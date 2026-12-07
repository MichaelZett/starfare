package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import de.zettsystems.starfare.style.HtmlAttributes;
import org.jspecify.annotations.Nullable;

/**
 * Short confirmations and refusals on the map, faded in and out by the browser alone. A vaadin-notification reported
 * its opening and, once it closed, two more requests without a click (platform measurement 07.12.2026); this line
 * needs none. Each message is a new line, so the fade starts again, and screen readers read it from the status region.
 */
final class MapToast extends Div {
    static final String LINE_CLASS = "map-toast-line";

    MapToast() {
        addClassName("map-toast");
        getElement().setAttribute("role", "status");
        getElement().setAttribute(HtmlAttributes.ARIA_LIVE, "polite");
        addAttachListener(event -> ComponentUtil.setData(event.getUI(), MapToast.class, this));
        addDetachListener(event -> {
            if (ComponentUtil.getData(event.getUI(), MapToast.class) == this) {
                ComponentUtil.setData(event.getUI(), MapToast.class, null);
            }
        });
    }

    void say(String text) {
        removeAll();
        Span line = new Span(text);
        line.addClassName(LINE_CLASS);
        add(line);
    }

    /** On the open map of this browser tab; without one, such as in a dialog of the lobby, as a notification. */
    static void show(String text) {
        UI ui = UI.getCurrent();
        @Nullable MapToast toast = ui == null ? null : ComponentUtil.getData(ui, MapToast.class);
        if (toast != null && toast.isAttached()) {
            toast.say(text);
        } else {
            Notification.show(text);
        }
    }
}
