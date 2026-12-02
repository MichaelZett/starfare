package de.zettsystems.starfare.game.values;

import org.jspecify.annotations.Nullable;

/**
 * Personal totals shown when a game ends; the economy is present only for Extended, the alliance only after an
 * alliance victory.
 */
public record GameOutcomeStatistics(int rounds, int systems, int shipsBuilt, int shipsDestroyed, int shipsLost,
                                    @Nullable EconomyTotals economy, @Nullable AllianceOutcome alliance) {
    public GameOutcomeStatistics(int rounds, int systems, int shipsBuilt, int shipsDestroyed, int shipsLost) {
        this(rounds, systems, shipsBuilt, shipsDestroyed, shipsLost, null, null);
    }
    public GameOutcomeStatistics(int rounds, int systems, int shipsBuilt, int shipsDestroyed, int shipsLost,
                                 @Nullable EconomyTotals economy) {
        this(rounds, systems, shipsBuilt, shipsDestroyed, shipsLost, economy, null);
    }
}
