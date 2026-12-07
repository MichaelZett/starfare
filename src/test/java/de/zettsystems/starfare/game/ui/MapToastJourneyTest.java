package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Confirmations on the map go to the status line the browser fades by itself; a notification cost three requests
 * (platform measurement 07.12.2026).
 */
class MapToastJourneyTest extends AbstractMapJourneyTest {

    @Test
    void aSentFleetIsConfirmedInTheStatusLineAndEachMessageIsANewLine() {
        createReviewGame();
        openSend("Alpha", "Beta", false);
        dialogClick("Flotte senden");

        Span first = find(Span.class).withClassName(MapToast.LINE_CLASS).single();
        assertThat(first.getText()).isEqualTo("Flottenauftrag vorgemerkt.");
        assertThat(find(Notification.class).all()).isEmpty();

        openSend("Alpha", "Beta", false);
        dialogClick("Flotte senden");

        assertThat(find(Span.class).withClassName(MapToast.LINE_CLASS).single()).as("a new line fades in again")
                .isNotSameAs(first);
    }
}
