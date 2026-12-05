package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.server.communication.UidlWriter;
import de.zettsystems.starfare.game.values.GalaxyLayout;
import de.zettsystems.starfare.game.values.GalaxySize;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.RulesetRef;
import java.util.Objects;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Budget of the answer to one click on the map (0.7.0). Choosing a foreign system as the target of a joint attack
 * only redraws the arrival badges; before, the whole map with every tooltip went out again: in the extended rules
 * on a large galaxy 82 instead of 11 KB per click (platform measurement 04.12.2026, round trip 37 to 76 ms).
 */
class MapClickAnswerSizeTest extends AbstractMapJourneyTest {

    @Test
    void clickingAForeignSystemSendsOnlyItsDetailsAndTheArrivalBadges() {
        email = loginAsNewPlayer("Budget");
        account = String.valueOf(accounts.findByEmail(email).orElseThrow().id());
        var setup = GameSetup.defaults().seatPlayers(1, 3).chooseGalaxy(GalaxySize.LARGE.systems(), GalaxyLayout.EVEN)
                .selectRuleset(RulesetRef.EXTENDED);
        id = games.newGame(setup, account, "Budget");
        player = games.joinGame(id, account, "P", "E").orElseThrow();
        assertThat(games.startGame(id)).isTrue();
        reviewGames.startSeen(id, account);
        openMap();
        UI ui = UI.getCurrent();
        answer(ui);
        var own = view().systems().stream().filter(system -> Objects.equals(system.ownerId(), player)).toList();
        var foreign = view().systems().stream().filter(system -> !Objects.equals(system.ownerId(), player)).toList();
        click(mapSystem(own.getFirst().name()));
        answer(ui);

        click(mapSystem(foreign.get(0).name()));
        assertThat(answer(ui)).as("first foreign system").isLessThan(30_000);
        click(mapSystem(foreign.get(1).name()));
        assertThat(answer(ui)).as("another foreign system").isLessThan(30_000);
        assertThat(find(Div.class).withClassName("sys-arrival").all()).as("the new target's arrival badges").isNotEmpty();
    }

    private static void click(Div dot) { ComponentUtil.fireEvent(dot, new ClickEvent<>(dot)); }

    /** Size of the answer the browser would receive now; writing it also clears the pending changes. */
    private static int answer(UI ui) {
        return new UidlWriter().createUidl(ui, false, true).toString().length();
    }
}
