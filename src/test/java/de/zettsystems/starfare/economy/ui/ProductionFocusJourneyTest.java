package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Input;
import de.zettsystems.starfare.testsupport.DomEvents;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Saving redraws the industry editor; the control in use keeps the focus so typing and dragging go on. */
class ProductionFocusJourneyTest extends AbstractEconomyUiTest {

    @Test
    void theEmpireShareKeepsTheFocusAfterSaving() {
        openGame(ExtendedStates.running(), "Focus empire Browserless");
        DomEvents.fire(field(IndustryPanel.EMPIRE_SHARE_ID), "focusin");
        enter(IndustryPanel.EMPIRE_SHARE_ID, 50);
        assertFocused(() -> field(IndustryPanel.EMPIRE_SHARE_ID));
    }

    @Test
    void theOwnShareKeepsTheFocusAfterSaving() {
        openGame(ExtendedStates.running(), "Focus own Browserless");
        ownShare(30);
        DomEvents.fire(field(IndustryPanel.ALLOCATION_ID), "focusin");
        enter(IndustryPanel.ALLOCATION_ID, 40);
        assertFocused(() -> field(IndustryPanel.ALLOCATION_ID));
    }

    @Test
    void theTargetKeepsTheFocusAfterSaving() {
        openGame(ExtendedStates.running(), "Focus target Browserless");
        DomEvents.fire(field(IndustryPanel.TARGET_ID), "focusin");
        enter(IndustryPanel.TARGET_ID, 11);
        assertFocused(() -> field(IndustryPanel.TARGET_ID));
    }

    @Test
    void theEmpireSliderKeepsTheFocusAfterSaving() {
        openGame(ExtendedStates.running(), "Focus empire slider Browserless");
        DomEvents.fire(empireSlider(), "focus");
        DomEvents.changeRange(empireSlider(), 60);
        runPendingUiAccess();
        expandDetails();
        assertFocused(this::empireSlider);
    }

    @Test
    void theOwnSliderKeepsTheFocusAfterSaving() {
        openGame(ExtendedStates.running(), "Focus own slider Browserless");
        ownShare(30);
        DomEvents.fire(ownSlider(), "focus");
        DomEvents.changeRange(ownSlider(), 45);
        runPendingUiAccess();
        expandDetails();
        assertFocused(this::ownSlider);
    }

    @Test
    void leavingAControlLetsTheRedrawFocusNothing() {
        openGame(ExtendedStates.running(), "Focus left Browserless");
        DomEvents.fire(field(IndustryPanel.EMPIRE_SHARE_ID), "focusin");
        DomEvents.fire(field(IndustryPanel.EMPIRE_SHARE_ID), "focusout");
        // Saved by the slider, which moves no focus itself: the editor is kept across redraws, so a value typed
        // through the tester would leave its field focused in the tester (a browser drops it with the redraw).
        DomEvents.changeRange(empireSlider(), 50);
        runPendingUiAccess();
        expandDetails();
        assertThat(test(field(IndustryPanel.EMPIRE_SHARE_ID)).isFocused()).isFalse();
        assertThat(test(empireSlider()).isFocused()).isFalse();
    }

    private Input empireSlider() {
        return find(Input.class).withId(IndustryPanel.EMPIRE_SLIDER_ID).single();
    }

    private Input ownSlider() {
        return find(Input.class).all().stream()
                .filter(input -> "range".equals(input.getType()) && input.getId().isEmpty()).findFirst().orElseThrow();
    }

    private void assertFocused(Supplier<? extends Component> control) {
        assertThat(test(control.get()).isFocused()).as("the redrawn control has the focus").isTrue();
    }
}
