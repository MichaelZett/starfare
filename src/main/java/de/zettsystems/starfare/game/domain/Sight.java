package de.zettsystems.starfare.game.domain;

import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.StarSystem;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * What a player sees live: every system within {@link #SENSOR_RANGE_ROUNDS} travel rounds of an own system or of an
 * own fleet's destination. Allies share their sight (K11h): their systems and fleet destinations count as sources
 * too. The player's map and first contacts with other empires use the same rule.
 */
public final class Sight {
    /** Travel rounds that own systems and fleets cover with their sensors. */
    public static final int SENSOR_RANGE_ROUNDS = 2;

    private Sight() { }

    /** Computed once per view: checking range for every pair of systems grew quadratically with the galaxy. */
    public static Set<Integer> coverage(GameState state, int playerId) {
        Set<Integer> sources = Stream.concat(
                        state.systems().stream().filter(system -> friendly(state, playerId, system.ownerId()))
                                .map(StarSystem::id),
                        state.fleets().stream().filter(fleet -> friendly(state, playerId, fleet.ownerId()))
                                .map(Fleet::toSystemId))
                .collect(Collectors.toSet());
        return state.systemsWithinRounds(sources, SENSOR_RANGE_ROUNDS);
    }

    /**
     * Notes for every human player what its sensors see at the start of the current round, so that a system that
     * drops out of sight stays on the map as last seen. Own systems need no note. Computers plan only with live
     * sight and battle counts as before; their play stays unchanged.
     */
    public static void remember(GameState state) {
        for (var player : state.players()) {
            if (player.ai()) { continue; }
            var seen = state.sightings().computeIfAbsent(player.id(), _ -> new java.util.HashMap<>());
            for (int systemId : coverage(state, player.id())) {
                StarSystem system = state.getSystem(systemId);
                if (Objects.equals(system.ownerId(), player.id())) { seen.remove(systemId); continue; }
                seen.put(systemId, new GameState.Sighting(system.ownerId(), state.turn(), system.garrison(),
                        system.productionPerTurn()));
            }
        }
    }

    private static boolean friendly(GameState state, int playerId, @Nullable Integer owner) {
        return Objects.equals(owner, playerId) || state.allied(playerId, owner);
    }
}
