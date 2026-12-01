package de.zettsystems.starfare.game.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Which step of a round the tutorial names, and when it keeps quiet. */
class TutorialGuideTest {

    @Test
    void theStepFollowsWhatThePlayerHasDone() {
        assertThat(TutorialGuide.step(situation(false, 0), ALL)).isEqualTo(TutorialGuide.Step.CHOOSE_SOURCE);
        assertThat(TutorialGuide.step(situation(true, 0), ALL)).isEqualTo(TutorialGuide.Step.CHOOSE_TARGET);
        assertThat(TutorialGuide.step(situation(true, 2), ALL)).as("a new fleet is being planned")
                .isEqualTo(TutorialGuide.Step.CHOOSE_TARGET);
        assertThat(TutorialGuide.step(situation(false, 1), ALL)).isEqualTo(TutorialGuide.Step.SUBMIT);
    }

    @Test
    void noStepOutsideATutorialWhileLockedAfterSubmittingOrOnceThatStepIsHidden() {
        assertThat(TutorialGuide.step(new TutorialGuide.Situation(false, false, false, false, 0), ALL)).isNull();
        assertThat(TutorialGuide.step(new TutorialGuide.Situation(true, true, false, false, 0), ALL)).isNull();
        assertThat(TutorialGuide.step(new TutorialGuide.Situation(true, false, true, false, 1), ALL)).isNull();
        assertThat(TutorialGuide.step(situation(false, 0), hidden("guide.choose_source"))).isNull();
        assertThat(TutorialGuide.step(situation(false, 1), hidden("guide.choose_source")))
                .as("hiding one step keeps the others").isEqualTo(TutorialGuide.Step.SUBMIT);
    }

    private static final TutorialHints ALL = new TutorialHints(true, java.util.Set.of(), _ -> { });

    private static TutorialHints hidden(String key) {
        return new TutorialHints(true, java.util.Set.of(key), _ -> { });
    }

    private static TutorialGuide.Situation situation(boolean sourceChosen, int plannedOrders) {
        return new TutorialGuide.Situation(true, false, false, sourceChosen, plannedOrders);
    }
}
