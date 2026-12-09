package de.zettsystems.starfare.navigation.domain;

import de.zettsystems.starfare.navigation.values.FlightRules;
import de.zettsystems.starfare.navigation.values.NavigationSettings;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.values.RangeView;
import de.zettsystems.starfare.navigation.values.RoutePreview;
import java.util.*;

/** Pure planning used by commands, production routing, AI and previews. */
public final class Routes {
    private Routes() { }
    public static boolean limited(GameState state) { return state.ruleset().isExtended(); }
    public static boolean stationAllowed(GameState state, int owner, int system) {
        StarSystem station = state.systems().stream().filter(candidate -> candidate.id() == system).findFirst().orElse(null);
        return station != null && (Objects.equals(station.ownerId(), owner) || state.allied(owner, station.ownerId()));
    }
    /**
     * Whether the system may serve as an intermediate station: allowed as a station and not out after a station
     * outage (User 04.12.2026). A fleet may still land there and start from there; it only cannot fly on.
     */
    public static boolean waypointAllowed(GameState state, int owner, int system) {
        return stationAllowed(state, owner, system) && !state.cosmic().stationDown(system, state.turn());
    }
    public static boolean withinRange(GameState state, int from, int to) {
        if (state.systems().stream().noneMatch(system -> system.id() == from) || state.systems().stream().noneMatch(system -> system.id() == to)) { return false; }
        return !limited(state) || state.distance(from, to) <= state.navigationSettings().orElseThrow().range();
    }
    public static Optional<RoutePreview> plan(GameState state, int owner, int from, int to) {
        if (from == to || !stationAllowed(state, owner, from) || state.systems().stream().noneMatch(system -> system.id() == to)
                || state.destroyed(to)) { return Optional.empty(); }
        if (withinRange(state, from, to)) { return Optional.of(preview(state, List.of(from, to))); }
        return new Search(state, owner, from, to).find();
    }

    /**
     * A direct Deep Space flight from an own or allied system: no range, no stations, {@link FlightRules}
     * times the straight-line travel time. Only the extended rules know it.
     */
    public static Optional<RoutePreview> deepSpace(GameState state, int owner, int from, int to) {
        if (!limited(state) || from == to || !stationAllowed(state, owner, from)
                || state.systems().stream().noneMatch(system -> system.id() == to) || state.destroyed(to)) {
            return Optional.empty();
        }
        int rounds = FlightRules.deepSpaceRounds(state.travelRounds(from, to));
        double range = state.navigationSettings().map(NavigationSettings::range).orElse(0.0);
        return Optional.of(new RoutePreview(List.of(from, to), List.of(state.getSystem(from).name(), state.getSystem(to).name()),
                rounds, range, List.of(rounds)));
    }

    /** The chosen way of flying: through Deep Space, or along the star roads. */
    public static Optional<RoutePreview> chosen(GameState state, int owner, int from, int to, boolean deepSpace) {
        return deepSpace ? deepSpace(state, owner, from, to) : plan(state, owner, from, to);
    }

    /**
     * The way a source of a joint attack takes: a direct flight. That is a star road without a stop, or Deep Space
     * where no road leads there (User 04.12.2026). A source whose road needs a stop is not offered: its ships are
     * better moved closer first, and a stop costs a round in which the fleet waits at the station (User 09.12.2026).
     */
    public static Optional<RoutePreview> jointFlight(GameState state, int owner, int from, int to) {
        Optional<RoutePreview> road = plan(state, owner, from, to);
        if (road.isPresent()) { return road.filter(route -> route.systems().size() == 2); }
        return deepSpace(state, owner, from, to);
    }

    /** Whether {@link #jointFlight} goes through Deep Space. */
    public static boolean onlyDeepSpace(GameState state, int owner, int from, int to) {
        return plan(state, owner, from, to).isEmpty() && deepSpace(state, owner, from, to).isPresent();
    }

    /** All legal travel durations from one station, without repeating a full search for every destination. */
    public static Map<Integer, Integer> reachableRounds(GameState state, int owner, int from) {
        if (!stationAllowed(state, owner, from)) { return Map.of(); }
        return reachableRounds(state, owner).getOrDefault(from, Map.of());
    }

    private static Set<Integer> stations(GameState state, int owner) {
        return state.systems().stream().map(StarSystem::id).filter(id -> stationAllowed(state, owner, id))
                .collect(java.util.stream.Collectors.toCollection(HashSet::new));
    }

    /** Batched station network for planners comparing many sources and destinations. */
    public static Map<Integer, Map<Integer, Integer>> reachableRounds(GameState state, int owner) {
        Set<Integer> stations = stations(state, owner);
        if (stations.isEmpty()) { return Map.of(); }
        Set<Integer> waypoints = new HashSet<>(stations);
        waypoints.removeIf(id -> state.cosmic().stationDown(id, state.turn()));
        var edges = travelEdges(state);
        Map<Integer, Map<Integer, Integer>> routes = new HashMap<>();
        for (int source : stations) { routes.put(source, shortestRounds(source, waypoints, edges, new HashMap<>())); }
        return Map.copyOf(routes);
    }

    private static Map<Integer, Map<Integer, Integer>> travelEdges(GameState state) {
        Map<Integer, Map<Integer, Integer>> edges = new HashMap<>();
        for (StarSystem source : state.systems()) {
            Map<Integer, Integer> destinations = new HashMap<>();
            for (StarSystem target : state.systems()) {
                if (source.id() != target.id() && withinRange(state, source.id(), target.id())) {
                    destinations.put(target.id(), state.travelRounds(source.id(), target.id()));
                }
            }
            edges.put(source.id(), destinations);
        }
        return edges;
    }

    /** Fastest rounds to every reachable system; {@code stops} receives the intermediate stations of each route. */
    private static Map<Integer, Integer> shortestRounds(int from, Set<Integer> stations,
                                                       Map<Integer, Map<Integer, Integer>> edges, Map<Integer, Integer> stops) {
        Map<Integer, Integer> costs = new HashMap<>();
        Set<Integer> visited = new HashSet<>();
        costs.put(from, 0);
        stops.put(from, -1);
        while (true) {
            Integer current = costs.keySet().stream().filter(id -> (id == from || stations.contains(id)) && !visited.contains(id))
                    .min(Comparator.comparingInt((Integer id) -> costs.getOrDefault(id, Integer.MAX_VALUE))
                            .thenComparingInt(Integer::intValue)).orElse(null);
            if (current == null) { break; }
            visited.add(current);
            int departureCost = costs.getOrDefault(current, 0) + (current == from ? 0 : 1);
            int stopsBefore = stops.getOrDefault(current, -1) + 1;
            edges.getOrDefault(current, Map.of()).forEach((target, duration) -> {
                if (departureCost + duration < costs.getOrDefault(target, Integer.MAX_VALUE)) {
                    costs.put(target, departureCost + duration);
                    stops.put(target, stopsBefore);
                }
            });
        }
        costs.remove(from);
        stops.remove(from);
        return Map.copyOf(costs);
    }

    /**
     * Range view for target selection from one permitted station; empty for unlimited rules.
     * Uses the same straight-line distance, range and station rules as every route command.
     */
    public static Optional<RangeView> rangeFrom(GameState state, int owner, int from) {
        var settings = state.navigationSettings();
        if (!limited(state) || settings.isEmpty() || !stationAllowed(state, owner, from)) { return Optional.empty(); }
        double range = settings.orElseThrow().range();
        Set<Integer> stations = stations(state, owner);
        Map<Integer, Integer> stops = new HashMap<>();
        var reachable = shortestRounds(from, stations, travelEdges(state), stops);
        Map<Integer, RangeView.Target> targets = new HashMap<>();
        for (StarSystem system : state.systems()) {
            if (system.id() == from) { continue; }
            RangeView.Target target = new RangeView.Target(RangeView.Reach.NONE, 0);
            if (withinRange(state, from, system.id())) { target = new RangeView.Target(RangeView.Reach.DIRECT, 0); }
            else if (reachable.containsKey(system.id())) {
                target = new RangeView.Target(RangeView.Reach.STATIONS, stops.getOrDefault(system.id(), 1));
            }
            targets.put(system.id(), target);
        }
        return Optional.of(new RangeView(from, range, targets));
    }

    /** Only automatic evacuation may start at a station without current treaty access. */
    public static Optional<RoutePreview> returnHome(GameState state, int owner, int from) {
        return state.systems().stream().filter(system -> Objects.equals(system.ownerId(), owner) && system.id() != from)
                .map(system -> withinRange(state, from, system.id()) ? Optional.of(preview(state, List.of(from, system.id()))) : new Search(state, owner, from, system.id()).find())
                .flatMap(Optional::stream).min(Comparator.comparingInt(RoutePreview::rounds).thenComparing(route -> route.systems().getLast()));
    }
    private static final class Search {
        private final GameState state;
        private final int owner;
        private final int from;
        private final int to;
        private final Map<Integer, Integer> costs = new HashMap<>();
        private final Map<Integer, Integer> previous = new HashMap<>();
        private final Set<Integer> visited = new HashSet<>();
        private Search(GameState state, int owner, int from, int to) {
            this.state = state; this.owner = owner; this.from = from; this.to = to;
            costs.put(from, 0);
        }
        private Optional<RoutePreview> find() {
            while (true) {
                Integer current = costs.keySet().stream().filter(id -> !visited.contains(id))
                        .min(Comparator.comparingInt((Integer id) -> costs.getOrDefault(id, Integer.MAX_VALUE))
                                .thenComparingInt(Integer::intValue)).orElse(null);
                if (current == null) { return Optional.empty(); }
                if (current == to) { return Optional.of(preview(state, reconstruct())); }
                visited.add(current); explore(current);
            }
        }
        private void explore(int current) {
            for (StarSystem target : state.systems()) {
                if (!usable(current, target.id())) { continue; }
                int cost = costs.getOrDefault(current, Integer.MAX_VALUE) + state.travelRounds(current, target.id())
                        + (target.id() == to ? 0 : 1);
                if (cost < costs.getOrDefault(target.id(), Integer.MAX_VALUE)) {
                    costs.put(target.id(), cost); previous.put(target.id(), current);
                }
            }
        }
        private List<Integer> reconstruct() {
            List<Integer> path = new ArrayList<>(); path.add(to);
            while (path.getLast() != from) { path.add(Objects.requireNonNull(previous.get(path.getLast()))); }
            Collections.reverse(path); return List.copyOf(path);
        }
        private boolean usable(int current, int target) {
            return !visited.contains(target) && (target == to || waypointAllowed(state, owner, target))
                    && withinRange(state, current, target);
        }
    }

    public static RoutePreview preview(GameState state, List<Integer> path) {
        int rounds = Math.max(0, path.size() - 2);
        List<Integer> legs = new ArrayList<>();
        for (int index = 1; index < path.size(); index++) {
            int duration = state.travelRounds(path.get(index - 1), path.get(index));
            legs.add(duration); rounds += duration;
        }
        double range = state.navigationSettings().map(NavigationSettings::range).orElse(0.0);
        return new RoutePreview(path, path.stream().map(id -> state.getSystem(id).name()).toList(), rounds, range, legs);
    }
    public static int remainingRounds(GameState state, List<Integer> stations, int legIndex) {
        return preview(state, stations.subList(legIndex, stations.size())).rounds();
    }
}
