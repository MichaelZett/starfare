package de.zettsystems.starfare.diplomacy.application;

import de.zettsystems.starfare.diplomacy.domain.Treaties;
import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyOrder;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.diplomacy.values.TreatyProposal;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.navigation.domain.Routes;
import de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged;
import de.zettsystems.starfare.report.values.TurnEvent.AllianceChanged.Change;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DefaultDiplomacyService implements DiplomacyService {
    @Override public boolean act(GameState state, int player, DiplomacyOrder order) {
        if (!state.victoryRules().alliancesAllowed() || !Routes.limited(state) || !state.started() || state.gameOver()) { return false; }
        if (!state.victoryRules().aiAlliancesAllowed() && bringsInAi(state, player, order)) { return false; }
        if (!metFor(state, player, order)) { return false; }
        // A game saved before fallen empires left their alliances catches up here.
        dropFallen(state);
        var before = state.diplomacy();
        var result = Treaties.apply(before, player, order, state.turn(), state.players().stream().map(Player::id)
                .filter(seat -> !state.fallen(seat)).collect(Collectors.toSet()));
        result.ifPresent(after -> {
            state.agreeTreaties(after);
            tellOrder(state, player, order, before, after);
        });
        return result.isPresent();
    }
    @Override public void beginRound(GameState state, int turn) {
        if (!Routes.limited(state) || !state.victoryRules().alliancesAllowed()) { return; }
        var previous = state.diplomacy();
        state.agreeTreaties(Treaties.beginRound(previous, turn));
        tellDepartures(state, previous, turn);
        for (var fleet : java.util.List.copyOf(state.fleets())) {
            Integer owner = state.getSystem(fleet.toSystemId()).ownerId();
            if (owner != null && previous.allied(fleet.ownerId(), owner) && !state.allied(fleet.ownerId(), owner)) {
                var journey = fleet.journey();
                if (journey == null) { continue; }
                state.replaceFleet(fleet.inFlight() ? fleet.beginEvacuation() : fleet.requireReturn());
                state.waitThisTurn().remove(fleet.globalId());
            }
        }
    }
    @Override public void dropFallen(GameState state) {
        if (!Routes.limited(state) || !state.victoryRules().alliancesAllowed()) { return; }
        Set<Integer> fallen = fallen(state);
        var previous = state.diplomacy();
        var after = Treaties.dropFallen(previous, fallen);
        if (after.equals(previous)) { return; }
        state.agreeTreaties(after);
        for (AllianceGroup group : previous.groups()) {
            List<Integer> leavers = group.members().stream().filter(fallen::contains).sorted().toList();
            if (leavers.isEmpty()) { continue; }
            boolean dissolved = after.groups().stream().noneMatch(remaining -> remaining.id() == group.id());
            String names = leavers.stream().map(leaver -> name(state, leaver)).collect(Collectors.joining(", "));
            group.members().stream().filter(member -> !fallen.contains(member)).sorted()
                    .forEach(stayer -> state.queueEvent(stayer, new AllianceChanged(stayer,
                            dissolved ? Change.DISSOLVED : Change.LEFT, group.id(), leavers.getFirst(), names,
                            partners(state, stayer, group.members()), 0)));
        }
    }

    /** The empires of the running game that hold neither systems nor fleets. */
    public static Set<Integer> fallen(GameState state) {
        return state.players().stream().map(Player::id).filter(state::fallen).collect(Collectors.toSet());
    }

    @Override public void answerAiProposals(GameState state) {
        for (var player : state.players().stream().filter(Player::ai).toList()) {
            for (var proposal : java.util.List.copyOf(state.diplomacy().proposals())) {
                if (proposal.voters().contains(player.id()) && !proposal.approvals().contains(player.id())) {
                    boolean leaving = state.diplomacy().groupFor(player.id()).map(group -> group.departures().containsKey(player.id())).orElse(false);
                    // A computer only allies with an empire it has met (K11d).
                    boolean refused = (!state.victoryRules().aiAlliancesAllowed() && newAiParty(state, proposal))
                            || (proposal.kind() != TreatyProposal.Kind.NOTICE && !state.hasMet(player.id(), proposal.candidate()));
                    act(state, player.id(), new DiplomacyOrder(leaving || refused ? DiplomacyOrder.Action.REJECT : DiplomacyOrder.Action.APPROVE, proposal.id()));
                }
            }
        }
    }

    /**
     * Queues the report lines of an accepted order for every party (K11g): a completed founding or admission, a
     * refused or withdrawn request and a notice of departure. A new request needs none; it shows as an open decision.
     */
    private static void tellOrder(GameState state, int player, DiplomacyOrder order, DiplomacyState before, DiplomacyState after) {
        switch (order.action()) {
            case APPROVE -> proposal(before, order.subject()).ifPresent(proposal -> tellApproval(state, proposal, before, after));
            case REJECT -> proposal(before, order.subject()).ifPresent(proposal -> {
                Change change = proposal.candidate() == player ? Change.WITHDRAWN : Change.REJECTED;
                proposal.voters().stream().filter(voter -> voter != player)
                        .forEach(voter -> tell(state, voter, change, proposal.groupId(), player, proposal.voters(), 0));
            });
            case LEAVE -> after.groupFor(player).ifPresent(group -> group.members().stream().filter(member -> member != player)
                    .forEach(member -> tell(state, member, Change.ANNOUNCED, group.id(), player, group.members(),
                            group.departures().getOrDefault(player, 0))));
            case FOUND, JOIN -> {
                // A new proposal is told once its voters have decided (tellApproval), not when it is made.
            }
        }
    }

    private static void tellApproval(GameState state, TreatyProposal proposal, DiplomacyState before, DiplomacyState after) {
        if (proposal.kind() == TreatyProposal.Kind.FOUND) {
            after.groups().stream().filter(group -> before.groups().stream().noneMatch(old -> old.id() == group.id()))
                    .findFirst().ifPresent(group -> group.members().forEach(member -> tell(state, member, Change.FOUNDED,
                            group.id(), group.members().stream().filter(other -> !other.equals(member)).findFirst().orElse(member),
                            group.members(), 0)));
        } else if (proposal.kind() == TreatyProposal.Kind.JOIN && before.groupFor(proposal.candidate()).isEmpty()) {
            after.groupFor(proposal.candidate()).filter(group -> group.id() == proposal.groupId())
                    .ifPresent(group -> group.members().forEach(member ->
                            tell(state, member, Change.JOINED, group.id(), proposal.candidate(), group.members(), 0)));
        }
    }

    /** Departures that took effect at the start of the round, told to the leavers and to those who stay. */
    private static void tellDepartures(GameState state, DiplomacyState previous, int turn) {
        for (AllianceGroup group : previous.groups()) {
            List<Integer> leavers = group.departures().entrySet().stream().filter(entry -> entry.getValue() <= turn)
                    .map(java.util.Map.Entry::getKey).sorted().toList();
            if (leavers.isEmpty()) { continue; }
            Set<Integer> stayers = new HashSet<>(group.members());
            leavers.forEach(stayers::remove);
            boolean dissolved = state.diplomacy().groups().stream().noneMatch(remaining -> remaining.id() == group.id());
            String names = leavers.stream().map(leaver -> name(state, leaver)).collect(Collectors.joining(", "));
            leavers.forEach(leaver -> tell(state, leaver, Change.LEFT, group.id(), leaver, group.members(), turn));
            stayers.stream().sorted().forEach(stayer -> state.queueEvent(stayer, new AllianceChanged(stayer,
                    dissolved ? Change.DISSOLVED : Change.LEFT, group.id(), leavers.getFirst(), names,
                    partners(state, stayer, group.members()), turn)));
        }
    }

    private static java.util.Optional<TreatyProposal> proposal(DiplomacyState state, int id) {
        return state.proposals().stream().filter(proposal -> proposal.id() == id).findFirst();
    }

    private static void tell(GameState state, int recipient, Change change, int groupId, int subject,
                             Collection<Integer> parties, int effectiveTurn) {
        state.queueEvent(recipient, new AllianceChanged(recipient, change, groupId, subject, name(state, subject),
                partners(state, recipient, parties), effectiveTurn));
    }

    private static String partners(GameState state, int recipient, Collection<Integer> parties) {
        return parties.stream().filter(party -> party != recipient).sorted().map(party -> name(state, party))
                .collect(Collectors.joining(", "));
    }

    private static String name(GameState state, int player) {
        return state.players().stream().filter(candidate -> candidate.id() == player).findFirst()
                .map(Player::empireNameOrName).orElse("");
    }

    /**
     * Alliances only between empires that have met (K11d): founding needs the partner met, joining at least one
     * member of the group. Votes and departures stay open.
     */
    private static boolean metFor(GameState state, int player, DiplomacyOrder order) {
        return switch (order.action()) {
            case FOUND -> state.hasMet(player, order.subject());
            case JOIN -> state.diplomacy().groups().stream().filter(group -> group.id() == order.subject())
                    .anyMatch(group -> group.members().stream().anyMatch(member -> state.hasMet(player, member)));
            case APPROVE, REJECT, LEAVE -> true;
        };
    }

    /**
     * Founding or joining that would make an AI empire a new alliance party. Treaty
     * management of existing groups (rejections, departures) stays open.
     */
    private static boolean bringsInAi(GameState state, int player, DiplomacyOrder order) {
        return switch (order.action()) {
            case FOUND -> isAi(state, player) || isAi(state, order.subject());
            case JOIN -> isAi(state, player);
            case APPROVE -> state.diplomacy().proposals().stream().filter(proposal -> proposal.id() == order.subject())
                    .anyMatch(proposal -> newAiParty(state, proposal));
            case REJECT, LEAVE -> false;
        };
    }

    private static boolean newAiParty(GameState state, de.zettsystems.starfare.diplomacy.values.TreatyProposal proposal) {
        return switch (proposal.kind()) {
            case FOUND -> proposal.voters().stream().anyMatch(voter -> isAi(state, voter));
            case JOIN -> isAi(state, proposal.candidate());
            case NOTICE -> false;
        };
    }

    private static boolean isAi(GameState state, int player) {
        return state.players().stream().anyMatch(candidate -> candidate.id() == player && candidate.ai());
    }
}
