package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.economy.domain.Industry;
import de.zettsystems.starfare.economy.values.IndustryView;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.fleet.values.ScheduledDeparture;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.*;
import de.zettsystems.starfare.navigation.domain.Routes;
import de.zettsystems.starfare.report.values.TurnReport;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class DefaultPlayerViewBuilder implements PlayerViewBuilder {

    /**
     * Wie viele Runden Kampfaufklärung als frisch gilt. Ein Kampf schreibt seine Intel
     * mit der Rundennummer <em>vor</em> {@code nextTurn()}, die Zahl aus dem
     * Rundenbericht ist also schon eine Runde alt, wenn der Spieler die Karte sieht.
     */
    private static final int FRESH_INTEL_TURNS = 1;

    @Override
    public PlayerViewState forPlayer(GameState state, int playerId) {
        return filteredView(state, playerId);
    }

    @Override
    public PlayerViewState forReview(GameState state, int playerId, boolean fogOfWar) {
        return fogOfWar ? filteredView(state, playerId) : forObserver(state);
    }

    private static PlayerViewState filteredView(GameState state, int playerId) {
        int turn = state.turn();
        var players = List.copyOf(state.players());
        List<FleetOrder> orders = state.gameOver() ? List.of()
                : state.pendingOrders().getOrDefault(playerId, List.of());
        Map<Integer, Integer> committedBySystem = committedShipsBySystem(orders);
        Map<Integer, Integer> routedBySystem = routedShipsBySystem(state, playerId);
        List<ScheduledDeparture> departures = state.gameOver() ? List.of() : state.departuresOf(playerId);
        Map<Integer, Integer> reservedBySystem = new HashMap<>();
        departures.forEach(departure -> reservedBySystem.merge(departure.fromSystemId(), departure.ships(), Integer::sum));

        Set<Integer> sensorCoverage = de.zettsystems.starfare.game.domain.Sight.coverage(state, playerId);
        var vis = state.systems().stream()
                .map(s -> buildVisibleSystem(state, playerId, s, committedBySystem, sensorCoverage, routedBySystem,
                        reservedBySystem.getOrDefault(s.id(), 0)))
                .toList();

        Map<Integer, String> sysNames = state.systems().stream()
                .collect(Collectors.toMap(StarSystem::id, StarSystem::name));
        List<PlannedOrder> plannedOrders = buildPlannedOrders(state, orders, sysNames);
        List<StandingOrderView> standing = buildStandingOrderViews(state,
                state.standingOrders().getOrDefault(playerId, List.of()), sysNames);

        var ownFleets = state.fleets().stream().filter(f -> f.ownerId() == playerId).toList();
        var report = state.reports().getOrDefault(playerId, new TurnReport(turn - 1, List.of()));
        return new PlayerViewState(turn, players, vis, ownFleets, report, state.gameOver(), state.winnerId(),
                plannedOrders, standing, empireStats(state, playerId, ownFleets), waitingFleetIds(state, orders),
                state.battlePresentationEnabled(), roundStatus(state), state.outcome(), SkyMarks.of(state.cosmic()),
                state.extent(), plannedDepartures(departures, sysNames),
                state.players().stream().map(Player::id).filter(other -> state.allied(playerId, other)).collect(Collectors.toSet()),
                state.met(playerId));
    }

    @Override
    public PlayerViewState forObserver(GameState state) {
        int turn = state.turn();
        return new PlayerViewState(turn, List.copyOf(state.players()), revealedSystems(state),
                List.copyOf(state.fleets()), null, state.gameOver(), state.winnerId(),
                List.of(), List.of(), EmpireStats.NONE, Set.of(), state.battlePresentationEnabled(), roundStatus(state), state.outcome(),
                SkyMarks.of(state.cosmic()), state.extent());
    }

    @Override
    public PlayerViewState forReplay(GameState state, ReplayFrame frame, int playerId) {
        List<VisibleSystem> systems = frame.systems().stream().map(system -> {
            Integer owner = system.ownerId();
            String color = owner != null ? playerById(state, owner).colorHex() : null;
            return new VisibleSystem(system.id(), system.name(), system.x(), system.y(), owner,
                    system.garrison(), system.productionPerTurn(), true, color, frame.turn(), false,
                    null, system.garrison(), ownershipHistory(state, system.id()),
                    industryView(frame.industries(), system, system.garrison(), 0));
        }).toList();
        List<Fleet> ownFleets = frame.fleets().stream().filter(fleet -> fleet.ownerId() == playerId).toList();
        TurnReport report = frame.reports().getOrDefault(playerId, new TurnReport(frame.turn(), List.of()));
        return new PlayerViewState(frame.turn(), List.copyOf(state.players()), systems, ownFleets, report,
                true, state.winnerId(), List.of(), List.of(), EmpireStats.NONE, Set.of(), state.battlePresentationEnabled(),
                RoundStatus.NONE, frame.outcome() == null ? state.outcome() : frame.outcome(), SkyMarks.NONE, state.extent());
    }

    /** Alle Systeme ohne Nebel: fuer Zuschauer und fuer die entschiedene Partie. */
    private static List<VisibleSystem> revealedSystems(GameState state) {
        int turn = state.turn();
        return state.systems().stream().map(s -> {
            Integer ownerId = s.ownerId();
            String color = ownerId != null ? playerById(state, ownerId).colorHex() : null;
            return new VisibleSystem(
                    s.id(), s.name(), s.x(), s.y(),
                    ownerId, s.garrison(), s.productionPerTurn(),
                    true, color, turn, false, null, s.garrison(), ownershipHistory(state, s.id()),
                    industryView(state.industries(), s, s.garrison(), 0));
        }).toList();
    }

    /** Nur Menschen haben eine Abgabe; die KI plant beim Rundenwechsel und gilt stets als fertig. */
    private static RoundStatus roundStatus(GameState state) {
        if (state.gameOver() || !state.started()) {
            return RoundStatus.NONE;
        }
        List<RoundStatus.Seat> seats = state.players().stream()
                .filter(player -> state.joinedHumanPlayerIds().contains(player.id()))
                .sorted(Comparator.comparingInt(Player::id))
                .map(player -> new RoundStatus.Seat(player.id(), player.empireNameOrName(), player.colorHex(),
                        state.submittedThisTurn().contains(player.id())))
                .toList();
        Set<Integer> pending = state.pendingHumanPlayerIds();
        Integer straggler = state.stragglerSince() != null && pending.size() == 1 ? pending.iterator().next() : null;
        return new RoundStatus(seats, state.roundDeadline(), straggler);
    }

    private static EmpireStats empireStats(GameState state, int playerId, List<Fleet> ownFleets) {
        int systems = 0;
        int production = 0;
        int garrison = 0;
        for (StarSystem s : state.systems()) {
            Integer ownerId = s.ownerId();
            if (ownerId != null && ownerId == playerId) {
                systems++;
                production += s.productionPerTurn();
                garrison += s.garrison();
            }
        }
        int inTransit = ownFleets.stream().mapToInt(Fleet::ships).sum();
        return new EmpireStats(systems, production, garrison + inTransit);
    }

    private static Set<Integer> waitingFleetIds(GameState state, List<FleetOrder> orders) {
        Set<Integer> waiting = new HashSet<>(state.waitThisTurn());
        for (FleetOrder order : orders) {
            if (order instanceof FleetOrder.Wait wait) {
                waiting.add(wait.fleetId());
            }
        }
        return Set.copyOf(waiting);
    }

    private static Map<Integer, Integer> committedShipsBySystem(List<FleetOrder> orders) {
        Map<Integer, Integer> committed = new HashMap<>();
        for (FleetOrder o : orders) {
            if (o instanceof FleetOrder.Send s) {
                committed.merge(s.fromSystemId(), s.ships(), Integer::sum);
            }
        }
        return committed;
    }

    private static List<PlannedDeparture> plannedDepartures(List<ScheduledDeparture> departures, Map<Integer, String> names) {
        return departures.stream()
                .sorted(Comparator.comparingInt(ScheduledDeparture::departureTurn).thenComparingInt(ScheduledDeparture::fromSystemId))
                .map(departure -> new PlannedDeparture(departure.fromSystemId(), departure.toSystemId(),
                        names.getOrDefault(departure.fromSystemId(), "?"), names.getOrDefault(departure.toSystemId(), "?"),
                        departure.ships(), departure.departureTurn(), departure.arrivalTurn(), departure.beneficiaryId(),
                        departure.viaDeepSpace()))
                .toList();
    }

    /** Je Quellsystem die Summe der ausgehenden Produktionsverlegungen. */
    private static Map<Integer, Integer> routedShipsBySystem(GameState state, int playerId) {
        Map<Integer, Integer> out = new HashMap<>();
        for (StandingOrder o : state.standingOrders().getOrDefault(playerId, List.of())) {
            out.merge(o.fromSystemId(), o.ships(), Integer::sum);
        }
        return out;
    }

    private static VisibleSystem buildVisibleSystem(GameState state, int playerId, StarSystem s,
                                                    Map<Integer, Integer> committedBySystem,
                                                    Set<Integer> sensorCoverage,
                                                    Map<Integer, Integer> routedBySystem, int reserved) {
        boolean own = Objects.equals(s.ownerId(), playerId);
        var intel = state.intel().getOrDefault(playerId, Map.of()).get(s.id());
        var sighting = state.sightings().getOrDefault(playerId, Map.of()).get(s.id());
        // Allies share their sight and their exact numbers, but not their controls (K11h). Only own orders commit
        // ships, so an allied system loses none to them.
        boolean exact = own || state.allied(playerId, s.ownerId());
        boolean inRange = !exact && sensorCoverage.contains(s.id());

        Integer visibleOwner;
        Integer garrison;
        Integer production = null;
        String color = null;
        Integer lastSeen = null;
        Integer counted = null;
        boolean estimated = inRange;
        if (exact) {
            visibleOwner = s.ownerId();
            garrison = s.garrison() - committedBySystem.getOrDefault(s.id(), 0);
            production = s.productionPerTurn();
            color = playerById(state, Objects.requireNonNull(visibleOwner)).colorHex();
            lastSeen = state.turn();
        } else if (inRange) {
            // Live sight: the owner is exact, the garrison an estimate - unless a battle here counted it. That count
            // stays shown, with its round, while it still fits what the sensors see (User 04.12.2026).
            visibleOwner = s.ownerId();
            Optional<GameState.Intel> count = countedIntel(state, s, intel);
            counted = count.map(GameState.Intel::turn).orElse(null);
            garrison = count.map(GameState.Intel::garrison).orElseGet(() -> approximateGarrison(s.garrison()));
            production = approximateProduction(s.productionPerTurn());
            color = colorOf(state, visibleOwner);
            lastSeen = state.turn();
        } else if (sighting != null && newerThanCount(sighting, intel)) {
            // Last sensor contact: the owner then and the sensors' estimates, with the round in the tooltip.
            visibleOwner = sighting.ownerId();
            garrison = approximateGarrison(sighting.garrison());
            production = approximateProduction(sighting.production());
            color = colorOf(state, visibleOwner);
            lastSeen = sighting.turn();
            estimated = true;
        } else if (intel != null) {
            // Nur Aufklaerung aus vergangenen Kaempfen; Alter steckt im Tooltip.
            visibleOwner = intel.ownerId();
            garrison = intel.garrison();
            if (visibleOwner != null) {
                color = playerById(state, visibleOwner).colorHex();
                lastSeen = intel.turn();
            }
        } else {
            visibleOwner = null;
            garrison = null;
        }
        return new VisibleSystem(
                s.id(), s.name(), s.x(), s.y(),
                visibleOwner,
                garrison,
                production,
                own, color, lastSeen, estimated,
                own ? routedBySystem.getOrDefault(s.id(), 0) : null,
                // Ships reserved for a planned later start still defend (garrison) but cannot be sent twice.
                own ? Math.max(0, s.garrison() - committedBySystem.getOrDefault(s.id(), 0) - reserved) : null,
                own ? ownershipHistory(state, s.id()) : List.of(),
                own ? industryView(state, s, playerId, Math.max(0, s.garrison()
                        - committedBySystem.getOrDefault(s.id(), 0) - reserved), routedBySystem.getOrDefault(s.id(), 0)) : null,
                counted);
    }

    private static @Nullable IndustryView industryView(GameState state, StarSystem system, int player, int available, int planned) {
        int reachable = state.standingOrders().getOrDefault(player, List.of()).stream()
                .filter(order -> order.fromSystemId() == system.id()
                        && Routes.chosen(state, player, order.fromSystemId(), order.toSystemId(), order.viaDeepSpace()).isPresent())
                .mapToInt(StandingOrder::ships).sum();
        IndustryView base = industryView(state.industries(), system, available, reachable);
        if (base == null) { return null; }
        return new IndustryView(base.capacity(), base.expansionAllocation(), base.expansionProgress(),
                base.expansionCost(), base.nextDelivery(), planned, state.expansionPolicy(system.id()),
                state.empireExpansionShare(player));
    }

    private static @Nullable IndustryView industryView(@Nullable Map<Integer, Industry> industries,
                                                        StarSystem system, int available, int routed) {
        Industry industry = industries == null ? null : industries.get(system.id());
        if (industry == null) { return null; }
        int delivery = Math.clamp(available + (long) system.productionPerTurn(), 0, routed);
        return new IndustryView(industry.capacity(), industry.expansionAllocation(), industry.expansionProgress(),
                industry.expansionCost(), delivery, routed);
    }

    private static List<SystemOwnership> ownershipHistory(GameState state, int systemId) {
        return List.copyOf(state.ownershipHistory().getOrDefault(systemId, List.of()));
    }

    private static @Nullable String colorOf(GameState state, @Nullable Integer owner) {
        return owner == null ? null : playerById(state, owner).colorHex();
    }

    /**
     * Whether the sighting is newer than the battle count: a battle of round n is counted at its end, which is what the
     * sensors see at the start of round n + 1, so a sighting of that round shows the same moment only as an estimate.
     */
    static boolean newerThanCount(GameState.Sighting sighting, GameState.@Nullable Intel intel) {
        return intel == null || sighting.turn() > intel.turn() + FRESH_INTEL_TURNS;
    }

    /**
     * The garrison a battle counted, while it is still the best knowledge: the owner is the one seen then, and either
     * the count is fresh or the system is neutral, builds no ships, and the sensors still see the same size. An
     * owned system keeps building, so its count is only shown right after the battle.
     */
    static Optional<GameState.Intel> countedIntel(GameState state, StarSystem system, GameState.@Nullable Intel intel) {
        Integer counted = intel == null ? null : intel.garrison();
        if (intel == null || counted == null || !Objects.equals(intel.ownerId(), system.ownerId())) {
            return Optional.empty();
        }
        if (intel.turn() >= state.turn() - FRESH_INTEL_TURNS) {
            return Optional.of(intel);
        }
        boolean unchanged = system.ownerId() == null
                && approximateGarrison(counted) == approximateGarrison(system.garrison());
        return unchanged ? Optional.of(intel) : Optional.empty();
    }

    private static int approximateGarrison(int ships) {
        if (ships < 10) {
            return 5;
        }
        if (ships < 25) {
            return 15;
        }
        if (ships < 50) {
            return 35;
        }
        return 75;
    }

    private static int approximateProduction(int production) {
        if (production <= 2) {
            return 2;
        }
        if (production <= 4) {
            return 4;
        }
        if (production <= 7) {
            return 7;
        }
        if (production <= 11) {
            return 11;
        }
        if (production <= 16) {
            return 16;
        }
        if (production <= 20) { return 20; }
        return Math.ceilDiv(production, 10) * 10;
    }

    private static List<StandingOrderView> buildStandingOrderViews(GameState state, List<StandingOrder> orders,
                                                                   Map<Integer, String> sysNames) {
        var out = new ArrayList<StandingOrderView>();
        for (StandingOrder o : orders) {
            var from = state.getSystem(o.fromSystemId());
            int prod = from != null ? from.productionPerTurn() : 0;
            out.add(new StandingOrderView(o.id(), o.fromSystemId(), o.toSystemId(),
                    sysNames.getOrDefault(o.fromSystemId(), "?"),
                    sysNames.getOrDefault(o.toSystemId(), "?"),
                    prod, o.ships(), Routes.limited(state)
                            ? Routes.chosen(state, o.ownerId(), o.fromSystemId(), o.toSystemId(), o.viaDeepSpace()).orElse(null)
                            : null, Routes.limited(state), o.viaDeepSpace()));
        }
        return List.copyOf(out);
    }

    private static List<PlannedOrder> buildPlannedOrders(GameState state, List<FleetOrder> orders,
                                                       Map<Integer, String> sysNames) {
        var result = new ArrayList<PlannedOrder>();
        for (int i = 0; i < orders.size(); i++) {
            FleetOrder o = orders.get(i);
            result.add(switch (o) {
                case FleetOrder.Send(int owner, int from, int to, int ships, Integer beneficiary, Boolean deepSpace) -> {
                    boolean direct = Boolean.TRUE.equals(deepSpace);
                    yield new PlannedOrder(i, direct ? PlannedOrder.DEEP_SPACE : PlannedOrder.SEND,
                        from, to,
                        sysNames.getOrDefault(from, "?"),
                        sysNames.getOrDefault(to, "?"),
                        ships, false, null, (direct ? Routes.deepSpace(state, owner, from, to) : Routes.plan(state, owner, from, to))
                                .map(route -> state.turn() + route.rounds()).orElse(null), beneficiary);
                }
                case FleetOrder.Wait wait -> waitOrder(state, i, wait, sysNames);
                case FleetOrder.Disband _ ->
                        new PlannedOrder(i, "map.orderType.disband", null, null, "-", "-", null, false, null);
                case FleetOrder.Move move -> moveOrder(state, i, move, sysNames);
            });
        }
        return List.copyOf(result);
    }

    /** An onward flight from the allied station; it disappears from the map when the fleet left the station. */
    private static PlannedOrder moveOrder(GameState state, int index, FleetOrder.Move order, Map<Integer, String> names) {
        var fleet = state.fleets().stream().filter(candidate -> candidate.globalId() == order.fleetId()).findFirst();
        Integer from = fleet.map(Fleet::toSystemId).orElse(null);
        Integer arrival = fleet.flatMap(docked -> order.viaDeepSpace()
                        ? Routes.deepSpace(state, order.ownerId(), docked.toSystemId(), order.toSystemId())
                        : Routes.plan(state, order.ownerId(), docked.toSystemId(), order.toSystemId()))
                .map(route -> state.turn() + route.rounds()).orElse(null);
        return new PlannedOrder(index, order.viaDeepSpace() ? PlannedOrder.MOVE_DEEP_SPACE : PlannedOrder.MOVE, from, order.toSystemId(),
                from == null ? "?" : names.getOrDefault(from, "?"), names.getOrDefault(order.toSystemId(), "?"),
                fleet.map(Fleet::ships).orElse(null), false, null, arrival);
    }

    private static PlannedOrder waitOrder(GameState state, int index, FleetOrder.Wait order,
                                           Map<Integer, String> names) {
        return state.fleets().stream().filter(fleet -> fleet.globalId() == order.fleetId())
                .findFirst().map(fleet -> waitingFleetOrder(index, fleet, names))
                .orElseGet(() -> new PlannedOrder(index, "map.orderType.wait", null, null,
                        "-", "-", null, false, null));
    }

    private static PlannedOrder waitingFleetOrder(int index, Fleet fleet, Map<Integer, String> names) {
        var journey = fleet.journey();
        int target = journey == null ? fleet.toSystemId() : journey.destination();
        int arrival = journey == null ? fleet.arrivalTurn() : journey.finalArrivalTurn();
        return new PlannedOrder(index, "map.orderType.wait", fleet.fromSystemId(), target,
                names.getOrDefault(fleet.fromSystemId(), "?"), names.getOrDefault(target, "?"),
                fleet.ships(), false, null, journey != null && journey.blocked() ? null : arrival + 1);
    }

    private static Player playerById(GameState state, int id) {
        return state.players().stream().filter(p -> p.id() == id).findFirst().orElseThrow();
    }
}
