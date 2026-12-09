package de.zettsystems.starfare.game.application;

import de.zettsystems.gamesplatformapi.FinishedMatch;
import de.zettsystems.starfare.diplomacy.values.DiplomacyView;
import de.zettsystems.starfare.diplomacy.values.DiplomacyOrder;
import de.zettsystems.starfare.game.values.*;
import de.zettsystems.starfare.navigation.values.RoutePreview;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface GameService {
    Optional<de.zettsystems.starfare.economy.values.ProductionPlanPreview> previewProduction(
            GameId id, String account, de.zettsystems.starfare.economy.values.ProductionAllocation plan);

    de.zettsystems.starfare.economy.values.ProductionCommit commitProduction(
            GameId id, String account, de.zettsystems.starfare.economy.values.ProductionAllocation plan);

    Optional<DiplomacyView> diplomacyFor(GameId id, String account);
    boolean diplomacyOrder(GameId id, String account, int turn, DiplomacyOrder order);

    boolean allocateExpansion(GameId id, int playerId, int expectedTurn, int systemId, int points);

    /** The expansion share for every own system that follows the empire; shortened relocations are named. */
    de.zettsystems.starfare.economy.values.ProductionCommit commitEmpireShare(GameId id, String account, int turn, int share);

    de.zettsystems.starfare.game.values.RulesetCatalog rulesets();

    boolean editOrder(GameId gameId, int playerId, int expectedTurn, PlannedOrder expected, int target, int ships);
    boolean undoOrders(GameId gameId, int playerId, int expectedTurn);
    /**
     * Joint attack on one target: all sources arrive in the round of the slowest one. Sources that would arrive
     * earlier start later; their ships stay in the garrison until then. All or nothing.
     */
    boolean planJointAttack(GameId gameId, int playerId, int expectedTurn, int target,
                            List<de.zettsystems.starfare.fleet.values.FleetDispatch> dispatches);

    /** Cancels one planned later start of a joint attack while the round is open. */
    boolean cancelDeparture(GameId gameId, int playerId, int expectedTurn, PlannedDeparture expected);
    /**
     * The games the account sees in the lobby or the archive. The lobby takes the summaries from memory and asks
     * the variant rule once per variant; within one HTTP request it is read once while no game changes.
     */
    List<GameSummary> visibleGamesFor(String account, GameListScope scope);

    /**
     * One page of the finished games the account held a seat in, for the platform's list of finished matches:
     * latest end first, then by id. The end is the one stored when the game was archived first; a game its winner
     * continued runs again and is not listed until it ends anew. Only the games of the page are read; an archive
     * that can no longer be read makes its page shorter.
     */
    List<FinishedMatch> finishedMatchesOf(String account, int offset, int limit);
    Optional<GameSummary> summaryFor(GameId id, String account);
    boolean changeVisibility(GameId id, String actor, GameVisibility visibility);
    Optional<PlayerViewState> reviewFor(GameId id, String account);

    Optional<PlayerViewState> reviewFor(GameId id, String account, int perspective, boolean fogOfWar);
    List<Integer> replayTurns(GameId id, String account);
    List<ReplayEventMarker> replayEventMarkers(GameId id, String account, int perspective);
    Optional<PlayerViewState> replayFor(GameId id, String account, int perspective, int turn);
    Optional<PlayerViewState> viewForAccount(GameId id, String account);

    Optional<GameOutcomeStatistics> outcomeStatisticsFor(GameId id, String account);

    /** Whether {@link #continueAfterVictory} would succeed: the account won and full conquest is not yet the goal. */
    boolean canContinueAfterVictory(GameId gameId, String account);

    /** Lets the recorded winner continue the running match towards full conquest. */
    boolean continueAfterVictory(GameId gameId, String account);

    /** Current host-controlled round rules, visible only to a game participant. */
    Optional<RoundRules> roundRulesFor(GameId gameId, String account);

    /** Changes the two running round deadlines; only the current host may do so. */
    boolean updateRoundRules(GameId gameId, String actor, RoundRules rules);

    GameId newGame(GameSetup setup, @Nullable String hostPlayerId, String name);

    GameId newGame(GameSetup setup);

    /** The new-game wizard: creates, seats the host, opens to all and starts against the computer in one save. */
    de.zettsystems.starfare.game.values.HostedGame newHostedGame(GameSetup setup, String hostPlayerId, String name,
            String playerName, String empireName, boolean openToAll);

    List<GameId> listGames();

    List<GameId> loadedGames();

    String gameNameOf(GameId gameId);

    void abortGame(GameId gameId);

    boolean abortGame(GameId gameId, @Nullable String actorPlayerId);

    Optional<String> hostPlayerIdOf(GameId gameId);

    boolean canAbort(GameId gameId, @Nullable String playerId);

    boolean hasActiveGame(GameId gameId);

    boolean hasStartedGame(GameId gameId);

    boolean joinGame(GameId gameId, int playerId);

    Optional<Integer> joinGame(GameId gameId, @Nullable String playerId);

    Optional<Integer> joinGame(GameId gameId, @Nullable String playerId, String playerName, String empireName);

    Optional<Integer> seatFor(GameId gameId, @Nullable String playerId);

    Optional<Integer> inviteUser(GameId gameId, @Nullable String inviteePlayerId);

    Optional<Integer> revokeInvite(GameId gameId, @Nullable String inviteePlayerId);

    Map<String, Integer> invitedSeatsOf(GameId gameId);

    Optional<Integer> seatReservedFor(GameId gameId, @Nullable String inviteePlayerId);

    boolean canStartGame(GameId gameId);

    /**
     * Starts without asking who starts: for internal runs (single-player start in the wizard,
     * tests, fixtures). Anything a person triggers goes through {@link #startGame(GameId, String)}.
     */
    boolean startGame(GameId gameId);

    /** Whether {@code actor} may start the game now: only its host, once all human seats are taken. */
    boolean canStartGame(GameId gameId, @Nullable String actor);

    /** Starts the game on behalf of {@code actor}; refused for anyone but the host. */
    boolean startGame(GameId gameId, @Nullable String actor);

    PlayerViewState viewFor(GameId gameId, int playerId);

    PlayerViewState viewForObserver(GameId gameId);

    /** Read-only running-game view from a selected player's perspective. */
    Optional<PlayerViewState> observerViewFor(GameId gameId, String account, int perspective, boolean fogOfWar);

    boolean observeGame(GameId gameId, @Nullable String playerId);

    boolean leaveObserve(GameId gameId, @Nullable String playerId);

    boolean advanceForObserver(GameId gameId, @Nullable String playerId);

    boolean isAiOnly(GameId gameId);

    /** Whether the game was created as a tutorial and so shows aids for learning the game. */
    boolean isTutorial(GameId gameId);

    /** Keys of the tutorial hints this seat hid in this game. */
    java.util.Set<String> dismissedHints(GameId gameId, int playerId);

    /** Hides one tutorial hint for this seat in this game; only seated humans of a tutorial, only plain keys. */
    boolean dismissHint(GameId gameId, int playerId, String key);

    boolean isObserver(GameId gameId, @Nullable String playerId);

    boolean observersAllowed(GameId gameId);

    /** Lobby-level read model of the game; the UI never sees the mutable {@code GameState}. */
    GameSummary summaryOf(GameId gameId);

    int travelTurns(GameId gameId, int fromId, int toId);
    java.util.Optional<RoutePreview> routeFor(GameId id, int player, int from, int to);

    /** The direct Deep Space flight from an own system (extended rules), else empty. */
    java.util.Optional<RoutePreview> deepSpaceFor(GameId id, int player, int from, int to);

    /**
     * Round in which a fleet sent now from each own system would reach the target in a joint attack: only direct
     * flights, without a stop on the way; systems that cannot reach it so are left out.
     */
    java.util.Map<Integer, Integer> arrivalTurnsTo(GameId id, int player, int target);
    /** The own systems of {@link #arrivalTurnsTo} that no star road connects: they join through Deep Space. */
    java.util.Set<Integer> deepSpaceSourcesTo(GameId id, int player, int target);

    /** Direct range and target reachability around a source during target selection; empty without range rules. */
    java.util.Optional<de.zettsystems.starfare.navigation.values.RangeView> rangeFor(GameId id, int player, int from);

    boolean sendFleet(GameId gameId, int playerId, int fromId, int toId, int ships);

    boolean sendFleet(GameId gameId, int playerId, int expectedTurn, int fromId, int toId, int ships, int beneficiary);
    List<Player> conquestCandidates(GameId gameId, int playerId);

    /** Queues a fleet from the send dialog and names the reason when it is refused. */
    de.zettsystems.starfare.fleet.values.SendResult send(GameId id, int playerId,
                                                        de.zettsystems.starfare.fleet.values.SendRequest request);

    /** Ships of a system's free garrison that its own relocations need next round; the send dialog holds them back. */
    int relocationReserve(GameId id, int playerId, int systemId);

    default boolean addStandingOrder(GameId gameId, int playerId, int fromId, int toId, int ships) {
        return addStandingOrder(gameId, playerId, fromId, toId, ships, false);
    }
    /** A relocation, through Deep Space when {@code deepSpace}. */
    boolean addStandingOrder(GameId gameId, int playerId, int fromId, int toId, int ships, boolean deepSpace);

    /** Groesse, die eine Verlegung von {@code fromId} nach {@code toId} hoechstens haben darf. */
    int routingHeadroom(GameId gameId, int playerId, int fromId, int toId);

    boolean removeStandingOrder(GameId gameId, int playerId, int orderId);

    boolean removeStandingOrderFrom(GameId gameId, int playerId, int fromSystemId);

    boolean submitTurn(GameId gameId, int playerId);

    /**
     * Submits the round the person saw. A deadline that ended that round first wins: the submission is
     * then refused instead of counting for the next round, which the person has not seen yet.
     */
    boolean submitTurn(GameId gameId, int playerId, int expectedTurn);

    /**
     * Beendet die Runde, wenn ihre Frist (Runden- oder Nachzügler-Limit) abgelaufen ist. Wer nicht
     * abgegeben hat, zieht mit den bis dahin erteilten Befehlen; nach
     * {@link GameConfig#MAX_MISSED_ROUNDS} verpassten Fristen in derselben Partie (nicht nur in Folge)
     * übernimmt die KI den Sitz endgültig, ohne Wiedereinstieg.
     */
    boolean enforceRoundDeadline(GameId gameId, Instant now);

    int unloadInactiveSingleHumanGames();

    boolean kickHuman(GameId gameId, @Nullable String actorPlayerId, int seatId);

    /** Gives up for good: the computer takes over the seat and the player cannot reclaim it. */
    boolean resignGame(GameId gameId, int playerId);

    boolean leaveGame(GameId gameId, int playerId);

    boolean hasSignificantEventsFor(GameId gameId, int playerId);

    boolean isWaitingForOtherPlayers(GameId gameId, int playerId);

    boolean setFleetWait(GameId gameId, int playerId, int fleetId);

    boolean cancelOrder(GameId gameId, int playerId, int orderIndex);

    boolean disbandFleet(GameId gameId, int playerId, int fleetId);

    /**
     * Plans the fleet docked at an allied system to fly on to {@code toId} as a whole (K11i), in the round the person
     * saw; a later order for the same fleet replaces it.
     */
    boolean moveFleet(GameId gameId, int playerId, int expectedTurn, int fleetId, int toId, boolean deepSpace);

    /** Plans the docked fleet's flight to the nearest reachable own system; false without one. */
    boolean recallFleet(GameId gameId, int playerId, int expectedTurn, int fleetId);
}
