package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.combat.domain.CombatResolver;
import de.zettsystems.starfare.economy.domain.Industry;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.CosmicEvent;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.PirateFleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.SectorOptions;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.domain.RoadNetwork;
import de.zettsystems.starfare.report.application.ReportService;
import de.zettsystems.starfare.report.values.CosmicNews;
import de.zettsystems.starfare.report.values.TurnEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Random events after Galactic Empire (1983), in Classic and from Extended 2.1.0 on (User 04.12.2026). Runs after the
 * arrivals of a round: due suns explode first (refugees, pirates, panic jumps), landing pirates fight, then every
 * switched-on event gets its roll. Fleets already resolved this round are gone; in Classic every fleet left is in
 * hyperspace, in Extended some wait at a station and the flight events pass them by. Losses go to the empires they
 * hit, gains (reinforcements, prosperity, defection) only to the empire that receives them.
 */
@org.springframework.stereotype.Component
final class CosmicEvents {
    private final ReportService reports;
    private final Supplier<Random> random;
    /** Learns every ship an event destroys; only the ship accounting of the tests listens. */
    private final IntConsumer losses;
    /** Learns every ship an event creates (reinforcements); only the ship accounting of the tests listens. */
    private final IntConsumer gains;
    /** Production a world can reach through prosperity: the highest maximum the dialog offers. */
    static final int PROSPERITY_LIMIT = 20;
    /** Rounds from the nearest own system within which a neutral system may defect. */
    static final int DEFECTION_REACH = 4;
    /** Rounds a station outage lasts at least; one more at random. */
    static final int STATION_OUTAGE_ROUNDS = 2;
    /** Rounds from the warning to the explosion of a sun in Extended (User 04.12.2026). */
    static final int EXTENDED_SUPERNOVA_WARNING = 3;

    @org.springframework.beans.factory.annotation.Autowired
    CosmicEvents(ReportService reports) {
        this(reports, java.util.concurrent.ThreadLocalRandom::current);
    }

    CosmicEvents(ReportService reports, Supplier<Random> random) {
        this(reports, random, _ -> { }, _ -> { });
    }

    CosmicEvents(ReportService reports, Supplier<Random> random, IntConsumer losses, IntConsumer gains) {
        this.reports = reports;
        this.random = random;
        this.losses = losses;
        this.gains = gains;
    }

    void resolve(GameState state) {
        SectorOptions options = state.sectorOptions();
        if (!state.ruleset().hasCosmicEvents()
                || (options.isDefault() && state.cosmic().unstableSystems().isEmpty() && state.cosmic().pirates().isEmpty())) {
            return;
        }
        state.updateCosmic(cosmic -> cosmic.restoreStations(state.turn() + 1));
        Random rng = random.get();
        explodeDueSuns(state, options, rng);
        for (int destroyed : state.cosmic().destroyedSystems().stream().sorted().toList()) {
            panicJumps(state, rng, destroyed);
        }
        landPirates(state, rng);
        rollNewEvents(state, options, rng);
    }

    /** One roll per event in a fixed order, so the same random sequence gives the same round. */
    private void rollNewEvents(GameState state, SectorOptions options, Random rng) {
        if (strikes(rng, state, CosmicEvent.COSMIC_STORM)) { storm(state); }
        if (strikes(rng, state, CosmicEvent.SPACETIME_QUAKE)) { spacetimeQuake(state); }
        if (strikes(rng, state, CosmicEvent.DISAPPEARANCE)) { disappearance(state, rng); }
        if (strikes(rng, state, CosmicEvent.SPACEPORT_QUAKE)) { spaceportQuake(state, rng); }
        if (strikes(rng, state, CosmicEvent.SUPERNOVA) && options.allowsSupernova(supernovae(state))) {
            destabilizeSun(state, rng);
        }
        if (strikes(rng, state, CosmicEvent.REINFORCEMENTS)) { reinforcements(state, rng); }
        if (strikes(rng, state, CosmicEvent.PROSPERITY)) { prosperity(state, rng); }
        if (strikes(rng, state, CosmicEvent.DEFECTION)) { defection(state, rng); }
        if (strikes(rng, state, CosmicEvent.INDUSTRIAL_ACCIDENT)) { industrialAccident(state, rng); }
        if (strikes(rng, state, CosmicEvent.STATION_OUTAGE)) { stationOutage(state, rng); }
        if (strikes(rng, state, CosmicEvent.WORMHOLE)) { wormhole(state, rng); }
        if (strikes(rng, state, CosmicEvent.TECHNOLOGY_BOOST)) { technologyBoost(state, rng); }
    }

    /** Suns that turned unstable in this game so far, exploded or still due. */
    private static int supernovae(GameState state) {
        return state.cosmic().destroyedSystems().size() + state.cosmic().unstableSystems().size();
    }

    /** Rolls only for events that exist under the rules, so a Classic game draws exactly as before. */
    private static boolean strikes(Random rng, GameState state, CosmicEvent event) {
        double chance = state.sectorOptions().chance(event, state.ruleset());
        return chance > 0 && rng.nextDouble() < chance;
    }

    private void storm(GameState state) {
        if (state.fleets().stream().noneMatch(Fleet::inFlight) && state.cosmic().pirates().isEmpty()) { return; }
        state.fleets().replaceAll(fleet -> fleet.inFlight() ? fleet.delayedByOneTurn() : fleet);
        state.updateCosmic(cosmic -> cosmic.movePirates(p -> p.rescheduled(p.arrivalTurn() + 1)));
        tellFleetOwners(state, TurnEvent.Cosmic.news(CosmicNews.STORM));
    }

    private void spacetimeQuake(GameState state) {
        if (state.fleets().stream().noneMatch(Fleet::inFlight) && state.cosmic().pirates().isEmpty()) { return; }
        int next = state.turn() + 1;
        state.fleets().replaceAll(fleet -> fleet.acceleratedTo(halved(next, fleet.arrivalTurn())));
        state.updateCosmic(cosmic -> cosmic.movePirates(p -> p.rescheduled(halved(next, p.arrivalTurn()))));
        tellFleetOwners(state, TurnEvent.Cosmic.news(CosmicNews.SPACETIME_QUAKE));
    }

    /** Halves the rounds still to fly after the coming one; one remaining round stays one round. */
    static int halved(int nextTurn, int arrivalTurn) {
        int remaining = Math.max(0, arrivalTurn - nextTurn);
        return nextTurn + (remaining + 1) / 2;
    }

    private void disappearance(GameState state, Random rng) {
        List<Fleet> flying = state.fleets().stream().filter(Fleet::inFlight).toList();
        if (flying.isEmpty()) { return; }
        Fleet fleet = flying.get(rng.nextInt(flying.size()));
        int lost = 1 + rng.nextInt(Math.max(1, fleet.ships() / 2));
        int remaining = Math.max(0, fleet.ships() - lost);
        state.fleets().remove(fleet);
        if (remaining > 0) {
            state.fleets().add(fleet.surviveBattle(remaining));
        }
        losses.accept(fleet.ships() - remaining);
        reports.appendEvent(state, fleet.ownerId(), new TurnEvent.Cosmic(CosmicNews.DISAPPEARANCE, fleet.toSystemId(),
                name(state, fleet.toSystemId()), fleet.localNo(), fleet.ships() - remaining, remaining, 0, ""));
    }

    private void spaceportQuake(GameState state, Random rng) {
        List<StarSystem> candidates = state.systems().stream()
                .filter(system -> !state.destroyed(system.id()) && system.garrison() > 0).toList();
        if (candidates.isEmpty()) { return; }
        StarSystem system = candidates.get(rng.nextInt(candidates.size()));
        int lost = 1 + rng.nextInt(system.garrison());
        state.updateSystem(system.id(), current -> current.loseShips(lost));
        losses.accept(lost);
        Integer owner = system.ownerId();
        if (owner != null) {
            CosmicNews news = lost * 2 < system.garrison() ? CosmicNews.SPACEPORT_QUAKE_LIGHT : CosmicNews.SPACEPORT_QUAKE_HEAVY;
            reports.appendEvent(state, owner, new TurnEvent.Cosmic(news, system.id(), system.name(), 0, lost,
                    system.garrison() - lost, 0, ""));
        }
    }

    /** Two or three rounds of production as new ships, at least three, for a world of a random empire. */
    private void reinforcements(GameState state, Random rng) {
        randomWorldOfRandomEmpire(state, rng, _ -> true).ifPresent(system -> {
            int ships = Math.max(3, system.productionPerTurn() * (2 + rng.nextInt(2)));
            CosmicNews reason = reason(rng, CosmicNews.REINFORCEMENT_REASONS);
            state.updateSystem(system.id(), current -> current.reinforce(ships));
            gains.accept(ships);
            reports.appendEvent(state, requireOwner(system), new TurnEvent.Cosmic(reason, system.id(), system.name(), 0,
                    ships, system.garrison() + ships, 0, ""));
        });
    }

    /**
     * One ship more per round for good, for a world of a random empire below the limit. In Extended the world gains a
     * capacity point instead, which its owner may build ships with or expand on (User 04.12.2026).
     */
    private void prosperity(GameState state, Random rng) {
        if (state.ruleset().isExtended()) {
            Map<Integer, Industry> industries = state.industries();
            randomWorldOfRandomEmpire(state, rng, system -> industry(industries, system).belowMaximum()).ifPresent(system -> {
                state.changeIndustryByEvent(system.id(), Industry::plusOneCapacity);
                reports.appendEvent(state, requireOwner(system), new TurnEvent.Cosmic(CosmicNews.CAPACITY_GAIN, system.id(),
                        system.name(), 0, 1, industry(industries, system).capacity() + 1, 0, ""));
            });
            return;
        }
        randomWorldOfRandomEmpire(state, rng, system -> system.productionPerTurn() < PROSPERITY_LIMIT).ifPresent(system -> {
            CosmicNews reason = reason(rng, CosmicNews.PROSPERITY_REASONS);
            state.updateSystem(system.id(), current -> current.prosper(1));
            reports.appendEvent(state, requireOwner(system), new TurnEvent.Cosmic(reason, system.id(), system.name(), 0,
                    1, system.productionPerTurn() + 1, 0, ""));
        });
    }

    /**
     * A neutral world joins an empire with its garrison. The empire is drawn with a weight of one over its number of
     * worlds, so weak empires win more often; the world is its nearest neutral one within {@link #DEFECTION_REACH}
     * rounds that no sun threatens, ties by system ID. Without such a world nothing happens.
     */
    private void defection(GameState state, Random rng) {
        Map<Integer, List<StarSystem>> empires = empires(state, _ -> true);
        // In Extended an empire with an ally has help enough; worlds defect only to empires that stand alone.
        if (state.ruleset().isExtended()) { empires.keySet().removeIf(empire -> hasAlly(state, empire)); }
        if (empires.isEmpty()) { return; }
        int owner = weakerMoreOften(empires, rng.nextDouble());
        List<StarSystem> worlds = Objects.requireNonNull(empires.get(owner));
        StarSystem joining = null;
        int nearest = DEFECTION_REACH + 1;
        for (StarSystem system : state.systems().stream().sorted(Comparator.comparingInt(StarSystem::id)).toList()) {
            if (system.ownerId() != null || state.destroyed(system.id()) || state.cosmic().unstable(system.id())) {
                continue;
            }
            int rounds = worlds.stream().mapToInt(world -> state.travelRounds(world.id(), system.id())).min()
                    .orElse(Integer.MAX_VALUE);
            if (rounds < nearest) {
                nearest = rounds;
                joining = system;
            }
        }
        if (joining == null) { return; }
        StarSystem system = joining;
        CosmicNews reason = reason(rng, CosmicNews.DEFECTION_REASONS);
        state.updateSystem(system.id(), current -> current.captureBy(owner, current.garrison()));
        reports.appendEvent(state, owner, new TurnEvent.Cosmic(reason, system.id(), system.name(), 0,
                system.garrison(), system.productionPerTurn(), 0, ""));
    }

    private static boolean hasAlly(GameState state, int empire) {
        return state.diplomacy().groupFor(empire).map(group -> group.members().size() > 1).orElse(false);
    }

    /** Extended: a world of a random empire loses the progress of its current expansion level. */
    private void industrialAccident(GameState state, Random rng) {
        Map<Integer, Industry> industries = state.industries();
        randomWorldOfRandomEmpire(state, rng, system -> industry(industries, system).expansionProgress() > 0).ifPresent(system -> {
            int lost = industry(industries, system).expansionProgress();
            state.changeIndustryByEvent(system.id(), Industry::progressLost);
            reports.appendEvent(state, requireOwner(system), new TurnEvent.Cosmic(CosmicNews.INDUSTRIAL_ACCIDENT,
                    system.id(), system.name(), 0, lost, industry(industries, system).capacity(), 0, ""));
        });
    }

    /** Extended: a world of a random empire finishes its current expansion level at once. */
    private void technologyBoost(GameState state, Random rng) {
        Map<Integer, Industry> industries = state.industries();
        randomWorldOfRandomEmpire(state, rng, system -> industry(industries, system).expanding()).ifPresent(system -> {
            state.changeIndustryByEvent(system.id(), Industry::levelFinished);
            reports.appendEvent(state, requireOwner(system), new TurnEvent.Cosmic(CosmicNews.TECHNOLOGY_BOOST,
                    system.id(), system.name(), 0, 1, industry(industries, system).capacity() + 1, 0, ""));
        });
    }

    /**
     * Extended: a world of a random empire serves as no intermediate station for two or three rounds. Fleets may
     * still land there and wait; they fly on once it is back. Its owner and allies, who route through it, hear of it.
     */
    private void stationOutage(GameState state, Random rng) {
        randomWorldOfRandomEmpire(state, rng, system -> !state.cosmic().stationDown(system.id(), state.turn() + 1))
                .ifPresent(system -> {
                    int availableAgain = state.turn() + 1 + STATION_OUTAGE_ROUNDS + rng.nextInt(2);
                    state.updateCosmic(cosmic -> cosmic.failStation(system.id(), availableAgain));
                    int owner = requireOwner(system);
                    TurnEvent.Cosmic news = new TurnEvent.Cosmic(CosmicNews.STATION_OUTAGE, system.id(), system.name(),
                            0, 0, 0, availableAgain - 1, "");
                    state.players().stream().map(Player::id)
                            .filter(player -> player == owner || state.allied(player, owner))
                            .forEach(player -> reports.appendEvent(state, player, news));
                });
    }

    /** Extended: one fleet in hyperspace skips its remaining stations and arrives in the next round. */
    private void wormhole(GameState state, Random rng) {
        int arrival = state.turn() + 2;
        List<Fleet> candidates = state.fleets().stream()
                .filter(fleet -> fleet.inFlight() && fleet.finalArrivalTurn() > arrival
                        && fleet.fromSystemId() != fleet.destination() && !state.destroyed(fleet.destination()))
                .toList();
        if (candidates.isEmpty()) { return; }
        Fleet fleet = candidates.get(rng.nextInt(candidates.size()));
        state.replaceFleet(fleet.throughWormhole(arrival));
        reports.appendEvent(state, fleet.ownerId(), new TurnEvent.Cosmic(CosmicNews.WORMHOLE, fleet.destination(),
                name(state, fleet.destination()), fleet.localNo(), fleet.ships(), 0, arrival, ""));
    }

    private static Industry industry(Map<Integer, Industry> industries, StarSystem system) {
        return Objects.requireNonNull(industries.get(system.id()), "every Extended system has an industry");
    }

    /** The empire a roll in [0, 1) picks when each one weighs one over its number of worlds. */
    static int weakerMoreOften(Map<Integer, List<StarSystem>> empires, double roll) {
        double total = empires.values().stream().mapToDouble(worlds -> 1.0 / worlds.size()).sum();
        double left = roll * total;
        int chosen = -1;
        for (var empire : empires.entrySet()) {
            chosen = empire.getKey();
            left -= 1.0 / empire.getValue().size();
            if (left < 0) { break; }
        }
        return chosen;
    }

    private static CosmicNews reason(Random rng, List<CosmicNews> reasons) {
        return reasons.get(rng.nextInt(reasons.size()));
    }

    /** An empire drawn evenly among those with a fitting world, then one of its fitting worlds. */
    private static Optional<StarSystem> randomWorldOfRandomEmpire(GameState state, Random rng, Predicate<StarSystem> fits) {
        Map<Integer, List<StarSystem>> empires = empires(state, fits);
        if (empires.isEmpty()) { return Optional.empty(); }
        List<List<StarSystem>> candidates = List.copyOf(empires.values());
        List<StarSystem> worlds = candidates.get(rng.nextInt(candidates.size()));
        return Optional.of(worlds.get(rng.nextInt(worlds.size())));
    }

    /** Living worlds per empire in player order, each list by system ID; empires without a fitting world are left out. */
    private static Map<Integer, List<StarSystem>> empires(GameState state, Predicate<StarSystem> fits) {
        Map<Integer, List<StarSystem>> empires = new LinkedHashMap<>();
        for (Player player : state.players()) {
            List<StarSystem> worlds = state.systems().stream()
                    .filter(system -> Objects.equals(system.ownerId(), player.id()) && !state.destroyed(system.id())
                            && fits.test(system))
                    .sorted(Comparator.comparingInt(StarSystem::id)).toList();
            if (!worlds.isEmpty()) { empires.put(player.id(), worlds); }
        }
        return empires;
    }

    private static int requireOwner(StarSystem system) {
        return Objects.requireNonNull(system.ownerId(), "the world of an empire has an owner");
    }

    /**
     * In Extended (User 04.12.2026) a sun that would tear its owner's star roads apart stays stable, the leading
     * empire's worlds and neutral ones are hit more often, and the warning comes {@link #EXTENDED_SUPERNOVA_WARNING}
     * rounds ahead; Classic keeps one uniform draw and one round.
     */
    private void destabilizeSun(GameState state, Random rng) {
        var cosmic = state.cosmic();
        boolean extended = state.ruleset().isExtended();
        List<StarSystem> candidates = state.systems().stream()
                .filter(system -> !cosmic.home(system.id()) && !cosmic.destroyed(system.id()) && !cosmic.unstable(system.id()))
                .filter(system -> !extended || !RoadNetwork.wouldSplit(state, system.id()))
                .toList();
        if (candidates.isEmpty()) { return; }
        StarSystem system = extended ? leaderMoreOften(state, candidates, rng.nextDouble())
                : candidates.get(rng.nextInt(candidates.size()));
        int explosion = state.turn() + (extended ? EXTENDED_SUPERNOVA_WARNING : 1);
        state.updateCosmic(current -> current.destabilize(system.id(), explosion));
        tellEveryone(state, new TurnEvent.Cosmic(CosmicNews.SUN_UNSTABLE, system.id(), system.name(), 0, 0, 0, explosion, ""));
    }

    /** Neutral suns weigh 2, those of the empire with the most systems 3, all others 1. */
    private static int leaderWeight(StarSystem system, Map<Integer, Long> worlds, long most) {
        if (system.ownerId() == null) { return 2; }
        return worlds.getOrDefault(system.ownerId(), 0L) == most ? 3 : 1;
    }

    /**
     * Weighted draw: worlds of the leading empire (most worlds, ties all lead) count three times, neutral ones twice,
     * those of every other empire once.
     */
    static StarSystem leaderMoreOften(GameState state, List<StarSystem> candidates, double roll) {
        Map<Integer, Long> worlds = state.systems().stream()
                .filter(system -> system.ownerId() != null && !state.destroyed(system.id()))
                .collect(java.util.stream.Collectors.groupingBy(StarSystem::ownerId, java.util.stream.Collectors.counting()));
        long most = worlds.values().stream().mapToLong(Long::longValue).max().orElse(0);
        java.util.function.ToIntFunction<StarSystem> weight = system -> leaderWeight(system, worlds, most);
        double left = roll * candidates.stream().mapToInt(weight).sum();
        for (StarSystem candidate : candidates) {
            left -= weight.applyAsInt(candidate);
            if (left < 0) { return candidate; }
        }
        return candidates.getLast();
    }

    private void explodeDueSuns(GameState state, SectorOptions options, Random rng) {
        for (int id : state.cosmic().dueToExplode(state.turn())) {
            StarSystem system = state.getSystem(id);
            state.updateCosmic(cosmic -> cosmic.explode(id));
            state.updateSystem(id, StarSystem::explode);
            tellEveryone(state, new TurnEvent.Cosmic(CosmicNews.SUPERNOVA, id, system.name(), 0, 0, 0, 0, ""));
            if (system.garrison() > 0) {
                boolean fled = randomTarget(state, rng, id).map(target -> flee(state, options, system, target)).orElse(false);
                if (!fled) { losses.accept(system.garrison()); }
            }
        }
    }

    /** Whether the garrison escaped the supernova, as refugees of its owner or as pirates. */
    private boolean flee(GameState state, SectorOptions options, StarSystem system, int target) {
        int arrival = state.turn() + 1 + state.travelRounds(system.id(), target);
        Integer owner = system.ownerId();
        if (owner != null) {
            int localNo = state.launchEventFleet(owner, system.id(), target, system.garrison(), arrival);
            reports.appendEvent(state, owner, new TurnEvent.Cosmic(CosmicNews.REFUGEES, system.id(), system.name(),
                    localNo, system.garrison(), 0, arrival, name(state, target)));
            return true;
        }
        if (options.enabled(CosmicEvent.PIRATES)) {
            state.updateCosmic(cosmic -> cosmic.launchPirates(system.id(), target, system.garrison(), arrival));
            tellEveryone(state, new TurnEvent.Cosmic(CosmicNews.PIRATES_FLEE, system.id(), system.name(), 0,
                    system.garrison(), 0, arrival, name(state, target)));
            return true;
        }
        return false;
    }

    /**
     * Fleets bound for the destroyed system find nothing there and jump on to a random system. In Extended a fleet may
     * have waited there at a station; it jumps from the coming round, not from its long past arrival.
     */
    private void panicJumps(GameState state, Random rng, int destroyed) {
        List<Fleet> bound = state.fleets().stream().filter(fleet -> fleet.toSystemId() == destroyed).toList();
        for (Fleet fleet : bound) {
            randomTarget(state, rng, destroyed).ifPresent(target -> {
                int arrival = Math.max(fleet.arrivalTurn(), state.turn() + 1) + state.travelRounds(destroyed, target);
                state.fleets().set(state.fleets().indexOf(fleet), fleet.panicJump(target, arrival));
                reports.appendEvent(state, fleet.ownerId(), new TurnEvent.Cosmic(CosmicNews.PANIC_JUMP, destroyed,
                        name(state, destroyed), fleet.localNo(), fleet.ships(), 0, arrival, name(state, target)));
            });
        }
        if (state.systems().stream().noneMatch(system -> system.id() != destroyed && !state.destroyed(system.id()))) {
            losses.accept(state.cosmic().pirates().stream().filter(pirates -> pirates.toSystemId() == destroyed)
                    .mapToInt(PirateFleet::ships).sum());
            state.updateCosmic(cosmic -> cosmic.dropPirates(pirates -> pirates.toSystemId() == destroyed));
            return;
        }
        state.updateCosmic(cosmic -> cosmic.movePirates(pirates -> pirates.toSystemId() == destroyed
                ? jumpOn(state, rng, destroyed, pirates) : pirates));
    }

    private static PirateFleet jumpOn(GameState state, Random rng, int destroyed, PirateFleet pirates) {
        int target = randomTarget(state, rng, destroyed).orElseThrow();
        return pirates.panicJump(target, pirates.arrivalTurn() + state.travelRounds(destroyed, target));
    }

    private void landPirates(GameState state, Random rng) {
        int next = state.turn() + 1;
        List<PirateFleet> landing = new ArrayList<>(state.cosmic().pirates().stream()
                .filter(pirates -> pirates.arrivalTurn() <= next).toList());
        state.updateCosmic(cosmic -> cosmic.dropPirates(pirates -> pirates.arrivalTurn() <= next));
        landing.forEach(pirates -> raid(state, rng, pirates));
    }

    private void raid(GameState state, Random rng, PirateFleet pirates) {
        int target = pirates.toSystemId();
        if (state.destroyed(target)) {
            losses.accept(pirates.ships());
            return;
        }
        StarSystem system = state.getSystem(target);
        var result = CombatResolver.resolve(pirates.ships(), system.garrison(), state.combatRandomnessPercent(), rng::nextDouble);
        Integer owner = system.ownerId();
        if (result.attackerWon()) {
            state.updateSystem(target, current -> current.fallToPirates(result.attackersLeft()));
        } else {
            state.updateSystem(target, current -> current.afterDefense(result.defendersLeft()));
        }
        losses.accept(pirates.ships() + system.garrison() - (result.attackerWon() ? result.attackersLeft() : result.defendersLeft()));
        if (owner != null) {
            reports.appendEvent(state, owner, new TurnEvent.Cosmic(
                    result.attackerWon() ? CosmicNews.PIRATE_RAID_WON : CosmicNews.PIRATE_RAID_REPELLED, target,
                    system.name(), 0, pirates.ships(),
                    result.attackerWon() ? result.attackersLeft() : result.defendersLeft(), 0, ""));
        }
    }

    private static Optional<Integer> randomTarget(GameState state, Random rng, int except) {
        List<StarSystem> candidates = state.systems().stream()
                .filter(system -> system.id() != except && !state.destroyed(system.id())).toList();
        return candidates.isEmpty() ? Optional.empty()
                : Optional.of(candidates.get(rng.nextInt(candidates.size())).id());
    }

    /** Hyperspace news reaches only the empires with fleets in flight; nobody else notices it (K8e). */
    private void tellFleetOwners(GameState state, TurnEvent event) {
        for (Player player : state.players()) {
            if (state.fleets().stream().anyMatch(fleet -> fleet.ownerId() == player.id() && fleet.inFlight())) {
                reports.appendEvent(state, player.id(), event);
            }
        }
    }

    private void tellEveryone(GameState state, TurnEvent event) {
        for (Player player : state.players()) {
            reports.appendEvent(state, player.id(), event);
        }
    }

    private static String name(GameState state, int systemId) {
        return state.getSystem(systemId).name();
    }
}
