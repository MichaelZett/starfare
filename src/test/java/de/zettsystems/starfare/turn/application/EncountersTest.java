package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.report.application.DefaultReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.testsupport.NavigationStates;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Empires meet when one sees a system of the other or reaches one with a fleet; each pair once, for both sides. */
class EncountersTest {
    private final DefaultReportService reports = new DefaultReportService();
    private final Encounters encounters = new Encounters(reports);

    @Test
    void neighboursInSightMeetOnceAndBothHearOfIt() {
        GameState state = NavigationStates.running();

        encounters.record(state, List.of());

        assertThat(state.hasMet(1, 2)).isTrue();
        assertThat(state.hasMet(2, 1)).isTrue();
        assertThat(met(state, 1)).containsExactly(new TurnEvent.EmpireMet(1, 2, "Opponent", 4, "Delta"));
        assertThat(met(state, 2)).containsExactly(new TurnEvent.EmpireMet(2, 1, "Navigator", 4, "Delta"));

        encounters.record(state, List.of());
        assertThat(met(state, 1)).as("a pair meets only once").hasSize(1);
    }

    @Test
    void distantEmpiresMeetOnlyWhenAFleetArrives() {
        GameState state = NavigationStates.running();
        state.systems().set(3, new StarSystem(4, "Delta", 2200, 1400, 2, 5, 4, false));

        encounters.record(state, List.of());
        assertThat(state.hasMet(1, 2)).isFalse();
        assertThat(state.met(1)).isEmpty();

        state.fleets().add(new Fleet(90, 2, 1, 4, 3, 5, state.turn(), state.turn() + 1));
        var arriving = encounters.arriving(state);
        assertThat(arriving).containsExactly(new Encounters.Contact(2, 1, 3));
        state.fleets().clear();

        encounters.record(state, arriving);
        assertThat(state.met(1)).containsExactly(2);
        assertThat(met(state, 1)).containsExactly(new TurnEvent.EmpireMet(1, 2, "Opponent", 3, "Gamma"));
    }

    @Test
    void ownAndNeutralSystemsAndLaterArrivalsAreNoContact() {
        GameState state = NavigationStates.running();
        state.fleets().add(new Fleet(90, 1, 1, 1, 5, 5, state.turn(), state.turn() + 1));
        state.fleets().add(new Fleet(91, 1, 2, 1, 4, 5, state.turn(), state.turn() + 3));

        assertThat(encounters.arriving(state)).isEmpty();
    }

    private static List<TurnEvent.EmpireMet> met(GameState state, int player) {
        var report = state.reports().get(player);
        if (report == null) { return List.of(); }
        return report.events().stream().filter(TurnEvent.EmpireMet.class::isInstance).map(TurnEvent.EmpireMet.class::cast).toList();
    }
}
