package de.zettsystems.starfare.game.domain;

import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.game.values.Fleet;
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
}
