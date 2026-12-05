package de.zettsystems.starfare.navigation.application;

import de.zettsystems.starfare.combat.application.DefaultCombatService;
import de.zettsystems.starfare.diplomacy.application.DefaultDiplomacyService;
import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyOrder;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.economy.application.DefaultEconomyService;
import de.zettsystems.starfare.fleet.application.DefaultFleetService;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.navigation.values.FlightJourney;
import de.zettsystems.starfare.navigation.domain.Routes;
import de.zettsystems.starfare.report.application.DefaultReportService;
import de.zettsystems.starfare.testsupport.NavigationStates;
import de.zettsystems.starfare.turn.application.RoundPipeline;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class AlliedNavigationTest {
    private final DefaultDiplomacyService diplomacy = new DefaultDiplomacyService();
    private final DefaultFleetService fleets = new DefaultFleetService();
    private final DefaultReportService reports = new DefaultReportService();
    private final RoundPipeline pipeline = new RoundPipeline(new DefaultCombatService(reports), reports, fleets);
    private GameState allied() {
        var state = de.zettsystems.starfare.testsupport.Contacts.meetEveryone(NavigationStates.running()); state.updateSystem(2, system -> system.captureBy(2, 5));
        assertThat(diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(diplomacy.act(state, 2, new DiplomacyOrder(DiplomacyOrder.Action.APPROVE, state.diplomacy().proposals().getFirst().id()))).isTrue();
        // A group saved before the fixed notice period: a departure takes effect at the next round start.
        var founded = state.diplomacy().groups().getFirst();
        state.agreeTreaties(new DiplomacyState(state.diplomacy().nextId(),
                List.of(new AllianceGroup(founded.id(), founded.members(), 0, founded.departures())), state.diplomacy().proposals()));
        return state;
    }
    private void advance(GameState state) { pipeline.advanceTurn(state, () -> { }, routed -> new DefaultEconomyService().produce(state, routed)); }
    private void through(GameState state, int turn) { while (state.turn() < turn) { advance(state); } }
    @Test void theFoundingReachesTheReportsOfBothPartnersWhenTheRoundResolves() {
        var state = allied();
        advance(state);
        for (int player : List.of(1, 2)) {
            assertThat(state.reports().get(player).events()).filteredOn(de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged.class::isInstance)
                    .singleElement().extracting(event -> ((de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged) event).change())
                    .isEqualTo(de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged.Change.FOUNDED);
        }
        assertThat(state.takePendingEvents()).as("told once").isEmpty();
    }
    @Test void aDockedFleetIsReportedAndFliesOnAsAWholeWhenOrdered() {
        var state = allied();
        assertThat(fleets.sendFleet(state, 1, 1, 2, 10)).isTrue();
        int fleetId = state.fleets().getFirst().globalId();
        while (!state.fleets().getFirst().docked()) { advance(state); }
        assertThat(state.reports().get(1).events()).contains(
                new de.zettsystems.starfare.report.values.TurnEvent.FleetDocked(1, 2, "Beta", "Opponent", 10, "F1"));

        assertThat(fleets.queueMove(state, 1, fleetId, 2, false)).as("already there").isFalse();
        assertThat(fleets.queueMove(state, 2, fleetId, 3, false)).as("not the partner's fleet").isFalse();
        assertThat(fleets.queueSend(state, 1, 1, 2, 1)).isTrue();
        var send = state.pendingOrders().get(1).getFirst();
        assertThat(fleets.queueMove(state, 1, fleetId, 3, true)).isTrue();
        assertThat(fleets.queueMove(state, 1, fleetId, 1, false)).isTrue();
        assertThat(state.pendingOrders().get(1)).as("the later order replaces the first, other orders stay")
                .containsExactly(send, new de.zettsystems.starfare.fleet.values.FleetOrder.Move(1, fleetId, 1, null));
        assertThat(state.undoOrders(1)).isTrue();
        assertThat(state.pendingOrders().get(1)).as("undo goes back one order")
                .containsExactly(send, new de.zettsystems.starfare.fleet.values.FleetOrder.Move(1, fleetId, 3, true));
        assertThat(fleets.queueMove(state, 1, fleetId, 1, false)).isTrue();
        state.pendingOrders().get(1).remove(send);
        assertThat(fleets.homeFor(state, 1, fleetId)).hasValue(1);

        int alpha = state.getSystem(1).garrison();
        int turn = state.turn();
        advance(state);
        var flying = state.fleets().getFirst();
        assertThat(flying.inFlight()).isTrue();
        assertThat(flying.fromSystemId()).isEqualTo(2);
        assertThat(flying.ships()).isEqualTo(10);
        assertThat(flying.launchTurn()).isEqualTo(turn);
        while (!state.fleets().isEmpty()) { advance(state); }
        assertThat(state.getSystem(1).garrison()).as("home with every ship").isGreaterThanOrEqualTo(alpha + 10);
    }
    @Test void aDirectOnwardFlightArrivesAfterItsFirstLegAndDeepSpaceAfterTheWholeFlight() {
        for (boolean deepSpace : List.of(false, true)) {
            var state = allied();
            assertThat(fleets.sendFleet(state, 1, 1, 2, 10)).isTrue();
            while (!state.fleets().getFirst().docked()) { advance(state); }
            int turn = state.turn();
            assertThat(fleets.moveFleet(state, 1, state.fleets().getFirst().globalId(), 4, deepSpace)).isTrue();
            var flying = state.fleets().getFirst();
            assertThat(flying.arrivalTurn()).as("deep space %s", deepSpace).isEqualTo(turn + (deepSpace
                    ? de.zettsystems.starfare.navigation.values.FlightRules.deepSpaceRounds(state.travelRounds(2, 4))
                    : state.travelRounds(2, 3)));
            assertThat(flying.toSystemId()).isEqualTo(deepSpace ? 4 : 3);
        }
    }
    @Test void computersBringTheirDockedFleetsHome() {
        var state = allied();
        assertThat(fleets.sendFleet(state, 1, 1, 2, 10)).isTrue();
        while (!state.fleets().getFirst().docked()) { advance(state); }
        int fleetId = state.fleets().getFirst().globalId();
        state.players().set(0, state.players().getFirst().asAi());
        new de.zettsystems.starfare.ai.application.DefaultExtendedPlanning(new DefaultEconomyService(),
                new de.zettsystems.starfare.game.application.DefaultPlayerViewBuilder()).plan(state, fleets);
        assertThat(state.pendingOrders().get(1)).contains(new de.zettsystems.starfare.fleet.values.FleetOrder.Move(1, fleetId, 1, null));
    }
    @Test void computersBringADockedFleetHomeThroughDeepSpaceWhereNoRoadLeadsHome() {
        var state = allied();
        assertThat(fleets.sendFleet(state, 1, 1, 2, 10)).isTrue();
        while (!state.fleets().getFirst().docked()) { advance(state); }
        int fleetId = state.fleets().getFirst().globalId();
        // The computer lost its systems along the road and kept only the remote one.
        state.updateSystem(1, system -> system.captureBy(2, 5));
        state.updateSystem(3, system -> system.captureBy(2, 5));
        state.updateSystem(5, system -> system.captureBy(1, 10));
        state.players().set(0, state.players().getFirst().asAi());
        new de.zettsystems.starfare.ai.application.DefaultExtendedPlanning(new DefaultEconomyService(),
                new de.zettsystems.starfare.game.application.DefaultPlayerViewBuilder()).plan(state, fleets);
        assertThat(state.pendingOrders().get(1)).contains(new de.zettsystems.starfare.fleet.values.FleetOrder.Move(1, fleetId, 5, true));
    }
    @Test void aComputerWithoutARoadToAForeignSystemAttacksThroughDeepSpace() {
        var state = NavigationStates.running();
        state.updateSystem(5, system -> system.captureBy(2, 50));
        state.players().set(1, state.players().get(1).asAi());
        new de.zettsystems.starfare.ai.application.DefaultExtendedPlanning(new DefaultEconomyService(),
                new de.zettsystems.starfare.game.application.DefaultPlayerViewBuilder()).plan(state, fleets);
        // From its strongest system Remote, half of 50 - 4: no road leads anywhere, Far is nearest through Deep Space.
        assertThat(state.pendingOrders().get(2)).containsExactly(
                new de.zettsystems.starfare.fleet.values.FleetOrder.Send(2, 5, 6, 23, null, true));
    }
    @Test void normalComputersRaidAnEmptiedHinterlandThroughDeepSpaceEasyOnesNever() {
        for (var strength : List.of(de.zettsystems.starfare.game.values.ComputerStrength.NORMAL,
                de.zettsystems.starfare.game.values.ComputerStrength.EASY)) {
            var state = NavigationStates.running(strength);
            // The person moved everything to the front at Gamma; Alpha and Beta behind it hold a few ships each.
            state.updateSystem(1, system -> system.captureBy(1, 2));
            state.updateSystem(4, system -> system.captureBy(2, 600));
            state.players().set(1, state.players().get(1).asAi());
            // Round 14 is a raid round of computer 2 at the rare pace (every sixth round).
            while (state.turn() < 14) { state.nextTurn(); }
            new de.zettsystems.starfare.ai.application.DefaultExtendedPlanning(new DefaultEconomyService(),
                    new de.zettsystems.starfare.game.application.DefaultPlayerViewBuilder()).plan(state, fleets);
            var raids = state.pendingOrders().getOrDefault(2, List.of()).stream()
                    .filter(de.zettsystems.starfare.fleet.values.FleetOrder.Send.class::isInstance)
                    .map(de.zettsystems.starfare.fleet.values.FleetOrder.Send.class::cast)
                    .filter(send -> send.toSystemId() == 1 || send.toSystemId() == 2).toList();
            if (strength == de.zettsystems.starfare.game.values.ComputerStrength.EASY) {
                assertThat(raids).as("easy computers never raid").isEmpty();
            } else {
                assertThat(raids).singleElement().satisfies(send -> assertThat(send.deepSpace()).isTrue());
            }
        }
    }
    @Test void anOnwardFlightNeedsTheStationToStayAllied() {
        var state = allied();
        assertThat(fleets.sendFleet(state, 1, 1, 2, 10)).isTrue();
        while (!state.fleets().getFirst().docked()) { advance(state); }
        int fleetId = state.fleets().getFirst().globalId();
        assertThat(fleets.queueMove(state, 1, fleetId, 3, false)).isTrue();
        state.agreeTreaties(DiplomacyState.EMPTY);
        assertThat(fleets.moveFleet(state, 1, fleetId, 3, false)).isFalse();
        assertThat(state.fleets().getFirst().docked()).isTrue();
    }
    @Test void alliedStationsAllowTransitButKeepShipsAndSystemsOwnedSeparately() {
        var state = allied(); assertThat(Routes.plan(state, 1, 1, 4).orElseThrow().systems()).containsExactly(1, 2, 3, 4);
        assertThat(fleets.sendFleet(state, 1, 1, 4, 10)).isTrue(); through(state, 3);
        assertThat(state.getSystem(2).ownerId()).isEqualTo(2); assertThat(state.getSystem(2).garrison()).isEqualTo(13);
        assertThat(state.fleets().getFirst().ownerId()).isEqualTo(1); assertThat(state.fleets().getFirst().ships()).isEqualTo(10);
        assertThat(fleets.queueDisband(state, 1, state.fleets().getFirst().globalId())).isFalse();
        through(state, 9); assertThat(state.getSystem(4).ownerId()).isEqualTo(2);
        assertThat(state.getSystem(4).garrison()).isEqualTo(37); assertThat(state.fleets().getFirst().journey().stationed()).isTrue();
        advance(state); assertThat(state.fleets().getFirst().ships()).isEqualTo(10);
        assertThat(state.reports().values().stream().flatMap(report -> report.events().stream())).noneMatch(event -> event instanceof de.zettsystems.starfare.report.values.TurnEvent.BattleWon);
    }
    @Test void arrivalAtAnAlliedSystemDocksTheContingentWhileTheAllianceHolds() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 2, 10);
        var navigation = new DefaultNavigationService();
        assertThat(navigation.interceptStationArrival(state, state.fleets().getFirst())).isTrue();
        assertThat(state.fleets().getFirst().journey().phase()).isEqualTo(FlightJourney.Phase.PARTNER);
        navigation.refreshStationAccess(state, state.turn() + 1);
        assertThat(state.fleets().getFirst().evacuating()).isFalse();
        assertThat(state.fleets().getFirst().journey().stationed()).isTrue();
    }
    @Test void conquestClaimsSurviveLaunchAndQueuedOrdersOnlyForAllies() {
        var state = allied(); state.players().add(new Player(3, "Third", false, "#009e73"));
        assertThat(fleets.sendFleet(state, 1, 1, 3, 5, 2)).isTrue();
        assertThat(fleets.sendFleet(state, 1, 1, 3, 5, 3)).isTrue();
        assertThat(state.fleets()).extracting(Fleet::beneficiaryId).containsExactly(2, null);
        assertThat(fleets.queueSend(state, 1, 1, 3, 5, 2)).isTrue();
        advance(state);
        assertThat(state.fleets()).extracting(Fleet::beneficiaryId).containsExactly(2, null, 2);
    }
    @Test void departureAutomaticallyReturnsDockedShipsWithoutAnAttackOrForeignDisband() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 4, 10); through(state, 3);
        assertThat(diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        advance(state); assertThat(state.allied(1, 2)).isFalse();
        var fleet = state.fleets().getFirst(); assertThat(fleet.evacuating()).isTrue(); assertThat(fleet.inFlight()).isFalse();
        assertThat(fleets.queueWait(state, 1, fleet.globalId())).isFalse();
        assertThat(fleets.setFleetWait(state, 1, fleet.globalId())).isFalse();
        assertThat(fleets.queueDisband(state, 1, fleet.globalId())).isFalse();
        through(state, 6); assertThat(state.fleets()).isEmpty(); assertThat(state.getSystem(2).ownerId()).isEqualTo(2);
        assertThat(state.getSystem(1).garrison()).isEqualTo(70);
    }
    @Test void aReturnWithoutOwnSystemsStaysBlockedAndResumesWhenAHomeBecomesReachable() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 4, 10); through(state, 3);
        state.updateSystem(1, system -> system.captureBy(2, 50)); state.updateSystem(3, system -> system.captureBy(2, 5));
        diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.LEAVE, 0)); through(state, 6);
        assertThat(state.fleets().getFirst().journey().blocked()).isTrue(); assertThat(state.fleets().getFirst().ships()).isEqualTo(10);
        state.updateSystem(1, system -> system.captureBy(1, 1)); advance(state);
        assertThat(state.fleets().getFirst().inFlight()).isTrue(); through(state, 8);
        assertThat(state.fleets()).isEmpty(); assertThat(state.getSystem(1).garrison()).isEqualTo(19);
    }
    @Test void aFlightAlreadyOnItsWayToAFormerPartnerCannotBecomeASurpriseAttack() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 2, 10);
        diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.LEAVE, 0)); through(state, 3);
        assertThat(state.getSystem(2).ownerId()).isEqualTo(2); assertThat(state.getSystem(2).garrison()).isEqualTo(13);
        assertThat(state.fleets().getFirst().evacuating()).isTrue(); through(state, 6);
        assertThat(state.fleets()).isEmpty(); assertThat(state.getSystem(1).garrison()).isEqualTo(70);
    }
    @Test void automaticReturnUsesRemainingAlliesAndOneFullRoundAtEveryStop() {
        var state = allied(); state.players().add(new de.zettsystems.starfare.game.values.Player(3, "Third", false, "#009e73"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 3); de.zettsystems.starfare.testsupport.Contacts.meetEveryone(state);
        int group = state.diplomacy().groups().getFirst().id();
        assertThat(diplomacy.act(state, 3, new DiplomacyOrder(DiplomacyOrder.Action.JOIN, group))).isTrue();
        int proposal = state.diplomacy().proposals().getFirst().id();
        diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.APPROVE, proposal));
        diplomacy.act(state, 2, new DiplomacyOrder(DiplomacyOrder.Action.APPROVE, proposal));
        state.updateSystem(3, system -> system.captureBy(3, 5)); state.updateSystem(4, system -> system.captureBy(1, 5));
        fleets.sendFleet(state, 1, 1, 2, 10); through(state, 3);
        state.updateSystem(1, system -> system.captureBy(2, 50));
        assertThat(diplomacy.act(state, 2, new DiplomacyOrder(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        through(state, 4); assertThat(state.allied(1, 3)).isTrue(); assertThat(state.allied(1, 2)).isFalse();
        through(state, 6); var stopped = state.fleets().getFirst();
        assertThat(stopped.toSystemId()).isEqualTo(3); assertThat(stopped.inFlight()).isFalse();
        assertThat(stopped.journey().readyTurn()).isEqualTo(7); assertThat(state.getSystem(3).garrison()).isEqualTo(25);
        through(state, 7); assertThat(state.fleets().getFirst().inFlight()).isFalse();
        through(state, 9); assertThat(state.fleets()).isEmpty();
        assertThat(state.getSystem(4).garrison()).isEqualTo(47); assertThat(state.getSystem(3).ownerId()).isEqualTo(3);
    }
    @Test void aLostPartnerStationReturnsItsIndependentContingentWithoutCapture() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 2, 10); through(state, 3);
        state.players().add(new de.zettsystems.starfare.game.values.Player(3, "Third", false, "#009e73"));
        state.updateSystem(2, system -> system.captureBy(3, 1)); advance(state);
        assertThat(state.fleets().getFirst().evacuating()).isTrue(); assertThat(state.getSystem(2).ownerId()).isEqualTo(3);
        through(state, 6); assertThat(state.fleets()).isEmpty(); assertThat(state.getSystem(2).ownerId()).isEqualTo(3);
    }
    @Test void aBlockedContingentRecoversWhenItsStationBecomesItsOnlyOwnSystem() {
        var state = allied(); fleets.sendFleet(state, 1, 1, 2, 10); through(state, 3);
        state.updateSystem(1, system -> system.captureBy(2, 50)); state.updateSystem(3, system -> system.captureBy(2, 5));
        diplomacy.act(state, 1, new DiplomacyOrder(DiplomacyOrder.Action.LEAVE, 0)); through(state, 5);
        assertThat(state.fleets().getFirst().journey().blocked()).isTrue();
        state.updateSystem(2, system -> system.captureBy(1, 1)); advance(state);
        assertThat(state.fleets()).isEmpty(); assertThat(state.getSystem(2).garrison()).isEqualTo(15);
    }
}
