package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.IntegerField;
import de.zettsystems.starfare.economy.values.EconomyRules;
import de.zettsystems.starfare.economy.values.ExpansionPolicy;
import de.zettsystems.starfare.economy.values.IndustryView;
import de.zettsystems.starfare.economy.values.ProductionCommit;
import de.zettsystems.starfare.economy.values.ProductionInputs;
import de.zettsystems.starfare.economy.values.ProductionPlanPreview;
import de.zettsystems.starfare.game.ui.TutorialHints;
import de.zettsystems.starfare.game.ui.UiTexts;
import de.zettsystems.starfare.game.values.RelocationAdjustment;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.HtmlAttributes;
import de.zettsystems.starfare.economy.values.AllocationSplit;
import java.util.Optional;

/**
 * The expansion plan of a system as a share of its capacity, without a separate apply step: by default the
 * empire's share, else an own one, optionally only up to a target capacity. Number fields, the box and the
 * target save immediately; the slider saves when released and only previews while dragged. The empire's
 * share is set here as well and applies to every system that follows it, also to systems conquered later.
 * Shipbuilding always receives the rest of the capacity.
 */
public final class ProductionEditor extends Div {
    private static final String VALUE = "element.value";
    private static final String PERCENT = "%";
    /** Below the target: which capacity the target starts from and how the map shows it. */
    static final String TARGET_HINT_CLASS = "production-target-hint";
    private static final int FIELD_CONTROL = 0;
    private static final int SLIDER_CONTROL = 1;
    private static final int EMPIRE_CONTROL = 2;
    private static final int TARGET_CONTROL = 3;
    private static final int EMPIRE_SLIDER_CONTROL = 4;
    private ProductionInputs.Input input;
    private IndustryPanel.Actions actions;
    private final IntegerField empire = new IntegerField();
    private final Input empireSlider = new Input();
    private final Checkbox followEmpire = new Checkbox();
    private final IntegerField amount = new IntegerField();
    private final Input slider = new Input();
    private final IntegerField target = new IntegerField();
    private final Span targetHint = new Span();
    private final Span result = new Span();
    private final Div notes = new Div();
    private final Span status = new Span();
    private boolean updating;

    public ProductionEditor(ProductionInputs.Input input, IndustryPanel.Actions actions, TutorialHints hints) {
        this.input = input; this.actions = actions;
        addClassName("production-editor");
        empire.setId(IndustryPanel.EMPIRE_SHARE_ID);
        percentField(empire, I18n.t(ProductionKeys.EMPIRE_SHARE));
        followEmpire.setId(IndustryPanel.FOLLOW_EMPIRE_ID);
        // The empire's share gets a slider like the system's own share: quick by dragging, +/- to fine-tune.
        shareSlider(empireSlider, I18n.t(ProductionKeys.EMPIRE_SHARE));
        empireSlider.setId(IndustryPanel.EMPIRE_SLIDER_ID);
        String label = I18n.t(ProductionKeys.EXPANSION);
        amount.setId(IndustryPanel.ALLOCATION_ID);
        percentField(amount, label);
        shareSlider(slider, label);
        target.setId(IndustryPanel.TARGET_ID);
        target.setMax(EconomyRules.MAX_CAPACITY); target.setStepButtonsVisible(true); target.setClearButtonVisible(true);
        target.setPlaceholder(I18n.t(ProductionKeys.TARGET_NONE));
        target.setAriaLabel(I18n.t(ProductionKeys.TARGET));
        listen();
        // The empire's share applies to every following system; set apart so it does not read as this system's.
        // Its explanation is a tooltip, and a hint only in a tutorial (User 04.12.2026).
        empire.setTooltipText(I18n.t(ProductionKeys.EMPIRE_SHARE_HINT));
        Div empireRow = new Div(row(new Span(I18n.t(ProductionKeys.EMPIRE_SHARE)), empire, empireSlider));
        hints.hint(TutorialHints.PRODUCTION_EMPIRE, I18n.t(ProductionKeys.EMPIRE_SHARE_HINT)).ifPresent(hint -> {
            hint.addClassName("production-empire-hint");
            empireRow.add(hint);
        });
        empireRow.addClassName("production-empire");
        Div row = row(new Span(label), amount, slider);
        Div targetRow = row(new Span(I18n.t(ProductionKeys.TARGET)), target);
        // Step buttons and the clear button leave too little room for two digits in the narrow column.
        targetRow.addClassName("production-target-row");
        targetHint.addClassName(TARGET_HINT_CLASS);
        result.addClassName(IndustryPanel.RESULT_CLASS);
        notes.addClassName("production-notes");
        status.addClassName("production-save-status");
        status.getElement().setAttribute(HtmlAttributes.ARIA_LIVE, "polite");
        add(empireRow, followEmpire, row, targetRow);
        hints.hint(TutorialHints.PRODUCTION_TARGET, targetHint).ifPresent(this::add);
        add(result, notes, status);
        sync();
        restoreFocus();
    }

    /**
     * Shows another system, or the same one after an update, in this editor instead of a new one: a new editor's
     * checkbox reports its first state as an extra request (platform measurement 07.12.2026).
     */
    public void show(ProductionInputs.Input shown, IndustryPanel.Actions shownActions) {
        input = shown;
        actions = shownActions;
        sync();
        restoreFocus();
    }

    private static Div row(com.vaadin.flow.component.Component... parts) {
        Div row = new Div(parts);
        row.addClassName("production-allocation-row");
        return row;
    }

    private static void shareSlider(Input range, String label) {
        range.setType("range");
        range.getElement().setAttribute(HtmlAttributes.MIN, "0");
        range.getElement().setAttribute(HtmlAttributes.MAX, String.valueOf(ExpansionPolicy.MAX_SHARE));
        range.getElement().setAttribute(HtmlAttributes.STEP, "5");
        range.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, label);
    }

    private static void percentField(IntegerField field, String label) {
        field.setMin(0); field.setMax(ExpansionPolicy.MAX_SHARE); field.setStepButtonsVisible(true);
        field.setSuffixComponent(new Span(PERCENT));
        field.setAriaLabel(label);
    }

    private void listen() {
        listenToPlan();
        listenToShare();
        track(amount, FIELD_CONTROL); track(empire, EMPIRE_CONTROL); track(target, TARGET_CONTROL);
        slider.getElement().addEventListener("focus", _ -> input.focus(SLIDER_CONTROL));
        slider.getElement().addEventListener("blur", _ -> input.focus(null));
        empireSlider.getElement().addEventListener("focus", _ -> input.focus(EMPIRE_SLIDER_CONTROL));
        empireSlider.getElement().addEventListener("blur", _ -> input.focus(null));
    }

    /** The empire's share, the box "like the empire" and the target. */
    private void listenToPlan() {
        empire.addValueChangeListener(event -> {
            if (!updating && event.isFromClient() && event.getValue() != null) { saveEmpire(event.getValue()); }
        });
        // Dragging only moves the number; letting go saves the share for the whole empire once.
        empireSlider.getElement().addEventListener("input", event -> {
            if (!updating) { empire.setValue(event.getEventData().path(VALUE).asInt()); }
        }).addEventData(VALUE);
        empireSlider.getElement().addEventListener("change", event -> {
            if (!updating) { saveEmpire(event.getEventData().path(VALUE).asInt()); }
        }).addEventData(VALUE);
        followEmpire.addValueChangeListener(event -> {
            if (!updating && event.isFromClient()) { input.followEmpire(event.getValue()); save(); }
        });
        target.addValueChangeListener(event -> {
            if (!updating && event.isFromClient()) { input.target(event.getValue()); save(); }
        });
    }

    /** The system's own share: the number saves at once, the slider previews while dragged. */
    private void listenToShare() {
        amount.addValueChangeListener(event -> {
            if (!updating && event.isFromClient() && event.getValue() != null) { input.share(event.getValue()); save(); }
        });
        slider.getElement().addEventListener("input", event -> {
            if (!updating) { input.share(event.getEventData().path(VALUE).asInt()); sync(); }
        }).addEventData(VALUE);
        slider.getElement().addEventListener("change", event -> {
            if (!updating) { input.share(event.getEventData().path(VALUE).asInt()); save(); }
        }).addEventData(VALUE);
    }

    private void track(IntegerField field, int control) {
        field.getElement().addEventListener("focusin", _ -> input.focus(control));
        field.getElement().addEventListener("focusout", _ -> input.focus(null));
    }

    private void restoreFocus() {
        Integer control = input.focus();
        if (control == null) { return; }
        switch (control) {
            case FIELD_CONTROL -> amount.focus();
            case EMPIRE_CONTROL -> empire.focus();
            case TARGET_CONTROL -> target.focus();
            case EMPIRE_SLIDER_CONTROL -> empireSlider.focus();
            default -> slider.focus();
        }
    }

    /** Saves the complete current plan once; an unchanged or refused plan shows the stored one. */
    private void save() {
        if (!input.changed()) { sync(); return; }
        ProductionCommit saved = actions.commit().apply(input.policy());
        if (saved.accepted()) { input.accepted(saved.relocations()); } else { input.rejected(); }
        sync();
    }

    /** The empire's share changes every system that follows it; the map shows the new splits after the save. */
    private void saveEmpire(int share) {
        if (share == input.industry().empireShare()) { return; }
        actions.empire().accept(Math.clamp(share, 0, ExpansionPolicy.MAX_SHARE));
    }

    private void sync() {
        updating = true;
        IndustryView industry = input.industry();
        ExpansionPolicy policy = input.policy();
        // At the maximum capacity nothing can be expanded, so the plan is fixed.
        boolean open = !industry.atMaximum();
        int share = policy.effectiveShare(industry.empireShare());
        empire.setValue(industry.empireShare());
        empireSlider.setValue(String.valueOf(industry.empireShare()));
        followEmpire.setLabel(I18n.t(ProductionKeys.FOLLOW_EMPIRE, industry.empireShare()));
        followEmpire.setValue(policy.followsEmpire());
        amount.setValue(share);
        slider.setValue(String.valueOf(share));
        target.setMin(industry.capacity() + 1);
        target.setValue(policy.target());
        followEmpire.setEnabled(open);
        amount.setEnabled(open && !policy.followsEmpire()); slider.setEnabled(open && !policy.followsEmpire());
        target.setEnabled(open);
        // The map shows ships and expansion points, not the capacity the target refers to (feedback 02.12.2026).
        AllocationSplit split = input.allocation();
        String explanation = I18n.t(ProductionKeys.TARGET_HINT, industry.capacity() + 1, industry.capacity(),
                split.ships(), split.expansion());
        targetHint.setText(explanation);
        target.setTooltipText(open ? explanation : null);
        targetHint.getParent().ifPresent(hint -> hint.setVisible(open));
        updating = false;
        renderResult(); renderStatus();
    }

    private void renderStatus() {
        status.removeAll();
        switch (input.status()) {
            case SAVED -> {
                status.add(new Span(I18n.t(ProductionKeys.SAVED)));
                input.relocations().forEach(adjustment -> status.add(new Span(relocation(adjustment))));
            }
            case NOT_SAVED -> {
                Span warning = new Span(I18n.t(ProductionKeys.NOT_SAVED)); warning.addClassName("production-warning");
                status.add(warning);
            }
            case NONE -> { /* nothing to report; the status line is hidden below */ }
        }
        status.setVisible(input.status() != ProductionInputs.Status.NONE);
    }

    static String relocation(RelocationAdjustment adjustment) {
        return adjustment.removed()
                ? I18n.t(ProductionKeys.RELOCATION_REMOVED, adjustment.toSystem(), adjustment.before())
                : I18n.t(ProductionKeys.RELOCATION_SHORTENED, adjustment.toSystem(), adjustment.before(), adjustment.after());
    }

    private void renderResult() {
        notes.removeAll();
        // The shown industry can lag behind a just accepted save until the server update arrives.
        boolean shown = input.allocation().equals(AllocationSplit.saved(input.industry()));
        Optional<ProductionPlanPreview> forecast = shown ? Optional.empty() : actions.preview().apply(input.policy());
        if (!shown && forecast.isEmpty()) {
            result.setText(IndustryPanel.result(input.industry()));
            note(I18n.t(ProductionKeys.INVALID), true);
        } else {
            IndustryView after = forecast.map(ProductionPlanPreview::industry).orElse(input.industry());
            result.setText(IndustryPanel.result(after));
            // A saved shortage stands with the system's relocations; here only what the unsaved plan would cause.
            if (forecast.isPresent() && after.deliveryBottleneck()) {
                note(I18n.t(UiTexts.UX_DELIVERY_SHORTAGE, after.nextDelivery(), after.plannedDelivery()), true);
            }
            forecast.ifPresent(plan -> plan.relocations().forEach(adjustment -> note(relocation(adjustment), false)));
        }
        notes.setVisible(notes.getChildren().findAny().isPresent());
    }

    private void note(String text, boolean warning) {
        Span label = new Span(text); label.addClassName(warning ? "production-warning" : "production-relocation"); notes.add(label);
    }
}
