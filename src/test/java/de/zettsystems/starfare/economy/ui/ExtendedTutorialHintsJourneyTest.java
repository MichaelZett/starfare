package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The tutorial explains production, range and alliances of the extended rules; each hint can be hidden per game. */
class ExtendedTutorialHintsJourneyTest extends AbstractEconomyUiTest {

    @Test
    void extendedHintsShowAtOwnSystemsUntilHiddenForThisGame() {
        openGame(ExtendedStates.runningTutorial(), "Hints Browserless");
        assertThat(hintKeys()).contains("extended.production", "extended.range", "extended.alliances");

        test(find(Checkbox.class, hint("extended.production")).single()).click();
        runPendingUiAccess();
        assertThat(hintKeys()).doesNotContain("extended.production").contains("extended.range");

        reloadMap();
        assertThat(hintKeys()).doesNotContain("extended.production").contains("extended.range");
        assertThat(games.dismissedHints(id, 1)).containsExactly("extended.production");
        assertThat(games.dismissedHints(id, 2)).as("the other seat still sees it").isEmpty();
    }

    /** User 04.12.2026: explanations of the production card are tutorial hints, the normal game keeps tooltips. */
    @Test
    void productionExplanationsAreHintsInATutorial() {
        openGame(ExtendedStates.runningTutorial(), "Production hints Browserless");

        assertThat(hintKeys()).contains("production.empire", "production.target");
        assertThat(hint("production.empire").getElement().getTextRecursively()).contains("Gilt für alle Systeme mit „Wie Reich“");
        assertThat(hint("production.target").getElement().getTextRecursively()).contains("Ziel ab 11, denn die Kapazität ist 10.");
    }

    @Test
    void aNormalGameShowsNoHints() {
        openGame(ExtendedStates.running(), "No Hints Browserless");

        assertThat(hintKeys()).isEmpty();
        assertThat(games.dismissHint(id, 1, "extended.range")).as("only a tutorial keeps hidden hints").isFalse();
    }

    @Test
    void onlyPlainKeysOfSeatedPlayersAreKept() {
        openGame(ExtendedStates.runningTutorial(), "Keys Browserless");

        assertThat(games.dismissHint(id, 1, "Extended Range")).isFalse();
        assertThat(games.dismissHint(id, 1, "x".repeat(65))).isFalse();
        assertThat(games.dismissHint(id, 9, "extended.range")).isFalse();
        assertThat(games.dismissHint(id, 1, "extended.range")).isTrue();
        assertThat(games.dismissHint(id, 1, "extended.range")).as("already hidden").isFalse();
        assertThat(games.dismissedHints(id, 1)).containsExactly("extended.range");
    }

    private List<String> hintKeys() {
        return find(Div.class).withClassName("tutorial-hint").all().stream()
                .map(hint -> hint.getElement().getAttribute("data-hint")).toList();
    }

    private Div hint(String key) {
        return find(Div.class).withClassName("tutorial-hint")
                .withCondition(hint -> key.equals(hint.getElement().getAttribute("data-hint"))).single();
    }
}
