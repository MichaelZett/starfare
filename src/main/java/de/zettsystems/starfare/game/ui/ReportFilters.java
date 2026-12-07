package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import de.zettsystems.starfare.i18n.I18n;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleConsumer;

/**
 * The report's event filters and the battle presentation speed, built once per map and only updated with each report.
 * A rebuilt checkbox or combo box reports its first state as an extra request, and the checkbox's listeners cannot be
 * filtered (platform measurement 07.12.2026). Kept, the fold also stays open while the player ticks several filters.
 */
final class ReportFilters {

    /** The filterable kinds of report events, in the order the fold lists them. */
    enum EventCategory {
        COALITION(UiTexts.COALITION_FILTER),
        PRODUCTION(UiTexts.ROUND_FILTER_PRODUCTION),
        REINFORCEMENT(UiTexts.ROUND_FILTER_REINFORCEMENT),
        BATTLE_WON(UiTexts.ROUND_FILTER_BATTLE_WON),
        BATTLE_LOST(UiTexts.ROUND_FILTER_BATTLE_LOST),
        SYSTEM_LOST(UiTexts.ROUND_FILTER_SYSTEM_LOST),
        DEFENSE_HELD(UiTexts.ROUND_FILTER_DEFENSE_HELD);

        private final String label;

        EventCategory(String label) {
            this.label = label;
        }
    }

    static final String UNUSED_CLASS = "report-filter-unused";
    private final Set<EventCategory> enabled;
    private final Map<EventCategory, Checkbox> boxes = new EnumMap<>(EventCategory.class);
    private final Span summary = new Span();
    private final ComboBox<Double> speed = new ComboBox<>(I18n.t(UiTexts.BATTLE_REPLAY_SPEED));
    private final Details details;

    /**
     * @param enabled  the shown categories, changed here when the player ticks a box
     * @param onFilter after a box was ticked or cleared
     * @param onSpeed  the presentation speed the player chose, 0 for none
     */
    ReportFilters(Set<EventCategory> enabled, Runnable onFilter, DoubleConsumer onSpeed) {
        this.enabled = enabled;
        VerticalLayout options = new VerticalLayout();
        options.setPadding(false);
        options.setSpacing(false);
        options.addClassName("report-filter-options");
        for (EventCategory category : EventCategory.values()) {
            Checkbox box = new Checkbox();
            box.addClassName("report-filter-item");
            box.addValueChangeListener(event -> {
                if (!event.isFromClient()) { return; }
                if (Boolean.TRUE.equals(event.getValue())) { enabled.add(category); } else { enabled.remove(category); }
                onFilter.run();
            });
            boxes.put(category, box);
            options.add(box);
        }
        speed.setItems(0.5, 1.0, 1.5, 2.0, 0.0);
        speed.setItemLabelGenerator(value -> value == 0 ? I18n.t(UiTexts.BATTLE_REPLAY_OFF) : value + "×");
        speed.addValueChangeListener(event -> {
            if (event.isFromClient() && event.getValue() != null) { onSpeed.accept(event.getValue()); }
        });
        options.add(speed);
        details = new QuietDetails(summary, options);
        details.addClassName("report-filter-details");
    }

    /**
     * The fold for this report: each box with its count, the coalition filter only when the report has a coalition
     * battle.
     */
    Details update(Map<EventCategory, Long> counts, boolean hasCoalition, double presentationSpeed) {
        boxes.forEach((category, box) -> {
            box.setLabel(I18n.t(category.label) + " (" + counts.getOrDefault(category, 0L) + ")");
            box.setValue(enabled.contains(category));
            // Hidden by a class, not setVisible: Vaadin sends nothing to an invisible box, so its value would only
            // arrive when shown, and the box would report it back as an extra request.
            box.setClassName(UNUSED_CLASS, !hasCoalition && category == EventCategory.COALITION);
        });
        speed.setValue(presentationSpeed);
        summary.setText(I18n.t(UiTexts.ROUND_FILTER_SUMMARY,
                enabled.stream().filter(category -> hasCoalition || category != EventCategory.COALITION).count(),
                EventCategory.values().length - (hasCoalition ? 0 : 1)));
        return details;
    }
}
