package de.zettsystems.starfare.game.application;

import de.zettsystems.gamesplatformapi.FinishedMatch;
import de.zettsystems.starfare.diplomacy.application.DefaultDiplomacyService;
import de.zettsystems.starfare.diplomacy.application.DiplomacyService;
import de.zettsystems.starfare.diplomacy.domain.Treaties;
import de.zettsystems.starfare.diplomacy.values.DiplomacyView;
import de.zettsystems.starfare.diplomacy.values.DiplomacyOrder;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.economy.application.DefaultEconomyService;
import de.zettsystems.starfare.economy.application.EconomyService;
import de.zettsystems.starfare.economy.values.AllocationSplit;
import de.zettsystems.starfare.fleet.application.FleetService;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.config.GameTimingProperties;
import de.zettsystems.starfare.game.domain.GameSession;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.platform.ArchiveListing;
import de.zettsystems.starfare.game.values.*;
import de.zettsystems.starfare.navigation.domain.Routes;
import de.zettsystems.starfare.navigation.values.RoutePreview;
import de.zettsystems.starfare.report.application.ReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.turn.application.TurnEngine;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "Spring-injected collaborators are kept by reference for the bean's lifetime by design.")
public class DefaultGameService implements GameService {

    @Override
    public Optional<de.zettsystems.starfare.economy.values.ProductionPlanPreview> previewProduction(
            GameId id, String account, de.zettsystems.starfare.economy.values.ProductionAllocation plan) {
        return registry.find(id).flatMap(session -> registry.readState(id, state -> {
            Integer player = state.activeSeat(account);
            if (player == null || !canPlan(state, player, plan.turn())
                    || !access.visible(state, session.hostPlayerId(), account)) { return Optional.empty(); }
            GameState draft = GameState.copyOf(state);
            var relocations = allocate(draft, player, plan);
            if (relocations == null) { return Optional.empty(); }
            PlayerViewState view = playerViewBuilder.forPlayer(draft, player);
            return view.systems().stream().filter(system -> system.id() == plan.systemId())
                    .map(VisibleSystem::industry).filter(Objects::nonNull)
                    .map(industry -> new de.zettsystems.starfare.economy.values.ProductionPlanPreview(industry, view.empire(), relocations)).findFirst();
        }));
    }

    @Override
    public de.zettsystems.starfare.economy.values.ProductionCommit commitProduction(GameId id, String account,
                                     de.zettsystems.starfare.economy.values.ProductionAllocation plan) {
        var rejected = de.zettsystems.starfare.economy.values.ProductionCommit.REJECTED;
        if (!isRunningGame(id)) { return rejected; }
        var result = registry.writeState(id, state -> {
            Integer player = state.activeSeat(account);
            if (player == null || !canPlan(state, player, plan.turn()) || plan.expected() == null) { return rejected; }
            var visible = playerViewBuilder.forPlayer(state, player).systems().stream()
                    .filter(system -> system.id() == plan.systemId() && java.util.Objects.equals(system.ownerId(), player))
                    .map(VisibleSystem::industry).filter(Objects::nonNull).findFirst();
            if (visible.isEmpty() || !AllocationSplit.saved(visible.orElseThrow()).equals(plan.expected())) {
                return rejected;
            }
            var relocations = allocate(state, player, plan);
            return relocations == null ? rejected : new de.zettsystems.starfare.economy.values.ProductionCommit(true, relocations);
        });
        if (result.accepted()) { broadcaster.publish(new GameEvent.ProductionAllocationChanged(id)); }
        return result;
    }

    /**
     * Applies one production plan, then shortens the system's outgoing relocations when its
     * expected shipbuilding dropped below them. Returns null for a rejected plan. Validation fails
     * before any mutation, and the copy-based preview runs the very same steps.
     */
    private @org.jspecify.annotations.Nullable List<de.zettsystems.starfare.game.values.RelocationAdjustment> allocate(
            GameState state, int player, de.zettsystems.starfare.economy.values.ProductionAllocation plan) {
        int before = state.expectedShipProduction(plan.systemId());
        if (!economy.planExpansion(state, player, plan.systemId(), plan.policy())) { return null; }
        return trimmed(state, player, plan.systemId(), before);
    }

    /** Shortens the system's outgoing relocations when its expected shipbuilding dropped below them. */
    private List<de.zettsystems.starfare.game.values.RelocationAdjustment> trimmed(GameState state, int player, int systemId, int before) {
        if (state.expectedShipProduction(systemId) >= before) { return List.of(); }
        return fleetService.trimRelocations(state, player, systemId);
    }

    @Override
    public de.zettsystems.starfare.economy.values.ProductionCommit commitEmpireShare(GameId id, String account, int turn, int share) {
        var rejected = de.zettsystems.starfare.economy.values.ProductionCommit.REJECTED;
        if (!isRunningGame(id)) { return rejected; }
        var result = registry.writeState(id, state -> {
            Integer player = state.activeSeat(account);
            if (player == null || !canPlan(state, player, turn)) { return rejected; }
            Map<Integer, Integer> before = new java.util.HashMap<>();
            state.systems().forEach(system -> before.put(system.id(), state.expectedShipProduction(system.id())));
            var changed = economy.planEmpireExpansion(state, player, share);
            if (changed.isEmpty()) { return rejected; }
            List<de.zettsystems.starfare.game.values.RelocationAdjustment> relocations = new java.util.ArrayList<>();
            changed.orElseThrow().forEach(system -> relocations.addAll(trimmed(state, player, system, before.getOrDefault(system, 0))));
            return new de.zettsystems.starfare.economy.values.ProductionCommit(true, relocations);
        });
        if (result.accepted()) { broadcaster.publish(new GameEvent.ProductionAllocationChanged(id)); }
        return result;
    }

    private boolean canPlan(GameState state, int player, int expectedTurn) {
        return state.started() && !state.gameOver() && state.turn() == expectedTurn
                && state.joinedHumanPlayerIds().contains(player) && !state.submittedThisTurn().contains(player)
                && seatMayUseVariant(state, player);
    }

    /**
     * Whether the person on the seat may still use the game's variant; after a downgrade of the variant
     * the platform takes away its games too, the running ones included. A seat without an account
     * (a computer opponent) has nobody to ask.
     */
    private boolean seatMayUseVariant(GameState state, int seat) {
        return state.seatByUser().entrySet().stream().filter(entry -> entry.getValue() == seat)
                .allMatch(entry -> rulesetAccess.mayUse(state.ruleset(), entry.getKey()));
    }

    @Override
    public boolean allocateExpansion(GameId id, int playerId, int expectedTurn, int systemId, int points) {
        if (!isRunningGame(id)) { return false; }
        boolean accepted = registry.writeState(id, state -> {
            return canPlan(state, playerId, expectedTurn) && economy.allocateExpansion(state, playerId, systemId, points);
        });
        if (accepted) { broadcaster.publish(new GameEvent.ProductionAllocationChanged(id)); }
        return accepted;
    }

    @Override
    public Optional<DiplomacyView> diplomacyFor(GameId id, String account) {
        return registry.find(id).flatMap(session -> registry.readState(id, state -> {
            Integer seat = state.activeSeat(account);
            if (!state.victoryRules().alliancesAllowed() || !Routes.limited(state) || seat == null
                    || !access.mayCommand(state, account)
                    || !access.visible(state, session.hostPlayerId(), account)) { return Optional.empty(); }
            // Fallen empires are out: not offered, not listed, even before the next round takes them out of the treaties.
            var fallen = DefaultDiplomacyService.fallen(state);
            var treaties = Treaties.dropFallen(state.diplomacy(), fallen);
            return Optional.of(new DiplomacyView(state.turn(), seat, canPlan(state, seat, state.turn()),
                    state.players().stream().filter(player -> !fallen.contains(player.id())).toList(), new DiplomacyState(
                            treaties.nextId(), treaties.groups(), treaties.proposals().stream()
                            .filter(proposal -> proposal.voters().contains(seat)).toList()),
                    state.victoryRules().aiAlliancesAllowed(), state.victoryRules().allianceSystemPercent(), state.met(seat)));
        }));
    }
    @Override
    public boolean diplomacyOrder(GameId id, String account, int turn, DiplomacyOrder order) {
        if (!isRunningGame(id)) { return false; }
        boolean accepted = registry.writeState(id, state -> {
            Integer seat = state.activeSeat(account);
            return seat != null && canPlan(state, seat, turn)
                    && diplomacy.act(state, seat, order);
        });
        if (accepted) { broadcaster.publish(new GameEvent.DiplomacyChanged(id)); }
        return accepted;
    }
    @Override
    public RulesetCatalog rulesets() { return registry.rulesets(); }

    @Override
    public boolean editOrder(GameId id, int player, int turn, PlannedOrder expected, int target, int ships) {
        return registry.writeState(id, state -> canPlan(state, player, turn)
                && de.zettsystems.starfare.fleet.domain.OrderPlanning.edit(state, player, expected, target, ships));
    }

    @Override
    public boolean undoOrders(GameId id, int player, int turn) {
        return registry.writeState(id, state -> canPlan(state, player, turn) && state.undoOrders(player));
    }

    @Override
    public boolean planJointAttack(GameId id, int player, int turn, int target,
                                   List<de.zettsystems.starfare.fleet.values.FleetDispatch> dispatches) {
        return registry.writeState(id, state -> canPlan(state, player, turn)
                && de.zettsystems.starfare.fleet.domain.OrderPlanning.jointAttack(state, player, target, dispatches));
    }

    @Override
    public boolean cancelDeparture(GameId id, int player, int turn, PlannedDeparture expected) {
        return registry.writeState(id, state -> canPlan(state, player, turn)
                && de.zettsystems.starfare.fleet.domain.OrderPlanning.cancelDeparture(state, player,
                new de.zettsystems.starfare.fleet.values.ScheduledDeparture(player, expected.fromSystemId(),
                        expected.toSystemId(), expected.ships(), expected.departureTurn(), expected.arrivalTurn(),
                        expected.beneficiaryId(), expected.deepSpace() ? Boolean.TRUE : null)));
    }

    private static final Logger LOG = LoggerFactory.getLogger(DefaultGameService.class);
    private final EconomyService economy;
    private final DiplomacyService diplomacy;
    private final GameRegistry registry;
    private final GameAccessPolicy access;
    private final TurnEngine turnEngine;
    private final FleetService fleetService;
    private final ReportService reportService;
    private final AutoplayRunner autoplayRunner;
    private final Broadcaster broadcaster;
    private final PlayerViewBuilder playerViewBuilder;
    private final GameEndRecorder gameEnds;
    private final GameArchiveStore archives;
    private final BattleAcknowledgementService battleAcknowledgements;
    private final GameTimingProperties timing;
    private final RulesetAccess rulesetAccess;

    public DefaultGameService(GameRegistry registry, TurnEngine turnEngine, FleetService fleetService,
                              ReportService reportService, AutoplayRunner autoplayRunner, Broadcaster broadcaster,
                              PlayerViewBuilder playerViewBuilder, GameAccessPolicy access,
                              GameEndRecorder gameEnds, GameArchiveStore archives, GameTimingProperties timing,
                              BattleAcknowledgementService battleAcknowledgements) {
        this(registry, turnEngine, fleetService, reportService, autoplayRunner, broadcaster,
                playerViewBuilder, access, gameEnds, archives, timing, battleAcknowledgements, new DefaultEconomyService());
    }

    public DefaultGameService(GameRegistry registry, TurnEngine turnEngine, FleetService fleetService,
                              ReportService reportService, AutoplayRunner autoplayRunner, Broadcaster broadcaster,
                              PlayerViewBuilder playerViewBuilder, GameAccessPolicy access,
                              GameEndRecorder gameEnds, GameArchiveStore archives, GameTimingProperties timing,
                              BattleAcknowledgementService battleAcknowledgements, EconomyService economy) {
        this(registry, turnEngine, fleetService, reportService, autoplayRunner, broadcaster, playerViewBuilder,
                access, gameEnds, archives, timing, battleAcknowledgements, economy, new DefaultDiplomacyService());
    }

    public DefaultGameService(GameRegistry registry, TurnEngine turnEngine, FleetService fleetService,
                              ReportService reportService, AutoplayRunner autoplayRunner, Broadcaster broadcaster,
                              PlayerViewBuilder playerViewBuilder, GameAccessPolicy access,
                              GameEndRecorder gameEnds, GameArchiveStore archives, GameTimingProperties timing,
                              BattleAcknowledgementService battleAcknowledgements, EconomyService economy,
                              DiplomacyService diplomacy) {
        this(registry, turnEngine, fleetService, reportService, autoplayRunner, broadcaster, playerViewBuilder,
                access, gameEnds, archives, timing, battleAcknowledgements, economy, diplomacy,
                RulesetAccess.unrestricted());
    }

    @Autowired
    public DefaultGameService(GameRegistry registry, TurnEngine turnEngine, FleetService fleetService,
                              ReportService reportService, AutoplayRunner autoplayRunner, Broadcaster broadcaster,
                              PlayerViewBuilder playerViewBuilder, GameAccessPolicy access,
                              GameEndRecorder gameEnds, GameArchiveStore archives, GameTimingProperties timing,
                              BattleAcknowledgementService battleAcknowledgements, EconomyService economy,
                              DiplomacyService diplomacy, RulesetAccess rulesetAccess) {
        this.rulesetAccess = rulesetAccess;
        this.diplomacy = diplomacy;
        this.economy = economy;
        this.registry = registry;
        this.battleAcknowledgements = battleAcknowledgements;
        this.access = access;
        this.turnEngine = turnEngine;
        this.fleetService = fleetService;
        this.reportService = reportService;
        this.autoplayRunner = autoplayRunner;
        this.broadcaster = broadcaster;
        this.playerViewBuilder = playerViewBuilder;
        this.gameEnds = gameEnds;
        this.archives = archives;
        this.timing = timing;
    }

    @Override
    public GameId newGame(GameSetup setup, @Nullable String hostPlayerId, String name) {
        GameId id = registry.createGame(setup, hostPlayerId, name);
        broadcaster.publish(new GameEvent.GameCreated(id));
        return id;
    }

    @Override
    public HostedGame newHostedGame(GameSetup setup, String hostPlayerId, String name, String playerName,
                                    String empireName, boolean openToAll) {
        HostedGame created = registry.createHostedGame(setup, hostPlayerId, name, playerName, empireName, openToAll);
        // The same events as creating, joining, opening and starting one by one, in that order.
        broadcaster.publish(new GameEvent.GameCreated(created.id()));
        Integer seat = created.seat();
        if (seat != null) { broadcaster.publish(new GameEvent.PlayerJoined(created.id(), seat)); }
        if (openToAll) { broadcaster.publish(new GameEvent.VisibilityChanged(created.id())); }
        if (created.started()) { broadcaster.publish(new GameEvent.GameStarted(created.id())); }
        return created;
    }

    @Override
    public GameId newGame(GameSetup setup) {
        GameId id = registry.createGame(setup);
        broadcaster.publish(new GameEvent.GameCreated(id));
        return id;
    }

    @Override
    public List<GameId> listGames() {
        return registry.listIds();
    }

    @Override
    public List<GameId> loadedGames() {
        return registry.loadedIds();
    }

    @Override
    public String gameNameOf(GameId gameId) {
        return registry.find(gameId).map(GameSession::name)
                .or(() -> archives.load(gameId).map(GameArchiveStore.ArchivedGame::name)).orElse("");
    }

    @Override
    public void abortGame(GameId gameId) {
        // Taken before the game is deleted: the platform learns who took part in an aborted match.
        GameEvent.GameAborted aborted = registry.find(gameId)
                .map(session -> session.readState(state -> new GameEvent.GameAborted(gameId,
                        state.started() && !state.gameOver(), accountsInSeatOrder(state), state.tutorial(),
                        state.ruleset().variant())))
                .orElseGet(() -> new GameEvent.GameAborted(gameId));
        registry.abortGame(gameId);
        battleAcknowledgements.forgetGame(gameId);
        broadcaster.publish(aborted);
    }

    private static List<String> accountsInSeatOrder(GameState state) {
        return state.seatByUser().entrySet().stream().sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).toList();
    }

    @Override
    public boolean abortGame(GameId gameId, @Nullable String actorPlayerId) {
        if (!canAbort(gameId, actorPlayerId)) {
            return false;
        }
        abortGame(gameId);
        return true;
    }

    @Override
    public Optional<String> hostPlayerIdOf(GameId gameId) {
        return registry.find(gameId).map(GameSession::hostPlayerId);
    }

    @Override
    public boolean canAbort(GameId gameId, @Nullable String playerId) {
        if (playerId == null || playerId.isBlank()) {
            return false;
        }
        return registry.find(gameId).map(session -> registry.readState(gameId, state ->
                !state.gameOver() && access.visible(state, session.hostPlayerId(), playerId)
                        && (session.hostPlayerId() == null || playerId.equals(session.hostPlayerId())))).orElse(false);
    }

    @Override
    public boolean hasActiveGame(GameId gameId) {
        return registry.find(gameId).isPresent();
    }

    @Override
    public boolean hasStartedGame(GameId gameId) {
        return registry.find(gameId)
                .map(s -> s.readState(GameState::started))
                .orElseGet(() -> archives.load(gameId).map(game -> game.state().started() && game.state().gameOver())
                        .orElse(false));
    }

    /** Guard für Befehle: Reine Archivpartien liegen nicht in der Registry, writeState würfe. */
    private boolean isRunningGame(GameId gameId) {
        return registry.find(gameId)
                .map(s -> s.readState(GameState::started))
                .orElse(false);
    }

    @Override
    public boolean joinGame(GameId gameId, int playerId) {
        boolean joined = registry.joinHumanPlayer(gameId, playerId);
        if (joined) {
            broadcaster.publish(new GameEvent.PlayerJoined(gameId, playerId));
        }
        return joined;
    }

    @Override
    public Optional<Integer> joinGame(GameId gameId, @Nullable String playerId) {
        Optional<Integer> seat = registry.claimSeat(gameId, playerId);
        seat.ifPresent(pid -> broadcaster.publish(new GameEvent.PlayerJoined(gameId, pid)));
        return seat;
    }

    @Override
    public Optional<Integer> joinGame(GameId gameId, @Nullable String playerId, String playerName, String empireName) {
        Optional<Integer> seat = registry.claimSeat(gameId, playerId, playerName, empireName);
        seat.ifPresent(pid -> broadcaster.publish(new GameEvent.PlayerJoined(gameId, pid)));
        return seat;
    }

    @Override
    public Optional<Integer> seatFor(GameId gameId, @Nullable String playerId) {
        Optional<Integer> liveSeat = registry.seatOf(gameId, playerId);
        if (liveSeat.isPresent() || playerId == null) {
            return liveSeat;
        }
        return archives.load(gameId).map(game -> game.state().seatByUser().get(playerId));
    }

    @Override
    public Optional<Integer> inviteUser(GameId gameId, @Nullable String inviteePlayerId) {
        if (inviteePlayerId == null || inviteePlayerId.isBlank()
                || !rulesetAccess.mayUse(registry.readState(gameId, GameState::ruleset), inviteePlayerId)) {
            return Optional.empty();
        }
        Integer seat = registry.writeState(gameId, state -> {
            if (state.started() || state.gameOver()) {
                return null;
            }
            if (state.invitedSeats().containsKey(inviteePlayerId)) {
                return null;
            }
            if (state.seatByUser().containsKey(inviteePlayerId)) {
                return null;
            }
            Set<Integer> reserved = new HashSet<>(state.invitedSeats().values());
            Integer candidate = state.players().stream()
                    .filter(p -> !p.ai())
                    .map(Player::id)
                    .filter(pid -> !state.joinedHumanPlayerIds().contains(pid))
                    .filter(pid -> !reserved.contains(pid))
                    .findFirst().orElse(null);
            if (candidate == null) {
                return null;
            }
            state.invitedSeats().put(inviteePlayerId, candidate);
            return candidate;
        });
        if (seat != null) {
            broadcaster.publish(new GameEvent.InvitationChanged(gameId));
        }
        return Optional.ofNullable(seat);
    }

    @Override
    public Optional<Integer> revokeInvite(GameId gameId, @Nullable String inviteePlayerId) {
        if (inviteePlayerId == null) {
            return Optional.empty();
        }
        Integer seat = registry.writeState(gameId, state -> state.gameOver() ? null : state.invitedSeats().remove(inviteePlayerId));
        if (seat != null) {
            broadcaster.publish(new GameEvent.InvitationChanged(gameId));
        }
        return Optional.ofNullable(seat);
    }

    @Override
    public Map<String, Integer> invitedSeatsOf(GameId gameId) {
        return registry.readState(gameId, state -> Map.copyOf(state.invitedSeats()));
    }

    @Override
    public Optional<Integer> seatReservedFor(GameId gameId, @Nullable String inviteePlayerId) {
        if (inviteePlayerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(registry.readState(gameId, state -> state.invitedSeats().get(inviteePlayerId)));
    }

    @Override
    public boolean canStartGame(GameId gameId) {
        return registry.canStartGame(gameId);
    }

    @Override
    public boolean startGame(GameId gameId) {
        boolean started = registry.startGame(gameId);
        if (started) {
            broadcaster.publish(new GameEvent.GameStarted(gameId));
        }
        return started;
    }

    @Override
    public boolean canStartGame(GameId gameId, @Nullable String actor) {
        return mayStart(gameId, actor) && registry.canStartGame(gameId);
    }

    @Override
    public boolean startGame(GameId gameId, @Nullable String actor) {
        return mayStart(gameId, actor) && startGame(gameId);
    }

    /** The host starts; a game whose host has gone may be started by any seated person. */
    private boolean mayStart(GameId gameId, @Nullable String actor) {
        if (actor == null || actor.isBlank() || registry.find(gameId).isEmpty()) {
            return false;
        }
        String host = registry.require(gameId).hostPlayerId();
        if (host != null && !host.isBlank()) {
            return host.equals(actor);
        }
        return registry.readState(gameId, state -> state.seatByUser().containsKey(actor));
    }

    @Override
    public PlayerViewState viewFor(GameId gameId, int playerId) {
        return registry.readState(gameId, state -> playerViewBuilder.forPlayer(state, playerId));
    }

    @Override
    public PlayerViewState viewForObserver(GameId gameId) {
        return registry.readState(gameId, playerViewBuilder::forObserver);
    }

    @Override
    public Optional<PlayerViewState> observerViewFor(GameId id, String account, int perspective, boolean fogOfWar) {
        return registry.find(id).flatMap(session -> registry.readState(id, state -> {
            boolean permitted = !state.gameOver()
                    && state.observers().contains(account)
                    && access.canObserve(state, session.hostPlayerId(), account);
            boolean knownPerspective = state.players().stream().anyMatch(player -> player.id() == perspective);
            if (!permitted || !knownPerspective) {
                return Optional.empty();
            }
            return Optional.of(playerViewBuilder.forReview(state, perspective, fogOfWar));
        }));
    }

    @Override
    public boolean observeGame(GameId gameId, @Nullable String playerId) {
        if (registry.find(gameId).isEmpty() || playerId == null || playerId.isBlank()) {
            return false;
        }
        boolean newcomersAdmitted = rulesetAccess.mayUse(registry.readState(gameId, GameState::ruleset), playerId);
        boolean added = registry.writeState(gameId, state -> {
            if (state.gameOver()) {
                return false;
            }
            if (!newcomersAdmitted && !state.observers().contains(playerId) && !state.seatByUser().containsKey(playerId)) {
                return false;
            }
            if (!access.canObserve(state, registry.require(gameId).hostPlayerId(), playerId)) {
                return false;
            }
            state.observers().add(playerId);
            return true;
        });
        if (added) {
            broadcaster.publish(new GameEvent.ObserverJoined(gameId, playerId));
        }
        return added;
    }

    @Override
    public boolean leaveObserve(GameId gameId, @Nullable String playerId) {
        if (playerId == null) {
            return false;
        }
        boolean removed = registry.writeState(gameId, state -> !state.gameOver() && state.observers().remove(playerId));
        if (removed) {
            broadcaster.publish(new GameEvent.ObserverLeft(gameId, playerId));
            if (shouldAutoplay(gameId)) {
                autoplayRunner.autoplayToEnd(gameId);
            }
        }
        return removed;
    }

    private boolean shouldAutoplay(GameId gameId) {
        return registry.readState(gameId, state ->
                state.started()
                        && !state.gameOver()
                        && state.observers().isEmpty()
                        && state.joinedHumanPlayerIds().isEmpty());
    }

    @Override
    public boolean advanceForObserver(GameId gameId, @Nullable String playerId) {
        if (playerId == null || playerId.isBlank()) {
            return false;
        }
        TurnResult result = registry.writeState(gameId, state -> {
            if (!state.started() || state.gameOver()) {
                return TurnResult.REJECTED;
            }
            if (!state.observers().contains(playerId)) {
                return TurnResult.REJECTED;
            }
            if (!state.joinedHumanPlayerIds().isEmpty()) {
                return TurnResult.REJECTED;
            }
            turnEngine.advanceTurn(state);
            state.submittedThisTurn().clear();
            return captureTurnResult(state);
        });
        publishTurnResult(gameId, result);
        return !TurnResult.REJECTED.equals(result);
    }

    @Override
    public boolean isAiOnly(GameId gameId) {
        return registry.find(gameId)
                .map(s -> s.readState(state -> state.joinedHumanPlayerIds().isEmpty()))
                .orElse(false);
    }

    private static final java.util.regex.Pattern HINT_KEY = java.util.regex.Pattern.compile("[a-z_]+([.][a-z_]+)*");
    private static final int MAX_HINT_KEY = 64;

    @Override
    public java.util.Set<String> dismissedHints(GameId gameId, int playerId) {
        return registry.find(gameId).map(_ -> registry.readState(gameId, state -> state.dismissedHints(playerId)))
                .orElse(java.util.Set.of());
    }

    @Override
    public boolean dismissHint(GameId gameId, int playerId, String key) {
        if (key.length() > MAX_HINT_KEY || !HINT_KEY.matcher(key).matches() || registry.find(gameId).isEmpty()) { return false; }
        return registry.writeState(gameId, state -> state.tutorial() && state.joinedHumanPlayerIds().contains(playerId)
                && state.dismissHint(playerId, key));
    }

    @Override
    public boolean isTutorial(GameId gameId) {
        return registry.find(gameId).map(s -> s.readState(GameState::tutorial)).orElse(false);
    }

    @Override
    public boolean isObserver(GameId gameId, @Nullable String playerId) {
        if (playerId == null) {
            return false;
        }
        return registry.find(gameId)
                .map(s -> s.readState(state -> state.observers().contains(playerId)))
                .orElse(false);
    }

    @Override
    public boolean observersAllowed(GameId gameId) {
        return registry.find(gameId).map(s -> s.readState(GameState::observersAllowed)).orElse(false);
    }

    @Override
    public GameSummary summaryOf(GameId gameId) {
        String name = gameNameOf(gameId);
        String hostPlayerId = hostPlayerIdOf(gameId).orElse(null);
        return registry.readState(gameId, state -> summaryOf(gameId, name, hostPlayerId, state));
    }

    private static GameSummary summaryOf(GameId gameId, String name, @Nullable String hostPlayerId, GameState state) {
        return GameSession.summaryOf(gameId, name, hostPlayerId, state);
    }

    @Override
    public java.util.Optional<RoutePreview> routeFor(GameId id, int player, int from, int to) {
        return registry.readState(id, state -> Routes.plan(state, player, from, to));
    }

    @Override
    public java.util.Optional<RoutePreview> deepSpaceFor(GameId id, int player, int from, int to) {
        return registry.readState(id, state -> Routes.deepSpace(state, player, from, to));
    }

    @Override
    public Map<Integer, Integer> arrivalTurnsTo(GameId id, int player, int target) {
        return registry.readState(id, state -> {
            Map<Integer, Integer> arrivals = new java.util.HashMap<>();
            for (StarSystem system : state.systems()) {
                if (Objects.equals(system.ownerId(), player) && system.id() != target) {
                    // Only direct flights: no stop on the way (User 09.12.2026), Deep Space without a road (04.12.2026).
                    Routes.jointFlight(state, player, system.id(), target)
                            .ifPresent(route -> arrivals.put(system.id(), state.turn() + route.rounds()));
                }
            }
            return Map.copyOf(arrivals);
        });
    }

    @Override
    public java.util.Set<Integer> deepSpaceSourcesTo(GameId id, int player, int target) {
        return registry.readState(id, state -> state.systems().stream()
                .filter(system -> Objects.equals(system.ownerId(), player) && system.id() != target
                        && Routes.onlyDeepSpace(state, player, system.id(), target))
                .map(StarSystem::id).collect(java.util.stream.Collectors.toUnmodifiableSet()));
    }

    @Override
    public java.util.Optional<de.zettsystems.starfare.navigation.values.RangeView> rangeFor(GameId id, int player, int from) {
        return registry.readState(id, state -> Routes.rangeFrom(state, player, from));
    }

    @Override
    public int travelTurns(GameId gameId, int fromId, int toId) {
        return registry.readState(gameId, state -> state.travelRounds(fromId, toId));
    }

    @Override
    public boolean sendFleet(GameId gameId, int playerId, int fromId, int toId, int ships) {
        if (!isRunningGame(gameId)) {
            return false;
        }
        return registry.writeState(gameId, state -> !state.gameOver() && fleetService.queueSend(state, playerId, fromId, toId, ships));
    }

    @Override
    public boolean sendFleet(GameId id, int player, int turn, int from, int to, int ships, int beneficiary) {
        if (!isRunningGame(id)) { return false; }
        return registry.writeState(id, state -> canPlan(state, player, turn)
                && fleetService.queueSend(state, player, from, to, ships, beneficiary));
    }
    @Override
    public de.zettsystems.starfare.fleet.values.SendResult send(GameId id, int player,
                                                               de.zettsystems.starfare.fleet.values.SendRequest request) {
        var locked = de.zettsystems.starfare.fleet.values.SendResult.LOCKED;
        if (!isRunningGame(id)) { return locked; }
        return registry.writeState(id, state -> {
            if (state.started() && !state.gameOver() && state.turn() != request.expectedTurn()) {
                return de.zettsystems.starfare.fleet.values.SendResult.ROUND_CHANGED;
            }
            return canPlan(state, player, request.expectedTurn()) ? fleetService.queueSend(state, player, request) : locked;
        });
    }

    @Override
    public int relocationReserve(GameId id, int player, int systemId) {
        return registry.readState(id, state -> fleetService.relocationReserve(state, player, systemId));
    }

    @Override
    public List<Player> conquestCandidates(GameId id, int player) {
        return registry.readState(id, state -> state.players().stream()
                .filter(candidate -> candidate.id() == player || state.allied(player, candidate.id())).toList());
    }

    @Override
    public boolean addStandingOrder(GameId gameId, int playerId, int fromId, int toId, int ships, boolean deepSpace) {
        if (!isRunningGame(gameId)) {
            return false;
        }
        return registry.writeState(gameId,
                state -> !state.gameOver() && fleetService.addStandingOrder(state, playerId, fromId, toId, ships, deepSpace) > 0);
    }

    @Override
    public int routingHeadroom(GameId gameId, int playerId, int fromId, int toId) {
        return registry.readState(gameId, state -> fleetService.routingHeadroom(state, playerId, fromId, toId));
    }

    @Override
    public boolean removeStandingOrder(GameId gameId, int playerId, int orderId) {
        return registry.writeState(gameId, state -> !state.gameOver() && fleetService.removeStandingOrder(state, playerId, orderId));
    }

    @Override
    public boolean removeStandingOrderFrom(GameId gameId, int playerId, int fromSystemId) {
        return registry.writeState(gameId, state -> !state.gameOver() && fleetService.removeStandingOrderFrom(state, playerId, fromSystemId));
    }

    @Override
    public boolean submitTurn(GameId gameId, int playerId) {
        return submit(gameId, playerId, null);
    }

    @Override
    public boolean submitTurn(GameId gameId, int playerId, int expectedTurn) {
        return submit(gameId, playerId, expectedTurn);
    }

    private boolean submit(GameId gameId, int playerId, @Nullable Integer expectedTurn) {
        SubmitResult result = registry.writeState(gameId, state -> {
            if (!state.started() || state.gameOver()) {
                return new SubmitResult(false, TurnResult.REJECTED);
            }
            if (expectedTurn != null && state.turn() != expectedTurn) {
                return new SubmitResult(false, TurnResult.REJECTED);
            }
            if (!state.joinedHumanPlayerIds().contains(playerId) || !seatMayUseVariant(state, playerId)) {
                return new SubmitResult(false, TurnResult.REJECTED);
            }
            state.submittedThisTurn().add(playerId);
            TurnResult turn = maybeAdvance(state);
            return new SubmitResult(true, turn);
        });
        if (result.accepted()) {
            broadcaster.publish(new GameEvent.PlayerSubmitted(gameId, playerId));
            publishTurnResult(gameId, result.turnResult());
        }
        return result.accepted();
    }

    @Override
    public boolean enforceRoundDeadline(GameId gameId, Instant now) {
        // Billiger Vorfilter: writeState persistiert bei jedem Aufruf einen Snapshot,
        // der Scheduler laeuft aber alle paar Sekunden ueber saemtliche Partien.
        if (!registry.readState(gameId, state -> deadlinePassed(state, now))) {
            return false;
        }
        DeadlineResult result = registry.writeState(gameId, state -> {
            if (!deadlinePassed(state, now)) {
                return DeadlineResult.none();
            }
            Set<Integer> late = Set.copyOf(state.pendingHumanPlayerIds());
            Set<Integer> handedOver = new HashSet<>();
            for (int id : late) {
                state.missedRounds().merge(id, 1, Integer::sum);
                if (state.timedOut(id)) {
                    handedOver.add(id);
                }
            }
            List<String> abandonedBy = handedOver.stream()
                    .map(id -> state.seatByUser().entrySet().stream()
                            .filter(entry -> Objects.equals(entry.getValue(), id))
                            .map(Map.Entry::getKey).findFirst().orElse(null))
                    .filter(Objects::nonNull)
                    .toList();
            // Places count before any seat changes hands, so that two seats removed together rank alike.
            handedOver.forEach(state::keepTimedOutPlace);
            handedOver.forEach(id -> {
                state.updatePlayer(id, Player::asAi);
                state.joinedHumanPlayerIds().remove(id);
                state.pendingOrders().remove(id);
                state.replaceDepartures(id, List.of());
                // The count stays, so the seat stays timed out: no way back (TIMED_OUT, platform decision
                // 19.11.2026). seatByUser stays as well, so the former player still reads chat and review.
            });
            List<GameEvent.RoundMissed> missed = state.seatByUser().entrySet().stream()
                    .filter(entry -> late.contains(entry.getValue()))
                    .map(entry -> new GameEvent.RoundMissed(gameId, entry.getKey(), state.turn(),
                            state.missedRounds().getOrDefault(entry.getValue(), 0), handedOver.contains(entry.getValue()), now))
                    .toList();
            // Wer die Frist verpasst, zieht mit den bis dahin erteilten Befehlen.
            return new DeadlineResult(late, handedOver, abandonedBy, missed, advance(state));
        });
        if (result.late().isEmpty()) {
            return false;
        }
        LOG.info("Round deadline passed in game {}: seat(s) {} missed it, seat(s) {} handed to the AI",
                gameId, result.late(), result.handedOver());
        result.missed().forEach(broadcaster::publish);
        result.handedOver().forEach(seatId -> broadcaster.publish(new GameEvent.SeatAbandoned(gameId, seatId)));
        publishTurnResult(gameId, result.turnResult());
        result.abandonedBy().forEach(playerId -> transferHostIfNeeded(gameId, playerId));
        if (shouldAutoplay(gameId)) {
            autoplayRunner.autoplayToEnd(gameId);
        }
        return true;
    }

    @Override
    public int unloadInactiveSingleHumanGames() {
        return registry.unloadInactiveSingleHumanGames(timing.singlePlayerUnloadAfter());
    }

    private static boolean deadlinePassed(GameState state, Instant now) {
        Instant deadline = state.roundDeadline();
        return deadline != null && !deadline.isAfter(now) && !state.pendingHumanPlayerIds().isEmpty();
    }

    private record DeadlineResult(Set<Integer> late, Set<Integer> handedOver, List<String> abandonedBy,
                                  List<GameEvent.RoundMissed> missed, TurnResult turnResult) {
        static DeadlineResult none() {
            return new DeadlineResult(Set.of(), Set.of(), List.of(), List.of(), TurnResult.REJECTED);
        }
    }

    @Override
    public boolean kickHuman(GameId gameId, @Nullable String actorPlayerId, int seatId) {
        if (!canAbort(gameId, actorPlayerId)) {
            return false;
        }
        String kickedPlayerId = playerIdBySeat(gameId, seatId).orElse(null);
        KickResult kick = registry.writeState(gameId, state -> resolveKick(state, seatId, actorPlayerId, kickedPlayerId));
        if (kick.accepted()) {
            broadcaster.publish(new GameEvent.SeatAbandoned(gameId, seatId));
            publishTurnResult(gameId, kick.turnResult());
            if (shouldAutoplay(gameId)) {
                autoplayRunner.autoplayToEnd(gameId);
            }
        }
        return kick.accepted();
    }

    @Override
    public boolean leaveGame(GameId gameId, int playerId) {
        return handOverToComputer(gameId, playerId, false);
    }

    @Override
    public boolean resignGame(GameId gameId, int playerId) {
        return handOverToComputer(gameId, playerId, true);
    }

    /** Leaving keeps the way back open where re-entry is allowed; resigning closes it for good. */
    private boolean handOverToComputer(GameId gameId, int playerId, boolean resign) {
        SubmitResult result = registry.writeState(gameId, state -> {
            if (!state.started() || state.gameOver()) {
                return new SubmitResult(false, TurnResult.REJECTED);
            }
            if (!state.joinedHumanPlayerIds().contains(playerId)) {
                return new SubmitResult(false, TurnResult.REJECTED);
            }
            boolean fallen = state.fallen(playerId);
            if (resign && !fallen) { state.resignedSeats().add(playerId); }
            if (fallen) { state.fallenDepartedSeats().add(playerId); }
            state.updatePlayer(playerId, Player::asAi);
            state.joinedHumanPlayerIds().remove(playerId);
            state.submittedThisTurn().remove(playerId);
            state.pendingOrders().remove(playerId);
            state.replaceDepartures(playerId, List.of());
            TurnResult turn = maybeAdvance(state);
            return new SubmitResult(true, turn);
        });
        if (result.accepted()) {
            broadcaster.publish(new GameEvent.SeatAbandoned(gameId, playerId));
            publishTurnResult(gameId, result.turnResult());
            playerIdBySeat(gameId, playerId).ifPresent(leavingPlayerId ->
                    transferHostIfNeeded(gameId, leavingPlayerId));
            if (shouldAutoplay(gameId)) {
                autoplayRunner.autoplayToEnd(gameId);
            }
        }
        return result.accepted();
    }

    private Optional<String> playerIdBySeat(GameId gameId, int playerId) {
        return registry.readState(gameId, state -> state.seatByUser().entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue() == playerId)
                .map(Map.Entry::getKey)
                .findFirst());
    }

    private void transferHostIfNeeded(GameId gameId, String leavingPlayerId) {
        registry.writeState(gameId, state -> {
            GameSession session = registry.require(gameId);
            if (!leavingPlayerId.equals(session.hostPlayerId())) { return null; }
            String newHost = state.joinedHumanPlayerIds().stream().sorted()
                    .map(pid -> state.seatByUser().entrySet().stream()
                            .filter(entry -> entry.getValue().equals(pid))
                            .map(Map.Entry::getKey).findFirst().orElse(null))
                    .filter(Objects::nonNull).findFirst().orElse(null);
            session.transferHostTo(newHost);
            return null;
        });
        broadcaster.publish(new GameEvent.HostChanged(gameId, hostPlayerIdOf(gameId).orElse(null)));
    }

    private KickResult resolveKick(GameState state, int seatId, @Nullable String actorPlayerId, @Nullable String kickedPlayerId) {
        if (state.gameOver()) {
            return new KickResult(false, TurnResult.REJECTED);
        }
        boolean existsAsHuman = state.players().stream().anyMatch(p -> p.id() == seatId && !p.ai());
        if (!existsAsHuman) {
            return new KickResult(false, TurnResult.REJECTED);
        }
        if (kickedPlayerId != null && kickedPlayerId.equals(actorPlayerId)) {
            return new KickResult(false, TurnResult.REJECTED);
        }
        if (!state.started()) {
            return kickBeforeStart(state, seatId, kickedPlayerId);
        }
        return kickDuringGame(state, seatId, kickedPlayerId);
    }

    private KickResult kickBeforeStart(GameState state, int seatId, @Nullable String kickedPlayerId) {
        state.updatePlayer(seatId, Player::asAi);
        state.joinedHumanPlayerIds().remove(seatId);
        if (kickedPlayerId != null) {
            state.seatByUser().remove(kickedPlayerId);
        }
        return new KickResult(true, TurnResult.NONE);
    }

    private KickResult kickDuringGame(GameState state, int seatId, @Nullable String kickedPlayerId) {
        if (!state.joinedHumanPlayerIds().contains(seatId)) {
            return new KickResult(false, TurnResult.REJECTED);
        }
        state.updatePlayer(seatId, Player::asAi);
        state.joinedHumanPlayerIds().remove(seatId);
        state.submittedThisTurn().remove(seatId);
        state.pendingOrders().remove(seatId);
        state.replaceDepartures(seatId, List.of());
        if (kickedPlayerId != null) {
            state.seatByUser().remove(kickedPlayerId);
        }
        return new KickResult(true, maybeAdvance(state));
    }

    private TurnResult maybeAdvance(GameState state) {
        if (state.joinedHumanPlayerIds().isEmpty()) {
            return TurnResult.NONE;
        }
        // Fallen empires only watch: they hold no round up, and alone they move it on themselves.
        if (state.submittedThisTurn().containsAll(state.activeHumanPlayerIds())) {
            return advance(state);
        }
        state.updateStragglerClock(Instant.now());
        return TurnResult.NONE;
    }

    private TurnResult advance(GameState state) {
        turnEngine.advanceTurn(state);
        state.submittedThisTurn().clear();
        return captureTurnResult(state);
    }

    private TurnResult captureTurnResult(GameState state) {
        if (state.gameOver()) {
            return new TurnResult.Finished(state.turn(), state.winnerId(), state.outcome().winnerIds(), state.outcome().allianceId());
        }
        return new TurnResult.Advanced(state.turn());
    }

    private void publishTurnResult(GameId gameId, TurnResult result) {
        switch (result) {
            case TurnResult.Advanced(int turn) -> broadcaster.publish(new GameEvent.TurnAdvanced(gameId, turn));
            case TurnResult.Finished(int turn, Integer winnerId, var winnerIds, var allianceId) -> {
                gameEnds.recordFinishedGame(gameId);
                broadcaster.publish(new GameEvent.TurnAdvanced(gameId, turn));
                broadcaster.publish(new GameEvent.GameFinished(gameId, winnerId, winnerIds, allianceId));
            }
            case TurnResult.None _ -> {
                // no event — nothing to publish when no turn was processed
            }
            case TurnResult.Rejected _ -> {
                // no event — rejections are surfaced to callers, not broadcast
            }
        }
    }

    @Override
    public boolean hasSignificantEventsFor(GameId gameId, int playerId) {
        return registry.readState(gameId, state -> reportService.hasSignificantEventsFor(state, playerId));
    }

    @Override
    public boolean isWaitingForOtherPlayers(GameId gameId, int playerId) {
        return registry.readState(gameId, state ->
                state.submittedThisTurn().contains(playerId)
                        && !state.submittedThisTurn().containsAll(state.joinedHumanPlayerIds()));
    }

    @Override
    public boolean setFleetWait(GameId gameId, int playerId, int fleetId) {
        if (!isRunningGame(gameId)) {
            return false;
        }
        return registry.writeState(gameId, state -> !state.gameOver() && fleetService.queueWait(state, playerId, fleetId));
    }

    @Override
    public boolean cancelOrder(GameId gameId, int playerId, int orderIndex) {
        return registry.writeState(gameId, state -> {
            if (state.gameOver()) { return false; }
            List<FleetOrder> orders = state.pendingOrders().get(playerId);
            if (orders == null || orderIndex < 0 || orderIndex >= orders.size()) {
                return false;
            }
            state.rememberOrders(playerId);
            orders.remove(orderIndex);
            return true;
        });
    }

    @Override
    public boolean moveFleet(GameId gameId, int playerId, int expectedTurn, int fleetId, int toId, boolean deepSpace) {
        if (!isRunningGame(gameId)) { return false; }
        return registry.writeState(gameId, state -> canPlan(state, playerId, expectedTurn)
                && fleetService.queueMove(state, playerId, fleetId, toId, deepSpace));
    }

    @Override
    public boolean recallFleet(GameId gameId, int playerId, int expectedTurn, int fleetId) {
        if (!isRunningGame(gameId)) { return false; }
        return registry.writeState(gameId, state -> canPlan(state, playerId, expectedTurn)
                && fleetService.homeFor(state, playerId, fleetId)
                        .map(home -> fleetService.queueMove(state, playerId, fleetId, home, false)).orElse(false));
    }

    @Override
    public boolean disbandFleet(GameId gameId, int playerId, int fleetId) {
        if (!isRunningGame(gameId)) {
            return false;
        }
        return registry.writeState(gameId, state -> !state.gameOver() && fleetService.queueDisband(state, playerId, fleetId));
    }

    @Override
    public List<GameSummary> visibleGamesFor(String account, GameListScope scope) {
        if (scope == GameListScope.LOBBY) {
            // The version first: a change while the list is built makes the next read build it anew.
            long version = registry.version();
            return perRequest("lobby." + account, version, () -> lobbyOf(account));
        }
        List<GameSummary> live = registry.listIds().stream().map(id -> summaryFor(id, account)).flatMap(Optional::stream).toList();
        var archived = archives.all().stream()
                .filter(game -> access.canReview(game.state(), game.hostPlayerId(), account))
                .map(game -> summaryOf(game.id(), game.name(), game.hostPlayerId(), game.state())).toList();
        return Stream.concat(live.stream().filter(GameSummary::gameOver), archived.stream())
                .collect(Collectors.toMap(GameSummary::gameId, summary -> summary, (first, _) -> first)).values().stream().toList();
    }
    /**
     * Running and open games the account sees, in one pass: summaries from memory (parked ones for unloaded games),
     * no archive lookups, and the variant rule asked once per variant. A game of a variant the account may no
     * longer use stays hidden, its own included (V2).
     */
    private List<GameSummary> lobbyOf(String account) {
        var usable = rulesetAccess.usableBy(account);
        return registry.listIds().stream().map(this::currentSummary).flatMap(Optional::stream)
                .filter(summary -> !summary.gameOver() && access.visible(summary, account, usable)).toList();
    }

    private Optional<GameSummary> currentSummary(GameId id) {
        return registry.parkedSummary(id).or(() -> registry.find(id).map(GameSession::summary));
    }

    private record RequestEntry(long version, Object value) {
    }

    /**
     * Keeps a read model for the rest of the current HTTP request. The platform builds a page from several lists of
     * the same game (running, open, invitations), each from the same lobby; within one request they share one pass.
     * The value counts only while the given version is unchanged, so a change in the same request reads anew.
     * Outside a request (push, scheduler, tests without one) it computes every time.
     */
    @SuppressWarnings("unchecked")
    private static <T> T perRequest(String key, long version, java.util.function.Supplier<T> compute) {
        var request = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (request == null) {
            return compute.get();
        }
        String attribute = DefaultGameService.class.getName() + "." + key;
        int scope = org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST;
        if (request.getAttribute(attribute, scope) instanceof RequestEntry entry && entry.version() == version) {
            return (T) entry.value();
        }
        T value = compute.get();
        request.setAttribute(attribute, new RequestEntry(version, value), scope);
        return value;
    }

    @Override
    public List<FinishedMatch> finishedMatchesOf(String account, int offset, int limit) {
        Set<GameId> running = visibleGamesFor(account, GameListScope.LOBBY).stream()
                .map(GameSummary::gameId).collect(Collectors.toSet());
        // A game continued after its victory runs again but keeps its archive: it is not finished.
        return archives.listedWithSeat(account, running, offset, limit).stream()
                .map(game -> ArchiveListing.finished(game.id(), game.name(), game.finishedAt(), game.tutorial(),
                        game.aborted(), game.seats()))
                .flatMap(Optional::stream).toList();
    }

    @Override
    public Optional<GameSummary> summaryFor(GameId id, String account) {
        // An unloaded game keeps the summary taken when it was unloaded; listing it must not load it again.
        Optional<GameSummary> parked = registry.parkedSummary(id);
        if (parked.isPresent()) {
            return parked.filter(summary -> access.visible(summary, account));
        }
        Optional<GameSummary> live = registry.find(id).flatMap(session -> registry.readState(id, state ->
                access.visible(state, session.hostPlayerId(), account)
                        ? Optional.of(summaryOf(id)) : Optional.empty()));
        return live.or(() -> archives.load(id).filter(game -> access.canReview(game.state(), game.hostPlayerId(), account))
                .map(game -> summaryOf(game.id(), game.name(), game.hostPlayerId(), game.state())));
    }
    @Override
    public boolean changeVisibility(GameId id, String actor, GameVisibility visibility) {
        if (registry.find(id).isEmpty()) { return false; }
        boolean changed = registry.writeState(id, state -> {
            String host = registry.require(id).hostPlayerId();
            if (!actor.equals(host) || state.started() || state.gameOver()) { return false; }
            if (visibility == GameVisibility.PUBLIC) { state.publishInLobby(); } else {
                state.makePrivate();
                state.observers().removeIf(account -> !access.related(state, host, account));
            }
            return true;
        });
        if (changed) { broadcaster.publish(new GameEvent.VisibilityChanged(id)); }
        return changed;
    }
    @Override
    public Optional<PlayerViewState> reviewFor(GameId id, String account) {
        Optional<PlayerViewState> live = registry.find(id).flatMap(session -> registry.readState(id, state -> {
            if (!access.canReview(state, session.hostPlayerId(), account)) { return Optional.empty(); }
            Integer seat = state.seatByUser().get(account);
            return Optional.of(seat == null ? playerViewBuilder.forObserver(state) : playerViewBuilder.forPlayer(state, seat));
        }));
        return live.or(() -> archives.load(id).filter(game -> access.canReview(game.state(), game.hostPlayerId(), account))
                .map(game -> { Integer seat = game.state().seatByUser().get(account); return seat == null
                        ? playerViewBuilder.forObserver(game.state()) : playerViewBuilder.forPlayer(game.state(), seat); }));
    }
    @Override
    public Optional<PlayerViewState> reviewFor(GameId id, String account, int perspective, boolean fogOfWar) {
        Optional<PlayerViewState> live = registry.find(id).flatMap(session -> registry.readState(id, state -> {
            if (!access.canReview(state, session.hostPlayerId(), account)
                    || state.players().stream().noneMatch(player -> player.id() == perspective)) {
                return Optional.empty();
            }
            return Optional.of(playerViewBuilder.forReview(state, perspective, fogOfWar));
        }));
        return live.or(() -> archives.load(id).filter(game -> access.canReview(game.state(), game.hostPlayerId(), account)
                        && game.state().players().stream().anyMatch(player -> player.id() == perspective))
                .map(game -> playerViewBuilder.forReview(game.state(), perspective, fogOfWar)));
    }

    @Override
    public List<Integer> replayTurns(GameId id, String account) {
        List<Integer> live = registry.find(id).map(session -> registry.readState(id, state ->
                access.canReview(state, session.hostPlayerId(), account)
                        ? state.replayFrames().keySet().stream().sorted().toList() : List.<Integer>of()))
                .orElseGet(List::of);
        return !live.isEmpty() || registry.find(id).isPresent() ? live : archives.load(id)
                .filter(game -> access.canReview(game.state(), game.hostPlayerId(), account))
                .map(game -> game.state().replayFrames().keySet().stream().sorted().toList()).orElseGet(List::of);
    }

    @Override
    public List<ReplayEventMarker> replayEventMarkers(GameId id, String account, int perspective) {
        Optional<List<ReplayEventMarker>> live = registry.find(id).flatMap(session -> registry.readState(id, state -> {
            if (!access.canReview(state, session.hostPlayerId(), account)
                    || state.players().stream().noneMatch(player -> player.id() == perspective)) {
                return Optional.empty();
            }
            return Optional.of(replayEventMarkers(state.replayFrames(), perspective));
        }));
        return live.or(() -> archives.load(id)
                .filter(game -> access.canReview(game.state(), game.hostPlayerId(), account)
                        && game.state().players().stream().anyMatch(player -> player.id() == perspective))
                .map(game -> replayEventMarkers(game.state().replayFrames(), perspective)))
                .orElseGet(List::of);
    }

    private List<ReplayEventMarker> replayEventMarkers(Map<Integer, ReplayFrame> frames, int perspective) {
        return frames.values().stream().sorted(java.util.Comparator.comparingInt(ReplayFrame::turn))
                .flatMap(frame -> {
                    var report = frame.reports().get(perspective);
                    if (report == null) { return Stream.empty(); }
                    return java.util.stream.IntStream.range(0, report.events().size()).boxed().flatMap(index -> {
                        TurnEvent event = report.events().get(index);
                        return event.battleSite().stream().map(site -> new ReplayEventMarker(frame.turn(),
                                site.systemId(), site.systemName(), index, changedOwner(event)));
                    });
                }).toList();
    }

    private static boolean changedOwner(TurnEvent event) {
        return event instanceof TurnEvent.BattleWon || event instanceof TurnEvent.SystemLost
                || (event instanceof TurnEvent.CoalitionBattle battle && !Objects.equals(battle.owner(), battle.previousOwner()));
    }

    @Override
    public Optional<PlayerViewState> replayFor(GameId id, String account, int perspective, int turn) {
        Optional<PlayerViewState> live = registry.find(id).flatMap(session -> registry.readState(id, state -> {
            if (!access.canReview(state, session.hostPlayerId(), account)
                    || state.players().stream().noneMatch(player -> player.id() == perspective)) {
                return Optional.empty();
            }
            var frame = state.replayFrames().get(turn);
            return frame == null ? Optional.empty() : Optional.of(playerViewBuilder.forReplay(state, frame, perspective));
        }));
        return live.or(() -> archives.load(id).filter(game -> access.canReview(game.state(), game.hostPlayerId(), account)
                        && game.state().players().stream().anyMatch(player -> player.id() == perspective))
                .flatMap(game -> Optional.ofNullable(game.state().replayFrames().get(turn))
                        .map(frame -> playerViewBuilder.forReplay(game.state(), frame, perspective))));
    }

    @Override
    public Optional<PlayerViewState> viewForAccount(GameId id, String account) {
        Optional<PlayerViewState> live = registry.find(id).flatMap(session -> registry.readState(id, state -> {
            if (state.gameOver()) { return reviewFor(id, account); }
            if (!access.visible(state, session.hostPlayerId(), account)) { return Optional.empty(); }
            Integer seat = state.activeSeat(account);
            if (seat != null && access.mayCommand(state, account)) {
                return Optional.of(playerViewBuilder.forPlayer(state, seat));
            }
            if (state.observers().contains(account) && access.canObserve(state, session.hostPlayerId(), account)) {
                return Optional.of(playerViewBuilder.forObserver(state));
            }
            return Optional.empty();
        }));
        if (live.isPresent()) {
            registry.touch(id);
        }
        return live.or(() -> reviewFor(id, account));
    }

    @Override
    public Optional<GameOutcomeStatistics> outcomeStatisticsFor(GameId id, String account) {
        return registry.find(id).flatMap(session -> registry.readState(id, state -> {
            Integer seat = state.seatByUser().get(account);
            if (!state.gameOver() || seat == null) {
                return Optional.empty();
            }
            return Optional.of(GameOutcomeStatisticsCalculator.withAlliance(state, seat));
        }));
    }

    @Override
    public boolean canContinueAfterVictory(GameId gameId, String account) {
        if (account == null || account.isBlank() || registry.find(gameId).isEmpty()) {
            return false;
        }
        return registry.readState(gameId, state -> continuable(state, account));
    }

    @Override
    public boolean continueAfterVictory(GameId gameId, String account) {
        if (account == null || account.isBlank() || registry.find(gameId).isEmpty()) {
            return false;
        }
        boolean continued = registry.writeState(gameId, state -> {
            if (!continuable(state, account)) {
                return false;
            }
            state.resumeForFullConquest(Instant.now());
            return true;
        });
        if (continued) {
            broadcaster.publish(new GameEvent.GameContinued(gameId));
        }
        return continued;
    }

    private static boolean continuable(GameState state, String account) {
        return state.gameOver() && state.outcome().wonBy(state.seatByUser().get(account)) && !state.requiresFullConquest()
                && !state.roundLimitReached();
    }

    @Override
    public Optional<RoundRules> roundRulesFor(GameId gameId, String account) {
        if (account == null || account.isBlank()) {
            return Optional.empty();
        }
        return registry.find(gameId).flatMap(session -> registry.readState(gameId, state ->
                state.started() && !state.gameOver() && state.seatByUser().containsKey(account)
                        ? Optional.of(state.roundRules()) : Optional.empty()));
    }

    @Override
    public boolean updateRoundRules(GameId gameId, String actor, RoundRules rules) {
        if (actor == null || actor.isBlank() || rules == null) {
            return false;
        }
        boolean changed = registry.find(gameId).map(session -> registry.writeState(gameId, state -> {
            // A tempo fixes the deadlines from the creation on; who joins has agreed to them.
            if (!state.started() || state.gameOver() || !actor.equals(session.hostPlayerId())
                    || state.roundRules().tempo() != null || rules.tempo() != null) {
                return false;
            }
            state.configureRoundRules(rules);
            return true;
        })).orElse(false);
        if (changed) {
            broadcaster.publish(new GameEvent.RoundRulesChanged(gameId));
        }
        return changed;
    }

    private static final class GameOutcomeStatisticsCalculator {
        private GameOutcomeStatisticsCalculator() {}

        /** The player's totals and, after an alliance victory, the winning alliance's members (K11j). */
        private static GameOutcomeStatistics withAlliance(GameState state, int playerId) {
            GameOutcomeStatistics own = calculate(state, playerId);
            var outcome = state.outcome();
            Integer allianceId = outcome.allianceId();
            if (allianceId == null) { return own; }
            List<AllianceOutcome.Member> members = outcome.winnerIds().stream().map(member -> {
                GameOutcomeStatistics totals = member == playerId ? own : calculate(state, member);
                Player player = state.players().stream().filter(candidate -> candidate.id() == member).findFirst().orElseThrow();
                return new AllianceOutcome.Member(member, player.empireNameOrName(), player.colorHex(), totals.systems(),
                        totals.shipsBuilt(), totals.shipsDestroyed(), totals.shipsLost());
            }).toList();
            Integer founded = state.diplomacy().groups().stream().filter(group -> group.id() == allianceId).findFirst()
                    .map(de.zettsystems.starfare.diplomacy.values.AllianceGroup::foundedTurn).orElse(null);
            var alliance = new AllianceOutcome(allianceId, founded, state.victoryRules().allianceSystemPercent(),
                    state.livingSystemCount(), members);
            return new GameOutcomeStatistics(own.rounds(), own.systems(), own.shipsBuilt(), own.shipsDestroyed(),
                    own.shipsLost(), own.economy(), alliance);
        }

        private static GameOutcomeStatistics calculate(GameState state, int playerId) {
            Totals totals = new Totals();
            state.replayFrames().values().stream()
                    .map(frame -> frame.reports().get(playerId))
                    .filter(Objects::nonNull)
                    .flatMap(report -> report.events().stream())
                    .forEach(event -> totals.record(event, playerId));
            int systems = (int) state.systems().stream()
                    .filter(system -> Objects.equals(system.ownerId(), playerId)).count();
            return new GameOutcomeStatistics(Math.max(0, state.turn() - 1), systems, totals.built, totals.destroyed,
                    totals.lost, economy(state, playerId));
        }

        private static de.zettsystems.starfare.game.values.@org.jspecify.annotations.Nullable EconomyTotals economy(
                GameState state, int playerId) {
            if (!state.ruleset().isExtended()) { return null; }
            var reports = state.replayFrames().entrySet().stream()
                    .filter(frame -> frame.getKey() < state.turn())
                    .map(frame -> frame.getValue().reports().get(playerId))
                    .filter(Objects::nonNull)
                    .toList();
            return de.zettsystems.starfare.game.values.EconomyTotals.of(reports, playerId);
        }

        private static final class Totals {
            private int built;
            private int destroyed;
            private int lost;

            private void record(TurnEvent event, int playerId) {
                switch (event) {
                    case TurnEvent.Production production -> {
                        if (production.playerId() == playerId) { built += production.amount(); }
                    }
                    case TurnEvent.BattleWon battle -> {
                        if (battle.attackerId() == playerId) {
                            destroyed += battle.defending();
                            lost += battle.attacking() - battle.remaining();
                        }
                    }
                    case TurnEvent.BattleLost battle -> {
                        if (battle.attackerId() == playerId) {
                            lost += battle.attacking();
                            destroyed += battle.defending() - battle.defendersLeft();
                        }
                    }
                    case TurnEvent.SystemLost loss -> {
                        if (loss.defenderId() == playerId) {
                            lost += loss.defending();
                            destroyed += loss.attacking() - loss.attackersRemaining();
                        }
                    }
                    case TurnEvent.DefenseHeld held -> {
                        if (held.defenderId() == playerId) {
                            destroyed += held.attacking();
                            lost += held.defending() - held.defendersLeft();
                        }
                    }
                    case TurnEvent.CoalitionBattle battle -> {
                        lost += battle.lostBy(playerId);
                        destroyed += battle.destroyedBy(playerId);
                    }
                    case TurnEvent.Reinforcement _, TurnEvent.Victory _, TurnEvent.EconomySummary _,
                            TurnEvent.Defeat _, TurnEvent.Cosmic _, TurnEvent.FinalScore _, TurnEvent.JointDeparture _,
                            TurnEvent.EmpireMet _, TurnEvent.AllianceChanged _,
                            TurnEvent.FleetDocked _, TurnEvent.EmpireFate _ -> { }
                }
            }
        }
    }

    private sealed interface TurnResult {
        TurnResult NONE = new None();
        TurnResult REJECTED = new Rejected();

        record Advanced(int turn) implements TurnResult {
        }

        record Finished(int turn, @Nullable Integer winnerId, List<Integer> winnerIds, @Nullable Integer allianceId) implements TurnResult {
            @SuppressWarnings("EffectivelyPrivate") // Interface member records require a public canonical constructor.
            public Finished { winnerIds = List.copyOf(winnerIds); }
        }

        record None() implements TurnResult {
        }

        record Rejected() implements TurnResult {
        }
    }

    private record SubmitResult(boolean accepted, TurnResult turnResult) {
    }

    private record KickResult(boolean accepted, TurnResult turnResult) {
    }
}
