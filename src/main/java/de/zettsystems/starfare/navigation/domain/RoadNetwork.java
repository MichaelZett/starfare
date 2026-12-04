package de.zettsystems.starfare.navigation.domain;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.StarSystem;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The star roads an empire can use: its own and its allies' systems as stations, linked within range. A supernova must
 * not tear such a network apart (User 04.12.2026: one that cut the supply line decided a close game).
 */
public final class RoadNetwork {
    private RoadNetwork() { }

    /**
     * Whether losing the system would split the stations of its owner and the owner's allies into more parts than
     * now. Neutral systems serve nobody as a station and never split anything; suns already unstable count as gone.
     */
    public static boolean wouldSplit(GameState state, int systemId) {
        if (!Routes.limited(state)) { return false; }
        Integer owner = state.getSystem(systemId).ownerId();
        if (owner == null) { return false; }
        List<StarSystem> stations = state.systems().stream()
                .filter(system -> !state.destroyed(system.id()) && !state.cosmic().unstable(system.id()))
                .filter(system -> Routes.stationAllowed(state, owner, system.id())).toList();
        List<StarSystem> without = stations.stream().filter(system -> system.id() != systemId).toList();
        double range = state.navigationSettings().orElseThrow().range();
        return parts(without, range) > parts(stations, range);
    }

    /** Connected parts of the systems when every pair within range is linked. */
    static int parts(List<StarSystem> systems, double range) {
        Set<Integer> seen = new HashSet<>();
        int parts = 0;
        for (StarSystem start : systems) {
            if (!seen.add(start.id())) { continue; }
            parts++;
            var open = new ArrayDeque<StarSystem>(List.of(start));
            while (!open.isEmpty()) {
                StarSystem current = open.poll();
                for (StarSystem next : systems) {
                    if (!seen.contains(next.id())
                            && Math.hypot(next.x() - current.x(), next.y() - current.y()) <= range) {
                        seen.add(next.id());
                        open.add(next);
                    }
                }
            }
        }
        return parts;
    }
}
