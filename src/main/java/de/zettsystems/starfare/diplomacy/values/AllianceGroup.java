package de.zettsystems.starfare.diplomacy.values;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * All members share one treaty; departures keep their originally agreed deadline. New alliances
 * always get the fixed notice period; the stored value keeps older saved groups readable.
 * {@code foundedTurn} is the round the alliance was formed in; groups saved before it is known have none.
 */
public record AllianceGroup(int id, Set<Integer> members, int noticeRounds, Map<Integer, Integer> departures,
                            @org.jspecify.annotations.Nullable Integer foundedTurn) {
    /** Fixed notice period of every new alliance. */
    public static final int NOTICE_ROUNDS = 3;

    public AllianceGroup(int id, Set<Integer> members, int noticeRounds, Map<Integer, Integer> departures) {
        this(id, members, noticeRounds, departures, null);
    }
    public AllianceGroup {
        members = Set.copyOf(members);
        departures = Map.copyOf(departures);
        if (id < 1 || members.size() < 2 || noticeRounds < 0 || noticeRounds > 50
                || !members.containsAll(departures.keySet()) || departures.values().stream().anyMatch(turn -> turn < 1)) {
            throw new IllegalArgumentException("Invalid alliance group");
        }
    }
    public AllianceGroup admit(int player) {
        var updated = new HashSet<>(members); updated.add(player);
        return new AllianceGroup(id, updated, noticeRounds, departures, foundedTurn);
    }
    public AllianceGroup announceDeparture(int player, int turn) {
        var updated = new HashMap<>(departures); updated.put(player, departureTurn(turn));
        return new AllianceGroup(id, members, noticeRounds, updated, foundedTurn);
    }
    public int departureTurn(int turn) { return turn + Math.max(1, noticeRounds); }
}
