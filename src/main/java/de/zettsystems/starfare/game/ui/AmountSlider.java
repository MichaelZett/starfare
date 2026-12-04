package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.data.value.ValueChangeMode;
import de.zettsystems.starfare.style.HtmlAttributes;

/**
 * A range slider beside a number field for ship amounts: the slider sets large amounts quickly, the field's step
 * buttons fine-tune them (User 04.12.2026). Both show the same value; the field stays the one the plan reads.
 */
final class AmountSlider {
    static final String CLASS_NAME = "amount-slider";

    private AmountSlider() {
    }

    /** A slider from {@code min} to {@code max} that follows {@code field} and sets it while dragged. */
    static Input bind(IntegerField field, int min, int max, String ariaLabel) {
        Input slider = new Input(ValueChangeMode.EAGER);
        slider.setType("range");
        slider.addClassName(CLASS_NAME);
        slider.getElement().setAttribute(HtmlAttributes.MIN, String.valueOf(min));
        slider.getElement().setAttribute(HtmlAttributes.MAX, String.valueOf(max));
        slider.getElement().setAttribute(HtmlAttributes.STEP, "1");
        slider.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, ariaLabel);
        slider.setValue(String.valueOf(clamp(field.getValue(), min, max)));
        slider.addValueChangeListener(event -> {
            if (!event.isFromClient()) { return; }
            int dragged = parse(event.getValue(), min);
            field.setValue(clamp(dragged, min, max));
        });
        field.addValueChangeListener(event -> {
            Integer typed = event.getValue();
            if (typed != null) { slider.setValue(String.valueOf(clamp(typed, min, max))); }
        });
        return slider;
    }

    private static int parse(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException _) {
            return fallback;
        }
    }

    private static int clamp(Integer value, int min, int max) {
        return value == null ? max : Math.clamp(value, min, max);
    }
}
