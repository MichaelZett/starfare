package de.zettsystems.starfare.economy.application;

import de.zettsystems.starfare.economy.values.IndustrialProduction;
import de.zettsystems.starfare.game.domain.GameState;
import java.util.List;
import java.util.Map;

public interface EconomyService {
    boolean allocateExpansion(GameState state, int playerId, int systemId, int points);

    /** A human player's plan for one own system; the split follows it at once. */
    boolean planExpansion(GameState state, int playerId, int systemId, de.zettsystems.starfare.economy.values.ExpansionPolicy policy);

    /**
     * A human player's share for every system that follows the empire, also for systems conquered later.
     * Returns the own systems whose split changed, or empty for a refused share.
     */
    java.util.Optional<List<Integer>> planEmpireExpansion(GameState state, int playerId, int share);
    List<IndustrialProduction> produce(GameState state, Map<Integer, Integer> routedShips);
}
