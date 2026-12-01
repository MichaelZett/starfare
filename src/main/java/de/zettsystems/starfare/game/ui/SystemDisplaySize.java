package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.game.values.VisibleSystem;

/** Calculates the visible diameter of a system without revealing exact production. */
final class SystemDisplaySize {

    static final int UNKNOWN_SIZE = 86;
    private static final int MIN_EXACT_SIZE = 70;
    private static final int MAX_EXACT_SIZE = 118;

    private SystemDisplaySize() {
    }

    /** Own systems grow with their capacity, so shifting capacity into expansion does not shrink them. */
    static int pixelsFor(VisibleSystem system) {
        var industry = system.industry();
        Integer production = system.fullyVisible() && industry != null ? Integer.valueOf(industry.capacity())
                : system.productionPerTurn();
        if (system.fullyVisible() && production != null) {
            return Math.clamp(MIN_EXACT_SIZE + production * 3L, MIN_EXACT_SIZE, MAX_EXACT_SIZE);
        }
        if (system.approximate() && production != null) {
            return Math.clamp(MIN_EXACT_SIZE + production * 3L, MIN_EXACT_SIZE, MAX_EXACT_SIZE);
        }
        return UNKNOWN_SIZE;
    }
}
