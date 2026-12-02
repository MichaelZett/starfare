package de.zettsystems.starfare.game.values;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AllianceOutcomeTest {
    private static final AllianceOutcome.Member COMMANDER = new AllianceOutcome.Member(1, "Commander", "#56b4e9", 11, 30, 12, 4);
    private static final AllianceOutcome.Member PARTNER = new AllianceOutcome.Member(2, "Partner", null, 5, 10, 2, 7);

    @Test
    void sumsTheMembersAndRoundsTheThresholdUpToWholeSystems() {
        var outcome = new AllianceOutcome(1, 3, 80, 20, List.of(COMMANDER, PARTNER));
        assertThat(outcome.systems()).isEqualTo(16);
        assertThat(outcome.requiredSystems()).isEqualTo(16);
        assertThat(new AllianceOutcome(1, null, 70, 16, List.of(COMMANDER, PARTNER)).requiredSystems())
                .as("11.2 systems need 12").isEqualTo(12);
    }

    @Test
    void sharesAreWholePercentOfAllLivingSystems() {
        var outcome = new AllianceOutcome(1, null, 70, 16, List.of(COMMANDER, PARTNER));
        assertThat(outcome.percentOf(COMMANDER)).isEqualTo(69);
        assertThat(outcome.percentOf(PARTNER)).isEqualTo(31);
        assertThat(new AllianceOutcome(1, null, 70, 0, List.of(PARTNER)).percentOf(PARTNER)).isZero();
    }
}
