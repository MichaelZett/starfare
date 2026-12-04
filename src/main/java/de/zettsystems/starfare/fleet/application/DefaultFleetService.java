package de.zettsystems.starfare.fleet.application;

import de.zettsystems.starfare.fleet.domain.ConquestOrders;
import de.zettsystems.starfare.fleet.domain.RelocationTrim;
import de.zettsystems.starfare.fleet.values.FleetOrder;
import de.zettsystems.starfare.fleet.values.SendRequest;
import de.zettsystems.starfare.fleet.values.SendResult;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.RelocationAdjustment;
import de.zettsystems.starfare.game.values.StandingOrder;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.domain.Routes;
import java.util.*;
import org.springframework.stereotype.Service;
import org.jspecify.annotations.Nullable;

@Service
public class DefaultFleetService implements FleetService {

    @Override
    public boolean queueSend(GameState state, int playerId, int fromId, int toId, int ships) {
        return queueSend(state, playerId, fromId, toId, ships, null);
    }
    @Override
    public boolean queueSend(GameState state, int playerId, int fromId, int toId, int ships,
                             @Nullable Integer beneficiary) {
        if (check(state, playerId, fromId, toId, ships, beneficiary, false) != SendResult.ACCEPTED) { return false; }
        queue(state, playerId, fromId, toId, ships, beneficiary);
        return true;
    }

    @Override
    public SendResult queueSend(GameState state, int playerId, SendRequest request) {
        SendResult result = check(state, playerId, request.fromId(), request.toId(), request.ships(), request.beneficiary(),
                request.deepSpace());
        if (result != SendResult.ACCEPTED) { return result; }
        if (!request.releaseRelocations() && request.ships() > freeShips(state, playerId, request.fromId())
                - relocationReserve(state, playerId, request.fromId())) {
            return SendResult.RESERVED_FOR_RELOCATIONS;
        }
        state.rememberOrders(playerId);
        pendingFor(state, playerId).add(new FleetOrder.Send(playerId, request.fromId(), request.toId(), request.ships(),
                request.beneficiary(), request.deepSpace() ? Boolean.TRUE : null));
        return SendResult.ACCEPTED;
    }

    private static SendResult check(GameState state, int playerId, int fromId, int toId, int ships,
                                    @Nullable Integer beneficiary, boolean deepSpace) {
        if (!ConquestOrders.allowed(state, playerId, beneficiary)) { return SendResult.BENEFICIARY_NOT_ALLOWED; }
        StarSystem from = state.findSystem(fromId).orElse(null);
        if (from == null || fromId == toId || state.findSystem(toId).isEmpty() || !Objects.equals(from.ownerId(), playerId)
                || state.destroyed(toId)) {
            return SendResult.INVALID_TARGET;
        }
        if (ships <= 0 || ships > freeShips(state, playerId, fromId)) { return SendResult.TOO_MANY_SHIPS; }
        return route(state, playerId, fromId, toId, deepSpace).isEmpty() ? SendResult.NO_ROUTE : SendResult.ACCEPTED;
    }

    private static java.util.Optional<de.zettsystems.starfare.navigation.values.RoutePreview> route(
            GameState state, int playerId, int fromId, int toId, boolean deepSpace) {
        return deepSpace ? Routes.deepSpace(state, playerId, fromId, toId) : Routes.plan(state, playerId, fromId, toId);
    }

    private static void queue(GameState state, int playerId, int fromId, int toId, int ships, @Nullable Integer beneficiary) {
        state.rememberOrders(playerId);
        pendingFor(state, playerId).add(new FleetOrder.Send(playerId, fromId, toId, ships, beneficiary));
    }

    private static int freeShips(GameState state, int playerId, int fromId) {
        return Math.max(0, state.getSystem(fromId).garrison() - committedShipsFrom(state, playerId, fromId));
    }

    /**
     * Relocations leave after fleet orders and draw on shipbuilding first, then on the garrison. The part they
     * need from the garrison stays reserved, at most what is still free there.
     */
    @Override
    public int relocationReserve(GameState state, int playerId, int systemId) {
        StarSystem system = state.findSystem(systemId).orElse(null);
        if (system == null || !Objects.equals(system.ownerId(), playerId)) { return 0; }
        int routed = standingFor(state, playerId).stream()
                .filter(order -> order.fromSystemId() == systemId
                        && Routes.chosen(state, playerId, order.fromSystemId(), order.toSystemId(), order.viaDeepSpace()).isPresent())
                .mapToInt(StandingOrder::ships).sum();
        int needed = Math.max(0, routed - state.expectedShipProduction(systemId));
        return Math.min(needed, freeShips(state, playerId, systemId));
    }

    @Override
    public boolean queueWait(GameState state, int playerId, int fleetId) {
        Fleet f = state.fleets().stream()
                .filter(x -> x.globalId() == fleetId && x.ownerId() == playerId)
                .findFirst().orElse(null);
        if (f == null || f.evacuating()) {
            return false;
        }
        List<FleetOrder> orders = pendingFor(state, playerId);
        boolean already = orders.stream()
                .anyMatch(o -> o instanceof FleetOrder.Wait w && w.fleetId() == fleetId);
        if (!already) {
            state.rememberOrders(playerId);
            orders.add(new FleetOrder.Wait(playerId, fleetId));
        }
        return true;
    }

    @Override
    public boolean queueMove(GameState state, int playerId, int fleetId, int toId, boolean deepSpace) {
        if (onwardRoute(state, playerId, fleetId, toId, deepSpace).isEmpty()) { return false; }
        state.rememberOrders(playerId);
        List<FleetOrder> orders = pendingFor(state, playerId);
        orders.removeIf(order -> order instanceof FleetOrder.Move move && move.fleetId() == fleetId);
        orders.add(new FleetOrder.Move(playerId, fleetId, toId, deepSpace ? Boolean.TRUE : null));
        return true;
    }

    @Override
    public boolean moveFleet(GameState state, int playerId, int fleetId, int toId, boolean deepSpace) {
        var route = onwardRoute(state, playerId, fleetId, toId, deepSpace);
        if (route.isEmpty()) { return false; }
        Fleet fleet = docked(state, playerId, fleetId).orElseThrow();
        var path = route.orElseThrow();
        int firstArrival = state.turn() + (deepSpace ? path.rounds() : state.travelRounds(path.systems().getFirst(), path.systems().get(1)));
        state.replaceFleet(fleet.departFromStation(path, state.turn(), firstArrival, deepSpace));
        state.waitThisTurn().remove(fleetId);
        return true;
    }

    @Override
    public Optional<Integer> homeFor(GameState state, int playerId, int fleetId) {
        return docked(state, playerId, fleetId)
                .flatMap(fleet -> Routes.returnHome(state, playerId, fleet.toSystemId()))
                .map(route -> route.systems().getLast());
    }

    /** The route of an onward flight: the fleet docks at a system that is still allied, and the target is reachable. */
    private static Optional<de.zettsystems.starfare.navigation.values.RoutePreview> onwardRoute(
            GameState state, int playerId, int fleetId, int toId, boolean deepSpace) {
        return docked(state, playerId, fleetId)
                .filter(fleet -> fleet.toSystemId() != toId && Routes.stationAllowed(state, playerId, fleet.toSystemId()))
                .flatMap(fleet -> route(state, playerId, fleet.toSystemId(), toId, deepSpace));
    }

    private static Optional<Fleet> docked(GameState state, int playerId, int fleetId) {
        return state.fleets().stream().filter(fleet -> fleet.globalId() == fleetId && fleet.ownerId() == playerId && fleet.docked())
                .findFirst();
    }

    @Override
    public boolean queueDisband(GameState state, int playerId, int fleetId) {
        Fleet f = state.fleets().stream()
                .filter(x -> x.globalId() == fleetId && x.ownerId() == playerId && canDisband(state, x))
                .findFirst().orElse(null);
        if (f == null) {
            return false;
        }
        List<FleetOrder> orders = pendingFor(state, playerId);
        boolean already = orders.stream()
                .anyMatch(o -> o instanceof FleetOrder.Disband d && d.fleetId() == fleetId);
        if (!already) {
            state.rememberOrders(playerId);
            orders.add(new FleetOrder.Disband(playerId, fleetId));
        }
        return true;
    }

    @Override
    public boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships) {
        return sendFleet(state, playerId, fromId, toId, ships, null);
    }
    @Override
    public boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships,
                             @Nullable Integer beneficiary) {
        return sendFleet(state, playerId, fromId, toId, ships, beneficiary, false);
    }

    @Override
    public boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships,
                             @Nullable Integer beneficiary, boolean deepSpace) {
        // A treaty can expire after planning. Preserve the launch, but fall back to the fleet's owner.
        Integer claim = ConquestOrders.allowed(state, playerId, beneficiary) ? beneficiary : null;
        StarSystem from = state.findSystem(fromId).orElse(null);
        if (from == null || fromId == toId || state.findSystem(toId).isEmpty() || !Objects.equals(from.ownerId(), playerId)
                || state.destroyed(toId)) {
            return false;
        }
        if (ships <= 0 || from.garrison() < ships || route(state, playerId, fromId, toId, deepSpace).isEmpty()) {
            return false;
        }
        state.updateSystem(fromId, current -> current.launchFleet(ships));
        int fleetId = state.addFleet(playerId, fromId, toId, ships, deepSpace);
        if (claim != null) {
            Fleet launched = state.fleets().stream().filter(fleet -> fleet.globalId() == fleetId).findFirst().orElseThrow();
            state.replaceFleet(launched.designateConquest(claim));
        }
        return true;
    }

    @Override
    public boolean setFleetWait(GameState state, int playerId, int fleetId) {
        var f = state.fleets().stream()
                .filter(x -> x.globalId() == fleetId && x.ownerId() == playerId)
                .findFirst().orElse(null);
        if (f == null || f.evacuating()) {
            return false;
        }
        state.waitThisTurn().add(fleetId);
        return true;
    }

    @Override
    public boolean disbandFleet(GameState state, int playerId, int fleetId) {
        var it = state.fleets().iterator();
        while (it.hasNext()) {
            Fleet f = it.next();
            if (f.globalId() == fleetId && f.ownerId() == playerId && canDisband(state, f)) {
                it.remove();
                state.waitThisTurn().remove(fleetId);
                state.updateSystem(f.inFlight() ? f.fromSystemId() : f.toSystemId(), current -> current.reinforce(f.ships()));
                return true;
            }
        }
        return false;
    }

    @Override
    public int addStandingOrder(GameState state, int playerId, int fromId, int toId, int ships, boolean deepSpace) {
        if (fromId == toId || ships <= 0) {
            return -1;
        }
        StarSystem from = state.findSystem(fromId).orElse(null);
        if (from == null || !Objects.equals(from.ownerId(), playerId)) {
            return -1;
        }
        if (state.findSystem(toId).isEmpty() || Routes.chosen(state, playerId, fromId, toId, deepSpace).isEmpty()) {
            return -1;
        }
        Boolean direct = deepSpace ? Boolean.TRUE : null;
        StandingOrder replaced = standingFor(state, playerId).stream()
                .filter(o -> o.fromSystemId() == fromId && o.toSystemId() == toId)
                .findFirst().orElse(null);
        if (ships > routingHeadroom(state, playerId, fromId, toId)) {
            return -1;
        }
        List<StandingOrder> list = state.standingOrders().computeIfAbsent(playerId, _ -> new ArrayList<>());
        if (replaced != null) {
            list.set(list.indexOf(replaced), new StandingOrder(replaced.id(), playerId, fromId, toId, ships, direct));
            return replaced.id();
        }
        int id = state.nextStandingOrderIdFor(playerId);
        list.add(new StandingOrder(id, playerId, fromId, toId, ships, direct));
        return id;
    }

    @Override
    public int routingCapacity(GameState state, int playerId, int systemId) {
        StarSystem system = state.findSystem(systemId).orElse(null);
        if (system == null || !Objects.equals(system.ownerId(), playerId)) {
            return 0;
        }
        // Eigene Produktion plus alles, was per Verlegung hierher geleitet wird.
        // Die eingehenden Schiffe reisen zwar, heben aber sofort die Obergrenze.
        int incoming = standingFor(state, playerId).stream()
                .filter(o -> o.toSystemId() == systemId)
                .mapToInt(StandingOrder::ships)
                .sum();
        return state.expectedShipProduction(systemId) + incoming;
    }

    @Override
    public int routingHeadroom(GameState state, int playerId, int fromId, int toId) {
        // Eine bestehende Verlegung auf dieselbe Route wird ersetzt und gibt ihren
        // Platz wieder frei — sonst liesse sie sich nie vergroessern.
        int existing = standingFor(state, playerId).stream()
                .filter(o -> o.fromSystemId() == fromId && o.toSystemId() == toId)
                .mapToInt(StandingOrder::ships)
                .sum();
        return Math.max(0, routingCapacity(state, playerId, fromId)
                - routedFrom(state, playerId, fromId) + existing);
    }

    @Override
    public List<RelocationAdjustment> trimRelocations(GameState state, int playerId, int systemId) {
        List<StandingOrder> list = state.standingOrders().get(playerId);
        if (list == null) { return List.of(); }
        List<StandingOrder> outgoing = list.stream().filter(o -> o.fromSystemId() == systemId).toList();
        Map<Integer, Integer> sizes = RelocationTrim.trim(outgoing, routingCapacity(state, playerId, systemId));
        List<RelocationAdjustment> adjustments = new ArrayList<>();
        for (StandingOrder order : outgoing) {
            Integer size = sizes.get(order.id());
            if (size == null) { continue; }
            adjustments.add(new RelocationAdjustment(order.id(), systemId, order.toSystemId(),
                    state.getSystem(order.toSystemId()).name(), order.ships(), size));
            if (size == 0) { list.remove(order); }
            else { list.set(list.indexOf(order), new StandingOrder(order.id(), playerId, systemId, order.toSystemId(), size,
                    order.deepSpace())); }
        }
        return List.copyOf(adjustments);
    }

    @Override
    public int routedFrom(GameState state, int playerId, int systemId) {
        return standingFor(state, playerId).stream()
                .filter(o -> o.fromSystemId() == systemId)
                .mapToInt(StandingOrder::ships)
                .sum();
    }

    @Override
    public boolean removeStandingOrder(GameState state, int playerId, int orderId) {
        List<StandingOrder> list = state.standingOrders().get(playerId);
        if (list == null) {
            return false;
        }
        return list.removeIf(o -> o.id() == orderId);
    }

    @Override
    public boolean removeStandingOrderFrom(GameState state, int playerId, int fromSystemId) {
        List<StandingOrder> list = state.standingOrders().get(playerId);
        if (list == null) {
            return false;
        }
        return list.removeIf(o -> o.fromSystemId() == fromSystemId);
    }

    @Override
    public Map<Integer, Integer> applyStandingOrdersForProduction(GameState state) {
        Map<Integer, Integer> routed = new HashMap<>();
        state.standingOrders().forEach((playerId, list) -> applyStandingOrders(state, playerId, list, routed));
        return routed;
    }

    private static void applyStandingOrders(GameState state, int playerId, List<StandingOrder> list,
                                            Map<Integer, Integer> routed) {
        Iterator<StandingOrder> it = list.iterator();
        while (it.hasNext()) {
            StandingOrder o = it.next();
            StarSystem from = state.findSystem(o.fromSystemId()).orElse(null);
            if (from == null || !Objects.equals(from.ownerId(), playerId) || from.neutral()) {
                it.remove();
            } else {
                routeOneOrder(state, playerId, o, from, routed);
            }
        }
    }

    private static void routeOneOrder(GameState state, int playerId, StandingOrder o, StarSystem from,
                                      Map<Integer, Integer> routed) {
        // Was das System diese Runde noch abgeben kann: Produktion plus Garnison ohne die Schiffe, die ein
        // späterer Start eines gemeinsamen Angriffs vorgemerkt hat, abzüglich dessen, was frühere Verlegungen
        // desselben Systems schon nehmen. Ohne Vormerkung ist das die ganze Garnison wie bisher.
        // Through Deep Space when chosen (User 04.12.2026); without a usable way the deliveries pause.
        if (Routes.chosen(state, playerId, o.fromSystemId(), o.toSystemId(), o.viaDeepSpace()).isEmpty()) { return; }
        int alreadyRouted = routed.getOrDefault(o.fromSystemId(), 0);
        int freeGarrison = Math.max(0, from.garrison() - state.reservedShips(playerId, o.fromSystemId()));
        int available = freeGarrison + from.productionPerTurn() - alreadyRouted;
        int ships = Math.clamp(o.ships(), 0, Math.max(0, available));
        if (ships <= 0) {
            return;
        }
        routed.merge(o.fromSystemId(), ships, Integer::sum);
        state.addFleet(playerId, o.fromSystemId(), o.toSystemId(), ships, o.viaDeepSpace());
    }

    private static boolean canDisband(GameState state, Fleet fleet) {
        int location = fleet.inFlight() ? fleet.fromSystemId() : fleet.toSystemId();
        return (!fleet.inFlight() || fleet.launchTurn() == state.turn())
                && !fleet.evacuating() && Objects.equals(state.getSystem(location).ownerId(), fleet.ownerId());
    }

    private static List<FleetOrder> pendingFor(GameState state, int playerId) {
        return state.pendingOrders().computeIfAbsent(playerId, _ -> new ArrayList<>());
    }

    private static List<StandingOrder> standingFor(GameState state, int playerId) {
        return state.standingOrders().getOrDefault(playerId, List.of());
    }

    /** Ships already queued to leave this round, plus those reserved for a planned later start. */
    private static int committedShipsFrom(GameState state, int playerId, int fromId) {
        int reserved = state.reservedShips(playerId, fromId);
        List<FleetOrder> orders = state.pendingOrders().get(playerId);
        if (orders == null) {
            return reserved;
        }
        return reserved + orders.stream()
                .filter(o -> o instanceof FleetOrder.Send s && s.fromSystemId() == fromId)
                .mapToInt(o -> ((FleetOrder.Send) o).ships())
                .sum();
    }
}
