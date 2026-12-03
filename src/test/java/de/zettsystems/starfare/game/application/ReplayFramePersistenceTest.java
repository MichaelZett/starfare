package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.AbstractIntegrationTest;
import de.zettsystems.starfare.game.domain.GameSession;
import de.zettsystems.starfare.game.domain.GameSessionEntity;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.ReplayFrame;
import de.zettsystems.starfare.game.values.RulesetCatalog;
import de.zettsystems.starfare.testsupport.ExtendedStates;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/**
 * Replay frames live in their own table (V2_18): the snapshot of a running game no longer carries them, a save
 * writes only new frames, and snapshots written before still load and move their frames on the next save
 * (platform measurement 02.12.2026: the frames were 95 % of the snapshot and every save wrote all of them).
 */
class ReplayFramePersistenceTest extends AbstractIntegrationTest {
    @Autowired private GameSessionRepository sessions;
    @Autowired private GameArchiveStore archives;
    @Autowired private ReplayFrameStore frames;
    @Autowired private RulesetCatalog catalog;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;
    private final List<GameId> created = new ArrayList<>();

    @AfterEach
    void cleanup() {
        created.forEach(id -> sessions.deleteById(id.value()));
    }

    private JpaGameSessionStore restart() {
        return new JpaGameSessionStore(sessions, archives, mapper, catalog, frames);
    }

    private static GameState playedRounds(int rounds) {
        GameState state = ExtendedStates.running();
        for (int round = 0; round < rounds; round++) {
            state.nextTurn();
            state.captureReplayFrame();
        }
        return state;
    }

    /** The connections do not commit by themselves. */
    private void update(String sql, Object... arguments) {
        new TransactionTemplate(transactionManager).executeWithoutResult(_ -> jdbc.update(sql, arguments));
    }

    private List<Integer> storedTurns(GameId id) {
        return jdbc.queryForList("select turn from game_replay_frames where game_id = ? order by turn", Integer.class, id.value());
    }

    private String snapshotJson(GameId id) {
        return sessions.findById(id.value()).orElseThrow().getStateJson();
    }

    @Test
    void framesAreStoredApartAndCompleteAfterARestart() {
        GameId id = GameId.newId(); created.add(id);
        GameState state = playedRounds(3);
        restart().save(new GameSession(id, "Frames", "host", Instant.now(), state));

        assertThat(snapshotJson(id)).doesNotContain("replayFrames");
        assertThat(storedTurns(id)).containsExactly(1, 2, 3, 4);
        Map<Integer, ReplayFrame> loaded = restart().load(id).orElseThrow().readState(GameState::replayFrames);
        assertThat(loaded).containsOnlyKeys(1, 2, 3, 4);
        assertThat(loaded.get(3)).usingRecursiveComparison().isEqualTo(state.replayFrames().get(3));
    }

    @Test
    void aSaveWithinARoundWritesNoFrameAndARoundEndOnlyItsOwn() {
        GameId id = GameId.newId(); created.add(id);
        // A plain store to count its calls; the template commits what the Spring bean would commit itself.
        ReplayFrameStore counted = spy(new ReplayFrameStore(jdbc, mapper));
        var store = new JpaGameSessionStore(sessions, archives, mapper, catalog, counted);
        var transactions = new TransactionTemplate(transactionManager);
        transactions.executeWithoutResult(_ -> store.save(new GameSession(id, "Frames", "host", Instant.now(), playedRounds(2))));
        GameSession session = store.load(id).orElseThrow();
        clearInvocations(counted);

        transactions.executeWithoutResult(_ -> store.save(session));
        verify(counted).write(eq(id), argThat(Map::isEmpty));

        session.writeState(state -> { state.nextTurn(); state.captureReplayFrame(); return null; });
        transactions.executeWithoutResult(_ -> store.save(session));
        verify(counted).write(eq(id), argThat(written -> written.keySet().equals(java.util.Set.of(4))));
        assertThat(storedTurns(id)).containsExactly(1, 2, 3, 4);
    }

    @Test
    void anOlderSnapshotWithEmbeddedFramesLoadsAndMovesThemOnTheNextSave() {
        GameId id = GameId.newId(); created.add(id);
        GameState state = playedRounds(2);
        String embedded = mapper.writeValueAsString(GameState.toSnapshot(state));
        assertThat(embedded).contains("replayFrames");
        sessions.save(new GameSessionEntity(id.value(), "Old", "host", Instant.now(), embedded));

        var store = restart();
        GameSession session = store.load(id).orElseThrow();
        assertThat(session.readState(GameState::replayFrames)).containsOnlyKeys(1, 2, 3);
        assertThat(storedTurns(id)).isEmpty();

        store.save(session);
        assertThat(storedTurns(id)).containsExactly(1, 2, 3);
        assertThat(snapshotJson(id)).doesNotContain("replayFrames");
        assertThat(restart().load(id).orElseThrow().readState(GameState::replayFrames)).containsOnlyKeys(1, 2, 3);
    }

    /** After a rollback an older release writes only the frames it played; the stored ones fill the gap. */
    @Test
    void storedAndEmbeddedFramesAreMergedWithTheEmbeddedOneWinning() {
        GameId id = GameId.newId(); created.add(id);
        GameState state = playedRounds(2);
        restart().save(new GameSession(id, "Mixed", "host", Instant.now(), state));
        GameState older = GameState.fromSnapshot(mapper.readValue(snapshotJson(id), de.zettsystems.starfare.game.domain.GameStateSnapshot.class));
        older.nextTurn();
        older.captureReplayFrame();
        String olderJson = mapper.writeValueAsString(GameState.toSnapshot(older));
        update("update game_sessions set state_json = ? where id = ?", olderJson, id.value());

        Map<Integer, ReplayFrame> loaded = restart().load(id).orElseThrow().readState(GameState::replayFrames);
        assertThat(loaded).containsOnlyKeys(1, 2, 3, 4);
        assertThat(loaded.get(4)).usingRecursiveComparison().isEqualTo(older.replayFrames().get(4));
    }

    @Test
    void framesOfRoundsAGameNoLongerHasAreRemovedAndDeletingTheGameRemovesAll() {
        GameId id = GameId.newId(); created.add(id);
        var store = restart();
        store.save(new GameSession(id, "Reset", "host", Instant.now(), playedRounds(2)));
        GameSession session = store.load(id).orElseThrow();
        session.writeState(state -> { state.replayFrames().keySet().removeIf(turn -> turn > 1); return null; });
        store.save(session);
        assertThat(storedTurns(id)).containsExactly(1);

        store.delete(id);
        assertThat(storedTurns(id)).isEmpty();
    }

    @Test
    void anUnreadableFrameCostsOnlyItsRound() {
        GameId id = GameId.newId(); created.add(id);
        restart().save(new GameSession(id, "Broken", "host", Instant.now(), playedRounds(1)));
        update("update game_replay_frames set frame_json = '{\"turn\":' where game_id = ? and turn = 2", id.value());

        assertThat(restart().load(id).orElseThrow().readState(GameState::replayFrames)).containsOnlyKeys(1);
    }
}
