package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.AbstractIntegrationTest;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.GameSetup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import jakarta.persistence.EntityManagerFactory;
import java.util.Map;
import java.util.Set;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Schlacht-Bestätigungen überdauern die Sitzung: Wer eine beendete Partie später
 * aus dem Archiv öffnet, soll nicht erneut durch die Auswertung geführt werden.
 */
class BattleAcknowledgementServiceTest extends AbstractIntegrationTest {

    private static final GameId GAME = GameId.of("ack-game");
    private static final GameId OTHER_GAME = GameId.of("ack-other-game");

    @Autowired
    private BattleAcknowledgementService acknowledgements;

    @Autowired
    private BattleAcknowledgementRepository repository;

    @Autowired
    private GameService games;

    @Autowired
    private EntityManagerFactory entityManagers;

    @AfterEach
    void clear() {
        repository.deleteAll();
    }

    @Test
    void acknowledgementsArePersistedPerPlayerGameAndTurn() {
        acknowledgements.acknowledge("alice", GAME, 5, 0);
        acknowledgements.acknowledge("alice", GAME, 5, 2);
        acknowledgements.acknowledge("alice", GAME, 5, 2);

        assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME, 5)).containsExactlyInAnyOrder(0, 2);
        assertThat(acknowledgements.acknowledgedEventIndices("bob", GAME, 5)).isEmpty();
        assertThat(acknowledgements.acknowledgedEventIndices("alice", OTHER_GAME, 5)).isEmpty();
        assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME, 6)).isEmpty();
    }

    @Test
    void acknowledgingALaterTurnDropsEarlierTurnsOfThatGameOnly() {
        acknowledgements.acknowledge("alice", GAME, 5, 0);
        acknowledgements.acknowledge("alice", OTHER_GAME, 5, 0);
        acknowledgements.acknowledge("bob", GAME, 5, 0);

        acknowledgements.acknowledge("alice", GAME, 6, 1);

        assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME, 5)).isEmpty();
        assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME, 6)).containsExactly(1);
        assertThat(acknowledgements.acknowledgedEventIndices("alice", OTHER_GAME, 5)).containsExactly(0);
        assertThat(acknowledgements.acknowledgedEventIndices("bob", GAME, 5)).containsExactly(0);
    }

    @Test
    void abortingAGameForgetsItsAcknowledgements() {
        GameId id = games.newGame(GameSetup.defaults(), "host", "Aborted");
        acknowledgements.acknowledge("host", id, 1, 0);
        acknowledgements.acknowledge("host", GAME, 1, 0);

        games.abortGame(id);

        assertThat(acknowledgements.acknowledgedEventIndices("host", id, 1)).isEmpty();
        assertThat(acknowledgements.acknowledgedEventIndices("host", GAME, 1)).containsExactly(0);
    }

    /** Platform measurement 02.12.2026: every map view of a request read the confirmations again. */
    @Test
    void viewsOfOnePlayerShareOneReadPerRequestAndAConfirmationReadsAnew() {
        acknowledgements.acknowledge("alice", GAME, 5, 0);
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        try {
            statistics.clear();
            assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME)).isEqualTo(Map.of(5, Set.of(0)));
            assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME)).isEqualTo(Map.of(5, Set.of(0)));
            assertThat(acknowledgements.acknowledgedEventIndices("bob", GAME)).isEmpty();
            assertThat(statistics.getQueryExecutionCount()).as("one read per player").isEqualTo(2);

            acknowledgements.acknowledge("alice", GAME, 5, 1);
            assertThat(acknowledgements.acknowledgedEventIndices("alice", GAME)).isEqualTo(Map.of(5, Set.of(0, 1)));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
        statistics.clear();
        acknowledgements.acknowledgedEventIndices("alice", GAME);
        acknowledgements.acknowledgedEventIndices("alice", GAME);
        assertThat(statistics.getQueryExecutionCount()).as("outside a request every call reads").isEqualTo(2);
    }
}
