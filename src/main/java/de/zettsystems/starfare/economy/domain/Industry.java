package de.zettsystems.starfare.economy.domain;

import de.zettsystems.starfare.economy.values.EconomyRules;

/**
 * Immutable per-system industry of the extended rules: the capacity is split between shipbuilding and
 * expansion. Conquest keeps capacity and progress and only clears the allocation.
 */
public record Industry(int capacity, int expansionAllocation, int expansionProgress) {
    public Industry {
        if (capacity < 1 || capacity > EconomyRules.MAX_CAPACITY || expansionAllocation < 0
                || expansionAllocation > capacity || expansionProgress < 0
                || expansionProgress >= EconomyRules.expansionCost(capacity)
                || (capacity == EconomyRules.MAX_CAPACITY && expansionAllocation != 0)) {
            throw new IllegalArgumentException("Invalid industrial capacity, allocation or progress");
        }
    }
    public static Industry establish(int capacity) { return new Industry(capacity, 0, 0); }
    public int shipbuilding() { return capacity - expansionAllocation; }
    public int expansionCost() { return EconomyRules.expansionCost(capacity); }
    public Industry allocateExpansion(int points) { return new Industry(capacity, points, expansionProgress); }
    public Industry captured() { return new Industry(capacity, 0, expansionProgress); }

    /** Whether a capacity point can still be gained. */
    public boolean belowMaximum() { return capacity < EconomyRules.MAX_CAPACITY; }

    /** Whether a level is being built: points are allocated and the maximum is not reached. */
    public boolean expanding() { return belowMaximum() && expansionAllocation > 0; }

    /**
     * One capacity point more at once (prosperity and technology boost, User 04.12.2026). The allocation stays, the
     * progress too as far as the next level allows; at the maximum nothing is left to build.
     */
    public Industry plusOneCapacity() {
        if (!belowMaximum()) { return this; }
        int next = capacity + 1;
        boolean full = next == EconomyRules.MAX_CAPACITY;
        return new Industry(next, full ? 0 : expansionAllocation,
                full ? 0 : Math.min(expansionProgress, EconomyRules.expansionCost(next) - 1));
    }

    /** The current level is finished at once; the next one starts from nothing (technology boost). */
    public Industry levelFinished() {
        if (!belowMaximum()) { return this; }
        Industry next = new Industry(capacity, expansionAllocation, 0).plusOneCapacity();
        return new Industry(next.capacity(), next.expansionAllocation(), 0);
    }

    /** The progress of the current level is lost (industrial accident). */
    public Industry progressLost() {
        return new Industry(capacity, expansionAllocation, 0);
    }

    /** Several levels may complete in one round; the remaining progress is kept. */
    public Industry expandForOneTurn() {
        if (capacity == EconomyRules.MAX_CAPACITY || expansionAllocation == 0) { return this; }
        int progress = expansionProgress + expansionAllocation;
        int nextCapacity = capacity;
        while (nextCapacity < EconomyRules.MAX_CAPACITY && progress >= EconomyRules.expansionCost(nextCapacity)) {
            progress -= EconomyRules.expansionCost(nextCapacity);
            nextCapacity++;
        }
        return new Industry(nextCapacity, nextCapacity == EconomyRules.MAX_CAPACITY ? 0 : expansionAllocation, progress);
    }
}
