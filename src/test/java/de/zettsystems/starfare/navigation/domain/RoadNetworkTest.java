package de.zettsystems.starfare.navigation.domain;

import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.RulesetRef;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.values.NavigationSettings;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoadNetworkTest {
    /** Alpha – Beta – Gamma of the Navigator in a row, each 100 apart at range 150; Delta of the Opponent below Beta. */
    private static GameState row(RulesetRef rules) {
        GameState state = new GameState();
        state.resetForNewGame();
        state.rememberSetup(GameSetup.defaults().selectRuleset(rules).chooseEvents(Set.of()));
        state.players().addAll(List.of(new Player(1, "Navigator", false, "#111111"), new Player(2, "Opponent", false, "#222222")));
        state.systems().addAll(List.of(new StarSystem(1, "Alpha", 100, 100, 1, 5, 4, false),
                new StarSystem(2, "Beta", 200, 100, 1, 5, 4, false),
                new StarSystem(3, "Gamma", 300, 100, 1, 5, 4, false),
                new StarSystem(4, "Delta", 200, 180, 2, 5, 4, false),
                new StarSystem(5, "Void", 400, 100, null, 5, 4, true)));
        if (rules.isExtended()) { state.configureNavigation(new NavigationSettings(150)); }
        return state;
    }

    @Test
    void aStationInTheMiddleOfTheOnlyRoadWouldSplitTheNetwork() {
        GameState state = row(RulesetRef.EXTENDED);

        assertThat(RoadNetwork.wouldSplit(state, 2)).isTrue();
        assertThat(RoadNetwork.wouldSplit(state, 1)).as("an end of the row").isFalse();
        assertThat(RoadNetwork.wouldSplit(state, 5)).as("a neutral world is nobody's station").isFalse();
        assertThat(RoadNetwork.wouldSplit(state, 4)).as("the Opponent's only world").isFalse();
    }

    @Test
    void anAlliedStationBridgesTheGap() {
        GameState state = row(RulesetRef.EXTENDED);
        state.agreeTreaties(new DiplomacyState(2, List.of(new AllianceGroup(1, Set.of(1, 2), 3, Map.of())), List.of()));

        assertThat(RoadNetwork.wouldSplit(state, 2)).isFalse();
    }

    @Test
    void aSunAlreadyUnstableCountsAsGone() {
        GameState state = row(RulesetRef.EXTENDED);
        state.agreeTreaties(new DiplomacyState(2, List.of(new AllianceGroup(1, Set.of(1, 2), 3, Map.of())), List.of()));
        state.updateCosmic(cosmic -> cosmic.destabilize(4, 5));

        assertThat(RoadNetwork.wouldSplit(state, 2)).isTrue();
    }

    @Test
    void classicGamesHaveNoRoadsToSplit() {
        assertThat(RoadNetwork.wouldSplit(row(RulesetRef.SECTOR_FORCES), 2)).isFalse();
    }
}
