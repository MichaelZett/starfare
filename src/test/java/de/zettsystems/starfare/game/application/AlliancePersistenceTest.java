package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.AbstractIntegrationTest;
import de.zettsystems.starfare.diplomacy.values.*;
import de.zettsystems.starfare.game.domain.*;
import de.zettsystems.starfare.game.values.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import static org.assertj.core.api.Assertions.*;

class AlliancePersistenceTest extends AbstractIntegrationTest {
    @Autowired ObjectMapper mapper;
    @Autowired GameEndRecorder gameEnds;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired GameService games;
    @Autowired GameSessionStore store;
    @Autowired GameTemplateService templates;

    @Test void legacyJsonKeepsEachVariantsDefaultsAndSingleWinner() {
        for (var ref : List.of(RulesetRef.SECTOR_FORCES, RulesetRef.EXTENDED)) {
            var state = sample(ref, false); state.endGame(1);
            var json = (ObjectNode) mapper.valueToTree(GameState.toSnapshot(state));
            json.remove(List.of("victoryRules", "outcome"));
            ((ObjectNode) json.get("originalSetup")).remove("victoryRules");
            var restored = GameState.fromSnapshot(mapper.treeToValue(json, GameStateSnapshot.class));
            assertThat(restored.ruleset()).isEqualTo(ref);
            assertThat(restored.victoryRules().alliancesAllowed()).isEqualTo(ref.isExtended());
            assertThat(restored.victoryRules().allianceVictoryAllowed()).isFalse();
            assertThat(restored.outcome().winnerIds()).containsExactly(1);
            restored.resumeForFullConquest(Instant.now());
            var continued = GameState.fromSnapshot(mapper.readValue(mapper.writeValueAsString(GameState.toSnapshot(restored)), GameStateSnapshot.class));
            assertThat(continued.ruleset()).isEqualTo(ref);
            assertThat(continued.victoryRules().individualSystemPercent()).isEqualTo(100);
            assertThat(continued.victoryRules().allianceVictoryAllowed()).isFalse();
        }
    }

    @Test void aiAllianceChoiceSurvivesJsonTemplatesAndContinuationWhileOldDataKeepsParticipation() {
        var state = new GameState(); state.resetForNewGame();
        state.rememberSetup(GameSetup.defaults().selectRuleset(RulesetRef.EXTENDED));
        state.configureVictoryRules(new VictoryRules(70, true, false, 70, false));
        state.players().add(new Player(1, "P1", false, GameConfig.PLAYER_PALETTE.getFirst()));
        state.systems().add(new StarSystem(1, "S1", 100, 100, 1, 5, 2, false));
        state.start();
        assertThat(state.victoryRules().aiAlliancesAllowed()).isFalse();
        var json = (ObjectNode) mapper.valueToTree(GameState.toSnapshot(state));
        var restored = GameState.fromSnapshot(mapper.treeToValue(json, GameStateSnapshot.class));
        assertThat(restored.victoryRules().aiAlliancesAllowed()).isFalse();
        restored.endGame(1); restored.resumeForFullConquest(Instant.now());
        assertThat(restored.victoryRules().aiAlliancesAllowed()).isFalse();
        ((ObjectNode) json.get("victoryRules")).remove("aiAlliancesAllowed");
        var legacy = GameState.fromSnapshot(mapper.treeToValue(json, GameStateSnapshot.class));
        assertThat(legacy.victoryRules().aiAlliancesAllowed()).isTrue();
        assertThat(new VictoryRules(70, false, false, 70, true).aiAlliancesAllowed()).isFalse();
    }

    @Test void groupOutcomeSetupAndReportsSurviveJson() {
        var state = sample(RulesetRef.EXTENDED, true);
        state.winAsAlliance(1, Set.of(1, 2));
        var reports = new de.zettsystems.starfare.report.application.DefaultReportService();
        reports.appendEvent(state, 2, new de.zettsystems.starfare.report.values.TurnEvent.Victory(2, 80, 1, List.of("P1", "P2")));
        reports.appendEvent(state, 3, new de.zettsystems.starfare.report.values.TurnEvent.Defeat(1, "P1, P2", List.of(1, 2), 1));
        state.captureReplayFrame();
        var restored = GameState.fromSnapshot(mapper.readValue(mapper.writeValueAsString(GameState.toSnapshot(state)), GameStateSnapshot.class));
        assertThat(restored.outcome()).isEqualTo(state.outcome());
        assertThat(restored.victoryRules()).isEqualTo(state.victoryRules());
        assertThat(restored.originalSetup()).isEqualTo(state.originalSetup());
        assertThat(restored.reports()).isEqualTo(state.reports());
        assertThat(restored.replayFrames().get(1).outcome()).isEqualTo(state.outcome());
        assertThat(new DefaultPlayerViewBuilder().forPlayer(restored, 2).wonBy(2)).isTrue();
    }

    @Test void theFoundingRoundSurvivesJson() {
        var state = sample(RulesetRef.EXTENDED, true);
        state.agreeTreaties(new DiplomacyState(2, List.of(new AllianceGroup(1, Set.of(1, 2), 3, Map.of(), 7)), List.of()));
        var restored = GameState.fromSnapshot(mapper.readValue(mapper.writeValueAsString(GameState.toSnapshot(state)), GameStateSnapshot.class));
        assertThat(restored.diplomacy().groups()).extracting(AllianceGroup::foundedTurn).containsExactly(7);
    }

    @Test void bothHumanWinnersCountAsWinsAndEitherCanContinueOnlyOnce() {
        var state = sample(RulesetRef.EXTENDED, true);
        state.seatByUser().putAll(Map.of("ally-one", 1, "ally-two", 2, "loser", 3));
        state.joinedHumanPlayerIds().addAll(Set.of(1, 2, 3));
        state.originalHumanPlayerIds().addAll(Set.of(1, 2, 3));
        state.winAsAlliance(1, Set.of(1, 2));
        var id = GameId.newId(); store.save(new GameSession(id, "Group result", "ally-one", Instant.now(), state));
        gameEnds.recordFinishedGame(id);
        assertThat(recordedEnds(id)).isOne();
        assertThat(games.summaryFor(id, "ally-two").orElseThrow().outcome().wonBy(2)).isTrue();
        var copiedSetup = templates.template(id, "ally-two").orElseThrow().setup();
        assertThat(copiedSetup.ruleset()).isEqualTo(RulesetRef.EXTENDED);
        // A rematch gets the fixed rules of a new extended game: alliances and an alliance victory at 70 %.
        assertThat(copiedSetup.victoryRules()).isEqualTo(new VictoryRules(70, true, true, 80, true));
        assertThat(games.reviewFor(id, "ally-two", 2, true).orElseThrow().wonBy(2)).isTrue();
        assertThat(games.continueAfterVictory(id, "loser")).isFalse();
        assertThat(games.continueAfterVictory(id, "ally-two")).isTrue();
        assertThat(games.continueAfterVictory(id, "ally-one")).isFalse();
        int groupPercent = registry.readState(id, s -> s.victoryRules().allianceSystemPercent());
        assertThat(groupPercent).isEqualTo(100);
        gameEnds.recordFinishedGame(id);
        assertThat(recordedEnds(id)).isOne();
    }

    private int recordedEnds(GameId id) {
        Integer count = jdbc.queryForObject("select count(*) from game_results where game_id = ?", Integer.class, id.value());
        return count == null ? 0 : count;
    }

    private static GameState sample(RulesetRef ref, boolean group) {
        var state = new GameState(); state.resetForNewGame();
        state.rememberSetup(GameSetup.defaults().selectRuleset(ref));
        if (group) { state.configureVictoryRules(new VictoryRules(90, true, true, 80)); }
        for (int player = 1; player <= 3; player++) {
            state.players().add(new Player(player, "P" + player, false, GameConfig.PLAYER_PALETTE.get(player - 1)));
            state.systems().add(new StarSystem(player, "S" + player, player * 100, 100, player, 5, 2, false));
        }
        state.start();
        if (ref.isExtended()) { state.agreeTreaties(new DiplomacyState(2,
                List.of(new AllianceGroup(1, Set.of(1, 2), 3, Map.of())), List.of())); }
        return state;
    }
}
