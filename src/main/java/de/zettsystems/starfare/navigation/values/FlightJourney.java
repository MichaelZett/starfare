package de.zettsystems.starfare.navigation.values;

import java.util.List;

/**
 * The complete itinerary and the actual phase of an independently owned fleet. A Deep Space journey has a
 * single leg that ignores the flight range ({@link FlightRules}).
 */
public record FlightJourney(List<Integer> stations, int legIndex, Phase phase, int readyTurn, int finalArrivalTurn,
                            @org.jspecify.annotations.Nullable Boolean returningHome,
                            @org.jspecify.annotations.Nullable Boolean deepSpace) {
    public FlightJourney(List<Integer> stations, int legIndex, Phase phase, int readyTurn, int finalArrivalTurn) {
        this(stations, legIndex, phase, readyTurn, finalArrivalTurn, null, null);
    }
    public FlightJourney(List<Integer> stations, int legIndex, Phase phase, int readyTurn, int finalArrivalTurn,
                         @org.jspecify.annotations.Nullable Boolean returningHome) {
        this(stations, legIndex, phase, readyTurn, finalArrivalTurn, returningHome, null);
    }
    /** A direct flight through Deep Space, arriving at {@code arrival}. */
    public static FlightJourney deepSpace(int from, int to, int arrival) {
        return new FlightJourney(List.of(from, to), 1, Phase.FLYING, 0, arrival, null, true);
    }
    public boolean viaDeepSpace() { return Boolean.TRUE.equals(deepSpace); }
    public boolean evacuating() { return Boolean.TRUE.equals(returningHome); }
    public boolean stationed() { return !flying() && !hasNextLeg(); }
    public enum Phase { FLYING, STATION, BLOCKED, PARTNER }
    public FlightJourney {
        stations = List.copyOf(stations);
        if (stations.size() < 2 || stations.stream().distinct().count() != stations.size() || legIndex < 1 || legIndex >= stations.size() || readyTurn < 0 || finalArrivalTurn < 1 || (legIndex == stations.size() - 1 && phase == Phase.STATION)
                || (phase == Phase.PARTNER && legIndex != stations.size() - 1)
                || (Boolean.TRUE.equals(deepSpace) && stations.size() != 2)) {
            throw new IllegalArgumentException("Invalid flight itinerary");
        }
        java.util.Objects.requireNonNull(phase);
        if ((phase == Phase.FLYING && readyTurn != 0) || (phase != Phase.FLYING && readyTurn < 1)) {
            throw new IllegalArgumentException("Invalid station readiness");
        }
    }
    public int destination() { return stations.getLast(); }
    public boolean hasNextLeg() { return legIndex < stations.size() - 1; }
    public boolean flying() { return phase == Phase.FLYING; }
    public boolean blocked() { return phase == Phase.BLOCKED; }
    public FlightJourney land(int turn) { return new FlightJourney(stations, legIndex, hasNextLeg() ? Phase.STATION : Phase.PARTNER, turn + 1, finalArrivalTurn, returningHome, deepSpace); }
    public FlightJourney block() { return new FlightJourney(stations, legIndex, Phase.BLOCKED, readyTurn, finalArrivalTurn, returningHome, deepSpace); }
    public FlightJourney resume(int ready, int arrival) { return new FlightJourney(stations, legIndex, Phase.STATION, ready, arrival, returningHome, deepSpace); }
    public FlightJourney depart(int arrival) { return new FlightJourney(stations, legIndex + 1, Phase.FLYING, 0, arrival, returningHome, deepSpace); }
    /** The flight takes {@code rounds} fewer to its destination (a space-time quake shortened the current leg). */
    public FlightJourney quickened(int rounds) { return new FlightJourney(stations, legIndex, phase, readyTurn, finalArrivalTurn - rounds, returningHome, deepSpace); }
    public FlightJourney delayed() { return new FlightJourney(stations, legIndex, phase, readyTurn == 0 ? 0 : readyTurn + 1, finalArrivalTurn + 1, returningHome, deepSpace); }
}
