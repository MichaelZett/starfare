package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.game.values.EmpireStats;
import de.zettsystems.starfare.game.values.GalaxyExtent;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.PlayerViewState;
import de.zettsystems.starfare.game.values.RoundStatus;
import de.zettsystems.starfare.game.values.SkyMarks;
import de.zettsystems.starfare.game.values.VisibleSystem;
import de.zettsystems.starfare.style.HtmlAttributes;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** User 07.12.2026: the empires met show in the header, each with what the map knows of it. */
class EmpireContactsTest {
    private static final Player ME = new Player(1, "Ich", false, "#56b4e9");
    private static final Player RED = new Player(2, "Rot", true, "#d55e00");
    private static final Player GREEN = new Player(3, "Grün", true, "#009e73");
    private static final Player UNMET = new Player(4, "Fremd", true, "#cc79a7");

    @Test
    void eachEmpireMetGetsADotAndALineInTheTooltip() {
        PlayerViewState view = view(Set.of(2, 3), Set.of(3),
                system(10, "Cadia", 2, 15), system(11, "Rannoch", 3, 17), system(12, "Hidden", 4, 17));
        EmpireContacts contacts = new EmpireContacts(() -> { });

        contacts.update(view);

        assertThat(contacts.getElement().getProperty(HtmlAttributes.TITLE)).isEqualTo("""
                Getroffene Reiche
                Grün (verbündet): 1 System bekannt, 1 in Sicht
                Rot: 1 System bekannt, zuletzt gesehen in Runde 15 bei Cadia""");
        assertThat(contacts.getChildren().flatMap(com.vaadin.flow.component.Component::getChildren)
                .filter(child -> child.hasClassName("app-header-contact")).count()).isEqualTo(2);
    }

    @Test
    void anEmpireWithoutKnownSystemsSaysSo() {
        assertThat(EmpireContacts.line(view(Set.of(2), Set.of()), RED)).isEqualTo("Rot: kein System bekannt");
    }

    @Test
    void nobodyMetYetShowsZeroAndAClickOpensTheDiplomacy() {
        AtomicInteger opened = new AtomicInteger();
        EmpireContacts contacts = new EmpireContacts(opened::incrementAndGet);

        contacts.update(view(Set.of(), Set.of()));

        assertThat(contacts.getElement().getProperty(HtmlAttributes.TITLE))
                .isEqualTo("Getroffene Reiche\nNoch kein Reich getroffen");
        com.vaadin.flow.component.ComponentUtil.fireEvent(contacts,
                new com.vaadin.flow.component.ClickEvent<>(contacts));
        assertThat(opened).hasValue(1);
    }

    private static VisibleSystem system(int id, String name, @Nullable Integer owner, int lastSeen) {
        return new VisibleSystem(id, name, 0, 0, owner, 5, 2, false, null, lastSeen, true, null, List.of());
    }

    private static PlayerViewState view(Set<Integer> met, Set<Integer> allies, VisibleSystem... systems) {
        return new PlayerViewState(17, List.of(ME, RED, GREEN, UNMET), List.of(systems), List.of(), null, false, null,
                List.of(), List.of(), EmpireStats.NONE, Set.of(), false, RoundStatus.NONE, null, SkyMarks.NONE,
                GalaxyExtent.LEGACY, List.of(), allies, met);
    }
}
