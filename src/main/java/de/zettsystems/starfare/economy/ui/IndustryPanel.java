package de.zettsystems.starfare.economy.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.economy.values.EconomyRules;
import de.zettsystems.starfare.economy.values.ExpansionPolicy;
import de.zettsystems.starfare.economy.values.IndustryView;
import de.zettsystems.starfare.economy.values.ProductionCommit;
import de.zettsystems.starfare.economy.values.ProductionInputs;
import de.zettsystems.starfare.economy.values.ProductionPlanPreview;
import de.zettsystems.starfare.game.ui.TutorialHints;
import de.zettsystems.starfare.game.ui.UiTexts;
import de.zettsystems.starfare.i18n.I18n;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Capacity, the expansion share and one line with its result. Editable before the round is
 * submitted, where every completed change is saved at once; afterwards only the result is shown.
 */
public final class IndustryPanel extends Div {
    private static final long serialVersionUID = 1L;
    /** The system's share in percent. */
    public static final String ALLOCATION_ID = "industry-expansion";
    public static final String EMPIRE_SHARE_ID = "industry-empire-share";
    public static final String EMPIRE_SLIDER_ID = "industry-empire-slider";
    public static final String FOLLOW_EMPIRE_ID = "industry-follow-empire";
    public static final String TARGET_ID = "industry-target";
    static final String RESULT_CLASS = "production-result";
    /** Preview and save of one system's plan, and the save of the empire's share. */
    public record Actions(Function<ExpansionPolicy, Optional<ProductionPlanPreview>> preview,
                          Function<ExpansionPolicy, ProductionCommit> commit, IntConsumer empire) { }
    public IndustryPanel(IndustryView industry, boolean editable, Actions actions) {
        this(industry, editable, actions, new ProductionInputs().forSystem(0, 0, industry), TutorialHints.NONE);
    }

    public IndustryPanel(IndustryView industry, boolean editable, Actions actions, ProductionInputs.Input input,
                         TutorialHints hints) {
        this(industry, editable ? new ProductionEditor(input, actions, hints) : null);
    }

    /** With the editor the caller keeps across rebuilds, already showing this system; without one, the result only. */
    public IndustryPanel(IndustryView industry, @Nullable ProductionEditor editor) {
        addClassName("industry-panel");
        add(new H3(I18n.t(UiTexts.ECONOMY_TITLE)),
                new Span(I18n.t(UiTexts.ECONOMY_CAPACITY, industry.capacity(), EconomyRules.MAX_CAPACITY)));
        if (editor != null) {
            add(editor);
        } else {
            Span result = new Span(result(industry));
            result.addClassName(RESULT_CLASS);
            add(result);
        }
    }

    /** One shortened or removed relocation, as the save confirmation names it. */
    public static String relocation(de.zettsystems.starfare.game.values.RelocationAdjustment adjustment) {
        return ProductionEditor.relocation(adjustment);
    }

    /** Ships per round, expansion progress after the next round and the rounds until the level completes. */
    static String result(IndustryView industry) {
        if (industry.atMaximum()) { return I18n.t(ProductionKeys.RESULT_MAXIMUM, industry.shipbuilding()); }
        int rounds = industry.turnsToExpansion();
        return rounds > 0
                ? I18n.t(ProductionKeys.RESULT_ROUNDS, industry.shipbuilding(), industry.nextProgress(), industry.expansionCost(), rounds)
                : I18n.t(ProductionKeys.RESULT, industry.shipbuilding(), industry.nextProgress(), industry.expansionCost());
    }
}
