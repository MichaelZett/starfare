package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import de.zettsystems.starfare.i18n.I18n;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The send dialog takes its checkboxes again instead of new ones, which reported their first state as an extra
 * request (platform measurement 07.12.2026); between dialogs they wait hidden on the map.
 */
class KeptCheckboxesJourneyTest extends AbstractMapJourneyTest {

    @Test
    void theNextDialogGetsTheSameBoxWithoutTheLastDialogsChoice() {
        createReviewGame();
        openSend("Alpha", "Beta", false);
        Dialog first = openedDialog();
        Checkbox standing = standing();
        test(standing).click();
        assertThat(standing.getValue()).isTrue();
        dialogClick("Abbrechen");
        ComponentUtil.fireEvent(first, new Dialog.ClosedEvent(first, true));

        assertThat(standing.getParent().orElseThrow()).isInstanceOf(KeptCheckboxes.class);
        assertThat(standing.isAttached()).as("the browser keeps its element").isTrue();

        openSend("Alpha", "Beta", false);

        assertThat(standing()).isSameAs(standing);
        assertThat(standing.getValue()).as("a send starts as a single send again").isFalse();
        assertThat(standing.getLabel()).isEqualTo(I18n.t(UiTexts.MAP_STANDING_ORDER_CHECKBOX));
        dialogClick("Flotte senden");
        assertThat(view().plannedOrders()).hasSize(1);
        assertThat(view().standingOrders()).isEmpty();
    }

    private Checkbox standing() {
        return find(Checkbox.class, openedDialog())
                .withCondition(box -> I18n.t(UiTexts.MAP_STANDING_ORDER_CHECKBOX).equals(box.getLabel())).single();
    }
}
