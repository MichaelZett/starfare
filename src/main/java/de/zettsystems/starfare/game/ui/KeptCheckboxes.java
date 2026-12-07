package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.shared.Registration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The checkboxes of the map's dialogs, one per purpose and browser tab, kept between dialogs. A new checkbox reports
 * its first state as an extra request, and Vaadin registers that listener without a filter, so only an element the
 * browser already has stays quiet (platform measurement 07.12.2026). Between dialogs the boxes wait in this invisible
 * holder on the map: taken out for a whole round trip, the browser would build them anew.
 */
final class KeptCheckboxes extends Div {
    private final Map<String, Kept> boxes = new HashMap<>();

    KeptCheckboxes() {
        addClassName("kept-checkboxes");
        setVisible(false);
        addAttachListener(event -> ComponentUtil.setData(event.getUI(), KeptCheckboxes.class, this));
        addDetachListener(event -> {
            if (ComponentUtil.getData(event.getUI(), KeptCheckboxes.class) == this) {
                ComponentUtil.setData(event.getUI(), KeptCheckboxes.class, null);
            }
        });
    }

    /**
     * The checkbox for {@code purpose}, cleared of what its last dialog set (listeners, label, tooltip, classes,
     * visibility, enabled state) and set to {@code value} before any new listener is added. Without a map, a new one.
     * The dialog takes it back with {@link #returnAfter}.
     */
    static Checkbox take(String purpose, boolean value) {
        KeptCheckboxes holder = current();
        Checkbox box = holder == null ? new Checkbox() : holder.boxes.computeIfAbsent(purpose, _ -> new Kept()).cleared();
        box.setValue(value);
        return box;
    }

    /** Puts the boxes back into the holder once the dialog has closed, in the request that removes the dialog. */
    static void returnAfter(Dialog dialog, Checkbox... used) {
        KeptCheckboxes holder = current();
        if (holder == null) { return; }
        dialog.addClosedListener(_ -> {
            for (Checkbox box : used) {
                if (box instanceof Kept) { holder.add(box); }
            }
        });
    }

    private static @Nullable KeptCheckboxes current() {
        UI ui = UI.getCurrent();
        KeptCheckboxes holder = ui == null ? null : ComponentUtil.getData(ui, KeptCheckboxes.class);
        return holder != null && holder.isAttached() ? holder : null;
    }

    /** A checkbox that knows its value listeners, so the next dialog starts without the last one's. */
    private static final class Kept extends Checkbox {
        /** Null while {@link Checkbox} constructs itself: its own listeners stay. */
        private @Nullable List<Registration> listeners;

        Kept() {
            listeners = new ArrayList<>();
        }

        @Override
        public Registration addValueChangeListener(
                ValueChangeListener<? super ComponentValueChangeEvent<Checkbox, Boolean>> listener) {
            Registration registration = super.addValueChangeListener(listener);
            List<Registration> dialogs = listeners;
            if (dialogs != null) { dialogs.add(registration); }
            return registration;
        }

        Kept cleared() {
            List<Registration> dialogs = listeners;
            if (dialogs != null) {
                dialogs.forEach(Registration::remove);
                dialogs.clear();
            }
            setLabel("");
            setTooltipText(null);
            getClassNames().clear();
            setVisible(true);
            setEnabled(true);
            return this;
        }
    }
}
