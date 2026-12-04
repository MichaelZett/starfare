package de.zettsystems.starfare.diplomacy.application;

import de.zettsystems.starfare.diplomacy.values.*;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged;
import de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged.Change;
import de.zettsystems.starfare.testsupport.NavigationStates;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class DiplomacyServiceTest {
    private final DefaultDiplomacyService service = new DefaultDiplomacyService();
    private static DiplomacyOrder order(DiplomacyOrder.Action action, int subject) { return new DiplomacyOrder(action, subject); }
    private void found(GameState state) {
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, state.diplomacy().proposals().getFirst().id()))).isTrue();
    }
    private static GameState threePlayers() {
        var state = NavigationStates.running(); state.players().add(new Player(3, "Third", false, "#009e73"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 3);
        return de.zettsystems.starfare.testsupport.Contacts.meetEveryone(state);
    }
    /** The Navigator takes every system of the empire; with no fleet it has fallen. */
    private static void fall(GameState state, int player) {
        state.systems().replaceAll(system -> java.util.Objects.equals(system.ownerId(), player) ? system.captureBy(1, 1) : system);
    }
    @Test void aFallenAllyLeavesAndTheOthersLearnIt() {
        var state = threePlayers(); found(state);
        int group = state.diplomacy().groups().getFirst().id();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isTrue();
        int request = state.diplomacy().proposals().getFirst().id();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.APPROVE, request))).isTrue();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, request))).isTrue();
        state.takePendingEvents();
        fall(state, 3); service.dropFallen(state);
        assertThat(state.diplomacy().groups()).singleElement().extracting(AllianceGroup::members)
                .isEqualTo(Set.of(1, 2));
        assertThat(state.takePendingEvents()).containsOnly(
                Map.entry(1, List.of(change(1, Change.LEFT, group, 3, "Third", "Opponent, Third", 0))),
                Map.entry(2, List.of(change(2, Change.LEFT, group, 3, "Third", "Navigator, Third", 0))));
        fall(state, 2); service.dropFallen(state);
        assertThat(state.diplomacy().groups()).as("one member is no alliance").isEmpty();
        assertThat(state.takePendingEvents()).containsOnly(
                Map.entry(1, List.of(change(1, Change.DISSOLVED, group, 2, "Opponent", "Opponent", 0))));
        service.dropFallen(state);
        assertThat(state.takePendingEvents()).as("told once").isEmpty();
    }
    @Test void nobodyCanAllyWithAFallenEmpire() {
        var state = threePlayers(); fall(state, 3);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 3))).isFalse();
        assertThat(state.diplomacy().proposals()).isEmpty();
    }
    @Test void foundingRequiresConsentAndRejectingDoesNotCreateMembership() {
        var state = threePlayers();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(state.allied(1, 2)).isFalse(); var proposal = state.diplomacy().proposals().getFirst();
        var before = GameState.toSnapshot(state);
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.APPROVE, proposal.id()))).isFalse();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.FOUND, 3))).isFalse();
        assertThat(GameState.toSnapshot(state)).isEqualTo(before);
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.REJECT, proposal.id()))).isTrue();
        assertThat(state.diplomacy().groups()).isEmpty(); assertThat(state.diplomacy().proposals()).isEmpty();
        found(state); assertThat(state.allied(1, 2)).isTrue(); assertThat(state.allied(1, 3)).isFalse();
        assertThat(state.allied(1, null)).isFalse();
    }
    @Test void alliancesNeedEmpiresThatHaveMetAndComputersRefuseStrangers() {
        var state = NavigationStates.running(); state.players().add(new Player(3, "Third", false, "#009e73"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 3);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).as("never met").isFalse();
        state.meet(1, 2); found(state);
        int group = state.diplomacy().groups().getFirst().id();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).as("knows no member").isFalse();
        state.meet(3, 1);
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isTrue();
        state.players().set(1, state.players().get(1).asAi());
        service.answerAiProposals(state);
        assertThat(state.diplomacy().proposals()).as("the computer has not met the applicant").isEmpty();
        assertThat(state.allied(1, 3)).isFalse();
    }
    @Test void everyTreatyChangeIsQueuedForTheNextReportOfEachParty() {
        var state = threePlayers();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(state.takePendingEvents()).as("a request is an open decision, not news").isEmpty();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.REJECT, state.diplomacy().proposals().getFirst().id()))).isTrue();
        assertThat(state.takePendingEvents()).containsExactly(Map.entry(2, List.of(change(2, Change.WITHDRAWN, 0, 1, "Navigator", "Navigator", 0))));
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.REJECT, state.diplomacy().proposals().getFirst().id()))).isTrue();
        assertThat(state.takePendingEvents()).containsExactly(Map.entry(1, List.of(change(1, Change.REJECTED, 0, 2, "Opponent", "Opponent", 0))));

        found(state);
        int group = state.diplomacy().groups().getFirst().id();
        assertThat(state.takePendingEvents()).containsExactly(
                Map.entry(1, List.of(change(1, Change.FOUNDED, group, 2, "Opponent", "Opponent", 0))),
                Map.entry(2, List.of(change(2, Change.FOUNDED, group, 1, "Navigator", "Navigator", 0))));
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isTrue();
        int admission = state.diplomacy().proposals().getFirst().id();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.APPROVE, admission))).isTrue();
        assertThat(state.takePendingEvents()).as("still waiting for the second member").isEmpty();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, admission))).isTrue();
        var joined = state.takePendingEvents();
        assertThat(joined).containsOnlyKeys(1, 2, 3);
        assertThat(joined.get(1)).containsExactly(change(1, Change.JOINED, group, 3, "Third", "Opponent, Third", 0));
        assertThat(joined.get(3)).containsExactly(change(3, Change.JOINED, group, 3, "Third", "Navigator, Opponent", 0));

        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        int leaves = state.turn() + AllianceGroup.NOTICE_ROUNDS;
        assertThat(state.takePendingEvents()).containsOnlyKeys(1, 2).extractingByKey(2)
                .isEqualTo(List.of(change(2, Change.ANNOUNCED, group, 3, "Third", "Navigator, Third", leaves)));
        service.beginRound(state, leaves);
        var left = state.takePendingEvents();
        assertThat(left.get(3)).containsExactly(change(3, Change.LEFT, group, 3, "Third", "Navigator, Opponent", leaves));
        assertThat(left.get(1)).containsExactly(change(1, Change.LEFT, group, 3, "Third", "Opponent, Third", leaves));

        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        state.takePendingEvents();
        service.beginRound(state, leaves);
        assertThat(state.diplomacy().groups()).isEmpty();
        assertThat(state.takePendingEvents().get(1)).containsExactly(change(1, Change.DISSOLVED, group, 2, "Opponent", "Opponent", leaves));
    }
    @Test void withTwoAlliancesEveryNoticeReachesTheRightGroupAndOnlyDueDeparturesAreTold() {
        var state = NavigationStates.running();
        state.players().add(new Player(3, "Third", false, "#009e73"));
        state.players().add(new Player(4, "Fourth", false, "#cc79a7"));
        state.players().add(new Player(5, "Fifth", false, "#d55e00"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 3, 4, 5);
        state.meet(1, 2); state.meet(3, 4); state.meet(5, 3);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.FOUND, 4))).isTrue();
        int older = state.diplomacy().proposals().getFirst().id();
        int newer = state.diplomacy().proposals().getLast().id();
        assertThat(service.act(state, 4, order(DiplomacyOrder.Action.REJECT, newer))).isTrue();
        assertThat(state.takePendingEvents()).as("only the voters of the rejected request")
                .containsExactly(Map.entry(3, List.of(change(3, Change.REJECTED, 0, 4, "Fourth", "Fourth", 0))));
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, older))).isTrue();
        int first = state.diplomacy().groups().getFirst().id();
        state.takePendingEvents();

        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.FOUND, 4))).isTrue();
        int second = state.diplomacy().proposals().getFirst().id();
        assertThat(service.act(state, 4, order(DiplomacyOrder.Action.APPROVE, second))).isTrue();
        int founded = state.diplomacy().groupFor(3).orElseThrow().id();
        assertThat(state.takePendingEvents()).as("the new alliance, not the older one").containsExactly(
                Map.entry(3, List.of(change(3, Change.FOUNDED, founded, 4, "Fourth", "Fourth", 0))),
                Map.entry(4, List.of(change(4, Change.FOUNDED, founded, 3, "Third", "Third", 0))));

        assertThat(service.act(state, 5, order(DiplomacyOrder.Action.JOIN, first))).as("met no member of this group").isFalse();
        assertThat(service.act(state, 5, order(DiplomacyOrder.Action.JOIN, founded))).as("met Third").isTrue();
        assertThat(service.act(state, 5, order(DiplomacyOrder.Action.REJECT, state.diplomacy().proposals().getFirst().id()))).isTrue();

        assertThat(service.act(state, 4, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        int leaves = state.diplomacy().groupFor(4).orElseThrow().departures().get(4);
        state.takePendingEvents();
        service.beginRound(state, leaves - 1);
        assertThat(state.takePendingEvents()).as("the notice period is still running").isEmpty();
        service.beginRound(state, leaves);
        assertThat(state.allied(1, 2)).isTrue();
        assertThat(state.takePendingEvents().get(3)).as("the other alliance remains, this one ends")
                .containsExactly(change(3, Change.DISSOLVED, founded, 4, "Fourth", "Fourth", leaves));
    }
    private static AllianceChanged change(int player, Change change, int group, int subject, String subjectName, String partners, int turn) {
        return new AllianceChanged(player, change, group, subject, subjectName, partners, turn);
    }
    @Test void admissionRequiresEveryExistingMemberAndPreservesOneGroupPerEmpire() {
        var state = threePlayers(); found(state); int group = state.diplomacy().groups().getFirst().id();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isTrue();
        int proposal = state.diplomacy().proposals().getFirst().id();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.APPROVE, proposal))).isTrue();
        assertThat(state.allied(1, 3)).isFalse();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, proposal))).isTrue();
        assertThat(state.diplomacy().groups().getFirst().members()).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(state.allied(2, 3)).isTrue();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.FOUND, 1))).isFalse();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isFalse();
    }
    @Test void aDepartureTakesEffectAfterTheFixedNoticePeriod() {
        var state = threePlayers(); found(state);
        assertThat(state.diplomacy().groups().getFirst().noticeRounds()).isEqualTo(3);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        assertThat(state.diplomacy().groups().getFirst().departures()).containsEntry(1, 4);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.LEAVE, 0))).isFalse();
        service.beginRound(state, 3); assertThat(state.allied(1, 2)).isTrue();
        service.beginRound(state, 4); assertThat(state.diplomacy().groups()).isEmpty();
        assertThat(state.gameOver()).isFalse();
    }
    @Test void aSavedZeroNoticeGroupWaitsUntilTheNextRoundAndStaleElectoratesAreDiscarded() {
        var state = threePlayers(); found(state);
        var founded = state.diplomacy().groups().getFirst();
        state.agreeTreaties(new DiplomacyState(state.diplomacy().nextId(),
                List.of(new AllianceGroup(founded.id(), founded.members(), 0, founded.departures())), List.of()));
        int group = founded.id();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isTrue();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        assertThat(state.diplomacy().groups().getFirst().departures()).containsEntry(1, 2);
        service.beginRound(state, 1); assertThat(state.allied(1, 2)).isTrue();
        service.beginRound(state, 2); assertThat(state.allied(1, 2)).isFalse();
        assertThat(state.diplomacy().proposals()).isEmpty();
    }
    @Test void aiAnswersInvitationsWithoutForcingHumanMembership() {
        var state = de.zettsystems.starfare.testsupport.Contacts.meetEveryone(NavigationStates.running()); state.players().set(1, state.players().get(1).asAi());
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        service.answerAiProposals(state); assertThat(state.allied(1, 2)).isTrue();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        assertThat(state.diplomacy().groups().getFirst().noticeRounds()).isEqualTo(3);
    }
    @Test void classicAndInvalidTreatyValuesAreRejectedWithoutMutation() {
        var classic = new GameState(); classic.start(); var before = GameState.toSnapshot(classic);
        assertThat(service.act(classic, 1, order(DiplomacyOrder.Action.FOUND, 2))).isFalse();
        service.beginRound(classic, 10); assertThat(GameState.toSnapshot(classic)).isEqualTo(before);
        var input1 = Set.of(1);
        Map<Integer, Integer> input2 = Map.of();
        assertThatThrownBy(() -> new AllianceGroup(1, input1, 1, input2)).isInstanceOf(IllegalArgumentException.class);
        var input3 = Set.of(1, 2);
        Map<Integer, Integer> input4 = Map.of();
        assertThatThrownBy(() -> new AllianceGroup(1, input3, -1, input4)).isInstanceOf(IllegalArgumentException.class);
        var input5 = List.of(new AllianceGroup(1, Set.of(1, 2), 1, Map.of()), new AllianceGroup(2, Set.of(2, 3), 1, Map.of()));
        List<de.zettsystems.starfare.diplomacy.values.TreatyProposal> input6 = List.of();
        assertThatThrownBy(() -> new DiplomacyState(3, input5, input6)).isInstanceOf(IllegalArgumentException.class);
        var state = NavigationStates.running();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 99))).isFalse();
        assertThat(state.diplomacy()).isEqualTo(DiplomacyState.EMPTY);
    }

    private static GameState withAi(boolean aiAlliances) {
        var state = NavigationStates.running(de.zettsystems.starfare.game.values.RulesetRef.EXTENDED,
                new de.zettsystems.starfare.game.values.VictoryRules(70, true, false, 70, aiAlliances));
        state.players().add(new Player(3, "Machine", true, "#009e73"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 3);
        return de.zettsystems.starfare.testsupport.Contacts.meetEveryone(state);
    }
    @Test void withoutAiAlliancesNoAiEmpireBecomesANewPartyButHumansStillAlly() {
        var state = withAi(false);
        assertThat(state.victoryRules().aiAlliancesAllowed()).isFalse();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 3))).isFalse();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.FOUND, 1))).isFalse();
        assertThat(state.diplomacy().proposals()).isEmpty();
        found(state);
        assertThat(state.allied(1, 2)).isTrue();
        int group = state.diplomacy().groups().getFirst().id();
        assertThat(service.act(state, 3, order(DiplomacyOrder.Action.JOIN, group))).isFalse();
    }
    @Test void enabledAiAlliancesKeepThePreviousAcceptingBehaviour() {
        var state = withAi(true);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 3))).isTrue();
        service.answerAiProposals(state);
        assertThat(state.allied(1, 3)).isTrue();
    }
    @Test void aiTakeoverKeepsExistingTreatiesAndRefusesNewEntriesUntilTheHumanReturns() {
        var state = withAi(false);
        found(state);
        state.players().replaceAll(player -> player.id() == 2 ? player.asAi() : player);
        assertThat(state.allied(1, 2)).isTrue();
        assertThat(state.diplomacy().groups().getFirst().noticeRounds()).isEqualTo(AllianceGroup.NOTICE_ROUNDS);
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.LEAVE, 0))).isTrue();
        service.beginRound(state, state.turn() + 5);
        assertThat(state.diplomacy().groups()).isEmpty();
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isFalse();
        state.players().replaceAll(player -> player.id() == 2 ? player.asHuman() : player);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
    }
    @Test void staleProposalsThatWouldBringInAnAiAreRejectedNotApproved() {
        var state = withAi(false);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        state.players().replaceAll(player -> player.id() == 2 ? player.asAi() : player);
        int proposal = state.diplomacy().proposals().getFirst().id();
        assertThat(service.act(state, 2, order(DiplomacyOrder.Action.APPROVE, proposal))).isFalse();
        service.answerAiProposals(state);
        assertThat(state.diplomacy().proposals()).isEmpty();
        assertThat(state.diplomacy().groups()).isEmpty();
    }
    @Test void aStaleAiProposalDoesNotBlockApprovalOfAnotherHumanTreaty() {
        var state = withAi(false);
        state.players().add(new Player(4, "Fourth", false, "#cc79a7")); state.players().add(new Player(5, "Fifth", false, "#d55e00"));
        de.zettsystems.starfare.testsupport.Empires.settle(state, 4, 5); de.zettsystems.starfare.testsupport.Contacts.meetEveryone(state);
        assertThat(service.act(state, 1, order(DiplomacyOrder.Action.FOUND, 2))).isTrue();
        state.players().replaceAll(player -> player.id() == 2 ? player.asAi() : player);
        assertThat(service.act(state, 4, order(DiplomacyOrder.Action.FOUND, 5))).isTrue();
        int humans = state.diplomacy().proposals().getLast().id();
        assertThat(service.act(state, 5, order(DiplomacyOrder.Action.APPROVE, humans))).isTrue();
        assertThat(state.allied(4, 5)).isTrue();
    }
}
