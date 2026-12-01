package de.zettsystems.starfare.economy.values;

import org.jspecify.annotations.Nullable;

/** Client command bound to the round and the split visible when its editor was opened. */
public record ProductionAllocation(int systemId, int turn, ExpansionPolicy policy, @Nullable AllocationSplit expected) {
    public ProductionAllocation(int systemId, int turn, ExpansionPolicy policy) { this(systemId, turn, policy, null); }
}
