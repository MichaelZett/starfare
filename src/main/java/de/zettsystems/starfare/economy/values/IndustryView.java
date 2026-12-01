package de.zettsystems.starfare.economy.values;

/**
 * Only exposed for fully visible systems of the extended rules, never for sensor estimates.
 * {@code nextDelivery} is what the system's relocations can send next round, {@code plannedDelivery} what they ask for.
 * {@code policy} and {@code empireShare} are the owner's expansion plan; the allocation already follows them.
 */
public record IndustryView(int capacity, int expansionAllocation, int expansionProgress,
                           int expansionCost, int nextDelivery, int plannedDelivery,
                           ExpansionPolicy policy, int empireShare) {
    public IndustryView(int capacity, int expansionAllocation, int expansionProgress,
                        int expansionCost, int nextDelivery, int plannedDelivery) {
        this(capacity, expansionAllocation, expansionProgress, expansionCost, nextDelivery, plannedDelivery,
                ExpansionPolicy.EMPIRE, 0);
    }

    /** The share in effect for this system. */
    public int effectiveShare() { return policy.effectiveShare(empireShare); }
    public boolean deliveryBottleneck() { return nextDelivery < plannedDelivery; }
    public int shipbuilding() { return capacity - expansionAllocation; }
    public boolean atMaximum() { return capacity == EconomyRules.MAX_CAPACITY; }
    /** Expansion progress after the next round, capped at the price of the current level. */
    public int nextProgress() { return Math.min(expansionCost, expansionProgress + expansionAllocation); }
    /** Rounds until the current level completes with this allocation; 0 without allocation or at the maximum. */
    public int turnsToExpansion() {
        return expansionAllocation == 0 || atMaximum() ? 0
                : Math.ceilDiv(expansionCost - expansionProgress, expansionAllocation);
    }
}
