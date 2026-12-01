package de.zettsystems.starfare.economy.values;

import org.jspecify.annotations.Nullable;

/**
 * How a human player expands one system: a share of its capacity in percent, or the empire's share when
 * {@code share} is null, optionally only up to a target capacity. The round converts it into whole points
 * ({@link #points}); the share grows with the capacity, and once the target is reached everything goes back
 * to shipbuilding. Computer players plan points directly and have no policy.
 */
public record ExpansionPolicy(@Nullable Integer share, @Nullable Integer target) {
    public static final int MAX_SHARE = 100;
    /** The default: follow the empire's share, without a target. */
    public static final ExpansionPolicy EMPIRE = new ExpansionPolicy(null, null);

    public ExpansionPolicy {
        if ((share != null && (share < 0 || share > MAX_SHARE))
                || (target != null && (target < 2 || target > EconomyRules.MAX_CAPACITY))) {
            throw new IllegalArgumentException("Invalid expansion share or target");
        }
    }

    public static ExpansionPolicy share(int percent) { return new ExpansionPolicy(percent, null); }

    public static boolean validShare(int percent) { return percent >= 0 && percent <= MAX_SHARE; }

    public boolean followsEmpire() { return share == null; }

    public ExpansionPolicy withShare(int percent) { return new ExpansionPolicy(percent, target); }

    public ExpansionPolicy withTarget(@Nullable Integer capacity) { return new ExpansionPolicy(share, capacity); }

    /** The share in effect: the own one, else the empire's. */
    public int effectiveShare(int empireShare) { return share == null ? empireShare : share; }

    /** Whole expansion points for this capacity; none at the maximum or once the target is reached. */
    public int points(int capacity, int empireShare) {
        if (capacity >= EconomyRules.MAX_CAPACITY || (target != null && capacity >= target)) { return 0; }
        return pointsFor(capacity, effectiveShare(empireShare));
    }

    /** A share in percent as whole points of the capacity, rounded half up. */
    public static int pointsFor(int capacity, int percent) {
        return Math.clamp((capacity * percent + MAX_SHARE / 2) / MAX_SHARE, 0, capacity);
    }

    /** The share that reproduces these points exactly (used for saves made in points). */
    public static int shareFor(int capacity, int points) {
        return Math.clamp(Math.round(points * (float) MAX_SHARE / capacity), 0, MAX_SHARE);
    }
}
