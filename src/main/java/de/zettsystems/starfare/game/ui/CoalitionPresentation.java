package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.HtmlAttributes;
import de.zettsystems.starfare.report.values.CoalitionSide;
import de.zettsystems.starfare.report.values.TurnEvent;
import java.util.List;

/** Battle facts and who won or keeps the system; the map reveals the new owner after acknowledgement. */
final class CoalitionPresentation {
    private CoalitionPresentation() { }
    static void populate(Div visual, de.zettsystems.starfare.report.values.BattleReplay replay) {
        List<CoalitionSide> sides = replay.coalitions();
        visual.addClassName("coalition-replay");
        if (replay.defenderSideId() == null) {
            visual.addClassName("coalition-roles-unknown");
            visual.add(new Span(I18n.t(UiTexts.BATTLE_ROLES_UNKNOWN)));
        }
        Div attackers = new Div(); attackers.addClassName("coalition-attackers");
        Div defenders = new Div(); defenders.addClassName("coalition-defenders");
        visual.add(attackers, defenders);
        for (var side : sides.stream().sorted(java.util.Comparator.comparingInt(CoalitionSide::id)).toList()) {
            Div card = new Div(); card.addClassNames("battle-side", "coalition-side");
            // Shown only on the side that the replay leaves standing.
            card.add(BattleReplayDialog.victor());
            card.getElement().setAttribute(HtmlAttributes.COALITION_SIDE, Integer.toString(side.id()));
            boolean defender = Integer.valueOf(side.id()).equals(replay.defenderSideId());
            if (replay.defenderSideId() != null) {
                card.add(new Span(I18n.t(defender ? UiTexts.BATTLE_REPLAY_DEFENDERS : UiTexts.BATTLE_REPLAY_ATTACKERS)));
            }
            card.add(new Span(identity(side)));
            BattleCondition.addTo(card, side.ships(), side.strength(), side.baseStrength(), side.id(),
                    CombatStrengthFormat.forCoalition(side.strength(), sides.stream().map(CoalitionSide::strength).toList(),
                            com.vaadin.flow.component.UI.getCurrentOrThrow().getLocale()));
            Span count = new Span(Integer.toString(side.ships())); count.addClassName("battle-number");
            count.getElement().setAttribute(HtmlAttributes.COALITION_COUNT, ""); card.add(count);
            for (var member : side.members()) {
                Span row = new Span(I18n.t(UiTexts.COALITION_MEMBER_START, memberName(member), member.ships()));
                row.getElement().setAttribute(HtmlAttributes.COALITION_MEMBER, Integer.toString(member.playerId()));
                row.getElement().setAttribute(HtmlAttributes.COALITION_FINAL, I18n.t(UiTexts.COALITION_MEMBER_END,
                        memberName(member), member.remaining(), member.ships() - member.remaining()));
                card.add(row);
            }
            (defender ? defenders : attackers).add(card);
        }
        if (sides.size() > 2 && replay.defenderSideId() != null) {
            visual.add(new Span(I18n.t(UiTexts.BATTLE_MULTIPLE_ATTACKERS)));
        }
        if (holdsWithoutSurvivors(replay)) {
            visual.getChildren().flatMap(com.vaadin.flow.component.Component::getChildren)
                    .filter(card -> Integer.toString(java.util.Objects.requireNonNull(replay.defenderSideId()))
                            .equals(card.getElement().getAttribute(HtmlAttributes.COALITION_SIDE)))
                    .forEach(card -> card.getElement().setAttribute(HtmlAttributes.COALITION_HOLDS, ""));
        }
        Span result = new Span(outcome(replay));
        result.addClassName("battle-replay-result"); result.getElement().setAttribute(HtmlAttributes.BATTLE_RESULT, ""); visual.add(result);
    }

    /** Without survivors nobody conquers: the defending side keeps the system, as the turn engine decides. */
    private static boolean holdsWithoutSurvivors(de.zettsystems.starfare.report.values.BattleReplay replay) {
        return replay.defenderSideId() != null && replay.coalitions().stream().allMatch(side -> side.remaining() == 0);
    }

    /** Who won, or who keeps the system when no ship is left on any side. */
    static String outcome(de.zettsystems.starfare.report.values.BattleReplay replay) {
        List<CoalitionSide> standing = replay.coalitions().stream().filter(side -> side.remaining() > 0).toList();
        if (standing.size() == 1) { return I18n.t(UiTexts.COALITION_RESOLVED_WINNER, identity(standing.getFirst())); }
        if (!standing.isEmpty()) { return I18n.t(UiTexts.COALITION_RESOLVED); }
        Integer defender = replay.defenderSideId();
        var holder = replay.coalitions().stream().filter(side -> Integer.valueOf(side.id()).equals(defender)).findFirst();
        if (holder.isEmpty()) { return I18n.t(UiTexts.COALITION_RESOLVED_UNCHANGED, replay.systemName()); }
        return holder.get().contains(0) ? I18n.t(UiTexts.COALITION_RESOLVED_NEUTRAL, replay.systemName())
                : I18n.t(UiTexts.COALITION_RESOLVED_HELD, replay.systemName(), identity(holder.get()));
    }
    static String identity(CoalitionSide side) {
        return side.members().stream().map(CoalitionPresentation::memberName).reduce((a, b) -> a + " + " + b).orElse("");
    }
    private static String memberName(CoalitionSide.Member member) {
        return member.playerId() == 0 ? I18n.t(UiTexts.BATTLE_REPLAY_NEUTRAL) : member.name();
    }
    static String report(TurnEvent.CoalitionBattle battle) {
        String survivors = battle.sides().stream().map(side -> I18n.t(UiTexts.COALITION_SIDE_RESULT, identity(side), side.remaining()))
                .reduce((a, b) -> a + " · " + b).orElse("");
        String owner = battle.owner() == null ? I18n.t(UiTexts.BATTLE_REPLAY_NEUTRAL) : battle.ownerName();
        return I18n.t(UiTexts.COALITION_REPORT, battle.systemName(), survivors, owner);
    }
}
