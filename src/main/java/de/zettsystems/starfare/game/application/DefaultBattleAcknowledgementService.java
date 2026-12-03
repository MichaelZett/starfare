package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.game.domain.BattleAcknowledgementEntity;
import de.zettsystems.starfare.game.values.GameId;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "Spring-injected BattleAcknowledgementRepository is kept by reference for the bean's lifetime by design.")
public class DefaultBattleAcknowledgementService implements BattleAcknowledgementService {
    private static final Logger LOG = LoggerFactory.getLogger(DefaultBattleAcknowledgementService.class);
    /** Request attribute: confirmations already read in this request, by player and game. */
    private static final String REQUEST_CACHE = DefaultBattleAcknowledgementService.class.getName() + ".read";

    private final BattleAcknowledgementRepository repository;

    public DefaultBattleAcknowledgementService(BattleAcknowledgementRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Integer> acknowledgedEventIndices(String playerId, GameId gameId, int turn) {
        return Set.copyOf(repository.findEventIndices(playerId, gameId.value(), turn));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, Set<Integer>> acknowledgedEventIndices(String playerId, GameId gameId) {
        Map<String, Map<Integer, Set<Integer>>> read = requestCache();
        if (read == null) { return read(playerId, gameId); }
        return read.computeIfAbsent(key(playerId, gameId), _ -> read(playerId, gameId));
    }

    /**
     * Every map view refreshes with its own reader, and a change or broadcast refreshes all views of the request
     * (platform measurement 02.12.2026: up to four reads in one request). Views of the same player share one read;
     * the debug line shows which players remain. Outside a request (push, scheduler) it reads every time.
     */
    private Map<Integer, Set<Integer>> read(String playerId, GameId gameId) {
        LOG.debug("Reading battle acknowledgements of player {} in game {}", playerId, gameId.value());
        return Map.copyOf(repository.findKeys(playerId, gameId.value()).stream().collect(Collectors.groupingBy(
                BattleAcknowledgementEntity.Key::turn, Collectors.mapping(BattleAcknowledgementEntity.Key::eventIndex,
                        Collectors.toUnmodifiableSet()))));
    }

    @SuppressWarnings("unchecked")
    private static @org.jspecify.annotations.Nullable Map<String, Map<Integer, Set<Integer>>> requestCache() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request == null) { return null; }
        Object cached = request.getAttribute(REQUEST_CACHE, RequestAttributes.SCOPE_REQUEST);
        if (cached instanceof Map<?, ?> map) { return (Map<String, Map<Integer, Set<Integer>>>) map; }
        Map<String, Map<Integer, Set<Integer>>> created = new HashMap<>();
        request.setAttribute(REQUEST_CACHE, created, RequestAttributes.SCOPE_REQUEST);
        return created;
    }

    private static String key(String playerId, GameId gameId) { return playerId + "|" + gameId.value(); }

    @Override
    @Transactional
    public void acknowledge(String playerId, GameId gameId, int turn, int eventIndex) {
        repository.insertIfAbsent(playerId, gameId.value(), turn, eventIndex, Instant.now());
        repository.deleteEarlierTurns(playerId, gameId.value(), turn);
        var read = requestCache();
        if (read != null) { read.remove(key(playerId, gameId)); }
    }

    @Override
    @Transactional
    public void forgetGame(GameId gameId) {
        repository.deleteByGameId(gameId.value());
        var read = requestCache();
        if (read != null) { read.keySet().removeIf(key -> key.endsWith("|" + gameId.value())); }
    }
}
