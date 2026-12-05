package de.zettsystems.starfare.ai.application;

import de.zettsystems.starfare.ai.domain.AiRoutes;
import de.zettsystems.starfare.ai.domain.RaidPolicy;
import de.zettsystems.starfare.ai.values.RaidPace;
import de.zettsystems.starfare.diplomacy.application.DefaultDiplomacyService;
import de.zettsystems.starfare.diplomacy.application.DiplomacyService;
import de.zettsystems.starfare.economy.application.EconomyService;
import de.zettsystems.starfare.fleet.application.FleetService;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.application.PlayerViewBuilder;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.game.values.VisibleSystem;
import de.zettsystems.starfare.navigation.domain.Routes;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import org.springframework.stereotype.Service;

/** Uses the same filtered system information available to a human player. */
@Service
public class DefaultExtendedPlanning implements ExtendedPlanning {
    private final ProfilePlanning profiles;
    private final EconomyService economy;
    private final PlayerViewBuilder views;
    private final DiplomacyService diplomacy;
    private final BiFunction<GameState, Player, RaidPace> raidPaces;
    public DefaultExtendedPlanning(EconomyService economy, PlayerViewBuilder views) {
        this(economy, views, new DefaultDiplomacyService());
    }
    /** For the strategy bench: {@code raidPaces} decides which seats raid, so a reference seat can stay without. */
    public DefaultExtendedPlanning(EconomyService economy, PlayerViewBuilder views,
                                   BiFunction<GameState, Player, RaidPace> raidPaces) {
        this(economy, views, new DefaultDiplomacyService(), new DefaultProfilePlanning(views, economy), raidPaces);
    }
    public DefaultExtendedPlanning(EconomyService economy, PlayerViewBuilder views, DiplomacyService diplomacy) {
        this(economy, views, diplomacy, new DefaultProfilePlanning(views, economy));
    }
    @org.springframework.beans.factory.annotation.Autowired
    public DefaultExtendedPlanning(EconomyService economy, PlayerViewBuilder views, DiplomacyService diplomacy,
                                    ProfilePlanning profiles) {
        this(economy, views, diplomacy, profiles, AiRoutes::raidPace);
    }
    private DefaultExtendedPlanning(EconomyService economy, PlayerViewBuilder views, DiplomacyService diplomacy,
                                    ProfilePlanning profiles, BiFunction<GameState, Player, RaidPace> raidPaces) {
        this.raidPaces = raidPaces;
        this.profiles = profiles;
        this.diplomacy = diplomacy;
        this.economy = economy;
        this.views = views;
    }
    @Override
    public void plan(GameState state, FleetService fleets) {
        diplomacy.answerAiProposals(state);
        state.players().stream().filter(Player::ai).forEach(player -> {
            recallDockedFleets(state, fleets, player);
            planPlayer(state, fleets, player);
        });
    }

    /**
     * A fleet docked at an ally would otherwise wait there for good; computers bring it home (K11i), along the star
     * roads or, where none leads home, through Deep Space.
     */
    private static void recallDockedFleets(GameState state, FleetService fleets, Player player) {
        state.fleets().stream().filter(fleet -> fleet.ownerId() == player.id() && fleet.docked()).toList()
                .forEach(fleet -> fleets.homeFor(state, player.id(), fleet.globalId()).ifPresentOrElse(
                        home -> fleets.queueMove(state, player.id(), fleet.globalId(), home, false),
                        () -> deepSpaceHome(state, player.id(), fleet).ifPresent(
                                home -> fleets.queueMove(state, player.id(), fleet.globalId(), home, true))));
    }

    /** The own system a docked fleet reaches soonest through Deep Space. */
    static Optional<Integer> deepSpaceHome(GameState state, int player, Fleet fleet) {
        int dock = fleet.toSystemId();
        return state.systems().stream().filter(system -> Objects.equals(system.ownerId(), player) && system.id() != dock)
                .flatMap(system -> Routes.deepSpace(state, player, dock, system.id()).stream()
                        .map(way -> Map.entry(system.id(), way.rounds())))
                .min(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey);
    }
    private void planPlayer(GameState state, FleetService fleets, Player player) {
        if (player.aiStrategy() != de.zettsystems.starfare.ai.values.AiStrategy.BASELINE) {
            profiles.plan(state, fleets, player);
            return;
        }
        PlayerViewState view = views.forPlayer(state, player.id());
        var owned = view.systems().stream().filter(s -> Objects.equals(s.ownerId(), player.id()) && s.fullyVisible()).toList();
        for (VisibleSystem system : owned) {
            var industry = system.industry();
            if (industry == null) { continue; }
            boolean threatened = view.systems().stream().anyMatch(contact -> contact.ownerId() != null
                    && !Objects.equals(contact.ownerId(), player.id()) && !state.allied(player.id(), contact.ownerId())
                    && state.travelRounds(system.id(), contact.id()) <= 2);
            int allocation = threatened || industry.atMaximum() ? 0 : industry.capacity() / 3;
            economy.allocateExpansion(state, player.id(), system.id(), allocation);
        }
        var base = owned.stream().max(Comparator.comparingInt(DefaultExtendedPlanning::knownGarrison));
        int sent = base.map(system -> sendFrom(state, fleets, player, system, view)).orElse(0);
        RaidPace pace = raidPaces.apply(state, player);
        if (pace == RaidPace.NONE) { return; }
        Map<Integer, Integer> committed = base.map(system -> Map.of(system.id(), sent)).orElse(Map.of());
        RaidPolicy.plan(AiRoutes.observe(state, player.id(), view), pace, committed)
                .forEach(order -> DefaultProfilePlanning.queue(fleets, state, order));
    }
    private static int knownGarrison(VisibleSystem system) {
        Integer garrison = system.garrison();
        return garrison == null ? 0 : garrison;
    }

    /**
     * Half the spare ships of the strongest system to the nearest foreign system a star road leads to; with none,
     * to the nearest one through Deep Space. Returns the ships sent.
     */
    private static int sendFrom(GameState state, FleetService fleets, Player player,
                                VisibleSystem base, PlayerViewState view) {
        var system = state.getSystem(base.id());
        int available = Math.max(0, system.garrison() - Math.max(1, system.productionPerTurn()));
        if (available == 0) { return 0; }
        List<VisibleSystem> foreign = view.systems().stream()
                .filter(s -> !Objects.equals(s.ownerId(), player.id()) && !state.allied(player.id(), s.ownerId())).toList();
        var road = nearest(state, base, foreign, target -> Routes.plan(state, player.id(), base.id(), target.id()).isPresent());
        var target = road.or(() -> nearest(state, base, foreign,
                candidate -> Routes.deepSpace(state, player.id(), base.id(), candidate.id()).isPresent()));
        if (target.isEmpty()) { return 0; }
        int ships = Math.max(1, available / 2);
        var order = new FleetOrder.Send(player.id(), base.id(), target.orElseThrow().id(), ships, null,
                road.isEmpty() ? Boolean.TRUE : null);
        return DefaultProfilePlanning.queue(fleets, state, order) ? ships : 0;
    }

    private static Optional<VisibleSystem> nearest(GameState state, VisibleSystem base, List<VisibleSystem> targets,
                                                   java.util.function.Predicate<VisibleSystem> reachable) {
        return targets.stream().filter(reachable).min(Comparator.comparingDouble(s -> state.distance(base.id(), s.id())));
    }
}
