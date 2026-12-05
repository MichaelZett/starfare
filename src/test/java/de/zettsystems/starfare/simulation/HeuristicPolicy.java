package de.zettsystems.starfare.simulation;

import de.zettsystems.starfare.ai.domain.AiRoutes;
import de.zettsystems.starfare.ai.domain.AiPolicy;
import de.zettsystems.starfare.ai.values.AiObservation;
import de.zettsystems.starfare.ai.values.AiStrategy;
import de.zettsystems.starfare.ai.values.RaidPace;
import de.zettsystems.starfare.game.domain.GameState;
import java.util.HashMap;
import java.util.Map;

/** Runs the same policies as selectable game AI against captured observations. */
final class HeuristicPolicy {
    private HeuristicPolicy() { }

    /** Along the star roads only and without raids. */
    static StrategyOrders plan(Strategy strategy, Observation observation) {
        var orders = AiPolicy.plan(AiStrategy.valueOf(strategy.name()), new AiObservation(observation.player(),
                observation.view(), roads(observation), observation.allies()));
        return new StrategyOrders(orders.sends(), orders.expansion());
    }

    /** As the game plans: Deep Space where no star road leads, and raids at the given pace. */
    static StrategyOrders plan(Strategy strategy, Observation observation, GameState state, RaidPace pace) {
        var roads = roads(observation);
        var deepSpace = AiRoutes.deepSpace(state, observation.player(), observation.view(), roads);
        var orders = AiPolicy.plan(AiStrategy.valueOf(strategy.name()), new AiObservation(observation.player(),
                observation.view(), roads, observation.allies(), deepSpace), pace);
        return new StrategyOrders(orders.sends(), orders.expansion());
    }

    private static Map<AiObservation.Route, Integer> roads(Observation observation) {
        Map<AiObservation.Route, Integer> travel = new HashMap<>();
        observation.travel().forEach((route, rounds) -> travel.put(new AiObservation.Route(route.from(), route.to()), rounds));
        return travel;
    }
}
