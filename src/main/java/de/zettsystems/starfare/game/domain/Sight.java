package de.zettsystems.starfare.game.domain;

import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.StarSystem;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a player sees live: every system within {@link #SENSOR_RANGE_ROUNDS} travel rounds of an own system or of an
 * own fleet's destination. The player's map and first contacts with other empires use the same rule.
 */
public final class Sight {
    /** Travel rounds that own systems and fleets cover with their sensors. */
    public static final int SENSOR_RANGE_ROUNDS = 2;

    private Sight() { }

    /** Computed once per view: checking range for every pair of systems grew quadratically with the galaxy. */
    public static Set<Integer> coverage(GameState state, int playerId) {
        Set<Integer> sources = Stream.concat(
                        state.systems().stream().filter(system -> Objects.equals(system.ownerId(), playerId))
                                .map(StarSystem::id),
                        state.fleets().stream().filter(fleet -> fleet.ownerId() == playerId)
                                .map(Fleet::toSystemId))
                .collect(Collectors.toSet());
        return state.systemsWithinRounds(sources, SENSOR_RANGE_ROUNDS);
    }
}
