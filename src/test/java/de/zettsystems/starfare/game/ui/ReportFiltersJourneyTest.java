package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.report.values.CosmicNews;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.report.values.TurnReport;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The report's filters stay the same components while the player ticks them (platform measurement 07.12.2026: a
 * rebuilt checkbox reports its first state as an extra request); the fold stays open meanwhile.
 */
class ReportFiltersJourneyTest extends AbstractMapJourneyTest {

    @Test
    void tickingAFilterKeepsTheFoldAndItsBoxes() {
        email = loginAsNewPlayer("Report Reader");
        account = String.valueOf(accounts.findByEmail(email).orElseThrow().id());
        id = games.newGame(GameSetup.defaults(), account, "Filters");
        player = games.joinGame(id, account, "Report Reader", "Filter Empire").orElseThrow();
        assertThat(games.startGame(id)).isTrue();
        int seat = player;
        registry.writeState(id, state -> {
            StarSystem home = state.systems().stream().filter(system -> Integer.valueOf(seat).equals(system.ownerId()))
                    .findFirst().orElseThrow();
            state.reports().put(seat, new TurnReport(state.turn(), List.of(), List.of(
                    new TurnEvent.Production(seat, home.id(), home.name(), 4),
                    TurnEvent.Cosmic.news(CosmicNews.STORM))));
            state.nextTurn();
            return null;
        });
        openMap();
        selectTab("Bericht");
        Details fold = find(Details.class).withClassName("report-filter-details").single();
        fold.setOpened(true);
        Checkbox production = box("Produktion");
        assertThat(production.getLabel()).endsWith("(1)");
        assertThat(find(Checkbox.class).withClassName("report-filter-item").all())
                .filteredOn(box -> !box.hasClassName(ReportFilters.UNUSED_CLASS)).hasSize(6);
        int cards = find(Div.class).withClassName("event-card").all().size();

        test(production).click();

        assertThat(find(Div.class).withClassName("event-card").all()).hasSize(cards - 1);
        assertThat(find(Details.class).withClassName("report-filter-details").single()).isSameAs(fold);
        assertThat(fold.isOpened()).isTrue();
        assertThat(box("Produktion")).isSameAs(production);
        assertThat(production.getValue()).isFalse();

        test(production).click();
        assertThat(find(Div.class).withClassName("event-card").all()).hasSize(cards);

        @SuppressWarnings("unchecked")
        ComboBox<Double> speed = find(ComboBox.class).withCaption(I18n.t(UiTexts.BATTLE_REPLAY_SPEED)).single();
        test(speed).selectItem(I18n.t(UiTexts.BATTLE_REPLAY_OFF));

        assertThat(BattlePresentationPreference.speed(true)).as("the choice outlasts the report").isZero();
        assertThat(find(ComboBox.class).withCaption(I18n.t(UiTexts.BATTLE_REPLAY_SPEED)).single()).isSameAs(speed);
        assertThat(speed.getValue()).isZero();
    }

    private Checkbox box(String label) {
        return find(Checkbox.class).withClassName("report-filter-item").all().stream()
                .filter(box -> box.getLabel().startsWith(label)).findFirst().orElseThrow();
    }
}
