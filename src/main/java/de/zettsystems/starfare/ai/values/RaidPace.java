package de.zettsystems.starfare.ai.values;

/**
 * How often computers of the extended rules raid the hinterland of another empire (User 05.12.2026: easy never,
 * normal rarely, hard regularly). A raid starts at most every {@code interval} rounds, never while {@code maxRaids}
 * raids are under way, and takes at most {@code share} of the free ships of its source.
 */
public enum RaidPace {
    NONE(0, 0, 0),
    RARE(6, 1, 0.3),
    REGULAR(3, 2, 0.4);

    private final int interval;
    private final int maxRaids;
    private final double share;

    RaidPace(int interval, int maxRaids, double share) {
        this.interval = interval;
        this.maxRaids = maxRaids;
        this.share = share;
    }

    public int interval() { return interval; }

    public int maxRaids() { return maxRaids; }

    public double share() { return share; }

    /** Whether this computer may start a raid in this round; the player's id spreads the rounds of several computers. */
    public boolean startsIn(int turn, int player) {
        return this != NONE && turn % interval == player % interval;
    }
}
