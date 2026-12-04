package de.zettsystems.starfare.fleet.application;

import de.zettsystems.starfare.game.domain.GameState;

import java.util.Map;
import org.jspecify.annotations.Nullable;

public interface FleetService {

    boolean queueSend(GameState state, int playerId, int fromId, int toId, int ships);

    default boolean queueSend(GameState state, int playerId, int fromId, int toId, int ships,
                              @Nullable Integer beneficiary) {
        return queueSend(state, playerId, fromId, toId, ships);
    }
    default boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships,
                              @Nullable Integer beneficiary) {
        return sendFleet(state, playerId, fromId, toId, ships);
    }

    /** {@code deepSpace}: directly without range or stations, slower (extended rules). */
    default boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships,
                              @Nullable Integer beneficiary, boolean deepSpace) {
        return !deepSpace && sendFleet(state, playerId, fromId, toId, ships, beneficiary);
    }

    /** A person's order from the send dialog: the reason on rejection, relocation reserve unless released. */
    de.zettsystems.starfare.fleet.values.SendResult queueSend(GameState state, int playerId,
                                                             de.zettsystems.starfare.fleet.values.SendRequest request);

    /** Ships of the system's free garrison that its own relocations need next round. */
    int relocationReserve(GameState state, int playerId, int systemId);

    boolean queueWait(GameState state, int playerId, int fleetId);

    boolean queueDisband(GameState state, int playerId, int fleetId);

    /**
     * Plans a fleet docked at an allied system to fly on to {@code toId} as a whole (K11i); a second order for the
     * same fleet replaces the first. False when the fleet is not docked there any more or no route leads there.
     */
    boolean queueMove(GameState state, int playerId, int fleetId, int toId, boolean deepSpace);

    /** Executes a planned onward flight at the start of the round; false when it is no longer possible. */
    boolean moveFleet(GameState state, int playerId, int fleetId, int toId, boolean deepSpace);

    /** The nearest own system a docked fleet can fly home to, if any. */
    java.util.Optional<Integer> homeFor(GameState state, int playerId, int fleetId);

    boolean sendFleet(GameState state, int playerId, int fromId, int toId, int ships);

    boolean setFleetWait(GameState state, int playerId, int fleetId);

    boolean disbandFleet(GameState state, int playerId, int fleetId);

    default int addStandingOrder(GameState state, int playerId, int fromId, int toId, int ships) {
        return addStandingOrder(state, playerId, fromId, toId, ships, false);
    }

    /** A relocation; with {@code deepSpace} its ships fly through Deep Space (User 04.12.2026). */
    int addStandingOrder(GameState state, int playerId, int fromId, int toId, int ships, boolean deepSpace);

    /** Obergrenze fuer alle ausgehenden Verlegungen: eigene Produktion plus eingehende. */
    int routingCapacity(GameState state, int playerId, int systemId);

    /** Summe der bereits von diesem System ausgehenden Verlegungen. */
    int routedFrom(GameState state, int playerId, int systemId);

    /**
     * Shortens the outgoing relocations of {@code systemId} to its current routing capacity
     * (expected shipbuilding plus incoming routes). Routes that drop to zero are removed.
     */
    java.util.List<de.zettsystems.starfare.game.values.RelocationAdjustment> trimRelocations(
            GameState state, int playerId, int systemId);

    /** Groesse, die eine neue oder ersetzte Verlegung {@code fromId → toId} hoechstens haben darf. */
    int routingHeadroom(GameState state, int playerId, int fromId, int toId);

    boolean removeStandingOrder(GameState state, int playerId, int orderId);

    boolean removeStandingOrderFrom(GameState state, int playerId, int fromSystemId);

    /** Fuehrt alle Verlegungen aus und meldet je Quellsystem, wie viel abgeflossen ist. */
    Map<Integer, Integer> applyStandingOrdersForProduction(GameState state);
}
