package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.report.application.ReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.report.values.TurnEvent.EmpireFate.Fate;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Tells the players when an empire goes under (User 04.12.2026, both rules). An empire without systems and fleets has
 * fallen: it learns so itself, and every empire that has met it learns that it is out. An empire that loses its last
 * system but still has fleets out is warned; the others learn nothing of it.
 */
@org.springframework.stereotype.Component
final class EmpireFates {
    private final ReportService reports;

    EmpireFates(ReportService reports) {
        this.reports = reports;
    }

    /** What an empire still holds. */
    record Holdings(boolean systems, boolean fleets) {
        boolean alive() {
            return systems || fleets;
        }
    }

    /** The holdings of every empire, taken before the round resolves. */
    Map<Integer, Holdings> holdings(GameState state) {
        Set<Integer> owners = state.systems().stream().map(StarSystem::ownerId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Integer> fleetOwners = state.fleets().stream().filter(fleet -> fleet.ships() > 0).map(Fleet::ownerId)
                .collect(Collectors.toSet());
        Map<Integer, Holdings> holdings = new TreeMap<>();
        state.players().forEach(player -> holdings.put(player.id(),
                new Holdings(owners.contains(player.id()), fleetOwners.contains(player.id()))));
        return holdings;
    }

    /** Reports every change between {@code before} and the state now, in seat order. */
    void report(GameState state, Map<Integer, Holdings> before) {
        Map<Integer, Holdings> after = holdings(state);
        before.forEach((player, was) -> {
            Holdings now = after.getOrDefault(player, new Holdings(false, false));
            if (was.alive() && !now.alive()) {
                fallen(state, player);
            } else if (was.systems() && !now.systems()) {
                reports.appendEvent(state, player, new TurnEvent.EmpireFate(player, Fate.LAST_SYSTEM_LOST, player,
                        name(state, player)));
            }
        });
    }

    private void fallen(GameState state, int player) {
        String name = name(state, player);
        reports.appendEvent(state, player, new TurnEvent.EmpireFate(player, Fate.FALLEN, player, name));
        state.players().stream().map(Player::id).sorted()
                .filter(other -> other != player && state.hasMet(/* player= */ other, /* other= */ player))
                .forEach(other -> reports.appendEvent(state, other,
                        new TurnEvent.EmpireFate(other, Fate.ELIMINATED, player, name)));
    }

    private static String name(GameState state, int player) {
        return state.players().stream().filter(candidate -> candidate.id() == player)
                .map(Player::empireNameOrName).findFirst().orElse("?");
    }
}
