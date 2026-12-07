package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PlayerViewBuilderTest {

    private final PlayerViewBuilder builder = new DefaultPlayerViewBuilder();
    private GameState state;

    @BeforeEach
    void setUp() {
        state = new GameState();
        state.players().add(new Player(1, "P1", false, "#aaaaaa"));
        state.players().add(new Player(2, "P2", false, "#bbbbbb"));
        // One round covers 160 map pixels: S2 is 10 rounds away, S3 20.
        state.systems().add(new StarSystem(1, "S1", 0, 0, 1, 10, 2, false));      // owned by P1
        state.systems().add(new StarSystem(2, "S2", 1600, 0, 2, 7, 1, false));     // owned by P2
        state.systems().add(new StarSystem(3, "S3", 3200, 0, null, 4, 1, true));   // neutral
        state.intel().put(1, new HashMap<>());
        state.intel().put(2, new HashMap<>());
    }

    private VisibleSystem visible(PlayerViewState view, int systemId) {
        return view.systems().stream().filter(s -> s.id() == systemId).findFirst().orElseThrow();
    }

    @Test
    void roundStatusUsesEmpiresWhilePlayerOverviewRetainsAccountNames() {
        state.players().clear();
        state.players().add(new Player(1, "Account One", false, "#aaaaaa", "First Empire"));
        state.joinedHumanPlayerIds().add(1);
        state.start();
        var view = builder.forPlayer(state, 1);
        assertThat(view.roundStatus().pendingPlayerLabels()).containsExactly("First Empire");
        assertThat(view.players().getFirst().label()).isEqualTo("First Empire (Account One)");
    }

    @Test
    void reviewFogLimitsFleetsToSelectedPlayer() {
        var firstFleet = new Fleet(1, 1, 1, 1, 1, 3, 0, 5);
        var secondFleet = new Fleet(2, 2, 1, 2, 2, 4, 0, 5);
        state.fleets().addAll(List.of(firstFleet, secondFleet));
        state.endGame(1);
        assertThat(builder.forReview(state, 1, true).ownFleets()).containsExactly(firstFleet);
        assertThat(builder.forReview(state, 2, true).ownFleets()).containsExactly(secondFleet);
        assertThat(builder.forReview(state, 1, false).ownFleets()).containsExactly(firstFleet, secondFleet);
    }

    @Test
    void finishedReviewSwitchesPerspectiveAndFogWithoutChangingState() {
        var firstBeforeFinish = builder.forPlayer(state, 1);
        var secondBeforeFinish = builder.forPlayer(state, 2);
        state.endGame(1);
        var snapshot = GameState.toSnapshot(state);

        var first = builder.forReview(state, 1, true);
        var second = builder.forReview(state, 2, true);
        assertThat(first.systems()).isEqualTo(firstBeforeFinish.systems());
        assertThat(second.systems()).isEqualTo(secondBeforeFinish.systems());
        assertThat(visible(first, 1).fullyVisible()).isTrue();
        assertThat(visible(first, 2).garrison()).isNull();
        assertThat(visible(second, 2).fullyVisible()).isTrue();
        assertThat(visible(second, 1).garrison()).isNull();
        assertThat(first.gameOver()).isTrue();
        assertThat(first.winnerId()).isOne();
        assertThat(builder.forReview(state, 1, false)).isEqualTo(builder.forObserver(state));
        assertThat(builder.forReview(state, 2, false).systems()).allMatch(VisibleSystem::fullyVisible);
        assertThat(GameState.toSnapshot(state)).isEqualTo(snapshot);
    }

    @Test
    void ownSystemShowsGarrisonOwnerColorAndCurrentTurn() {
        PlayerViewState view = builder.forPlayer(state, 1);

        VisibleSystem own = visible(view, 1);
        assertThat(own.fullyVisible()).isTrue();
        assertThat(own.ownerId()).isOne();
        assertThat(own.garrison()).isEqualTo(10);
        assertThat(own.productionPerTurn()).isEqualTo(2);
        assertThat(own.colorHex()).isEqualTo("#aaaaaa");
        assertThat(own.lastSeenTurn()).isEqualTo(state.turn());
    }

    @Test
    void enemyWithoutIntelHasNullVisibility() {
        PlayerViewState view = builder.forPlayer(state, 1);

        VisibleSystem enemy = visible(view, 2);
        assertThat(enemy.fullyVisible()).isFalse();
        assertThat(enemy.ownerId()).isNull();
        assertThat(enemy.garrison()).isNull();
        assertThat(enemy.productionPerTurn()).isNull();
        assertThat(enemy.colorHex()).isNull();
        assertThat(enemy.lastSeenTurn()).isNull();
    }

    @Test
    void enemyWithOwnerIntelExposesColorAndLastSeen() {
        state.intel().get(1).put(2, new GameState.Intel(2, 5));

        PlayerViewState view = builder.forPlayer(state, 1);

        VisibleSystem enemy = visible(view, 2);
        assertThat(enemy.colorHex()).isEqualTo("#bbbbbb");
        assertThat(enemy.lastSeenTurn()).isEqualTo(5);
        assertThat(enemy.garrison()).as("garrison stays hidden — intel only carries owner+turn").isNull();
    }

    @Test
    void intelWithNullOwnerLeavesColorEmpty() {
        // intel says "I once saw it, no owner at the time" (neutral)
        state.intel().get(1).put(3, new GameState.Intel(null, 4));

        PlayerViewState view = builder.forPlayer(state, 1);

        VisibleSystem neutral = visible(view, 3);
        assertThat(neutral.colorHex()).isNull();
        assertThat(neutral.lastSeenTurn()).as("lastSeen is only filled together with a known owner").isNull();
    }

    @Test
    void committedShipsAreSubtractedFromOwnGarrison() {
        state.pendingOrders().put(1, List.of(
                new FleetOrder.Send(1, 1, 2, 3),
                new FleetOrder.Send(1, 1, 3, 2)));

        PlayerViewState view = builder.forPlayer(state, 1);

        // 10 garrison - 3 - 2 already committed = 5 visible
        assertThat(visible(view, 1).garrison()).isEqualTo(5);
    }

    @Test
    void plannedOrdersIncludeSendWaitAndDisbandWithDistinctTypes() {
        state.pendingOrders().put(1, List.of(
                new FleetOrder.Send(1, 1, 2, 3),
                new FleetOrder.Wait(1, 99),
                new FleetOrder.Disband(1, 100)));

        PlayerViewState view = builder.forPlayer(state, 1);

        assertThat(view.plannedOrders()).hasSize(3);
        PlannedOrder send = view.plannedOrders().getFirst();
        assertThat(send.type()).isEqualTo("map.orderType.send");
        assertThat(send.fromSystem()).isEqualTo("S1");
        assertThat(send.toSystem()).isEqualTo("S2");
        assertThat(send.ships()).isEqualTo(3);
        assertThat(view.plannedOrders().get(1).type()).isEqualTo("map.orderType.wait");
        assertThat(view.plannedOrders().get(2).type()).isEqualTo("map.orderType.disband");
    }

    @Test
    void standingOrderViewsCarryNamesAndProduction() {
        state.standingOrders().put(1, List.of(new StandingOrder(7, 1, 1, 2, 2)));

        PlayerViewState view = builder.forPlayer(state, 1);

        assertThat(view.standingOrders()).hasSize(1);
        var so = view.standingOrders().getFirst();
        assertThat(so.id()).isEqualTo(7);
        assertThat(so.fromSystem()).isEqualTo("S1");
        assertThat(so.toSystem()).isEqualTo("S2");
        assertThat(so.productionPerTurn()).isEqualTo(2);
    }

    @Test
    void ownFleetsArePlayerScoped() {
        state.addFleet(1, 1, 2, 3);
        state.addFleet(2, 2, 1, 4);

        PlayerViewState p1 = builder.forPlayer(state, 1);
        PlayerViewState p2 = builder.forPlayer(state, 2);

        assertThat(p1.ownFleets()).hasSize(1);
        assertThat(p1.ownFleets().getFirst().ownerId()).isOne();
        assertThat(p2.ownFleets()).hasSize(1);
        assertThat(p2.ownFleets().getFirst().ownerId()).isEqualTo(2);
    }

    @Test
    void observerSeesEverySystemWithOwnerColors() {
        PlayerViewState view = builder.forObserver(state);

        assertThat(view.systems()).hasSize(3);
        for (VisibleSystem s : view.systems()) {
            assertThat(s.fullyVisible()).isTrue();
            assertThat(s.lastSeenTurn()).isEqualTo(state.turn());
        }
        assertThat(visible(view, 1).colorHex()).isEqualTo("#aaaaaa");
        assertThat(visible(view, 2).colorHex()).isEqualTo("#bbbbbb");
        assertThat(visible(view, 3).colorHex()).as("neutral systems have no owner color").isNull();
    }

    @Test
    void systemInSensorRangeShowsLiveOwnerAndApproximateGarrison() {
        // Reichweite haengt an der Distanz, nicht am Besitz: S4 liegt dicht an P1s Heimatsystem.
        state.systems().add(new StarSystem(4, "S4", 80, 0, 2, 42, 3, false));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.approximate()).isTrue();
        assertThat(seen.fullyVisible()).as("fremde Systeme bleiben unvollstaendig sichtbar").isFalse();
        assertThat(seen.ownerId()).isEqualTo(2);
        assertThat(seen.colorHex()).isEqualTo("#bbbbbb");
        assertThat(seen.lastSeenTurn()).isEqualTo(state.turn());
        assertThat(seen.garrison()).as("nur grob, nicht die echten 42").isEqualTo(35);
        assertThat(seen.productionPerTurn()).as("nur grob, nicht die echten 3").isEqualTo(4);
    }

    @Test
    void neutralSystemInSensorRangeDropsStaleIntelColor() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, null, 8, 1, true));
        for (int i = 0; i < 5; i++) {
            state.nextTurn();
        }
        // Bewusst alte Aufklaerung: frische wuerde die Schaetzung ueberschreiben.
        state.intel().get(1).put(4, new GameState.Intel(2, 1, 20));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.approximate()).isTrue();
        assertThat(seen.ownerId()).as("live als neutral erkennbar").isNull();
        assertThat(seen.colorHex()).as("nicht mehr die Farbe des alten Eigners").isNull();
        assertThat(seen.garrison()).isEqualTo(5);
    }

    @Test
    void systemOutOfSensorRangeFallsBackToIntel() {
        state.intel().get(1).put(2, new GameState.Intel(2, 3, 17));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 2);

        assertThat(seen.approximate()).isFalse();
        assertThat(seen.ownerId()).isEqualTo(2);
        assertThat(seen.garrison()).as("Kampfaufklaerung ist exakt, aber alt").isEqualTo(17);
        assertThat(seen.lastSeenTurn()).isEqualTo(3);
    }

    /** User 07.12.2026: an empire met at a system stays on the map once the fleet that saw it is gone. */
    @Test
    void aSystemOutOfSightShowsItsLastSightingAsAnEstimate() {
        for (int i = 0; i < 4; i++) {
            state.nextTurn();
        }
        state.sightings().put(1, new HashMap<>());
        state.sightings().get(1).put(2, new GameState.Sighting(2, 3, 42, 3));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 2);

        assertThat(seen.ownerId()).isEqualTo(2);
        assertThat(seen.colorHex()).isEqualTo("#bbbbbb");
        assertThat(seen.lastSeenTurn()).isEqualTo(3);
        assertThat(seen.garrison()).as("so grob, wie die Sensoren es sahen").isEqualTo(35);
        assertThat(seen.productionPerTurn()).isEqualTo(4);
        assertThat(seen.garrisonEstimated()).isTrue();
        assertThat(seen.countedTurn()).isNull();
    }

    @Test
    void aBattleCountOfTheSameMomentBeatsTheSighting() {
        for (int i = 0; i < 6; i++) {
            state.nextTurn();
        }
        state.sightings().put(1, new HashMap<>());
        // A battle at the end of round 3 is what the sensors see at the start of round 4.
        state.intel().get(1).put(2, new GameState.Intel(2, 3, 17));
        state.sightings().get(1).put(2, new GameState.Sighting(2, 4, 42, 3));

        VisibleSystem counted = visible(builder.forPlayer(state, 1), 2);
        assertThat(counted.garrison()).isEqualTo(17);
        assertThat(counted.garrisonEstimated()).isFalse();

        state.sightings().get(1).put(2, new GameState.Sighting(null, 5, 3, 1));
        VisibleSystem later = visible(builder.forPlayer(state, 1), 2);
        assertThat(later.ownerId()).as("seither neutral gesehen").isNull();
        assertThat(later.colorHex()).isNull();
        assertThat(later.garrison()).isEqualTo(5);
        assertThat(later.lastSeenTurn()).isEqualTo(5);
    }

    @Test
    void theViewListsTheEmpiresMet() {
        state.meet(1, 2);

        assertThat(builder.forPlayer(state, 1).met()).containsExactly(2);
    }

    @Test
    void fleetDestinationProvidesSensorCoverage() {
        state.systems().add(new StarSystem(4, "S4", 3120, 0, 2, 12, 1, false));
        assertThat(visible(builder.forPlayer(state, 1), 4).approximate())
                .as("ohne Flotte ausser Reichweite").isFalse();

        state.addFleet(1, 1, 3, 2);

        assertThat(visible(builder.forPlayer(state, 1), 4).approximate())
                .as("Flottenziel S3 deckt das benachbarte S4 ab").isTrue();
    }

    @Test
    void freshCombatIntelBeatsTheSensorEstimate() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, 2, 42, 3, false));
        state.nextTurn();
        // Kampf der letzten Runde: der Spieler kennt die genaue Zahl aus dem Bericht.
        state.intel().get(1).put(4, new GameState.Intel(2, state.turn() - 1, 12));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.approximate()).isTrue();
        assertThat(seen.garrison()).as("exakt statt gerundet").isEqualTo(12);
        assertThat(seen.countedTurn()).isEqualTo(state.turn() - 1);
        assertThat(seen.garrisonEstimated()).as("gezaehlt, nur die Produktion bleibt geschaetzt").isFalse();
    }

    /** User 04.12.2026: a neutral system builds no ships, so a failed attack's count stays valid with its round. */
    @Test
    void aNeutralGarrisonCountedInABattleStaysExactWithItsRound() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, null, 3, 16, true));
        for (int i = 0; i < 5; i++) {
            state.nextTurn();
        }
        state.intel().get(1).put(4, new GameState.Intel(null, 1, 3));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.garrison()).isEqualTo(3);
        assertThat(seen.countedTurn()).isEqualTo(1);
        assertThat(seen.garrisonEstimated()).isFalse();
        assertThat(seen.approximate()).as("die Produktion bleibt geschaetzt").isTrue();
        assertThat(seen.productionPerTurn()).isEqualTo(16);
    }

    @Test
    void aNeutralCountGivesWayWhenTheSensorsSeeAnotherSize() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, null, 20, 3, true));
        for (int i = 0; i < 5; i++) {
            state.nextTurn();
        }
        state.intel().get(1).put(4, new GameState.Intel(null, 1, 3));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.countedTurn()).isNull();
        assertThat(seen.garrisonEstimated()).isTrue();
        assertThat(seen.garrison()).isEqualTo(15);
    }

    @Test
    void aCountOfAnotherOwnerIsNoLongerShown() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, 2, 3, 3, false));
        state.nextTurn();
        state.intel().get(1).put(4, new GameState.Intel(null, state.turn() - 1, 3));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.countedTurn()).as("erobert seit dem Kampf").isNull();
        assertThat(seen.garrison()).isEqualTo(5);
    }

    @Test
    void staleCombatIntelDoesNotOverrideTheSensorEstimate() {
        state.systems().add(new StarSystem(4, "S4", 80, 0, 2, 42, 3, false));
        for (int i = 0; i < 5; i++) {
            state.nextTurn();
        }
        state.intel().get(1).put(4, new GameState.Intel(2, 1, 12));

        VisibleSystem seen = visible(builder.forPlayer(state, 1), 4);

        assertThat(seen.garrison()).as("alte Zahl zaehlt nicht mehr").isEqualTo(35);
    }

    @Test
    void finishedGameKeepsFogUntilExplicitReview() {
        PlayerViewState before = builder.forPlayer(state, 1);
        state.endGame(1);

        PlayerViewState view = builder.forPlayer(state, 1);

        assertThat(view.systems()).isEqualTo(before.systems());
        assertThat(visible(view, 2).garrison()).isNull();
        assertThat(builder.forReview(state, 1, false).systems()).allMatch(VisibleSystem::fullyVisible);
    }

    @Test
    void ordersShowActualArrivalRoundAndWaitAddsOneRound() {
        int fleetId = state.addFleet(1, 1, 2, 3);
        Fleet fleet = state.fleets().getFirst();
        state.pendingOrders().put(1, List.of(new FleetOrder.Send(1, 1, 2, 2),
                new FleetOrder.Wait(1, fleetId), new FleetOrder.Disband(1, fleetId)));
        List<PlannedOrder> orders = builder.forPlayer(state, 1).plannedOrders();
        assertThat(orders.get(0).arrivalTurn()).isEqualTo(fleet.arrivalTurn());
        assertThat(orders.get(1).arrivalTurn()).isEqualTo(fleet.arrivalTurn() + 1);
        assertThat(orders.get(1).toSystem()).isEqualTo("S2");
        assertThat(orders.get(2).arrivalTurn()).isNull();
    }
}
