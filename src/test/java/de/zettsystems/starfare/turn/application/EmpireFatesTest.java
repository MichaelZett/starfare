package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.report.application.DefaultReportService;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.report.values.TurnEvent.EmpireFate.Fate;
import de.zettsystems.starfare.testsupport.NavigationStates;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * User 04.12.2026: a fallen empire learns it, the empires that met it learn that it is out, and the loss of the last
 * system with fleets still out is a warning for that empire only.
 */
class EmpireFatesTest {
    private final DefaultReportService reports = new DefaultReportService();
    private final EmpireFates fates = new EmpireFates(reports);

    @Test
    void aFallenEmpireIsToldAndOnlyEmpiresThatMetItHearThatItIsOut() {
        GameState state = withThirdEmpire();
        state.meet(1, 2);
        var before = fates.holdings(state);

        conquer(state, 4, 1);
        fates.report(state, before);

        assertThat(fates(state, 2)).containsExactly(new TurnEvent.EmpireFate(2, Fate.FALLEN, 2, "Opponent"));
        assertThat(fates(state, 1)).containsExactly(new TurnEvent.EmpireFate(1, Fate.ELIMINATED, 2, "Opponent"));
        assertThat(fates(state, 3)).as("the third empire never met it").isEmpty();
    }

    @Test
    void losingTheLastSystemWithAFleetOutIsAWarningForThatEmpireOnly() {
        GameState state = withThirdEmpire();
        state.meet(1, 2);
        state.fleets().add(new Fleet(90, 2, 1, 4, 5, 6, state.turn(), state.turn() + 3));
        var before = fates.holdings(state);

        conquer(state, 4, 1);
        fates.report(state, before);

        assertThat(fates(state, 2)).containsExactly(new TurnEvent.EmpireFate(2, Fate.LAST_SYSTEM_LOST, 2, "Opponent"));
        assertThat(fates(state, 1)).isEmpty();

        before = fates.holdings(state);
        state.fleets().clear();
        fates.report(state, before);
        assertThat(fates(state, 2)).as("the last fleet gone, the empire has fallen")
                .endsWith(new TurnEvent.EmpireFate(2, Fate.FALLEN, 2, "Opponent"));
        assertThat(fates(state, 1)).containsExactly(new TurnEvent.EmpireFate(1, Fate.ELIMINATED, 2, "Opponent"));
    }

    @Test
    void anEmpireThatWasAlreadyGoneIsNotToldAgain() {
        GameState state = withThirdEmpire();
        conquer(state, 4, 1);
        var before = fates.holdings(state);

        fates.report(state, before);

        assertThat(fates(state, 2)).isEmpty();
    }

    @Test
    void aRoundOfTheGameReportsTheFall() {
        GameState state = NavigationStates.running();
        state.meet(1, 2);
        // Alpha's 50 ships arrive at Delta, which holds 5: Opponent loses its only system and has no fleet.
        state.fleets().add(new Fleet(90, 1, 1, 1, 4, 50, state.turn(), state.turn() + 1));
        state.systems().set(0, new StarSystem(1, "Alpha", 100, 100, 1, 0, 4, false));
        new RoundPipeline(new de.zettsystems.starfare.combat.application.DefaultCombatService(reports, () -> 0.5),
                reports, new de.zettsystems.starfare.fleet.application.DefaultFleetService())
                .advanceTurn(state, () -> { }, _ -> { });

        assertThat(state.getSystem(4).ownerId()).isEqualTo(1);
        assertThat(fates(state, 2)).containsExactly(new TurnEvent.EmpireFate(2, Fate.FALLEN, 2, "Opponent"));
        assertThat(fates(state, 1)).containsExactly(new TurnEvent.EmpireFate(1, Fate.ELIMINATED, 2, "Opponent"));
    }

    private static GameState withThirdEmpire() {
        GameState state = NavigationStates.running();
        state.players().add(new Player(3, "Third", false, "#009e73"));
        state.systems().set(4, new StarSystem(5, "Remote", 3000, 1800, 3, 50, 4, false));
        return state;
    }

    private static void conquer(GameState state, int systemId, int newOwner) {
        StarSystem old = state.getSystem(systemId);
        state.systems().replaceAll(system -> system.id() == systemId
                ? new StarSystem(old.id(), old.name(), old.x(), old.y(), newOwner, 1, old.productionPerTurn(), false)
                : system);
    }

    private static List<TurnEvent.EmpireFate> fates(GameState state, int player) {
        var report = state.reports().get(player);
        if (report == null) { return List.of(); }
        return report.events().stream().filter(TurnEvent.EmpireFate.class::isInstance)
                .map(TurnEvent.EmpireFate.class::cast).toList();
    }
}
