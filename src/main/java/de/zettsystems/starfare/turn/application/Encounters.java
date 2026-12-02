package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.domain.Sight;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.report.application.ReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * First contacts between empires (K11d, both rules): a system of the other empire lies in the player's sight at the
 * end of the round, or a fleet of the other empire arrives at one of the player's systems. Each pair meets once, for
 * both sides, and both get a report line; alliances are only possible between empires that have met.
 */
@org.springframework.stereotype.Component
final class Encounters {
    private final ReportService reports;

    Encounters(ReportService reports) {
        this.reports = reports;
    }

    /** A meeting of two empires at a system; {@code seer} saw or reached a system of {@code seen}. */
    record Contact(int seer, int seen, int systemId) { }

    /**
     * Fleets arriving this round at a system of another empire. Taken before the arrivals resolve, because a battle
     * removes the attackers and may change the owner.
     */
    List<Contact> arriving(GameState state) {
        List<Contact> contacts = new ArrayList<>();
        for (Fleet fleet : state.fleets()) {
            if (!fleet.inFlight() || fleet.arrivalTurn() != state.turn() + 1) { continue; }
            Integer owner = state.getSystem(fleet.toSystemId()).ownerId();
            if (owner != null && owner != fleet.ownerId()) {
                contacts.add(new Contact(fleet.ownerId(), owner, fleet.toSystemId()));
            }
        }
        return contacts;
    }

    /** Records the arrivals and every foreign system in sight after the round, in a stable order. */
    void recordContacts(GameState state, List<Contact> arrivals) {
        List<Contact> contacts = new ArrayList<>(arrivals);
        state.players().stream().map(Player::id).sorted().forEach(player -> Sight.coverage(state, player).stream()
                .sorted().map(state::getSystem)
                .filter(system -> system.ownerId() != null && !Objects.equals(system.ownerId(), player))
                .forEach(system -> contacts.add(new Contact(player, Objects.requireNonNull(system.ownerId()), system.id()))));
        contacts.sort(Comparator.comparingInt(Contact::seer).thenComparingInt(Contact::seen));
        for (Contact contact : contacts) {
            if (state.meet(contact.seer(), contact.seen())) {
                StarSystem where = state.getSystem(contact.systemId());
                report(state, contact.seer(), contact.seen(), where);
                report(state, contact.seen(), contact.seer(), where);
            }
        }
    }

    private void report(GameState state, int player, int other, StarSystem where) {
        String name = state.players().stream().filter(candidate -> candidate.id() == other).findFirst()
                .map(Player::empireNameOrName).orElse("");
        reports.appendEvent(state, player, new TurnEvent.EmpireMet(player, other, name, where.id(), where.name()));
    }
}
