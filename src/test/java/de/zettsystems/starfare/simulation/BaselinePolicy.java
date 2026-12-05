package de.zettsystems.starfare.simulation;

import de.zettsystems.starfare.ai.application.DefaultAiService;
import de.zettsystems.starfare.ai.values.AiStrategy;
import de.zettsystems.starfare.ai.application.DefaultExtendedPlanning;
import de.zettsystems.starfare.economy.application.DefaultEconomyService;
import de.zettsystems.starfare.fleet.application.DefaultFleetService;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.application.PlayerViewBuilder;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;
import java.util.HashMap;
import java.util.List;

/** Runs the existing AI unchanged on an isolated copy; only this seat can plan. */
final class BaselinePolicy {
    private BaselinePolicy() { }

    static StrategyOrders plan(GameState original, int player, PlayerViewBuilder views) {
        // Raids follow the seat as the game stored it: a computer raids at its strength's pace, the reference never.
        var pace = SimulationEngine.raidPace(original, player);
        var state = GameState.copyOf(original);
        state.pendingOrders().clear();
        // The seat plays the baseline even if the game stored another profile for it.
        state.players().replaceAll(p -> p.id() == player
                ? new Player(p.id(), p.name(), true, p.colorHex(), p.empireName(), AiStrategy.BASELINE) : p.asHuman());
        var fleets = new DefaultFleetService();
        if (state.ruleset().isExtended()) {
            new DefaultExtendedPlanning(new DefaultEconomyService(), views, (_, _) -> pace).plan(state, fleets);
        } else {
            new DefaultAiService().planAiTurns(state, fleets);
        }
        var expansion = new HashMap<Integer, Integer>();
        state.systems().stream().filter(s -> java.util.Objects.equals(s.ownerId(), player)).forEach(s -> {
            var industry = state.industries().get(s.id());
            if (industry != null) { expansion.put(s.id(), industry.expansionAllocation()); }
        });
        var sends = state.pendingOrders().getOrDefault(player, List.of()).stream()
                .filter(FleetOrder.Send.class::isInstance).map(FleetOrder.Send.class::cast).toList();
        return new StrategyOrders(sends, expansion);
    }
}
