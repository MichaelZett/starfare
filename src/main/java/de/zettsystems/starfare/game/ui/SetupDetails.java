package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.IntegerField;
import de.zettsystems.starfare.game.values.CosmicEvent;
import de.zettsystems.starfare.game.values.RulesetRef;
import de.zettsystems.starfare.game.values.SectorOptions;
import de.zettsystems.starfare.i18n.I18n;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Collapsed details after Galactic Empire (1983): which cosmic events may strike and, in Classic, a round limit with a
 * score. How often events strike follows the chosen randomness. Each rule offers its own events (User 04.12.2026);
 * what the host switched off stays off when the rules change.
 */
final class SetupDetails extends Details {
    static final int DEFAULT_ROUND_LIMIT = 60;
    /** Key of the events switched off in the kept choice. */
    static final String EVENTS_OFF = "eventsOff";
    /** Key of the events switched on in choices kept before the events of K10 existed. */
    static final String LEGACY_EVENTS_ON = "events";
    private static final String NONE = "none";
    private static final Set<CosmicEvent> ADDED_IN_K10 =
            EnumSet.of(CosmicEvent.REINFORCEMENTS, CosmicEvent.PROSPERITY, CosmicEvent.DEFECTION);

    private final CheckboxGroup<CosmicEvent> events = new CheckboxGroup<>(I18n.t(UiTexts.SECTOR_EVENTS_CHOICE));
    private final Checkbox roundLimitEnabled = new Checkbox(I18n.t(UiTexts.SECTOR_ROUND_LIMIT));
    private final IntegerField roundLimit = new IntegerField(I18n.t(UiTexts.SECTOR_ROUND_LIMIT_LAST));
    /** Events the host switched off, also those the current rules do not offer. */
    private final EnumSet<CosmicEvent> switchedOff = EnumSet.noneOf(CosmicEvent.class);
    private RulesetRef rules = RulesetRef.SECTOR_FORCES;

    SetupDetails() {
        super(I18n.t(UiTexts.SETUP_SECTION_DETAILS));
        addClassName("setup-details");
        setId("setup-details");
        events.setId("sector-events");
        events.setItems(offered());
        events.setItemLabelGenerator(SetupDetails::label);
        events.setValue(offered());
        events.setItemEnabledProvider(event -> event != CosmicEvent.PIRATES
                || events.getValue().contains(CosmicEvent.SUPERNOVA));
        com.vaadin.flow.component.shared.Tooltip.forComponent(events).setText(I18n.t(UiTexts.SECTOR_EVENTS_HINT));
        // refreshAll() would rebuild the boxes and drop the selection; only the pirates depend on another box.
        events.addValueChangeListener(change -> {
            EnumSet<CosmicEvent> shownOff = offered();
            shownOff.removeAll(change.getValue());
            switchedOff.removeAll(offered());
            switchedOff.addAll(shownOff);
            events.getDataProvider().refreshItem(CosmicEvent.PIRATES);
        });
        roundLimitEnabled.setId("sector-round-limit-enabled");
        com.vaadin.flow.component.shared.Tooltip.forComponent(roundLimitEnabled).setText(I18n.t(UiTexts.SECTOR_ROUND_LIMIT_HINT));
        roundLimit.setId("sector-round-limit");
        roundLimit.setMin(SectorOptions.MIN_ROUND_LIMIT);
        roundLimit.setMax(SectorOptions.MAX_ROUND_LIMIT);
        roundLimit.setStepButtonsVisible(true);
        roundLimit.setValue(DEFAULT_ROUND_LIMIT);
        roundLimit.setEnabled(false);
        roundLimitEnabled.addValueChangeListener(event -> roundLimit.setEnabled(Boolean.TRUE.equals(event.getValue())));
        Div content = new Div(events, roundLimitEnabled, roundLimit);
        content.addClassName("setup-details-content");
        add(content);
    }

    /** The explanations as helper texts in a tutorial; otherwise only their tooltips remain. */
    void explain(boolean shown) {
        events.setHelperText(shown ? I18n.t(UiTexts.SECTOR_EVENTS_HINT) : null);
        roundLimitEnabled.setHelperText(shown ? I18n.t(UiTexts.SECTOR_ROUND_LIMIT_HINT) : null);
    }

    /** Offers the events of the rules, keeps what was switched off, and the round limit only in Classic. */
    void showRules(RulesetRef chosen) {
        if (chosen.equals(rules)) { return; }
        rules = chosen;
        EnumSet<CosmicEvent> on = offered();
        on.removeAll(switchedOff);
        events.setItems(offered());
        events.setValue(on);
        roundLimitEnabled.setVisible(chosen.usesSectorOptions());
        roundLimit.setVisible(chosen.usesSectorOptions());
    }

    private EnumSet<CosmicEvent> offered() {
        EnumSet<CosmicEvent> offered = EnumSet.noneOf(CosmicEvent.class);
        Arrays.stream(CosmicEvent.values()).filter(event -> event.availableIn(rules)).forEach(offered::add);
        return offered;
    }

    /** Single events only matter when the randomness lets events strike at all. */
    void showEvents(boolean shown) {
        events.setVisible(shown);
    }

    /** Every event that is not switched off; the rules decide which of them can strike. */
    Set<CosmicEvent> chosenEvents() {
        EnumSet<CosmicEvent> chosen = EnumSet.allOf(CosmicEvent.class);
        chosen.removeAll(switchedOff);
        return chosen;
    }

    /**
     * The events switched off, as names joined by commas ({@code none} when every event is on), and the last round, 0
     * without a limit. Keeping what is off lets events added later start switched on.
     */
    Map<String, String> choices() {
        Map<String, String> choices = new LinkedHashMap<>();
        Set<CosmicEvent> off = EnumSet.allOf(CosmicEvent.class);
        off.removeAll(chosenEvents());
        choices.put(EVENTS_OFF, off.isEmpty() ? NONE
                : off.stream().map(CosmicEvent::name).collect(Collectors.joining(",")));
        choices.put("roundLimit", String.valueOf(chosenRoundLimit()));
        return choices;
    }

    /**
     * Kept events and round limit; unknown event names are dropped, a limit out of range keeps the default. A choice
     * kept before 0.5.0 lists the events that were on; the events added since (K10) start switched on there too.
     */
    void recall(Map<String, String> choices) {
        String off = choices.get(EVENTS_OFF);
        String on = choices.get(LEGACY_EVENTS_ON);
        if (off != null) {
            switchOff(named(off));
        } else if (on != null) {
            // Only the classic events of then could be switched off; everything added since starts switched on.
            EnumSet<CosmicEvent> legacyOff = EnumSet.noneOf(CosmicEvent.class);
            Arrays.stream(CosmicEvent.values()).filter(event -> event.availableIn(RulesetRef.SECTOR_FORCES)).forEach(legacyOff::add);
            legacyOff.removeAll(named(on));
            legacyOff.removeAll(ADDED_IN_K10);
            switchOff(legacyOff);
        }
        NewGamePanel.number(choices, "roundLimit").ifPresent(last -> {
            boolean limited = last >= SectorOptions.MIN_ROUND_LIMIT && last <= SectorOptions.MAX_ROUND_LIMIT;
            roundLimitEnabled.setValue(limited);
            if (limited) {
                roundLimit.setValue(last);
            }
        });
    }

    private void switchOff(Set<CosmicEvent> off) {
        switchedOff.clear();
        switchedOff.addAll(off);
        EnumSet<CosmicEvent> on = offered();
        on.removeAll(off);
        events.setValue(on);
    }

    private static EnumSet<CosmicEvent> named(String names) {
        return names.equals(NONE) ? EnumSet.noneOf(CosmicEvent.class)
                : Arrays.stream(names.split(",", -1)).map(name -> NewGamePanel.constant(CosmicEvent.class, name))
                        .flatMap(Optional::stream).collect(Collectors.toCollection(() -> EnumSet.noneOf(CosmicEvent.class)));
    }

    /** The last round of the game, 0 without a limit. */
    int chosenRoundLimit() {
        if (!Boolean.TRUE.equals(roundLimitEnabled.getValue())) {
            return 0;
        }
        Integer last = roundLimit.getValue();
        return last == null ? DEFAULT_ROUND_LIMIT : last;
    }

    static String label(CosmicEvent event) {
        return I18n.t(switch (event) {
            case COSMIC_STORM -> UiTexts.SECTOR_EVENT_STORM;
            case SPACETIME_QUAKE -> UiTexts.SECTOR_EVENT_SPACETIME_QUAKE;
            case DISAPPEARANCE -> UiTexts.SECTOR_EVENT_DISAPPEARANCE;
            case SPACEPORT_QUAKE -> UiTexts.SECTOR_EVENT_SPACEPORT_QUAKE;
            case SUPERNOVA -> UiTexts.SECTOR_EVENT_SUPERNOVA;
            case PIRATES -> UiTexts.SECTOR_EVENT_PIRATES;
            case REINFORCEMENTS -> UiTexts.SECTOR_EVENT_REINFORCEMENTS;
            case PROSPERITY -> UiTexts.SECTOR_EVENT_PROSPERITY;
            case DEFECTION -> UiTexts.SECTOR_EVENT_DEFECTION;
            case INDUSTRIAL_ACCIDENT -> UiTexts.SECTOR_EVENT_INDUSTRIAL_ACCIDENT;
            case STATION_OUTAGE -> UiTexts.SECTOR_EVENT_STATION_OUTAGE;
            case WORMHOLE -> UiTexts.SECTOR_EVENT_WORMHOLE;
            case TECHNOLOGY_BOOST -> UiTexts.SECTOR_EVENT_TECHNOLOGY_BOOST;
        });
    }
}
