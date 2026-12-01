package de.zettsystems.starfare.economy.application;

import de.zettsystems.starfare.economy.domain.Industry;
import de.zettsystems.starfare.economy.values.EconomyRules;
import de.zettsystems.starfare.economy.values.ExpansionPolicy;
import de.zettsystems.starfare.economy.values.IndustrialProduction;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.StarSystem;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class DefaultEconomyService implements EconomyService {
    @Override
    public boolean allocateExpansion(GameState state, int playerId, int systemId, int points) {
        if (!state.ruleset().isExtended() || points < 0) { return false; }
        StarSystem system = state.findSystem(systemId).orElse(null);
        Industry industry = state.industries().get(systemId);
        if (system == null || system.neutral() || !Objects.equals(system.ownerId(), playerId)
                || industry == null || points > industry.capacity()
                || (industry.capacity() == EconomyRules.MAX_CAPACITY && points != 0)) { return false; }
        state.planIndustrialExpansion(systemId, industry.allocateExpansion(points));
        // A human player's points become the system's own share, so that later rounds keep the plan.
        if (plansByShare(state, playerId)) {
            state.chooseExpansionPolicy(systemId, state.expansionPolicy(systemId).withShare(
                    ExpansionPolicy.shareFor(industry.capacity(), points)));
        }
        return true;
    }

    @Override
    public boolean planExpansion(GameState state, int playerId, int systemId, ExpansionPolicy policy) {
        if (!ownsIndustry(state, playerId, systemId)
                || !plansByShare(state, playerId)) { return false; }
        state.chooseExpansionPolicy(systemId, policy);
        state.applyExpansionPolicy(systemId);
        return true;
    }

    @Override
    public Optional<List<Integer>> planEmpireExpansion(GameState state, int playerId, int share) {
        if (!state.ruleset().isExtended() || !ExpansionPolicy.validShare(share)
                || !plansByShare(state, playerId)) {
            return Optional.empty();
        }
        state.chooseEmpireExpansionShare(playerId, share);
        List<Integer> changed = new ArrayList<>();
        for (StarSystem system : List.copyOf(state.systems())) {
            if (!ownsIndustry(state, playerId, system.id())) { continue; }
            int before = Objects.requireNonNull(state.industries().get(system.id())).expansionAllocation();
            state.applyExpansionPolicy(system.id());
            if (Objects.requireNonNull(state.industries().get(system.id())).expansionAllocation() != before) {
                changed.add(system.id());
            }
        }
        return Optional.of(List.copyOf(changed));
    }

    private static boolean plansByShare(GameState state, int playerId) {
        return state.players().stream().anyMatch(player -> player.id() == playerId && !player.ai());
    }

    private static boolean ownsIndustry(GameState state, int playerId, int systemId) {
        StarSystem system = state.findSystem(systemId).orElse(null);
        return state.ruleset().isExtended() && system != null && !system.neutral()
                && Objects.equals(system.ownerId(), playerId) && state.industries().containsKey(systemId);
    }

    @Override
    public List<IndustrialProduction> produce(GameState state, Map<Integer, Integer> routedShips) {
        if (!state.ruleset().isExtended()) {
            throw new IllegalArgumentException("Industrial production requires the extended rules");
        }
        List<IndustrialProduction> results = new ArrayList<>();
        for (StarSystem system : List.copyOf(state.systems())) {
            Integer ownerId = system.ownerId();
            if (ownerId == null || system.neutral()) { continue; }
            Industry current = state.industries().get(system.id());
            if (current == null) { throw new IllegalStateException("Missing industry for system " + system.id()); }
            int shipped = routedShips.getOrDefault(system.id(), 0);
            int produced = system.productionPerTurn();
            Industry expanded = current.expandForOneTurn();
            state.completeIndustrialProduction(system.id(), expanded, shipped);
            // The share grows with the new capacity; a reached target hands the points back to shipbuilding.
            state.applyExpansionPolicy(system.id());
            results.add(new IndustrialProduction(ownerId, system.id(), system.name(), produced,
                    expanded.capacity() - current.capacity()));
        }
        return List.copyOf(results);
    }
}
