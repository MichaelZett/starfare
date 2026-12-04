package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.game.values.VisibleSystem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** User 04.12.2026: after a failed attack the plan shows the counted garrison with its round, not an estimate. */
class JointAttackPlanDefenceTest {

    @Test
    void aCountedGarrisonShowsExactlyWithItsRound() {
        VisibleSystem themis = target(7);

        assertThat(defence(themis)).isEqualTo("Themis: 3 Schiffe (Stand R7) · Produktion ~16");
    }

    @Test
    void anEstimateKeepsItsTilde() {
        VisibleSystem themis = target(null);

        assertThat(defence(themis)).isEqualTo("Themis: ~3 Schiffe · Produktion ~16");
    }

    private static VisibleSystem target(Integer countedTurn) {
        return new VisibleSystem(9, "Themis", 0, 0, null, 3, 16, false, null, 9, true, null, null, List.of(), null,
                countedTurn);
    }

    private static String defence(VisibleSystem target) {
        JointAttackPlan plan = new JointAttackPlan(target, false, List.of(), Set.of(), 9, new java.util.HashMap<>(Map.of()),
                _ -> { }, _ -> true, () -> { }, TutorialHints.NONE);
        return plan.getChildren().filter(Span.class::isInstance).map(Span.class::cast)
                .filter(span -> span.hasClassName("joint-plan-defence")).findFirst().orElseThrow().getText();
    }
}
