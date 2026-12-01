package de.zettsystems.starfare.fleet.values;

import org.jspecify.annotations.Nullable;

/**
 * A fleet a person sends once from the dialog. {@code releaseRelocations} lets the fleet take ships that the
 * system's own relocations need next round; those relocations then deliver less this round. {@code deepSpace}
 * flies directly without range or stations, slower (extended rules).
 */
public record SendRequest(int expectedTurn, int fromId, int toId, int ships, @Nullable Integer beneficiary,
                          boolean releaseRelocations, boolean deepSpace) {
    public SendRequest(int expectedTurn, int fromId, int toId, int ships, @Nullable Integer beneficiary,
                       boolean releaseRelocations) {
        this(expectedTurn, fromId, toId, ships, beneficiary, releaseRelocations, false);
    }
}
