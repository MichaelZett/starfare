package de.zettsystems.starfare.game.domain;

import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.testsupport.NavigationStates;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Own systems and fleet destinations cover their surroundings; allies add theirs (K11h). */
class SightTest {

    @Test
    void alliesShareTheSightOfTheirSystemsAndFleets() {
        GameState state = NavigationStates.running();
        state.fleets().add(new Fleet(90, 2, 1, 4, 5, 5, state.turn(), state.turn() + 9));

        assertThat(Sight.coverage(state, 1)).contains(1, 2, 3, 4).doesNotContain(5);
        assertThat(Sight.coverage(state, 2)).contains(5);

        state.agreeTreaties(new DiplomacyState(2, List.of(new AllianceGroup(1, Set.of(1, 2), 3, Map.of())), List.of()));
        assertThat(Sight.coverage(state, 1)).contains(5).isEqualTo(Sight.coverage(state, 2));
    }

    /** User 07.12.2026: what the sensors saw stays known once the fleet that saw it is gone. */
    @Test
    void humansRememberForeignSystemsInSightAndComputersNothing() {
        GameState state = NavigationStates.running();
        state.players().set(1, new Player(2, "Opponent", true, "#d55e00"));

        Sight.remember(state);

        assertThat(state.sightings().get(1)).containsOnlyKeys(4)
                .containsEntry(4, new GameState.Sighting(2, state.turn(), 5, 4));
        assertThat(state.sightings()).as("the computer plans with live sight only").doesNotContainKey(2);
    }

    @Test
    void aSightingFollowsTheSystemAndEndsWhenItBecomesOwn() {
        GameState state = NavigationStates.running();
        Sight.remember(state);
        state.nextTurn();
        state.systems().set(3, new StarSystem(4, "Delta", 400, 100, 2, 9, 4, false));

        Sight.remember(state);
        assertThat(state.sightings().get(1)).containsEntry(4, new GameState.Sighting(2, state.turn(), 9, 4));

        state.systems().set(3, new StarSystem(4, "Delta", 400, 100, 1, 3, 4, false));
        Sight.remember(state);
        assertThat(state.sightings().get(1)).as("own systems are seen exactly anyway").doesNotContainKey(4);
    }

    @Test
    void aSystemOutOfSightKeepsItsLastSighting() {
        GameState state = NavigationStates.running();
        Sight.remember(state);
        state.nextTurn();
        state.systems().set(3, new StarSystem(4, "Delta", 2200, 1400, 2, 30, 4, false));

        Sight.remember(state);

        assertThat(Sight.coverage(state, 1)).doesNotContain(4);
        assertThat(state.sightings().get(1)).containsEntry(4, new GameState.Sighting(2, 1, 5, 4));
    }
}
