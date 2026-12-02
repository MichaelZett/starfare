package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import de.zettsystems.starfare.AbstractBrowserlessTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The phone layout shows the map legend as its map help. */
class MapLegendTest extends AbstractBrowserlessTest {

    @Test
    void explainsTheMapSymbolsAndCloses() {
        MapLegend.open(false);
        Dialog dialog = openedDialog();

        assertThat(dialog.getHeaderTitle()).isEqualTo("Kartenhilfe");
        assertThat(elementText(dialog.getElement())).contains("Garnison ·", "Produktion ·", "~: geschätzt")
                .doesNotContain("G:", "P:", "Zwischenstationen");
        assertThat(find(com.vaadin.flow.component.html.Span.class, dialog).withClassName("map-legend-symbol").all())
                .as("the same shield and cog as on the map")
                .anySatisfy(symbol -> assertThat(symbol.hasClassName("sys-garrison")).isTrue())
                .anySatisfy(symbol -> assertThat(symbol.hasClassName("sys-production")).isTrue());

        test(find(Button.class).withText("Schließen").single()).click();
        assertThat(dialog.isOpened()).isFalse();
    }

    @Test
    void explainsStaysOnlyForTheExtendedRules() {
        MapLegend.open(true);

        assertThat(elementText(openedDialog().getElement()))
                .contains("Zwischenstationen benötigen einen Aufenthalt.");
    }
}
