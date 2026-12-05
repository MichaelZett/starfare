package de.zettsystems.starfare.ai.domain;

import de.zettsystems.starfare.ai.values.AiObservation;
import de.zettsystems.starfare.ai.values.AiStrategy;
import de.zettsystems.starfare.ai.values.RaidPace;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.values.EmpireStats;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.game.values.RoundStatus;
import de.zettsystems.starfare.game.values.VisibleSystem;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RaidPolicyTest {
    private static final int ME = 1;
    /** Player 1 may start a regular raid in rounds 10, 13, 16 …, a rare one in rounds 13, 19, 25 … */
    private static final int REGULAR_ROUND = 10;
    private static final int RARE_ROUND = 13;

    /** Own home 1; the enemy's front system 3 is strong and near, its system 5 weak and only reachable through Deep Space. */
    private static List<VisibleSystem> galaxy(int home) {
        return List.of(own(1, home, 2), enemy(3, 20, 3), enemy(5, 1, 1));
    }

    private static final Map<Integer, Integer> ROADS = Map.of(3, 3);
    private static final Map<Integer, Integer> DEEP_SPACE = Map.of(5, 8);

    @Test
    void raidsAWeakSystemBehindTheFrontThroughDeepSpace() {
        // Garrison 1 and eight rounds of production 1: (1 + 8) * 1.5 + 1 = 15 ships; 40 % of 60 allows 24.
        assertThat(raid(REGULAR_ROUND, RaidPace.REGULAR, galaxy(60), List.of(), Map.of()))
                .containsExactly(new FleetOrder.Send(ME, 1, 5, 15, null, true));
    }

    @Test
    void takesOnlyPartOfTheShipsAndWhatOtherOrdersLeave() {
        assertThat(raid(REGULAR_ROUND, RaidPace.REGULAR, galaxy(37), List.of(), Map.of())).as("40 % of 37 is 14").isEmpty();
        assertThat(raid(REGULAR_ROUND, RaidPace.REGULAR, galaxy(60), List.of(), Map.of(1, 30))).as("40 % of 30 is 12").isEmpty();
        assertThat(raid(REGULAR_ROUND, RaidPace.RARE, galaxy(60), List.of(), Map.of())).as("not a round of the rare pace").isEmpty();
        assertThat(raid(RARE_ROUND, RaidPace.RARE, galaxy(60), List.of(), Map.of())).as("30 % of 60 is 18")
                .containsExactly(new FleetOrder.Send(ME, 1, 5, 15, null, true));
    }

    @Test
    void neverInTheFirstRoundsOffItsRoundsOrWithoutAPace() {
        assertThat(raid(4, RaidPace.REGULAR, galaxy(60), List.of(), Map.of())).isEmpty();
        assertThat(raid(REGULAR_ROUND + 1, RaidPace.REGULAR, galaxy(60), List.of(), Map.of())).isEmpty();
        assertThat(raid(REGULAR_ROUND, RaidPace.NONE, galaxy(60), List.of(), Map.of())).isEmpty();
    }

    @Test
    void theFrontIsNoRaidTargetAndNoSecondFleetGoesToATarget() {
        var front = List.of(own(1, 60, 2), enemy(3, 1, 1));
        assertThat(raid(REGULAR_ROUND, RaidPace.REGULAR, front, List.of(), Map.of())).isEmpty();
        var flying = new Fleet(7, ME, 1, 1, 5, 15, 9, 18);
        assertThat(raid(REGULAR_ROUND, RaidPace.REGULAR, galaxy(60), List.of(flying), Map.of())).isEmpty();
    }

    @Test
    void stopsAtTheRaidsUnderWayItsPaceAllows() {
        var systems = List.of(own(1, 60, 2), enemy(3, 20, 3), enemy(5, 1, 1), enemy(6, 1, 1));
        var deep = Map.of(5, 8, 6, 8);
        var flying = new Fleet(7, ME, 1, 1, 6, 15, 9, 18);
        assertThat(plan(RARE_ROUND, RaidPace.RARE, systems, deep, List.of(flying), Map.of())).isEmpty();
        assertThat(plan(RARE_ROUND, RaidPace.REGULAR, systems, deep, List.of(flying), Map.of()))
                .as("round 13 is also a regular round").extracting(FleetOrder.Send::toSystemId).containsExactly(5);
    }

    @Test
    void theProfilePlansFirstAndTheRaidTakesWhatIsLeft() {
        var easyFront = observation(REGULAR_ROUND, galaxy(60), DEEP_SPACE, List.of());
        assertThat(AiPolicy.plan(AiStrategy.CAUTIOUS, easyFront, RaidPace.REGULAR).sends()).as("the front takes every spare ship")
                .extracting(FleetOrder.Send::toSystemId).containsExactly(3);

        // A front of 40 needs (40 + 9) * 1.5 + 1 = 75 ships: the calm profile waits, the raid goes.
        var strongFront = observation(REGULAR_ROUND, List.of(own(1, 60, 2), enemy(3, 40, 3), enemy(5, 1, 1)), DEEP_SPACE, List.of());
        assertThat(AiPolicy.plan(AiStrategy.CAUTIOUS, strongFront, RaidPace.REGULAR).sends())
                .containsExactly(new FleetOrder.Send(ME, 1, 5, 15, null, true));
        assertThat(AiPolicy.plan(AiStrategy.CAUTIOUS, strongFront, RaidPace.NONE).sends()).isEmpty();
    }

    @Test
    void theObservationPrefersTheRoadAndMarksDeepSpace() {
        var observation = new AiObservation(ME, view(1, galaxy(60), List.of()), Map.of(new AiObservation.Route(1, 3), 3),
                Set.of(), Map.of(new AiObservation.Route(1, 5), 8));
        assertThat(observation.rounds(1, 5)).as("roads only").isEqualTo(Integer.MAX_VALUE);
        assertThat(observation.cutOff()).as("a road leads to the rival").isFalse();
        var both = observation.withDeepSpace();
        assertThat(both.rounds(1, 3)).isEqualTo(3);
        assertThat(both.viaDeepSpace(1, 3)).isFalse();
        assertThat(both.rounds(1, 5)).isEqualTo(8);
        assertThat(both.send(1, 5, 4)).isEqualTo(new FleetOrder.Send(ME, 1, 5, 4, null, true));
        assertThat(both.send(1, 3, 4)).isEqualTo(new FleetOrder.Send(ME, 1, 3, 4));
        assertThat(both.rounds(1, 9)).isEqualTo(Integer.MAX_VALUE);
    }

    private static List<FleetOrder.Send> raid(int turn, RaidPace pace, List<VisibleSystem> systems, List<Fleet> fleets,
                                              Map<Integer, Integer> committed) {
        return plan(turn, pace, systems, DEEP_SPACE, fleets, committed);
    }

    private static List<FleetOrder.Send> plan(int turn, RaidPace pace, List<VisibleSystem> systems, Map<Integer, Integer> deep,
                                              List<Fleet> fleets, Map<Integer, Integer> committed) {
        return RaidPolicy.plan(observation(turn, systems, deep, fleets), pace, committed);
    }

    private static AiObservation observation(int turn, List<VisibleSystem> systems, Map<Integer, Integer> deep, List<Fleet> fleets) {
        var roads = new java.util.HashMap<AiObservation.Route, Integer>();
        ROADS.forEach((target, rounds) -> roads.put(new AiObservation.Route(1, target), rounds));
        var deepSpace = new java.util.HashMap<AiObservation.Route, Integer>();
        deep.forEach((target, rounds) -> deepSpace.put(new AiObservation.Route(1, target), rounds));
        return new AiObservation(ME, view(turn, systems, fleets), roads, Set.of(), deepSpace);
    }

    private static PlayerViewState view(int turn, List<VisibleSystem> systems, List<Fleet> fleets) {
        var players = List.of(new Player(1, "P1", true, "#fff"), new Player(2, "P2", false, "#000"));
        return new PlayerViewState(turn, players, systems, fleets, null, false, null, List.of(), List.of(),
                EmpireStats.NONE, Set.of(), false, RoundStatus.NONE, null);
    }

    private static VisibleSystem own(int id, int garrison, int production) {
        return new VisibleSystem(id, "S" + id, 0, 0, ME, garrison, production, true, "#fff", null, false, null, garrison, List.of());
    }

    private static VisibleSystem enemy(int id, int garrison, int production) {
        return new VisibleSystem(id, "S" + id, 0, 0, 2, garrison, production, false, "#000", 4, false, null, List.of());
    }
}
