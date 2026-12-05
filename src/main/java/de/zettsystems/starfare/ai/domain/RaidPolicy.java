package de.zettsystems.starfare.ai.domain;

import de.zettsystems.starfare.ai.values.AiObservation;
import de.zettsystems.starfare.ai.values.RaidPace;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.VisibleSystem;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Raids on the hinterland of another empire (User 04.12.2026: "Was fehlt ist der Überraschungseffekt"): a weakly held
 * system behind the front the empire shows this computer, reached along the star roads or through Deep Space. Like
 * every profile the computer plans only with what it sees: the estimated or counted garrison grows with the
 * estimated production until the fleet arrives, and the fleet beats that by {@link CautiousPolicy#SUPERIORITY}. A raid
 * takes only part of a source's ships above its home guard and at most one starts per round; {@link RaidPace} sets
 * how often. Ties use system IDs.
 */
public final class RaidPolicy {
    /** No raid before this round: the first rounds belong to expansion. */
    static final int FIRST_ROUND = 10;

    private RaidPolicy() { }

    /**
     * The raid this computer starts in this round, if any.
     *
     * @param committed ships per own system that other orders of this round already take
     */
    public static List<FleetOrder.Send> plan(AiObservation roads, RaidPace pace, Map<Integer, Integer> committed) {
        var observation = roads.withDeepSpace();
        int turn = observation.view().turn();
        if (turn < FIRST_ROUND || !pace.startsIn(turn, observation.player())) { return List.of(); }
        var owned = owned(observation);
        var fronts = CautiousPolicy.fronts(observation, owned);
        Set<Integer> inFlight = observation.view().ownFleets().stream().map(Fleet::toSystemId).collect(Collectors.toSet());
        long underWay = observation.view().systems().stream()
                .filter(system -> inFlight.contains(system.id()) && target(observation, owned, system, fronts)).count();
        if (underWay >= pace.maxRaids()) { return List.of(); }
        var best = best(observation, pace, owned, observation.view().systems().stream()
                .filter(target -> !inFlight.contains(target.id()) && target(observation, owned, target, fronts)).toList(),
                committed);
        return best == null ? List.of() : List.of(observation.send(best.source(), best.target(), best.ships()));
    }

    /** The cheapest raid from any own system on any of the targets. */
    private static @Nullable Raid best(AiObservation observation, RaidPace pace, List<VisibleSystem> owned,
                                       List<VisibleSystem> targets, Map<Integer, Integer> committed) {
        double guardRounds = CautiousPolicy.guardRounds(observation);
        Raid best = null;
        for (var target : targets) {
            for (var source : owned) {
                var raid = raid(observation, pace, source, target, guardRounds, committed.getOrDefault(source.id(), 0));
                if (raid != null && (best == null || raid.betterThan(best))) { best = raid; }
            }
        }
        return best;
    }

    /** Whether the system is one this computer would raid: another empire's, behind the front it shows. */
    public static boolean target(AiObservation roads, VisibleSystem system) {
        var observation = roads.withDeepSpace();
        var owned = owned(observation);
        return target(observation, owned, system, CautiousPolicy.fronts(observation, owned));
    }

    private static boolean target(AiObservation observation, List<VisibleSystem> owned, VisibleSystem system,
                                  Map<Integer, Integer> fronts) {
        Integer owner = system.ownerId();
        return owner != null && !Objects.equals(owner, observation.player()) && observation.hostile(system)
                && CautiousPolicy.hinterland(observation, owned, system, fronts);
    }

    private static List<VisibleSystem> owned(AiObservation observation) {
        return observation.view().systems().stream().filter(observation::owned)
                .sorted(Comparator.comparingInt(VisibleSystem::id)).toList();
    }

    private record Raid(int source, int target, int ships, int rounds) {
        boolean betterThan(Raid other) {
            if (ships + rounds != other.ships + other.rounds) { return ships + rounds < other.ships + other.rounds; }
            if (target != other.target) { return target < other.target; }
            return source < other.source;
        }
    }

    private static @Nullable Raid raid(AiObservation observation, RaidPace pace, VisibleSystem source, VisibleSystem target,
                                       double guardRounds, int committed) {
        int rounds = observation.rounds(source.id(), target.id());
        if (rounds == Integer.MAX_VALUE) { return null; }
        int free = Objects.requireNonNullElse(source.availableShips(), 0) - committed;
        int ships = CautiousPolicy.required(target, rounds);
        int allowed = Math.min((int) (free * pace.share()), CautiousPolicy.spare(source, guardRounds) - committed);
        return ships <= allowed ? new Raid(source.id(), target.id(), ships, rounds) : null;
    }
}
