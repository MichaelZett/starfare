package de.zettsystems.starfare.ai.domain;

import de.zettsystems.starfare.ai.values.AiObservation;
import de.zettsystems.starfare.ai.values.RaidPace;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.ComputerStrength;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.navigation.domain.Routes;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The ways a computer may plan with: the star roads, and under the extended rules Deep Space where no road leads
 * (User 04.12.2026, BACKLOG a/b). The road comes first, as for the sources of a joint attack.
 */
public final class AiRoutes {
    private AiRoutes() { }

    /** What the player sees, with the travel times of both ways and its allies. */
    public static AiObservation observe(GameState state, int player, PlayerViewState view) {
        var allies = state.players().stream().filter(p -> state.allied(player, p.id()))
                .map(Player::id).collect(Collectors.toSet());
        var roads = roads(state, player, view);
        return new AiObservation(player, view, roads, allies, deepSpace(state, player, view, roads));
    }

    /** Rounds along the star roads from every own system; straight on without limited range. */
    public static Map<AiObservation.Route, Integer> roads(GameState state, int player, PlayerViewState view) {
        Map<AiObservation.Route, Integer> travel = new HashMap<>();
        var limited = Routes.limited(state) ? Routes.reachableRounds(state, player) : Map.<Integer, Map<Integer, Integer>>of();
        for (var source : view.systems()) {
            if (!Objects.equals(source.ownerId(), player) || !source.fullyVisible()) { continue; }
            if (Routes.limited(state)) {
                limited.getOrDefault(source.id(), Map.of()).forEach((target, rounds) ->
                        travel.put(new AiObservation.Route(source.id(), target), rounds));
            } else {
                view.systems().stream().filter(target -> target.id() != source.id()).forEach(target ->
                        travel.put(new AiObservation.Route(source.id(), target.id()), state.travelRounds(source.id(), target.id())));
            }
        }
        return travel;
    }

    /** Rounds through Deep Space from every own system to every system no star road leads to; none in classic. */
    public static Map<AiObservation.Route, Integer> deepSpace(GameState state, int player, PlayerViewState view,
                                                              Map<AiObservation.Route, Integer> roads) {
        if (!Routes.limited(state)) { return Map.of(); }
        Map<AiObservation.Route, Integer> travel = new HashMap<>();
        for (var source : view.systems()) {
            if (!Objects.equals(source.ownerId(), player) || !source.fullyVisible()) { continue; }
            for (var target : view.systems()) {
                var route = new AiObservation.Route(source.id(), target.id());
                if (target.id() == source.id() || roads.containsKey(route)) { continue; }
                Routes.deepSpace(state, player, source.id(), target.id()).ifPresent(way -> travel.put(route, way.rounds()));
            }
        }
        return travel;
    }

    /** How often this computer raids: by the strength of the game's computers; people never. */
    public static RaidPace raidPace(GameState state, Player player) {
        if (!player.ai()) { return RaidPace.NONE; }
        return state.originalSetup().map(GameSetup::computerStrength).orElse(ComputerStrength.DEFAULT)
                .raidPace(state.ruleset());
    }
}
