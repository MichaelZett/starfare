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
