package de.zettsystems.starfare.simulation;

import de.zettsystems.starfare.fleet.values.FleetOrder;
import java.util.List;
import java.util.Map;

/**
 * One seat's orders of a round.
 *
 * @param raids the sends of this round that raid another empire's hinterland, with the round they arrive
 */
record StrategyOrders(List<FleetOrder.Send> sends, Map<Integer, Integer> expansion, List<Raid> raids) {
    record Raid(int target, int arrival) { }

    StrategyOrders {
        sends = List.copyOf(sends);
        expansion = Map.copyOf(expansion);
        raids = List.copyOf(raids);
    }

    StrategyOrders(List<FleetOrder.Send> sends, Map<Integer, Integer> expansion) {
        this(sends, expansion, List.of());
    }
}
