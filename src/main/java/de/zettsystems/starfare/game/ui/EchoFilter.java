package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.dom.DomListenerRegistration;
import com.vaadin.flow.dom.Element;

/**
 * Keeps a web component from reporting a value the server already knows (platform measurement 07.12.2026: about every
 * second action took 2–3 requests). A new or server-switched component fires its {@code <property>-changed} event
 * with the value it just received, and Vaadin sends it back as an extra round trip with nothing to do.
 * <p>
 * The server keeps a copy of the value in the browser property {@code __sf<property>}, for every change: its own and
 * the player's. The event reaches the server only when the browser's value differs from that copy. A copy written
 * only in the browser would go stale: the server skips a property it believes unchanged, and the next switch back
 * would pass the filter (the rest after a right-click in the probe).
 */
final class EchoFilter {
    private EchoFilter() {
    }

    /** Synchronises {@code property} only on real changes; the component's own sync must be switched off. */
    static void install(Element element, String property, Runnable remember) {
        remember.run();
        filter(element.addEventListener(property + "-changed", _ -> remember.run()).synchronizeProperty(property),
                property);
    }

    /** Filters a component's own synchronisation of {@code property}; the caller keeps the copy up to date. */
    static void filter(DomListenerRegistration synchronisation, String property) {
        synchronisation.setFilter("event.detail.value !== event.target." + shadow(property));
    }

    /** The browser property holding the server's copy. */
    static String shadow(String property) {
        return "__sf" + property;
    }
}
