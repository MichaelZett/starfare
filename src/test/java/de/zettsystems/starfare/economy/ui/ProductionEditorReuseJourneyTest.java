package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The map keeps one production editor and shows each selected system in it: a new editor's checkbox reported its
 * first state as an extra request with every click on a system (platform measurement 07.12.2026).
 */
class ProductionEditorReuseJourneyTest extends AbstractEconomyUiTest {

    @Test
    void anotherOwnSystemShowsInTheSameEditorWithItsOwnPlan() {
        openGame(ExtendedStates.running(), "Editor reuse Browserless");
        ownShare(30);
        ProductionEditor editor = find(ProductionEditor.class).single();

        select("Beta");

        assertThat(find(ProductionEditor.class).single()).isSameAs(editor);
        assertThat(follow().getValue()).as("Beta follows the empire").isTrue();
        assertThat(field(IndustryPanel.ALLOCATION_ID).isEnabled()).isFalse();

        select("Alpha");

        assertThat(find(ProductionEditor.class).single()).isSameAs(editor);
        assertThat(follow().getValue()).isFalse();
        assertThat(field(IndustryPanel.ALLOCATION_ID).getValue()).isEqualTo(30);
    }

    @Test
    void aForeignSystemParksTheEditorHiddenInsteadOfTakingItOut() {
        openGame(ExtendedStates.running(), "Editor parking Browserless");
        ProductionEditor editor = find(ProductionEditor.class).single();

        select("Neutral");

        assertThat(editor.isAttached()).as("the browser keeps its element").isTrue();
        assertThat(editor.getParent().orElseThrow().hasClassName("production-editor-parking")).isTrue();
        assertThat(editor.getParent().orElseThrow().isVisible()).isFalse();
        assertThat(find(IndustryPanel.class).all()).isEmpty();

        select("Alpha");

        assertThat(find(IndustryPanel.class).single().getChildren()).contains(editor);
    }

    private Checkbox follow() {
        return find(Checkbox.class).withId(IndustryPanel.FOLLOW_EMPIRE_ID).single();
    }
}
