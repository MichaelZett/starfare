package de.zettsystems.starfare.game.values;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * How an alliance won (K11j): each member's share and the sum against the threshold.
 *
 * @param foundedTurn    the round the alliance was formed; null for alliances saved before it was known
 * @param livingSystems  every system that still exists, the base of the threshold
 */
public record AllianceOutcome(int allianceId, @Nullable Integer foundedTurn, int requiredPercent, int livingSystems,
                              List<Member> members) {
    /** One member's numbers over the whole game. */
    public record Member(int playerId, String name, @Nullable String colorHex, int systems, int shipsBuilt,
                         int shipsDestroyed, int shipsLost) {
    }

    public AllianceOutcome {
        members = List.copyOf(members);
    }

    /** Systems the alliance holds together. */
    public int systems() {
        return members.stream().mapToInt(Member::systems).sum();
    }

    /** The fewest systems that reach the threshold. */
    public int requiredSystems() {
        return (int) Math.ceilDiv((long) livingSystems * requiredPercent, 100L);
    }

    /** A member's share of all living systems in whole percent. */
    public int percentOf(Member member) {
        return livingSystems == 0 ? 0 : Math.round(100f * member.systems() / livingSystems);
    }
}
