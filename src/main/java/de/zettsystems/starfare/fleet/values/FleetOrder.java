package de.zettsystems.starfare.fleet.values;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * A pending fleet command queued by a player, applied at the start of the next turn advance.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = FleetOrder.Send.class, name = "send"),
        @JsonSubTypes.Type(value = FleetOrder.Wait.class, name = "wait"),
        @JsonSubTypes.Type(value = FleetOrder.Disband.class, name = "disband"),
        @JsonSubTypes.Type(value = FleetOrder.Move.class, name = "move")
})
public sealed interface FleetOrder {

    int ownerId();

    /** {@code deepSpace} flies directly without range or stations (extended rules); orders saved before have none. */
    record Send(int ownerId, int fromSystemId, int toSystemId, int ships,
                @org.jspecify.annotations.Nullable Integer beneficiaryId,
                @org.jspecify.annotations.Nullable Boolean deepSpace) implements FleetOrder {
        public Send(int ownerId, int fromSystemId, int toSystemId, int ships) { this(ownerId, fromSystemId, toSystemId, ships, null, null); }
        public Send(int ownerId, int fromSystemId, int toSystemId, int ships,
                    @org.jspecify.annotations.Nullable Integer beneficiaryId) {
            this(ownerId, fromSystemId, toSystemId, ships, beneficiaryId, null);
        }
        public int conquestOwner() { return beneficiaryId == null ? ownerId : beneficiaryId; }
        public boolean viaDeepSpace() { return Boolean.TRUE.equals(deepSpace); }
    }

    record Wait(int ownerId, int fleetId) implements FleetOrder {}

    record Disband(int ownerId, int fleetId) implements FleetOrder {}

    /**
     * Sends a fleet docked at an allied system on to any target (K11i), always as a whole; {@code deepSpace} flies
     * directly without range or stations. The fleet conquers for its owner.
     */
    record Move(int ownerId, int fleetId, int toSystemId,
                @org.jspecify.annotations.Nullable Boolean deepSpace) implements FleetOrder {
        public boolean viaDeepSpace() { return Boolean.TRUE.equals(deepSpace); }
    }
}
