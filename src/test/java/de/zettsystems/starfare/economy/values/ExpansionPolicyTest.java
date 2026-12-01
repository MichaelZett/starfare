package de.zettsystems.starfare.economy.values;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A share in percent becomes whole points of the capacity; a target or the maximum ends the expansion. */
class ExpansionPolicyTest {

    @Test
    void sharesBecomeWholePointsRoundedHalfUp() {
        assertThat(ExpansionPolicy.pointsFor(4, 25)).isOne();
        assertThat(ExpansionPolicy.pointsFor(10, 25)).as("2.5").isEqualTo(3);
        assertThat(ExpansionPolicy.pointsFor(10, 0)).isZero();
        assertThat(ExpansionPolicy.pointsFor(7, 100)).isEqualTo(7);
    }

    @Test
    void theEmpireShareAppliesUntilAnOwnShareIsSet() {
        assertThat(ExpansionPolicy.EMPIRE.points(10, 30)).isEqualTo(3);
        assertThat(ExpansionPolicy.share(50).points(10, 30)).isEqualTo(5);
        assertThat(ExpansionPolicy.EMPIRE.followsEmpire()).isTrue();
        assertThat(ExpansionPolicy.share(0).followsEmpire()).isFalse();
    }

    @Test
    void aReachedTargetOrTheMaximumExpandsNothing() {
        assertThat(new ExpansionPolicy(50, 12).points(11, 0)).isEqualTo(6);
        assertThat(new ExpansionPolicy(50, 12).points(12, 0)).isZero();
        assertThat(ExpansionPolicy.share(100).points(EconomyRules.MAX_CAPACITY, 0)).isZero();
    }

    @Test
    void pointsSavedAsSharesGiveTheSamePointsAgain() {
        for (int capacity = 1; capacity < EconomyRules.MAX_CAPACITY; capacity++) {
            for (int points = 0; points <= capacity; points++) {
                int share = ExpansionPolicy.shareFor(capacity, points);
                assertThat(ExpansionPolicy.pointsFor(capacity, share)).as(capacity + "/" + points).isEqualTo(points);
            }
        }
    }

    @Test
    void sharesAndTargetsStayInRange() {
        assertThatThrownBy(() -> ExpansionPolicy.share(101)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ExpansionPolicy.share(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExpansionPolicy(null, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExpansionPolicy(null, EconomyRules.MAX_CAPACITY + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
