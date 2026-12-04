package de.zettsystems.starfare.diplomacy.domain;

import de.zettsystems.starfare.diplomacy.values.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Pure unanimous voting; stale proposals are discarded whenever the electorate changes. Every new
 * alliance gets the fixed notice period {@link AllianceGroup#NOTICE_ROUNDS}; notice periods are
 * never negotiated.
 */
public final class Treaties {
    private Treaties() { }
    public static Optional<DiplomacyState> apply(DiplomacyState state, int player, DiplomacyOrder order, int turn, Set<Integer> players) {
        if (!players.contains(player)) { return Optional.empty(); }
        return switch (order.action()) {
            case FOUND, JOIN -> propose(state, player, order, players);
            case APPROVE, REJECT -> vote(state, player, order.subject(), order.action() == DiplomacyOrder.Action.APPROVE, turn);
            case LEAVE -> leave(state, player, turn);
        };
    }
    private static Optional<DiplomacyState> propose(DiplomacyState state, int player, DiplomacyOrder order, Set<Integer> players) {
        var own = state.groupFor(player);
        Set<Integer> voters = new HashSet<>(); voters.add(player);
        int groupId = 0;
        TreatyProposal.Kind kind;
        if (order.action() == DiplomacyOrder.Action.FOUND) {
            if (own.isPresent() || player == order.subject() || !players.contains(order.subject()) || state.groupFor(order.subject()).isPresent()) { return Optional.empty(); }
            voters.add(order.subject()); kind = TreatyProposal.Kind.FOUND;
        } else {
            var group = state.groups().stream().filter(candidate -> candidate.id() == order.subject()).findFirst();
            if (group.isEmpty() || own.isPresent()) { return Optional.empty(); }
            voters.addAll(group.orElseThrow().members()); groupId = group.orElseThrow().id();
            kind = TreatyProposal.Kind.JOIN;
        }
        if (state.proposals().stream().anyMatch(p -> p.voters().stream().anyMatch(voters::contains))) { return Optional.empty(); }
        var pending = new ArrayList<>(state.proposals());
        pending.add(new TreatyProposal(state.nextId(), kind, groupId, player, AllianceGroup.NOTICE_ROUNDS, voters, Set.of(player)));
        return Optional.of(new DiplomacyState(state.nextId() + 1, state.groups(), pending));
    }
    private static Optional<DiplomacyState> vote(DiplomacyState state, int player, int proposalId, boolean approve, int turn) {
        var found = state.proposals().stream().filter(p -> p.id() == proposalId).findFirst();
        if (found.isEmpty() || !found.orElseThrow().voters().contains(player)) { return Optional.empty(); }
        var proposal = found.orElseThrow();
        if (approve && proposal.approvals().contains(player)) { return Optional.empty(); }
        var pending = new ArrayList<>(state.proposals()); pending.remove(proposal);
        var groups = new ArrayList<>(state.groups());
        if (approve) {
            proposal = proposal.approve(player);
            if (!proposal.unanimous()) { pending.add(proposal); }
            else if (proposal.kind() == TreatyProposal.Kind.FOUND) {
                groups.add(new AllianceGroup(state.nextId(), proposal.voters(), AllianceGroup.NOTICE_ROUNDS, java.util.Map.of(), turn));
                return Optional.of(new DiplomacyState(state.nextId() + 1, groups, pending));
            } else if (proposal.kind() == TreatyProposal.Kind.JOIN) {
                var completed = proposal;
                groups.replaceAll(group -> group.id() == completed.groupId() ? group.admit(completed.candidate()) : group);
            }
        }
        return Optional.of(new DiplomacyState(state.nextId(), groups, pending));
    }
    private static Optional<DiplomacyState> leave(DiplomacyState state, int player, int turn) {
        var own = state.groupFor(player);
        if (own.isEmpty() || own.orElseThrow().departures().containsKey(player)) { return Optional.empty(); }
        var groups = state.groups().stream().map(group -> group.id() == own.orElseThrow().id() ? group.announceDeparture(player, turn) : group).toList();
        return Optional.of(new DiplomacyState(state.nextId(), groups, state.proposals()));
    }
    /**
     * Fallen empires (no systems, no fleets) leave every alliance at once; an alliance left with one member dissolves,
     * and every proposal a fallen empire votes on lapses. Unchanged state when nobody of them takes part.
     */
    public static DiplomacyState dropFallen(DiplomacyState state, Set<Integer> fallen) {
        boolean involved = state.groups().stream().anyMatch(group -> group.members().stream().anyMatch(fallen::contains))
                || state.proposals().stream().anyMatch(proposal -> proposal.voters().stream().anyMatch(fallen::contains));
        if (!involved) { return state; }
        var groups = new ArrayList<AllianceGroup>();
        for (var group : state.groups()) {
            var remaining = new HashSet<>(group.members()); remaining.removeAll(fallen);
            if (remaining.size() < 2) { continue; }
            var departures = new java.util.HashMap<>(group.departures()); departures.keySet().retainAll(remaining);
            groups.add(new AllianceGroup(group.id(), remaining, group.noticeRounds(), departures, group.foundedTurn()));
        }
        return new DiplomacyState(state.nextId(), groups, state.proposals().stream()
                .filter(proposal -> proposal.voters().stream().noneMatch(fallen::contains)).toList());
    }
    /** Applies due departures; former notice changes lapse like proposals whose electorate changed. */
    public static DiplomacyState beginRound(DiplomacyState state, int turn) {
        var groups = new ArrayList<AllianceGroup>();
        var changed = new HashSet<Integer>();
        for (var group : state.groups()) {
            var remaining = new HashSet<>(group.members());
            remaining.removeIf(player -> group.departures().getOrDefault(player, Integer.MAX_VALUE) <= turn);
            if (!remaining.equals(group.members())) { changed.addAll(group.members()); }
            if (remaining.size() < 2) { continue; }
            var departures = new java.util.HashMap<>(group.departures()); departures.keySet().retainAll(remaining);
            groups.add(new AllianceGroup(group.id(), remaining, group.noticeRounds(), departures, group.foundedTurn()));
        }
        return new DiplomacyState(state.nextId(), groups, state.proposals().stream()
                .filter(proposal -> proposal.kind() != TreatyProposal.Kind.NOTICE)
                .filter(proposal -> proposal.voters().stream().noneMatch(changed::contains)).toList());
    }
}
