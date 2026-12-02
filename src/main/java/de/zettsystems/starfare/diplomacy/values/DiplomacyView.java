package de.zettsystems.starfare.diplomacy.values;

import de.zettsystems.starfare.game.values.GameConfig;
import de.zettsystems.starfare.game.values.Player;
import java.util.List;

/**
 * {@code aiAlliancesAllowed} false: AI empires cannot be offered a new alliance in this game.
 * {@code allianceVictoryPercent} is the share of all systems an alliance needs to win together.
 */
public record DiplomacyView(int turn, int player, boolean canAct, List<Player> players, DiplomacyState treaties,
                            boolean aiAlliancesAllowed, int allianceVictoryPercent) {
    public DiplomacyView { players = List.copyOf(players); }
    public DiplomacyView(int turn, int player, boolean canAct, List<Player> players, DiplomacyState treaties,
                         boolean aiAlliancesAllowed) {
        this(turn, player, canAct, players, treaties, aiAlliancesAllowed, GameConfig.ALLIANCE_VICTORY_SYSTEM_PERCENT);
    }
    public DiplomacyView(int turn, int player, boolean canAct, List<Player> players, DiplomacyState treaties) {
        this(turn, player, canAct, players, treaties, true);
    }

    /** Proposals still waiting for this player's vote; former notice changes decide nothing any more. */
    public long openDecisions() {
        return treaties.proposals().stream().filter(proposal -> proposal.voters().contains(player))
                .filter(proposal -> proposal.kind() != TreatyProposal.Kind.NOTICE)
                .filter(proposal -> !proposal.approvals().contains(player)).count();
    }
}
