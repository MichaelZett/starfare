package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.report.values.BattleReplay;
import de.zettsystems.starfare.report.values.CoalitionSide;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CoalitionOutcomeTest {
    private static final CoalitionSide EMPIRE_GONE = side(1, 1, "Zett Empire", 0);
    private static final CoalitionSide NEUTRAL_GONE = side(0, 0, "", 0);

    @Test
    void namesTheOnlySideLeftStanding() {
        assertThat(CoalitionPresentation.outcome(replay(0, side(1, 1, "Zett Empire", 3), NEUTRAL_GONE)))
                .isEqualTo("Sieger: Zett Empire");
    }

    @Test
    void neutralSystemStaysNeutralWhenNobodySurvives() {
        assertThat(CoalitionPresentation.outcome(replay(0, EMPIRE_GONE, NEUTRAL_GONE)))
                .isEqualTo("Keine Seite hat Schiffe übrig – Proxima Centauri bleibt neutral.");
    }

    @Test
    void defendingEmpireKeepsItsSystemWhenNobodySurvives() {
        assertThat(CoalitionPresentation.outcome(replay(1, EMPIRE_GONE, side(2, 2, "Rivalen", 0))))
                .isEqualTo("Keine Seite hat Schiffe übrig – Proxima Centauri bleibt bei Zett Empire.");
    }

    @Test
    void unknownRolesKeepThePreviousOwner() {
        assertThat(CoalitionPresentation.outcome(replay(null, EMPIRE_GONE, side(2, 2, "Rivalen", 0))))
                .isEqualTo("Keine Seite hat Schiffe übrig – Proxima Centauri behält seinen bisherigen Besitzer.");
    }

    private static BattleReplay replay(@Nullable Integer defender, CoalitionSide... sides) {
        return new BattleReplay("Proxima Centauri", 0, 0, new BattleReplay.Outcome(0, 0, false), 0, 0, List.of(sides), defender);
    }

    private static CoalitionSide side(int id, int player, String name, int remaining) {
        return new CoalitionSide(id, 10, List.of(new CoalitionSide.Member(player, name, 10, remaining, 10 - remaining)));
    }
}
