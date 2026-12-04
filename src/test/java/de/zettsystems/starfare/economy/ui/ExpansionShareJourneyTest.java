package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import de.zettsystems.starfare.economy.values.ExpansionPolicy;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** One share for the whole empire, own shares where a system differs, and a target capacity. */
class ExpansionShareJourneyTest extends AbstractEconomyUiTest {

    private int points(int system) {
        return registry.readState(id, state -> state.industries().get(system).expansionAllocation());
    }

    @Test
    void theEmpireShareReachesEverySystemThatFollowsIt() {
        openGame(ExtendedStates.running(), "Empire share Browserless");
        assertThat(follow().getValue()).isTrue();
        assertThat(text("production-empire")).as("the empire's share is set apart, its scope only as a tooltip")
                .contains("Ausbau im Reich").doesNotContain("Gilt für alle Systeme");
        assertThat(field(IndustryPanel.EMPIRE_SHARE_ID).getTooltip().getText()).startsWith("Gilt für alle Systeme mit „Wie Reich“");

        enter(IndustryPanel.EMPIRE_SHARE_ID, 50);
        assertThat(points(1)).isEqualTo(5);
        assertThat(points(2)).as("half of Beta's 4").isEqualTo(2);
        assertThat(follow().getLabel()).isEqualTo("Wie Reich (50 %)");
        assertThat(field(IndustryPanel.ALLOCATION_ID).getValue()).isEqualTo(50);
        assertThat(field(IndustryPanel.ALLOCATION_ID).isEnabled()).isFalse();

        select("Beta");
        ownShare(0);
        assertThat(points(2)).isZero();
        enter(IndustryPanel.EMPIRE_SHARE_ID, 20);
        assertThat(points(1)).isEqualTo(2);
        assertThat(points(2)).as("own share stays").isZero();

        test(follow()).click();
        runPendingUiAccess();
        assertThat(points(2)).as("20 % of 4, rounded half up").isOne();
    }

    /** User 04.12.2026: the empire's share has a slider; dragging previews the number, letting go saves it. */
    @Test
    void theEmpireSliderSavesTheShareWhenLetGo() {
        openGame(ExtendedStates.running(), "Empire slider Browserless");
        com.vaadin.flow.component.html.Input slider = find(com.vaadin.flow.component.html.Input.class)
                .withId(IndustryPanel.EMPIRE_SLIDER_ID).single();

        de.zettsystems.starfare.testsupport.DomEvents.previewRange(slider, 60);
        assertThat(field(IndustryPanel.EMPIRE_SHARE_ID).getValue()).isEqualTo(60);
        assertThat(points(1)).as("nothing saved while dragging").isNotEqualTo(6);

        de.zettsystems.starfare.testsupport.DomEvents.changeRange(slider, 60);
        runPendingUiAccess();
        assertThat(points(1)).as("60 % of Alpha's 10").isEqualTo(6);
        assertThat(follow().getLabel()).isEqualTo("Wie Reich (60 %)");
    }

    @Test
    void aTargetIsSavedWithThePlan() {
        openGame(ExtendedStates.running(), "Target Browserless");
        enter(IndustryPanel.EMPIRE_SHARE_ID, 40);
        enter(IndustryPanel.TARGET_ID, 11);

        ExpansionPolicy saved = registry.readState(id, state -> state.expansionPolicy(1));
        assertThat(saved).isEqualTo(new ExpansionPolicy(null, 11));
        assertThat(points(1)).isEqualTo(4);
        reloadMap();
        assertThat(field(IndustryPanel.TARGET_ID).getValue()).isEqualTo(11);
    }

    /** Feedback 02.12.2026: the map shows "6 ↑4", the target counts from the capacity 10 (target from 11). */
    @Test
    void theTargetHintNamesTheCapacityBehindTheMapLabel() {
        openGame(ExtendedStates.running(), "Target hint Browserless");
        assertThat(find(com.vaadin.flow.component.html.Span.class).withClassName(ProductionEditor.TARGET_HINT_CLASS).all())
                .as("outside a tutorial the hint is only a tooltip").isEmpty();
        assertThat(field(IndustryPanel.TARGET_ID).getTooltip().getText()).isEqualTo("Ziel ab 11, denn die Kapazität ist 10.");
        assertThat(field(IndustryPanel.TARGET_ID).getMin()).isEqualTo(11);

        enter(IndustryPanel.EMPIRE_SHARE_ID, 40);
        assertThat(field(IndustryPanel.TARGET_ID).getTooltip().getText()).isEqualTo(
                "Ziel ab 11, denn die Kapazität ist 10. Auf der Karte steht sie als 6 ↑4: 6 Schiffe und 4 Ausbau je Runde.");
    }

    private Checkbox follow() {
        return find(Checkbox.class).withId(IndustryPanel.FOLLOW_EMPIRE_ID).single();
    }
}
