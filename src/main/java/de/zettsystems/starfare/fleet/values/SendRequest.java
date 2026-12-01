package de.zettsystems.starfare.fleet.values;

import org.jspecify.annotations.Nullable;

/**
 * A fleet a person sends once from the dialog. {@code releaseRelocations} lets the fleet take ships that the
 * system's own relocations need next round; those relocations then deliver less this round.
 */
public record SendRequest(int expectedTurn, int fromId, int toId, int ships, @Nullable Integer beneficiary,
                          boolean releaseRelocations) {
}
