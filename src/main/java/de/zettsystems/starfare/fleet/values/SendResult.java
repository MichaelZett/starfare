package de.zettsystems.starfare.fleet.values;

/** Outcome of a fleet order a person queues; every rejection names its reason. */
public enum SendResult {
    ACCEPTED,
    /** The round was submitted, the game is over or the seat may no longer plan. */
    LOCKED,
    /** The round moved on after the dialog opened. */
    ROUND_CHANGED,
    /** Source not owned, target unknown, destroyed or the source itself. */
    INVALID_TARGET,
    NO_ROUTE,
    TOO_MANY_SHIPS,
    /** The ships are needed by the system's own relocations and were not released. */
    RESERVED_FOR_RELOCATIONS,
    BENEFICIARY_NOT_ALLOWED;

    public boolean accepted() { return this == ACCEPTED; }
}
