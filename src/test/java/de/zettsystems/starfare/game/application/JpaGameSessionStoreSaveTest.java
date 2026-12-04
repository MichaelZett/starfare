package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.AbstractIntegrationTest;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.Player;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Saving a game writes its snapshot without reading the row first. Every change of a game saves it, and the snapshot
 * is large: reading it back to find the row and once more to merge it made six selects of the same game in a request
 * with three changes (platform measurement 30.11.2026).
 */
class JpaGameSessionStoreSaveTest extends AbstractIntegrationTest {
    @Autowired private JpaGameSessionStore store;
    @Autowired private GameSessionRepository repository;
    @Autowired private EntityManagerFactory entityManagers;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void savingAKnownGameReadsNothing() {
        GameId id = registry.createGame(GameSetup.defaults(), "alice", "save-game");
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        registry.writeState(id, state -> state.players().add(new Player(1, "First", false, "#111111")));
        registry.writeState(id, state -> state.players().add(new Player(2, "Second", true, "#222222")));

        assertThat(statistics.getEntityLoadCount()).as("game rows read to save").isZero();
        assertThat(statistics.getPrepareStatementCount()).as("one update per save").isEqualTo(2);
    }

    /** Measurement 04.12.2026: every call of writeState wrote the game, also a refused action that changed nothing. */
    @Test
    void aSaveThatChangesNothingWritesNothingButANewHostIsWritten() {
        GameId id = registry.createGame(GameSetup.defaults(), "alice", "save-game");
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        long version = registry.version();

        boolean refused = registry.writeState(id, _ -> false);
        assertThat(refused).isFalse();

        assertThat(statistics.getPrepareStatementCount()).as("statements of an unchanged save").isZero();
        assertThat(registry.version()).as("an unchanged save is no change for the lobby").isEqualTo(version);

        registry.require(id).transferHostTo("bob");
        registry.writeState(id, _ -> true);

        assertThat(statistics.getPrepareStatementCount()).as("the host alone changed").isOne();
        assertThat(repository.findById(id.value()).orElseThrow().getHostPlayerId()).isEqualTo("bob");
    }

    @Test
    void aSaveThatWasRolledBackIsWrittenByTheNextOne() {
        GameId id = registry.createGame(GameSetup.defaults(), "alice", "save-game");
        int before = registry.readState(id, state -> state.players().size());
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            registry.writeState(id, state -> state.players().add(new Player(1, "First", false, "#111111")));
            status.setRollbackOnly();
        });
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        registry.writeState(id, _ -> false);

        assertThat(statistics.getPrepareStatementCount()).as("the state the rollback did not keep").isOne();
        store.invalidate(id);
        int players = registry.readState(id, state -> state.players().size());
        assertThat(players).isEqualTo(before + 1);
    }

    @Test
    void theSavedSnapshotAndHostAreWhatALaterLoadSees() {
        GameId id = registry.createGame(GameSetup.defaults(), "alice", "save-game");
        int before = registry.readState(id, state -> state.players().size());
        registry.writeState(id, state -> state.players().add(new Player(1, "First", false, "#111111")));
        long version = repository.findById(id.value()).orElseThrow().getVersion();
        registry.writeState(id, state -> state.players().add(new Player(2, "Second", true, "#222222")));

        store.invalidate(id);

        int players = registry.readState(id, state -> state.players().size());
        assertThat(players).isEqualTo(before + 2);
        var row = repository.findById(id.value()).orElseThrow();
        assertThat(row.getHostPlayerId()).isEqualTo("alice");
        assertThat(row.getVersion()).as("the update counts the version on").isGreaterThan(version);
    }
}
