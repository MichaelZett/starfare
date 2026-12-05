package de.zettsystems.starfare.ai.application;

import de.zettsystems.starfare.ai.domain.AiPolicy;
import de.zettsystems.starfare.ai.domain.AiRoutes;
import de.zettsystems.starfare.economy.application.EconomyService;
import de.zettsystems.starfare.fleet.application.FleetService;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.fleet.values.SendRequest;
import de.zettsystems.starfare.fleet.values.SendResult;
import de.zettsystems.starfare.game.application.PlayerViewBuilder;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;
import org.springframework.stereotype.Service;

/** Captures visible facts before applying a selected profile under the caller's game lock. */
@Service
public class DefaultProfilePlanning implements ProfilePlanning {
    private final PlayerViewBuilder views;
    private final EconomyService economy;

    public DefaultProfilePlanning(PlayerViewBuilder views, EconomyService economy) {
        this.views = views;
        this.economy = economy;
    }

    @Override
    public void plan(GameState state, FleetService fleets, Player player) {
        var observation = AiRoutes.observe(state, player.id(), views.forPlayer(state, player.id()));
        var orders = AiPolicy.plan(player.aiStrategy(), observation, AiRoutes.raidPace(state, player));
        orders.expansion().forEach((system, points) -> economy.allocateExpansion(state, player.id(), system, points));
        orders.sends().forEach(order -> queue(fleets, state, order));
    }

    /** Queues a computer's order along its way: the star roads, or Deep Space when the order says so. */
    public static boolean queue(FleetService fleets, GameState state, FleetOrder.Send order) {
        if (!Boolean.TRUE.equals(order.deepSpace())) {
            return fleets.queueSend(state, order.ownerId(), order.fromSystemId(), order.toSystemId(), order.ships(),
                    order.beneficiaryId());
        }
        var request = new SendRequest(state.turn(), order.fromSystemId(), order.toSystemId(), order.ships(),
                order.beneficiaryId(), true, true);
        return fleets.queueSend(state, order.ownerId(), request) == SendResult.ACCEPTED;
    }
}
