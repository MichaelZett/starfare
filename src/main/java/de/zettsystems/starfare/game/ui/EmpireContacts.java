package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.game.values.VisibleSystem;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.CssProperties;
import de.zettsystems.starfare.style.HtmlAttributes;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The empires the player has met (K11d), in the header beside the empire figures: one dot in each empire's colour,
 * and per empire what the map knows of it (User 07.12.2026). The tooltip lists them all; a click opens the
 * diplomacy, which also works on phones without tooltips.
 */
final class EmpireContacts extends Span {
    private final Span dots = new Span();
    private final Span none = new Span("0");

    EmpireContacts(Runnable onOpen) {
        addClassNames("app-header-stat", "app-header-contacts");
        var icon = VaadinIcon.USERS.create();
        icon.addClassName("app-header-stat-icon");
        // Own class: the three empire figures stay the only stat values.
        none.addClassName("app-header-contact-count");
        dots.addClassName("app-header-contact-dots");
        add(icon, none, dots);
        getElement().setAttribute("role", "button");
        getElement().setAttribute("tabindex", "0");
        addClickListener(_ -> onOpen.run());
        getElement().addEventListener("keydown", _ -> onOpen.run()).setFilter("event.key === 'Enter'");
    }

    void update(PlayerViewState view) {
        List<Player> met = view.players().stream().filter(player -> view.met().contains(player.id()))
                .sorted(Comparator.comparing(Player::empireNameOrName)).toList();
        dots.removeAll();
        none.setVisible(met.isEmpty());
        StringBuilder all = new StringBuilder(I18n.t(UiTexts.MAP_CONTACTS_TITLE));
        if (met.isEmpty()) { all.append('\n').append(I18n.t(UiTexts.MAP_CONTACTS_NONE)); }
        for (Player empire : met) {
            String line = line(view, empire);
            all.append('\n').append(line);
            Span dot = new Span();
            dot.addClassName("app-header-contact");
            dot.getStyle().set(CssProperties.BACKGROUND, empire.colorHex());
            dot.getElement().setProperty(HtmlAttributes.TITLE, line);
            dots.add(dot);
        }
        String text = all.toString();
        getElement().setProperty(HtmlAttributes.TITLE, text);
        getElement().setAttribute(HtmlAttributes.ARIA_LABEL, text);
    }

    /** One empire: name, alliance, and what the map knows of its systems. */
    static String line(PlayerViewState view, Player empire) {
        String name = view.alliedWith(empire.id())
                ? I18n.t(UiTexts.MAP_CONTACTS_ALLIED, empire.empireNameOrName()) : empire.empireNameOrName();
        List<VisibleSystem> known = view.systems().stream()
                .filter(system -> Objects.equals(system.ownerId(), empire.id())).toList();
        if (known.isEmpty()) { return I18n.t(UiTexts.MAP_CONTACTS_UNKNOWN, name); }
        long inSight = known.stream().filter(system -> Objects.equals(system.lastSeenTurn(), view.turn())).count();
        if (inSight > 0) { return I18n.t(UiTexts.MAP_CONTACTS_IN_SIGHT, name, known.size(), inSight); }
        return known.stream().filter(system -> system.lastSeenTurn() != null)
                .max(Comparator.comparingInt(system -> Objects.requireNonNull(system.lastSeenTurn())))
                .map(latest -> I18n.t(UiTexts.MAP_CONTACTS_LAST_SEEN, name, known.size(),
                        Objects.requireNonNull(latest.lastSeenTurn()), latest.name()))
                .orElseGet(() -> I18n.t(UiTexts.MAP_CONTACTS_KNOWN, name, known.size()));
    }
}
