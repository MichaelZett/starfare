package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.i18n.I18n;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The guided first moves of a tutorial, next to the button that ends the round: choose an own system, choose the
 * target, then plan more or submit. It follows what the player is doing and says only the next step. Each step is a
 * tutorial hint of its own ({@link TutorialHints}): the player may hide it for this game. Only a tutorial shows it:
 * in a normal game the idea for a move has to come from the player.
 */
final class TutorialGuide extends Div {

    /** The next step of a round. */
    enum Step {
        CHOOSE_SOURCE(UiTexts.TUTORIAL_GUIDE_SOURCE),
        CHOOSE_TARGET(UiTexts.TUTORIAL_GUIDE_TARGET),
        SUBMIT(UiTexts.TUTORIAL_GUIDE_SUBMIT);

        private final String textKey;

        Step(String textKey) {
            this.textKey = textKey;
        }

        String hintKey() {
            return TutorialHints.GUIDE_PREFIX + name().toLowerCase(Locale.ROOT);
        }
    }

    /** What the seated player of a tutorial can do next; nothing while the round is locked or submitted. */
    record Situation(boolean tutorial, boolean locked, boolean submitted, boolean sourceChosen, int plannedOrders) {
    }

    private final Span text = new Span();

    TutorialGuide() {
        addClassName("tutorial-guide");
        text.addClassName("tutorial-guide-text");
        add(text);
        setVisible(false);
    }

    static @Nullable Step step(Situation situation, TutorialHints hints) {
        if (!situation.tutorial() || situation.locked() || situation.submitted()) {
            return null;
        }
        Step step;
        if (situation.sourceChosen()) {
            step = Step.CHOOSE_TARGET;
        } else {
            step = situation.plannedOrders() > 0 ? Step.SUBMIT : Step.CHOOSE_SOURCE;
        }
        return hints.shows(step.hintKey()) ? step : null;
    }

    void show(Situation situation, TutorialHints hints) {
        Step step = step(situation, hints);
        setVisible(step != null);
        removeAll();
        if (step != null) {
            text.setText(I18n.t(step.textKey));
            getElement().setAttribute("data-step", step.name().toLowerCase(Locale.ROOT));
            add(text, hints.dismissBox(step.hintKey(), this));
        }
    }
}
