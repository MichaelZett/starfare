package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.i18n.I18n;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The tutorial hints a seated player of a tutorial still sees. Each hint has a stable key; ticking "do not show this
 * hint again" hides it for this player in this game only (platform guideline, pillar 3 tutorial). A hint that is
 * reworded in substance gets a new key, so that it shows again. Outside a tutorial nothing shows.
 */
record TutorialHints(boolean active, Set<String> dismissed, Consumer<String> dismiss) {
    static final TutorialHints NONE = new TutorialHints(false, Set.of(), _ -> { });
    static final String CLASS_NAME = "tutorial-hint";

    static final String GUIDE_PREFIX = "guide.";
    static final String WALKTHROUGH_WAITING = "walkthrough.waiting";
    static final String EXTENDED_PRODUCTION = "extended.production";
    static final String EXTENDED_RANGE = "extended.range";
    static final String EXTENDED_ALLIANCES = "extended.alliances";

    TutorialHints {
        dismissed = Set.copyOf(dismissed);
    }

    boolean shows(String key) {
        return active && !dismissed.contains(key);
    }

    /** The hint with its own "do not show again" box, or nothing when the player hid it or plays no tutorial. */
    Optional<Div> hint(String key, String text) {
        if (!shows(key)) {
            return Optional.empty();
        }
        Div hint = new Div();
        hint.addClassName(CLASS_NAME);
        hint.getElement().setAttribute("data-hint", key);
        Span body = new Span(text);
        body.addClassName("tutorial-hint-text");
        hint.add(body, dismissBox(key, hint));
        return Optional.of(hint);
    }

    /** The box that hides one hint for good in this game; {@code owner} disappears at once. */
    Checkbox dismissBox(String key, com.vaadin.flow.component.Component owner) {
        Checkbox never = new Checkbox(I18n.t(UiTexts.TUTORIAL_HINT_DISMISS));
        never.addClassName("tutorial-hint-dismiss");
        never.addValueChangeListener(event -> {
            if (Boolean.TRUE.equals(event.getValue())) {
                owner.setVisible(false);
                dismiss.accept(key);
            }
        });
        return never;
    }
}
