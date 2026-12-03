package de.zettsystems.starfare.game.values;

import org.jspecify.annotations.Nullable;

/**
 * UI-friendly representation of a queued fleet order for this turn.
 * {@code index} is the position in the player's pendingOrders list and is used for cancellation.
 * System ids, ship count and standing-order id are null for non-send/non-standing orders.
 */
public record PlannedOrder(int index, String type,
                           @Nullable Integer fromSystemId, @Nullable Integer toSystemId,
                           String fromSystem, String toSystem, @Nullable Integer ships,
                           boolean standing, @Nullable Integer standingOrderId, @Nullable Integer arrivalTurn, @Nullable Integer beneficiaryId) {
    public PlannedOrder(int index, String type, @Nullable Integer fromSystemId, @Nullable Integer toSystemId,
                        String fromSystem, String toSystem, @Nullable Integer ships, boolean standing,
                        @Nullable Integer standingOrderId, @Nullable Integer arrivalTurn) {
        this(index, type, fromSystemId, toSystemId, fromSystem, toSystem, ships, standing, standingOrderId, arrivalTurn, null);
    }
    public static final String SEND = "map.orderType.send";
    public static final String DEEP_SPACE = "map.orderType.deepSpace";
    /** A docked fleet flying on from an allied system (K11i). */
    public static final String MOVE = "map.orderType.move";
    /** An onward flight of a docked fleet straight through Deep Space. */
    public static final String MOVE_DEEP_SPACE = "map.orderType.moveDeepSpace";
    /** Ships that leave this round: sends from a system and onward flights of a docked fleet. */
    public boolean isSend() { return SEND.equals(type) || viaDeepSpace() || MOVE.equals(type); }
    /** Flies directly without stations; the map draws it straight and in the Deep Space colour. */
    public boolean viaDeepSpace() { return DEEP_SPACE.equals(type) || MOVE_DEEP_SPACE.equals(type); }
    /** Only a send from a system can be changed in place; an onward flight is planned anew. */
    public boolean editable() { return SEND.equals(type) || DEEP_SPACE.equals(type); }

    public PlannedOrder(int index, String type, @Nullable Integer fromSystemId, @Nullable Integer toSystemId,
                        String fromSystem, String toSystem, @Nullable Integer ships,
                        boolean standing, @Nullable Integer standingOrderId) {
        this(index, type, fromSystemId, toSystemId, fromSystem, toSystem, ships, standing, standingOrderId, null);
    }
}
