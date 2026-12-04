package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.game.domain.GameSession;
import de.zettsystems.starfare.game.domain.GameSessionEntity;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.domain.GameStateSnapshot;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.GameSummary;
import de.zettsystems.starfare.game.values.ReplayFrame;
import de.zettsystems.starfare.game.values.RulesetCatalog;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.annotation.PostConstruct;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JpaGameSessionStore implements GameSessionStore {

    private static final Logger LOG = LoggerFactory.getLogger(JpaGameSessionStore.class);

    private final GameSessionRepository repository;
    private final GameArchiveStore archives;
    private final ObjectMapper objectMapper;
    /** Writes the snapshot without its replay frames; those go to {@link ReplayFrameStore}. */
    private final ObjectMapper sessionWriter;
    private final ReplayFrameStore frames;
    /** Per loaded game the frames as they are stored, by identity: a save writes only frames not among them. */
    private final ConcurrentHashMap<GameId, Map<Integer, ReplayFrame>> storedFrames = new ConcurrentHashMap<>();
    /**
     * Per loaded game the snapshot and host as last committed: a save that would write the same writes nothing, such
     * as a refused action (measurement 04.12.2026: every call of writeState wrote, changed or not).
     */
    private final ConcurrentHashMap<GameId, Written> lastWritten = new ConcurrentHashMap<>();
    private final RulesetCatalog catalog;
    private final ConcurrentHashMap<GameId, GameSession> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<GameId, Instant> lastAccess = new ConcurrentHashMap<>();
    private final Set<GameId> readableIds = ConcurrentHashMap.newKeySet();
    /** Lobby summaries of unloaded games, taken at unload; a game is either cached or parked here. */
    private final ConcurrentHashMap<GameId, GameSummary> parked = new ConcurrentHashMap<>();
    private final Object cacheMonitor = new Object();
    private final java.util.concurrent.atomic.AtomicLong version = new java.util.concurrent.atomic.AtomicLong();

    JpaGameSessionStore(GameSessionRepository repository, GameArchiveStore archives, ObjectMapper objectMapper,
                        ReplayFrameStore frames) {
        this(repository, archives, objectMapper, RulesetCatalog.builtIn(), frames);
    }

    @Autowired
    JpaGameSessionStore(GameSessionRepository repository, GameArchiveStore archives, ObjectMapper objectMapper,
                        RulesetCatalog catalog, ReplayFrameStore frames) {
        this.catalog = catalog;
        this.repository = repository;
        this.archives = archives;
        this.objectMapper = objectMapper;
        this.sessionWriter = objectMapper.rebuild().addMixIn(GameStateSnapshot.class, WithoutReplayFrames.class).build();
        this.frames = frames;
    }

    private record Written(@Nullable String host, String json) {
    }

    /** Leaves the replay frames out of the written snapshot; reading still accepts them (snapshots before V2_18). */
    @JsonIgnoreProperties("replayFrames")
    private abstract static class WithoutReplayFrames {
    }

    /**
     * Stellt beim Start alle Partien wieder her. Eine Zeile, die sich nicht lesen
     * laesst — etwa ein Snapshot aus einem aelteren Schema — kostet nur diese
     * Partie, nicht den Start der Anwendung. Die Zeile bleibt unangetastet in der
     * DB, damit sie nachtraeglich untersucht oder repariert werden kann; sie ist
     * lediglich nicht im Cache und damit fuer die Anwendung unsichtbar.
     */
    @PostConstruct
    void loadFromDatabase() {
        int restored = 0;
        int skipped = 0;
        for (GameSessionEntity entity : repository.findAll()) {
            if (restore(entity)) {
                restored++;
            } else {
                skipped++;
            }
        }
        if (skipped > 0) {
            LOG.warn("Restored {} game session(s), skipped {} unreadable one(s); "
                    + "the affected rows are still in game_sessions", restored, skipped);
        } else {
            LOG.info("Restored {} game session(s) from DB", restored);
        }
    }

    private boolean restore(GameSessionEntity entity) {
        try {
            GameStateSnapshot snapshot = objectMapper.readValue(entity.getStateJson(), GameStateSnapshot.class);
            GameState state = GameState.fromSnapshot(snapshot);
            catalog.requireSupported(state.ruleset());
            String idValue = Objects.requireNonNull(entity.getId(), "Persisted game session must have an id");
            GameId id = GameId.of(idValue);
            Map<Integer, ReplayFrame> stored = mergeStoredFrames(id, state);
            if (cache.putIfAbsent(id, new GameSession(id, entity.getName(), entity.getHostPlayerId(), entity.getCreatedAt(), state)) == null) {
                // Ohne Zugriffszeit wäre die Partie für unloadInactiveSingleHumanGames nie untätig.
                lastAccess.put(id, Instant.now());
                storedFrames.put(id, stored);
            }
            readableIds.add(id);
            parked.remove(id);
            return true;
        } catch (RuntimeException e) {
            // Auch fromSnapshot kann an unvollstaendigen Altdaten scheitern, nicht nur Jackson.
            LOG.error("Skipping game session {}: snapshot could not be restored", entity.getId(), e);
            return false;
        }
    }

    /**
     * Adds the stored frames to those still embedded in the snapshot (written before V2_18, or by an older release
     * after a rollback); an embedded frame is the newer one. Returns the frames that need no writing.
     */
    private Map<Integer, ReplayFrame> mergeStoredFrames(GameId id, GameState state) {
        Map<Integer, ReplayFrame> embedded = state.replayFrames();
        Map<Integer, ReplayFrame> unchanged = new HashMap<>();
        frames.load(id).forEach((turn, frame) -> {
            if (embedded.putIfAbsent(turn, frame) == null) { unchanged.put(turn, frame); }
        });
        return unchanged;
    }

    @Override
    @Transactional
    public void save(GameSession session) {
        GameStateSnapshot snapshot = session.readState(state -> {
            catalog.requireSupported(state.ruleset());
            return GameState.toSnapshot(state);
        });
        Written current;
        try {
            current = new Written(session.hostPlayerId(), sessionWriter.writeValueAsString(snapshot));
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to persist game session " + session.id(), e);
        }
        boolean unchanged = current.equals(lastWritten.get(session.id()));
        synchronized (cacheMonitor) {
            cache.put(session.id(), session);
            readableIds.add(session.id());
            parked.remove(session.id());
            lastAccess.put(session.id(), Instant.now());
            if (!unchanged) { version.incrementAndGet(); }
        }
        if (!unchanged) {
            if (repository.replaceSnapshot(session.id().value(), current.json(), session.hostPlayerId()) == 0) {
                // Flushed at once: the frames below refer to the row.
                repository.saveAndFlush(new GameSessionEntity(session.id().value(), session.name(),
                        session.hostPlayerId(), session.createdAt(), current.json()));
            }
            archives.save(session, snapshot);
            // Only once committed: after a rollback the next save writes the snapshot again.
            afterCommit(() -> lastWritten.put(session.id(), current));
        }
        saveFrames(session.id(), Objects.requireNonNullElse(snapshot.replayFrames(), Map.of()));
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }

    /** Writes new and changed frames, removes those of rounds the game no longer has (a game set back). */
    // rationale: an unchanged frame is the very object stored before; equals would compare every system of every frame.
    @SuppressWarnings("ReferenceEquality")
    private void saveFrames(GameId id, Map<Integer, ReplayFrame> current) {
        Map<Integer, ReplayFrame> stored = storedFrames.getOrDefault(id, Map.of());
        Map<Integer, ReplayFrame> changed = new HashMap<>();
        current.forEach((turn, frame) -> { if (stored.get(turn) != frame) { changed.put(turn, frame); } });
        List<Integer> removed = stored.keySet().stream().filter(turn -> !current.containsKey(turn)).toList();
        frames.delete(id, removed);
        frames.write(id, changed);
        Map<Integer, ReplayFrame> written = Map.copyOf(current);
        // Only once committed: after a rollback the next save writes the frames again.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { storedFrames.computeIfPresent(id, (_, _) -> written); }
            });
            storedFrames.putIfAbsent(id, Map.of());
        } else {
            storedFrames.put(id, written);
        }
    }

    @Override
    public Optional<GameSession> load(GameId id) {
        synchronized (cacheMonitor) {
            GameSession cached = cache.get(id);
            if (cached != null) {
                return Optional.of(cached);
            }
            return repository.findById(id.value()).filter(this::restore).map(_ -> cache.get(id));
        }
    }

    @Override
    public List<GameId> listIds() {
        return repository.findAllIdsOrderByCreatedAt().stream()
                .map(GameId::of)
                .filter(readableIds::contains).toList();
    }

    @Override
    public List<GameId> loadedIds() {
        return List.copyOf(cache.keySet());
    }

    @Override
    public void delete(GameId id) {
        repository.deleteById(id.value());
        synchronized (cacheMonitor) {
            cache.remove(id);
            storedFrames.remove(id);
            lastWritten.remove(id);
            lastAccess.remove(id);
            readableIds.remove(id);
            parked.remove(id);
            version.incrementAndGet();
        }
    }

    @Override
    public void invalidate(GameId id) {
        synchronized (cacheMonitor) {
            cache.remove(id);
            storedFrames.remove(id);
            lastWritten.remove(id);
            lastAccess.remove(id);
            parked.remove(id);
            version.incrementAndGet();
        }
    }

    @Override
    public void touch(GameId id) {
        cache.computeIfPresent(id, (key, session) -> {
            lastAccess.put(key, Instant.now());
            return session;
        });
    }

    @Override
    public int unloadInactiveSingleHumanGames(Duration inactivity) {
        Instant cutoff = Instant.now().minus(inactivity);
        // readState nie unter cacheMonitor: save() läuft unter dem Schreib-Lock der
        // Partie und wartet auf cacheMonitor — umgekehrt verklemmten sich beide.
        List<Candidate> candidates = cache.entrySet().stream()
                .filter(entry -> isIdle(entry.getKey(), cutoff))
                .filter(entry -> entry.getValue().readState(state -> state.started()
                        && !state.gameOver() && state.originalHumanPlayerIds().size() == 1))
                .map(entry -> new Candidate(entry.getKey(), entry.getValue(), entry.getValue().summary()))
                .toList();
        int unloaded = 0;
        synchronized (cacheMonitor) {
            for (var candidate : candidates) {
                GameId id = candidate.id();
                // Zwischenzeitlich gespeichert oder berührt: nicht mehr untätig.
                if (isIdle(id, cutoff) && cache.remove(id, candidate.session())) {
                    lastAccess.remove(id);
                    storedFrames.remove(id);
                    lastWritten.remove(id);
                    parked.put(id, candidate.summary());
                    version.incrementAndGet();
                    unloaded++;
                }
            }
        }
        return unloaded;
    }

    @Override
    public long version() {
        return version.get();
    }

    @Override
    public Optional<GameSummary> parkedSummary(GameId id) {
        return Optional.ofNullable(parked.get(id));
    }

    private record Candidate(GameId id, GameSession session, GameSummary summary) {
    }

    private boolean isIdle(GameId id, Instant cutoff) {
        Instant accessed = lastAccess.get(id);
        return accessed != null && accessed.isBefore(cutoff);
    }
}
