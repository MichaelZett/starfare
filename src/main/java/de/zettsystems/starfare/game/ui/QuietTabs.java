package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.Synchronize;
import com.vaadin.flow.component.tabs.Tabs;

/**
 * Tabs that report {@code selected-changed} only when the player picks another tab. A switch by the server (system
 * click, round change, right-click) otherwise came back as an extra request.
 */
final class QuietTabs extends Tabs {
    private static final String SELECTED = "selected";

    QuietTabs() {
        EchoFilter.install(getElement(), SELECTED, this::remember);
    }

    @Override
    @Synchronize(property = SELECTED, value = {})
    public int getSelectedIndex() {
        return super.getSelectedIndex();
    }

    /** Also called by the constructor of {@link Tabs}, before this class is set up; it needs no field of its own. */
    @Override
    public void setSelectedIndex(int selectedIndex) {
        super.setSelectedIndex(selectedIndex);
        remember();
    }

    private void remember() {
        getElement().setProperty(EchoFilter.shadow(SELECTED), getSelectedIndex());
    }
}
