package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.diplomacy.application.DefaultDiplomacyService;
import de.zettsystems.starfare.diplomacy.application.DiplomacyService;
import de.zettsystems.starfare.combat.application.CombatService;
import de.zettsystems.starfare.combat.application.CoalitionCombatService;
import de.zettsystems.starfare.combat.application.DefaultCoalitionCombatService;
import de.zettsystems.starfare.fleet.application.FleetService;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.domain.Sight;
import de.zettsystems.starfare.game.values.AttackOrder;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.application.DefaultNavigationService;
import de.zettsystems.starfare.navigation.application.NavigationService;
import de.zettsystems.starfare.report.application.ReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "Spring-injected collaborators are kept by reference for the bean's lifetime by design.")
public class RoundPipeline {
    private final VictoryEvaluation victory;
    private final CombatService combatService;
    private final ReportService reportService;
    private final FleetService fleetService;
    private final NavigationService navigation;
    private final DiplomacyService diplomacy;
    private final CoalitionCombatService coalitions;
    private final java.util.function.Supplier<java.util.Random> attackRandom;
    private final CosmicEvents cosmicEvents;
    private final JointDepartures jointDepartures;
    private final Encounters encounters;
    private final EmpireFates fates;

    public RoundPipeline(CombatService combatService, ReportService reportService, FleetService fleetService) {
        this(combatService, reportService, fleetService, new DefaultNavigationService());
    }
    public RoundPipeline(CombatService combatService, ReportService reportService, FleetService fleetService,
                         NavigationService navigation) {
        this(combatService, reportService, fleetService, navigation, new DefaultDiplomacyService());
    }
    public RoundPipeline(CombatService combatService, ReportService reportService, FleetService fleetService,
                         NavigationService navigation, DiplomacyService diplomacy) {
        this(combatService, reportService, fleetService, navigation, diplomacy,
                new DefaultCoalitionCombatService(reportService, navigation));
    }
    @org.springframework.beans.factory.annotation.Autowired
    public RoundPipeline(CombatService combatService, ReportService reportService, FleetService fleetService,
                         NavigationService navigation, DiplomacyService diplomacy,
                         CoalitionCombatService coalitions) {
        this(combatService, reportService, fleetService, navigation, diplomacy, coalitions, ThreadLocalRandom::current);
    }

    public RoundPipeline(CombatService combatService, ReportService reportService, FleetService fleetService,
                         NavigationService navigation, DiplomacyService diplomacy,
                         CoalitionCombatService coalitions, java.util.function.Supplier<java.util.Random> attackRandom) {
        this.victory = new VictoryEvaluation(reportService);
        this.attackRandom = attackRandom;
        this.cosmicEvents = new CosmicEvents(reportService, attackRandom);
        this.jointDepartures = new JointDepartures(fleetService, reportService);
        this.encounters = new Encounters(reportService);
        this.fates = new EmpireFates(reportService);
        this.coalitions = coalitions;
        this.diplomacy = diplomacy;
        this.navigation = navigation;
        this.combatService = combatService;
        this.reportService = reportService;
        this.fleetService = fleetService;
    }

    private RoundPipeline(RoundPipeline base, CosmicEvents cosmicEvents) {
        this.victory = base.victory;
        this.attackRandom = base.attackRandom;
        this.cosmicEvents = cosmicEvents;
        this.jointDepartures = base.jointDepartures;
        this.encounters = base.encounters;
        this.fates = base.fates;
        this.coalitions = base.coalitions;
        this.diplomacy = base.diplomacy;
        this.navigation = base.navigation;
        this.combatService = base.combatService;
        this.reportService = base.reportService;
        this.fleetService = base.fleetService;
    }

    /**
     * The same rounds, telling {@code losses} every ship a cosmic event destroys and {@code gains} every ship one
     * creates; for the ship accounting of tests.
     */
    RoundPipeline countingCosmicShips(java.util.function.IntConsumer losses, java.util.function.IntConsumer gains) {
        return new RoundPipeline(this, new CosmicEvents(reportService, attackRandom, losses, gains));
    }

    public void advanceTurn(GameState state, Runnable planOrders, Consumer<Map<Integer, Integer>> produce) {
        if (state.gameOver()) { return; }
        var holdings = fates.holdings(state);
        planOrders.run();
        jointDepartures.launchDue(state);
        applyOrders(state);
        navigation.departReadyFleets(state);
        produce.accept(fleetService.applyStandingOrdersForProduction(state));
        applyWaitOrders(state);
        diplomacy.beginRound(state, state.turn() + 1);
        var arrivingContacts = encounters.arriving(state);
        resolveArrivals(state);
        navigation.refreshStationAccess(state, state.turn() + 1);
        cosmicEvents.resolve(state);
        jointDepartures.cancelLost(state);
        encounters.recordContacts(state, arrivingContacts);
        fates.report(state, holdings);
        diplomacy.dropFallen(state);
        // Treaty changes of the open round and of this resolution reach the report now (K11g).
        state.takePendingEvents().forEach((player, events) -> events.forEach(event -> reportService.appendEvent(state, player, event)));
        checkVictory(state);
        state.captureReplayFrame();
        state.nextTurn();
        // What the sensors see as the new round starts stays known once it drops out of sight.
        Sight.remember(state);
    }

    private static void applyWaitOrders(GameState state) {
        if (state.waitThisTurn().isEmpty()) {
            return;
        }
        var list = new ArrayList<>(state.fleets());
        state.fleets().clear();
        for (Fleet f : list) {
            if (state.waitThisTurn().contains(f.globalId())) {
                state.fleets().add(f.delayedByOneTurn());
            } else {
                state.fleets().add(f);
            }
        }
        state.waitThisTurn().clear();
    }

    private void resolveArrivals(GameState state) {
        if (state.ruleset().isExtended()) {
            coalitions.resolveArrivals(state); return;
        }
        // Without Extended navigation there are no itineraries, stations or alliances to intercept an arrival.
        Map<Integer, Map<Integer, MergedArrival>> merged = groupArrivals(state);
        state.fleets().removeIf(f -> f.inFlight() && f.arrivalTurn() == state.turn() + 1);
        for (var e : merged.entrySet()) {
            resolveSystemArrival(state, e.getKey(), e.getValue());
        }
    }

    private static Map<Integer, Map<Integer, MergedArrival>> groupArrivals(GameState state) {
        Map<Integer, Map<Integer, MergedArrival>> merged = new HashMap<>();
        state.fleets().stream()
                .filter(f -> f.inFlight() && f.arrivalTurn() == state.turn() + 1)
                .forEach(f -> merged
                        .computeIfAbsent(f.toSystemId(), _ -> new HashMap<>())
                        .merge(f.ownerId(),
                                new MergedArrival(f.ships(), List.of(f.localNo())),
                                (a, b) -> new MergedArrival(a.ships + b.ships, concat(a.localNos, b.localNos))));
        return merged;
    }

    private void resolveSystemArrival(GameState state, int toId, Map<Integer, MergedArrival> ownerMap) {
        Integer ownerOnTarget = state.getSystem(toId).ownerId();
        if (ownerOnTarget != null) {
            applyReinforcement(state, toId, ownerOnTarget, ownerMap);
        }
        for (var atk : attackOrder(state, ownerMap)) {
            combatService.resolveAttack(state, atk.getKey(), toId, atk.getValue().ships, atk.getValue().localNos);
        }
    }

    /** Orders attackers by the configured rule; each fights the remaining target garrison. */
    private List<Map.Entry<Integer, MergedArrival>> attackOrder(GameState state,
                                                                       Map<Integer, MergedArrival> ownerMap) {
        List<Map.Entry<Integer, MergedArrival>> attackers = new ArrayList<>(ownerMap.entrySet());
        if (state.roundRules().attackOrder() == AttackOrder.RANDOM) {
            Collections.shuffle(attackers, attackRandom.get());
        } else {
            attackers.sort(Comparator.comparingInt((Map.Entry<Integer, MergedArrival> e) -> e.getValue().ships)
                    .reversed()
                    .thenComparing(Map.Entry::getKey));
        }
        return attackers;
    }

    private void applyReinforcement(GameState state, int toId, int ownerOnTarget, Map<Integer, MergedArrival> ownerMap) {
        MergedArrival self = ownerMap.get(ownerOnTarget);
        if (self == null || self.ships <= 0) {
            return;
        }
        StarSystem t = state.getSystem(toId);
        state.updateSystem(toId, current -> current.reinforce(self.ships));
        int totalAfter = state.getSystem(toId).garrison();
        reportService.appendEvent(state, ownerOnTarget,
                new TurnEvent.Reinforcement(ownerOnTarget, toId, t.name(), self.ships, totalAfter,
                        "F" + listNos(self.localNos)));
        ownerMap.remove(ownerOnTarget);
    }

    private void applyOrders(GameState state) {
        state.pendingOrders().forEach((_, orders) -> {
            for (FleetOrder order : orders) {
                switch (order) {
                    case FleetOrder.Send(int ownerId, int from, int to, int ships, var beneficiary, var deepSpace) -> {
                        if (state.ruleset().isExtended()) {
                            fleetService.sendFleet(state, ownerId, from, to, ships, beneficiary, Boolean.TRUE.equals(deepSpace));
                        } else { fleetService.sendFleet(state, ownerId, from, to, ships); }
                    }
                    case FleetOrder.Wait(int ownerId, int fleetId) ->
                            fleetService.setFleetWait(state, ownerId, fleetId);
                    case FleetOrder.Disband(int ownerId, int fleetId) ->
                            fleetService.disbandFleet(state, ownerId, fleetId);
                    case FleetOrder.Move move ->
                            fleetService.moveFleet(state, move.ownerId(), move.fleetId(), move.toSystemId(), move.viaDeepSpace());
                }
            }
        });
        state.pendingOrders().clear();
    }

    private void checkVictory(GameState state) { victory.resolve(state); }

    private static List<Integer> concat(List<Integer> a, List<Integer> b) {
        var out = new ArrayList<>(a);
        out.addAll(b);
        return List.copyOf(out);
    }

    private static String listNos(List<Integer> nos) {
        return nos.stream().sorted().map(String::valueOf).reduce((x, y) -> x + "," + y).orElse("");
    }

    record MergedArrival(int ships, List<Integer> localNos) {
    }
}
