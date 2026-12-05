package de.zettsystems.starfare.ai.values;

import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.game.values.VisibleSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Policies see player-visible facts and legal route durations, never the mutable game state.
 *
 * @param travel    rounds of the ways the policy plans with: the star roads (or straight on without limited range),
 *                  and after {@link #withDeepSpace()} also Deep Space where no road leads
 * @param deepSpace rounds through Deep Space for the routes without a star road (extended rules only); the road
 *                  always comes first, as for the sources of a joint attack
 */
public record AiObservation(int player, PlayerViewState view, Map<Route, Integer> travel, Set<Integer> allies,
                            Map<Route, Integer> deepSpace) {
    public record Route(int from, int to) { }
    public AiObservation {
        travel = Map.copyOf(travel);
        allies = Set.copyOf(allies);
        deepSpace = Map.copyOf(deepSpace);
    }

    public AiObservation(int player, PlayerViewState view, Map<Route, Integer> travel, Set<Integer> allies) {
        this(player, view, travel, allies, Map.of());
    }

    public boolean owned(VisibleSystem system) { return system.fullyVisible() && Objects.equals(system.ownerId(), player); }
    public boolean hostile(VisibleSystem system) {
        return !owned(system) && (system.ownerId() == null || !allies.contains(system.ownerId()));
    }

    /** Rounds of the planned way; {@link Integer#MAX_VALUE} if none. */
    public int rounds(int from, int to) { return travel.getOrDefault(new Route(from, to), Integer.MAX_VALUE); }

    /** The same view that also plans through Deep Space where no star road leads. */
    public AiObservation withDeepSpace() {
        if (deepSpace.isEmpty()) { return this; }
        Map<Route, Integer> both = new HashMap<>(deepSpace);
        both.putAll(travel);
        return new AiObservation(player, view, both, allies, deepSpace);
    }

    /** Whether no planned way leads to any hostile system: an empire without a star road to its rivals. */
    public boolean cutOff() {
        var owned = view.systems().stream().filter(this::owned).map(VisibleSystem::id).toList();
        return view.systems().stream().filter(this::hostile)
                .noneMatch(target -> owned.stream().anyMatch(source -> travel.containsKey(new Route(source, target.id()))));
    }

    /** Whether the way from one system to another leads through Deep Space because no star road does. */
    public boolean viaDeepSpace(int from, int to) { return deepSpace.containsKey(new Route(from, to)); }

    /** A fleet order along the way {@link #rounds} measures. */
    public FleetOrder.Send send(int from, int to, int ships) {
        return new FleetOrder.Send(player, from, to, ships, null, viaDeepSpace(from, to) ? Boolean.TRUE : null);
    }
}
