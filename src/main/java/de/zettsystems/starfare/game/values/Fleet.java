package de.zettsystems.starfare.game.values;

import de.zettsystems.starfare.navigation.values.RoutePreview;
import de.zettsystems.starfare.navigation.values.FlightJourney;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

/**
 * Immutable fleet transfer between star systems. Snapshots from before the extended rules 2.0.0 may
 * still carry the ship generations of the removed research ({@code composition}); they are ignored.
 */
@JsonIgnoreProperties({"composition"})
public record Fleet(
        int globalId,      // spielweit eindeutig
        int ownerId,
        int localNo,       // fortlaufend je Spieler: 1,2,3,...
        int fromSystemId,
        int toSystemId,
        int ships,
        int launchTurn,
        int arrivalTurn,
        @Nullable FlightJourney journey,
        @Nullable Integer beneficiaryId
) {
    public Fleet(int globalId, int ownerId, int localNo, int fromSystemId, int toSystemId, int ships, int launchTurn, int arrivalTurn) {
        this(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, null);
    }
    public Fleet(int globalId, int ownerId, int localNo, int fromSystemId, int toSystemId, int ships,
                 int launchTurn, int arrivalTurn, @Nullable FlightJourney journey) {
        this(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, journey, null);
    }
    public int conquestOwner() { return beneficiaryId == null ? ownerId : beneficiaryId; }
    public Fleet designateConquest(int beneficiary) {
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, journey, beneficiary);
    }
    public Fleet surviveBattle(int survivors) {
        if (survivors < 0 || survivors > ships) { throw new IllegalArgumentException("Combat cannot create ships"); }
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, survivors, launchTurn, arrivalTurn, journey, beneficiaryId);
    }
    public boolean inFlight() { return journey == null || journey.flying(); }
    /** Where the fleet is bound in the end: the last station of its itinerary, or its target. */
    public int destination() { return journey == null ? toSystemId : journey.destination(); }
    /** When the fleet arrives at its destination, stops included. */
    public int finalArrivalTurn() { return journey == null ? arrivalTurn : journey.finalArrivalTurn(); }
    /**
     * A wormhole carried the fleet past its remaining stations (User 04.12.2026): it flies straight to its destination
     * and arrives at {@code arrival}. With an itinerary the jump counts as Deep Space, which knows no range.
     */
    public Fleet throughWormhole(int arrival) {
        FlightJourney jump = journey == null ? null : new FlightJourney(java.util.List.of(fromSystemId, journey.destination()), 1,
                FlightJourney.Phase.FLYING, 0, arrival, journey.returningHome(), true);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, destination(), ships, launchTurn, arrival, jump, beneficiaryId);
    }
    /** Launched through Deep Space: one direct leg without range or stations. */
    public boolean viaDeepSpace() { return journey != null && journey.viaDeepSpace(); }
    /** A hostile intermediate arrival ends the itinerary at the site of combat. */
    public Fleet endJourneyAfterBattle() {
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, null, beneficiaryId);
    }
    public Fleet landForRefueling() {
        FlightJourney route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, route.land(arrivalTurn), beneficiaryId);
    }
    public Fleet holdAtBlockedStation() {
        FlightJourney route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, route.block(), beneficiaryId);
    }
    public Fleet resumeAtStation(int ready, int finalArrival) {
        FlightJourney route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, route.resume(ready, finalArrival), beneficiaryId);
    }
    public Fleet continueFlight(int from, int to, int departure, int arrival, int finalArrival) {
        FlightJourney route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, from, to, ships, departure, arrival, route.depart(finalArrival), beneficiaryId);
    }
    public boolean evacuating() { return journey != null && journey.evacuating(); }
    public Fleet prepareReturn(RoutePreview route, int turn, int firstArrival) {
        return new Fleet(globalId, ownerId, localNo, route.systems().getFirst(), route.systems().get(1), ships,
                turn, firstArrival, new FlightJourney(route.systems(), 1, FlightJourney.Phase.FLYING, 0, turn + route.rounds(), true), beneficiaryId);
    }
    /**
     * Leaves the allied station where the fleet is docked along a new route (K11i); unlike the automatic return it
     * is an ordinary flight that may attack. A planned conquest for someone else ends with the old target.
     */
    public Fleet departFromStation(RoutePreview route, int turn, int firstArrival, boolean deepSpace) {
        int from = route.systems().getFirst();
        int to = route.systems().getLast();
        FlightJourney flight = deepSpace ? FlightJourney.deepSpace(from, to, turn + route.rounds())
                : new FlightJourney(route.systems(), 1, FlightJourney.Phase.FLYING, 0, turn + route.rounds());
        return new Fleet(globalId, ownerId, localNo, from, route.systems().get(1), ships, turn, firstArrival, flight, null);
    }
    /** Docked at an allied system: the fleet waits there for an order to fly on. */
    public boolean docked() { return journey != null && journey.phase() == FlightJourney.Phase.PARTNER && !journey.evacuating(); }
    public Fleet beginEvacuation() {
        var route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn,
                new FlightJourney(route.stations(), route.legIndex(), route.phase(), route.readyTurn(), route.finalArrivalTurn(), true, route.deepSpace()), beneficiaryId);
    }
    public Fleet dockAtPartner() {
        var route = journey == null ? new FlightJourney(java.util.List.of(fromSystemId, toSystemId), 1, FlightJourney.Phase.FLYING, 0, arrivalTurn) : journey;
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn, route.land(arrivalTurn), beneficiaryId);
    }
    public Fleet requireReturn() {
        var route = java.util.Objects.requireNonNull(journey);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrivalTurn,
                new FlightJourney(route.stations(), route.legIndex(), FlightJourney.Phase.BLOCKED, Math.max(1, route.readyTurn()), route.finalArrivalTurn(), true, route.deepSpace()), beneficiaryId);
    }
    /**
     * A space-time quake shortens the current flight; a fleet waiting at a station is not in hyperspace and stays. An
     * itinerary arrives at its destination as many rounds earlier.
     */
    public Fleet acceleratedTo(int arrival) {
        if (!inFlight() || arrival > arrivalTurn) { return this; }
        FlightJourney quickened = journey == null ? null : journey.quickened(arrivalTurn - arrival);
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn, arrival, quickened, beneficiaryId);
    }

    /** The target exploded: the navigation computer panics and jumps from there to another system. */
    public Fleet panicJump(int newTarget, int newArrival) {
        return new Fleet(globalId, ownerId, localNo, toSystemId, newTarget, ships, launchTurn, newArrival, null, beneficiaryId);
    }

    /**
     * Slips the fleet by one turn (used by the "wait this turn" order).
     */
    public Fleet delayedByOneTurn() {
        return new Fleet(globalId, ownerId, localNo, fromSystemId, toSystemId, ships, launchTurn,
                inFlight() ? arrivalTurn + 1 : arrivalTurn, journey == null ? null : journey.delayed(), beneficiaryId);
    }
}
