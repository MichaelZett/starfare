package de.zettsystems.starfare.navigation.values;

/**
 * Tunable flight values of the extended rules, kept in one place because they are starting values to be tried
 * out (user decisions 2026-12-01, factor 1.0 on 2026-12-02, 1.15 on 2026-12-04 for new games): the range per leg is the longest edge of the galaxy's minimum spanning tree
 * times {@link #RANGE_FACTOR}; a Deep Space flight ignores range and stations but takes
 * {@link #DEEP_SPACE_SLOWDOWN} times the straight-line travel time. Deep Space costs nothing else for now.
 */
public final class FlightRules {
    public static final double RANGE_FACTOR = 1.15;
    public static final int DEEP_SPACE_SLOWDOWN = 2;

    private FlightRules() { }

    public static int deepSpaceRounds(int directRounds) { return directRounds * DEEP_SPACE_SLOWDOWN; }
}
