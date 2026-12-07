package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Synchronize;
import com.vaadin.flow.component.details.Details;

/**
 * A fold that tells the server only when the player opens or closes it. A new vaadin-details reports its first state
 * with {@code opened-changed}, so every rebuilt sidebar cost one extra request (pattern from heirs-of-the-realm).
 */
public final class QuietDetails extends Details {
    private static final String OPENED = "opened";

    /** Empty, for a place that may get no fold. */
    public QuietDetails() {
        EchoFilter.install(getElement(), OPENED, this::remember);
    }

    public QuietDetails(Component summary, Component... content) {
        super(summary, content);
        EchoFilter.install(getElement(), OPENED, this::remember);
    }

    public QuietDetails(String summary, Component... content) {
        super(summary, content);
        EchoFilter.install(getElement(), OPENED, this::remember);
    }

    @Override
    @Synchronize(property = OPENED, value = {})
    public boolean isOpened() {
        return super.isOpened();
    }

    @Override
    public void setOpened(boolean opened) {
        super.setOpened(opened);
        remember();
    }

    private void remember() {
        getElement().setProperty(EchoFilter.shadow(OPENED), isOpened());
    }
}
