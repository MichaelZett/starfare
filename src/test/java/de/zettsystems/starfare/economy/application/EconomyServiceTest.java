package de.zettsystems.starfare.economy.application;

import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.economy.domain.Industry;
import de.zettsystems.starfare.economy.values.ExpansionPolicy;
import de.zettsystems.starfare.fleet.application.DefaultFleetService;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.domain.GameStateSnapshot;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;

class EconomyServiceTest {
    private final EconomyService economy = new DefaultEconomyService();
    @Test void productionUsesCurrentCapacityAndGrowthAffectsTheFollowingRound() {
        GameState state = ExtendedStates.running();
        assertThat(economy.allocateExpansion(state, 1, 1, 4)).isTrue();
        // The first level above 10 costs 10 points: 4 points a round complete it in the third round.
        for (int turn = 0; turn < 3; turn++) {
            assertThat(economy.produce(state, Map.of()).stream().filter(r -> r.systemId() == 1).findFirst().orElseThrow().ships()).isEqualTo(6);
        }
        assertThat(state.getSystem(1).garrison()).isEqualTo(30);
        assertThat(state.getSystem(1).productionPerTurn()).isEqualTo(7);
        assertThat(state.industries()).containsEntry(1, new Industry(11, 4, 2));
        economy.produce(state, Map.of());
        assertThat(state.getSystem(1).garrison()).isEqualTo(37);
    }
    @Test void allocationChangesKeepRoutesAndServeCompetingTransfers() {
        GameState state = ExtendedStates.running();
        var fleets = new DefaultFleetService();
        assertThat(fleets.addStandingOrder(state, 1, 1, 3, 7)).isPositive();
        assertThat(fleets.addStandingOrder(state, 1, 1, 4, 3)).isPositive();
        assertThat(economy.allocateExpansion(state, 1, 1, 4)).isTrue();
        assertThat(fleets.routingCapacity(state, 1, 1)).isEqualTo(6);
        assertThat(fleets.addStandingOrder(state, 1, 1, 3, 7)).isEqualTo(-1);
        Map<Integer, Integer> routed = fleets.applyStandingOrdersForProduction(state);
        assertThat(routed).containsEntry(1, 10);
        assertThat(state.fleets()).extracting(Fleet::ships).containsExactly(7, 3);
        economy.produce(state, routed);
        assertThat(state.getSystem(1).garrison()).isEqualTo(8);
        assertThat(state.standingOrders().get(1)).hasSize(2);
    }
    @Test void captureRetainsCapacityAndProgressButRestoresFullShipbuilding() {
        GameState state = ExtendedStates.running();
        economy.allocateExpansion(state, 1, 1, 4);
        economy.produce(state, Map.of());
        economy.produce(state, Map.of());
        state.updateSystem(1, system -> system.captureBy(2, 5));
        assertThat(state.industries()).containsEntry(1, new Industry(10, 0, 8));
        assertThat(state.getSystem(1).productionPerTurn()).isEqualTo(10);
        assertThat(state.getSystem(1).garrison()).isEqualTo(5);
    }
    @Test void allExpansionBuildsNoShipsThisRoundAndNeutralSystemsDoNotGrow() {
        GameState state = ExtendedStates.running();
        StarSystem neutral = state.getSystem(4);
        assertThat(economy.allocateExpansion(state, 1, 1, 10)).isTrue();
        economy.produce(state, Map.of());
        assertThat(state.getSystem(1).garrison()).isEqualTo(12);
        // Ten points complete the level at once; the whole capacity stays on expansion as a share of 100 %.
        assertThat(state.industries()).containsEntry(1, new Industry(11, 11, 0));
        assertThat(state.getSystem(1).productionPerTurn()).isZero();
        assertThat(state.getSystem(4)).isEqualTo(neutral);
    }
    @Test void unauthorizedOrInvalidAllocationsAndClassicAreUnchanged() {
        GameState state = ExtendedStates.running();
        var before = GameState.toSnapshot(state);
        assertThat(economy.allocateExpansion(state, 2, 1, 4)).isFalse();
        assertThat(economy.allocateExpansion(state, 1, 4, 2)).isFalse();
        assertThat(economy.allocateExpansion(state, 1, 1, -1)).isFalse();
        assertThat(economy.allocateExpansion(state, 1, 1, 11)).isFalse();
        assertThat(GameState.toSnapshot(state)).isEqualTo(before);
        GameState classic = new GameState();
        assertThat(economy.allocateExpansion(classic, 1, 1, 1)).isFalse();
        Map<Integer, Integer> input1 = Map.of();
        assertThatThrownBy(() -> economy.produce(classic, input1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(classic.industries()).isEmpty();
    }
    @Test void zeroPointsStopAnExpansion() {
        GameState state = ExtendedStates.running();
        assertThat(economy.allocateExpansion(state, 1, 1, 4)).isTrue();
        assertThat(economy.allocateExpansion(state, 1, 1, 0)).isTrue();
        assertThat(state.industries().get(1).expansionAllocation()).isZero();
        assertThat(economy.allocateExpansion(state, 1, 1, -1)).isFalse();
    }
    @Test void aShareGrowsWithTheCapacityAndATargetHandsThePointsBackToShipbuilding() {
        GameState state = ExtendedStates.running();
        assertThat(economy.planExpansion(state, 1, 1, new ExpansionPolicy(50, 11))).isTrue();
        assertThat(state.industries().get(1).expansionAllocation()).isEqualTo(5);
        economy.produce(state, Map.of());
        economy.produce(state, Map.of());
        assertThat(state.industries()).as("target reached").containsEntry(1, new Industry(11, 0, 0));
        assertThat(state.getSystem(1).productionPerTurn()).isEqualTo(11);
        assertThat(economy.planExpansion(state, 1, 1, ExpansionPolicy.share(50))).isTrue();
        assertThat(state.industries().get(1).expansionAllocation()).as("half of 11, rounded up").isEqualTo(6);
    }

    @Test void theEmpireShareReachesFollowingSystemsAndLaterConquestsButNotOwnShares() {
        GameState state = ExtendedStates.running();
        assertThat(economy.planExpansion(state, 1, 2, ExpansionPolicy.share(0))).isTrue();
        assertThat(economy.planEmpireExpansion(state, 1, 30)).contains(java.util.List.of(1));
        assertThat(state.industries().get(1).expansionAllocation()).isEqualTo(3);
        assertThat(state.industries().get(2).expansionAllocation()).as("own share").isZero();
        assertThat(economy.planEmpireExpansion(state, 1, 101)).isEmpty();
        assertThat(economy.planEmpireExpansion(state, 2, -1)).isEmpty();

        state.updateSystem(3, system -> system.captureBy(1, 5));
        assertThat(state.industries().get(3).expansionAllocation()).as("30 % of 8").isEqualTo(2);
        assertThat(state.expansionPolicy(3)).isEqualTo(ExpansionPolicy.EMPIRE);
        state.updateSystem(2, system -> system.captureBy(2, 1));
        assertThat(state.expansionPolicy(2)).as("the former owner's plan is gone").isEqualTo(ExpansionPolicy.EMPIRE);
        assertThat(state.industries().get(2).expansionAllocation()).isZero();
    }

    @Test void computerPlayersKeepTheirPointsAndHaveNoPlan() {
        GameState state = ExtendedStates.running();
        state.players().set(1, state.players().get(1).asAi());
        assertThat(economy.allocateExpansion(state, 2, 3, 4)).isTrue();
        assertThat(economy.planExpansion(state, 2, 3, ExpansionPolicy.share(50))).isFalse();
        assertThat(economy.planEmpireExpansion(state, 2, 50)).isEmpty();
        economy.produce(state, Map.of());
        assertThat(state.industries().get(3).expansionAllocation()).isEqualTo(4);
        assertThat(state.expansionPolicy(3)).isEqualTo(ExpansionPolicy.EMPIRE);
    }

    @Test void plansSurviveTheSnapshotAndOldSavesKeepTheirPointsAsShares() {
        GameState state = ExtendedStates.running();
        economy.planEmpireExpansion(state, 1, 20);
        economy.planExpansion(state, 1, 2, new ExpansionPolicy(40, 9));
        GameState restored = GameState.fromSnapshot(GameState.toSnapshot(state));
        assertThat(restored.empireExpansionShare(1)).isEqualTo(20);
        assertThat(restored.expansionPolicy(2)).isEqualTo(new ExpansionPolicy(40, 9));

        GameState old = ExtendedStates.running();
        old.planIndustrialExpansion(1, old.industries().get(1).allocateExpansion(3));
        var snapshot = GameState.toSnapshot(old);
        var legacy = withoutExpansionPlans(snapshot);
        GameState migrated = GameState.fromSnapshot(legacy);
        assertThat(migrated.expansionPolicy(1)).isEqualTo(ExpansionPolicy.share(30));
        economy.produce(migrated, Map.of());
        assertThat(migrated.industries().get(1).expansionAllocation()).isEqualTo(3);
    }

    @Test void productionReportsTheCapacityGainedThisRound() {
        GameState state = ExtendedStates.running();
        assertThat(economy.allocateExpansion(state, 1, 1, 10)).isTrue();
        assertThat(economy.produce(state, Map.of()).stream().filter(r -> r.systemId() == 1).findFirst().orElseThrow().capacityGained()).isOne();
        assertThat(economy.produce(state, Map.of()).stream().filter(r -> r.systemId() == 1).findFirst().orElseThrow().capacityGained()).isZero();
    }

    /** The same snapshot as a save from before expansion shares existed. */
    private static GameStateSnapshot withoutExpansionPlans(GameStateSnapshot snapshot) {
        try {
            var components = GameStateSnapshot.class.getRecordComponents();
            Object[] values = new Object[components.length];
            Class<?>[] types = new Class<?>[components.length];
            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                values[i] = "expansionPlans".equals(components[i].getName()) ? null : components[i].getAccessor().invoke(snapshot);
            }
            return GameStateSnapshot.class.getDeclaredConstructor(types).newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
