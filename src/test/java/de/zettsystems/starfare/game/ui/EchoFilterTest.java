package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.dom.DomEvent;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.internal.JacksonUtils;
import com.vaadin.flow.internal.nodefeature.ElementListenerMap;
import com.vaadin.flow.internal.nodefeature.ElementPropertyMap;
import java.io.Serializable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Platform measurement 07.12.2026: a fold or tab reports its state only when the browser's value differs from the
 * server's copy, and that copy follows every change, the server's and the player's.
 */
class EchoFilterTest {
    private static final String FILTER = "event.detail.value !== event.target.";

    @Test
    void theFoldReportsOnlyWhatTheServerDoesNotKnow() {
        QuietDetails details = new QuietDetails("Logistik");
        assertThat(openedCopy(details)).isFalse();
        assertThat(details.getElement().getNode().getFeature(ElementListenerMap.class).getExpressions("opened-changed"))
                .contains(FILTER + "__sfopened");

        details.setOpened(true);
        assertThat(openedCopy(details)).isTrue();

        fromBrowser(details.getElement(), "opened", false);
        assertThat(details.isOpened()).isFalse();
        assertThat(openedCopy(details)).isFalse();
    }

    @Test
    void aTabTheServerSwitchesBackToAfterThePlayersChoiceIsSentAgain() {
        QuietTabs tabs = new QuietTabs();
        tabs.add(new Tab("Details"), new Tab("Flotten"));
        assertThat(copy(tabs.getElement(), "selected")).isEqualTo(0.0);

        fromBrowser(tabs.getElement(), "selected", 1.0);
        assertThat(tabs.getSelectedIndex()).isEqualTo(1);
        assertThat(copy(tabs.getElement(), "selected")).as("a copy kept only in the browser would stay at 0")
                .isEqualTo(1.0);

        tabs.setSelectedIndex(0);
        assertThat(copy(tabs.getElement(), "selected")).isEqualTo(0.0);
    }

    private static boolean openedCopy(QuietDetails details) {
        return details.getElement().getProperty(EchoFilter.shadow("opened"), true);
    }

    private static Serializable copy(Element element, String property) {
        return element.getPropertyRaw(EchoFilter.shadow(property));
    }

    /**
     * The player's change as Vaadin applies it: first the synchronised property, then the event, with the result of
     * the filter the browser evaluated (the server calls a filtered listener only when it is true).
     */
    private static void fromBrowser(Element element, String property, Serializable value) {
        element.getNode().getFeature(ElementPropertyMap.class).setProperty(property, value, false);
        var data = JacksonUtils.createObjectNode().put(FILTER + EchoFilter.shadow(property), true);
        element.getNode().getFeature(ElementListenerMap.class)
                .fireEvent(new DomEvent(element, property + "-changed", data));
    }
}
