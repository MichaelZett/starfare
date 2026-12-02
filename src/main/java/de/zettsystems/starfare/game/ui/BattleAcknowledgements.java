package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.auth.ui.UserContext;
import de.zettsystems.starfare.game.application.BattleAcknowledgementService;
import com.vaadin.flow.server.VaadinRequest;
import de.zettsystems.starfare.game.values.GameId;
import org.jspecify.annotations.Nullable;
import de.zettsystems.starfare.report.values.TurnReport;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which battles and other located events ({@link RoundWalkthrough}) of the current round report the player has
 * confirmed. Stored per account through {@link BattleAcknowledgementService}, so a reload, a new session or another
 * device neither skips nor repeats them.
 *
 * <p>Eine Instanz gehört zu einer View. Sie lädt den Stand einer Partie für alle Runden mit einer Abfrage und
 * hält ihn bis {@link #reload()}; die Views rufen das zu Beginn jedes Neuaufbaus. Innerhalb derselben Anfrage
 * bleibt der Stand: Mehrere Neuaufbauten einer Anfrage (Aktion und Rundfunk) lasen ihn sonst mehrfach
 * (Plattformmessung 30.11.2026), und eigene Bestätigungen trägt {@link #acknowledge} ohnehin sofort ein.
 */
final class BattleAcknowledgements {

    static final int START_TURN = 0;
    static final int START_EVENT = 0;

    private final BattleAcknowledgementService service;
    /** Confirmed event indices per round, per game. */
    private final Map<GameId, Map<Integer, Set<Integer>>> acknowledgedByGame = new HashMap<>();
    /** The request of the last {@link #reload()}; a second reload in the same request keeps the state. */
    private @Nullable Object reloadedIn;

    BattleAcknowledgements(BattleAcknowledgementService service) {
        this.service = service;
    }

    /** Verwirft den geladenen Stand; der nächste Zugriff liest ihn neu. */
    @SuppressWarnings("ReferenceEquality") // rationale: one reload per request object, not per equal request
    void reload() {
        Object request = VaadinRequest.getCurrent();
        if (request != null && request == reloadedIn) {
            return;
        }
        reloadedIn = request;
        acknowledgedByGame.clear();
    }

    Set<Integer> pending(GameId gameId, TurnReport report) {
        return pending(report, acknowledged(gameId, report.turn()));
    }

    /** Ob gerade diese Schlacht noch offen ist — nicht bloß eine andere am selben System. */
    boolean isPending(GameId gameId, TurnReport report, int eventIndex) {
        return isPending(report, eventIndex, acknowledged(gameId, report.turn()));
    }

    /** The first located event of the round the player has not gone through yet. */
    Optional<RoundWalkthrough.Step> walkthrough(GameId gameId, TurnReport report) {
        return RoundWalkthrough.current(report, acknowledged(gameId, report.turn()));
    }

    /** Confirms a battle or another located event; any other event, or one already confirmed, is left alone. */
    void acknowledge(GameId gameId, TurnReport report, int eventIndex) {
        Set<Integer> acknowledged = acknowledged(gameId, report.turn());
        if (!RoundWalkthrough.isOpen(report, eventIndex, acknowledged)) {
            return;
        }
        UserContext.currentPlayerId()
                .ifPresent(playerId -> service.acknowledge(playerId, gameId, report.turn(), eventIndex));
        Set<Integer> updated = new HashSet<>(acknowledged);
        updated.add(eventIndex);
        remember(gameId, report.turn(), Set.copyOf(updated));
    }

    /** Systeme mit mindestens einer noch nicht bestätigten Schlacht. */
    static Set<Integer> pending(TurnReport report, Set<Integer> acknowledgedIndices) {
        Set<Integer> pending = new HashSet<>();
        for (int eventIndex = 0; eventIndex < report.events().size(); eventIndex++) {
            if (!acknowledgedIndices.contains(eventIndex)) {
                report.events().get(eventIndex).battleSystemId().ifPresent(pending::add);
            }
        }
        return Set.copyOf(pending);
    }

    /** Original indices remain stable when cards are filtered or sorted. */
    static boolean isPending(TurnReport report, int eventIndex, Set<Integer> acknowledgedIndices) {
        return eventIndex >= 0 && eventIndex < report.events().size()
                && report.events().get(eventIndex).battleSystemId().isPresent()
                && !acknowledgedIndices.contains(eventIndex);
    }

    /**
     * Whether the player still has to see the start of the game ({@link StartCard}). Kept as event 0 of round 0,
     * which no report has; confirming the first real event later removes it with the older rounds.
     */
    boolean startOpen(GameId gameId) {
        return !acknowledged(gameId, START_TURN).contains(START_EVENT);
    }

    void confirmStart(GameId gameId) {
        if (!startOpen(gameId)) {
            return;
        }
        UserContext.currentPlayerId().ifPresent(playerId -> service.acknowledge(playerId, gameId, START_TURN, START_EVENT));
        remember(gameId, START_TURN, Set.of(START_EVENT));
    }

    private Set<Integer> acknowledged(GameId gameId, int turn) {
        return rounds(gameId).getOrDefault(turn, Set.of());
    }

    /** All rounds of the game, read once until the next {@link #reload()}. */
    private Map<Integer, Set<Integer>> rounds(GameId gameId) {
        return acknowledgedByGame.computeIfAbsent(gameId, _ -> new HashMap<>(UserContext.currentPlayerId()
                .map(playerId -> service.acknowledgedEventIndices(playerId, gameId))
                .orElse(Map.of())));
    }

    /** Confirming an event of a round drops the confirmations of earlier rounds, as the service does. */
    private void remember(GameId gameId, int turn, Set<Integer> acknowledged) {
        Map<Integer, Set<Integer>> rounds = rounds(gameId);
        rounds.keySet().removeIf(earlier -> earlier < turn);
        rounds.put(turn, acknowledged);
    }
}
