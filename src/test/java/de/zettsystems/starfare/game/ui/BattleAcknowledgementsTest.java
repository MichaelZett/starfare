package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.server.VaadinRequest;
import de.zettsystems.gamesplatformapi.AccountId;
import de.zettsystems.gamesplatformapi.PlatformAccounts;
import de.zettsystems.starfare.auth.ui.TestSignIn;
import de.zettsystems.starfare.game.application.BattleAcknowledgementService;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.report.values.TurnReport;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BattleAcknowledgementsTest {

    @Test
    void acknowledgementOnlyClearsTheChosenBattleInTheCurrentRound() {
        TurnReport report = new TurnReport(4, List.of(), List.of(
                new TurnEvent.BattleWon(1, 10, "Vega", 12, 8, 4, false),
                new TurnEvent.BattleLost(1, 11, "Sirius", 9, 11, 3)));

        assertThat(BattleAcknowledgements.pending(report, Set.of())).containsExactlyInAnyOrder(10, 11);

        assertThat(BattleAcknowledgements.isPending(report, 0, Set.of())).isTrue();
        assertThat(BattleAcknowledgements.pending(report, Set.of(0))).containsExactly(11);
    }

    @Test
    void nonBattleReportEventsDoNotCreateAnAcknowledgement() {
        TurnReport report = new TurnReport(4, List.of(), List.of(
                new TurnEvent.Production(1, 10, "Vega", 2)));

        assertThat(BattleAcknowledgements.pending(report, Set.of())).isEmpty();
        assertThat(BattleAcknowledgements.isPending(report, 0, Set.of())).isFalse();
    }

    @Test
    void acknowledgementDoesNotClearAnotherBattleAtTheSameSystem() {
        TurnReport report = new TurnReport(4, List.of(), List.of(
                new TurnEvent.BattleWon(1, 10, "Vega", 12, 8, 4, false),
                new TurnEvent.BattleLost(2, 10, "Vega", 9, 7, 2)));

        assertThat(BattleAcknowledgements.pending(report, Set.of(0))).containsExactly(10);
        assertThat(BattleAcknowledgements.isPending(report, 0, Set.of(0))).isFalse();
        assertThat(BattleAcknowledgements.isPending(report, 1, Set.of(0))).isTrue();
    }

    @Test
    void identicalBattlesInOneRoundCanBothBeAcknowledged() {
        TurnEvent battle = new TurnEvent.BattleLost(2, 10, "Vega", 9, 7, 2);
        TurnReport report = new TurnReport(4, List.of(), List.of(battle, battle));

        assertThat(BattleAcknowledgements.isPending(report, 0, Set.of(1))).isTrue();
        assertThat(BattleAcknowledgements.isPending(report, 1, Set.of(1))).isFalse();
        assertThat(BattleAcknowledgements.pending(report, Set.of(1))).containsExactly(10);
        assertThat(BattleAcknowledgements.pending(report, Set.of(0, 1))).isEmpty();
    }

    /** Platform measurement 30.11.2026: up to four reads of the confirmations in one request of the map. */
    @Test
    void aRequestReadsTheConfirmationsOfEveryRoundOnce() {
        GameId game = GameId.newId();
        TurnReport report = new TurnReport(5, List.of(), List.of(new TurnEvent.BattleWon(1, 10, "Vega", 12, 8, 4, false)));
        BattleAcknowledgementService service = mock(BattleAcknowledgementService.class);
        when(service.acknowledgedEventIndices(anyString(), any(GameId.class)))
                .thenReturn(Map.of(BattleAcknowledgements.START_TURN, Set.of(BattleAcknowledgements.START_EVENT)));
        PlatformAccounts accounts = mock(PlatformAccounts.class);
        when(accounts.current()).thenReturn(Optional.of(AccountId.of(7)));
        PlatformAccounts previous = TestSignIn.bind(accounts);
        try {
            var acknowledgements = new BattleAcknowledgements(service);
            CurrentInstance.set(VaadinRequest.class, mock(VaadinRequest.class));
            acknowledgements.reload();
            assertThat(acknowledgements.startOpen(game)).isFalse();
            assertThat(acknowledgements.walkthrough(game, report)).isPresent();
            acknowledgements.reload();
            assertThat(acknowledgements.pending(game, report)).containsExactly(10);
            verify(service, times(1)).acknowledgedEventIndices("7", game);

            CurrentInstance.set(VaadinRequest.class, mock(VaadinRequest.class));
            acknowledgements.reload();
            acknowledgements.walkthrough(game, report);
            verify(service, times(2)).acknowledgedEventIndices("7", game);
            verify(service, never()).acknowledgedEventIndices(anyString(), any(GameId.class), anyInt());
        } finally {
            CurrentInstance.clearAll();
            TestSignIn.bind(previous);
        }
    }

    @Test
    void confirmingAnEventDropsTheEarlierRoundsAsTheServiceDoes() {
        GameId game = GameId.newId();
        TurnReport report = new TurnReport(5, List.of(), List.of(new TurnEvent.BattleWon(1, 10, "Vega", 12, 8, 4, false)));
        BattleAcknowledgementService service = mock(BattleAcknowledgementService.class);
        when(service.acknowledgedEventIndices(anyString(), any(GameId.class)))
                .thenReturn(Map.of(BattleAcknowledgements.START_TURN, Set.of(BattleAcknowledgements.START_EVENT)));
        PlatformAccounts accounts = mock(PlatformAccounts.class);
        when(accounts.current()).thenReturn(Optional.of(AccountId.of(7)));
        PlatformAccounts previous = TestSignIn.bind(accounts);
        try {
            var acknowledgements = new BattleAcknowledgements(service);
            acknowledgements.acknowledge(game, report, 0);

            verify(service).acknowledge("7", game, 5, 0);
            assertThat(acknowledgements.pending(game, report)).isEmpty();
            assertThat(acknowledgements.startOpen(game)).as("the start card went with the older rounds").isTrue();
        } finally {
            TestSignIn.bind(previous);
        }
    }
}
