package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import de.zettsystems.starfare.game.values.AllianceOutcome;
import de.zettsystems.starfare.game.values.EconomyTotals;
import de.zettsystems.starfare.game.values.GameOutcomeStatistics;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.CssProperties;

/** Final result, deliberately opened only after the current report's battles are acknowledged. */
final class GameOutcomeDialog {

    private GameOutcomeDialog() {}

    /** What the three closing buttons do: play on to full conquest, review the map, or leave for the lobby. */
    record Actions(Runnable continueGame, Runnable review, Runnable lobby) { }

    /** {@code continuable}: offer continuing towards full conquest, false once it already is the goal. */
    static Dialog open(boolean victory, boolean continuable, String winnerName, String winnerColor,
                     GameOutcomeStatistics statistics, Actions actions) {
        Dialog dialog = new Dialog();
        dialog.setCloseOnEsc(false);
        dialog.setCloseOnOutsideClick(false);
        dialog.addClassName("game-outcome-dialog");
        VerticalLayout content = content(victory, winnerName, winnerColor, statistics);
        Button review = new Button(I18n.t(UiTexts.GAME_OUTCOME_REVIEW), _ -> {
            dialog.close();
            actions.review().run();
        });
        review.addClassName("game-outcome-review");
        review.addThemeVariants(ButtonVariant.PRIMARY);
        Button continueGame = new Button(I18n.t(UiTexts.GAME_OUTCOME_CONTINUE), _ -> {
            dialog.close();
            actions.continueGame().run();
        });
        continueGame.setVisible(victory && continuable);
        Button lobby = new Button(I18n.t(UiTexts.GAME_OUTCOME_LOBBY), _ -> {
            dialog.close();
            actions.lobby().run();
        });
        lobby.addClassName("game-outcome-lobby");
        dialog.add(content);
        dialog.getFooter().add(lobby, continueGame, review);
        dialog.open();
        return dialog;
    }

    /** The same result again from the review, closed with one button and without playing on. */
    static Dialog openSummary(boolean victory, String winnerName, String winnerColor, GameOutcomeStatistics statistics) {
        Dialog dialog = new Dialog();
        dialog.addClassName("game-outcome-dialog");
        dialog.add(content(victory, winnerName, winnerColor, statistics));
        Button close = new Button(I18n.t(UiTexts.GAME_OUTCOME_CLOSE), _ -> dialog.close());
        close.addThemeVariants(ButtonVariant.PRIMARY);
        dialog.getFooter().add(close);
        dialog.open();
        return dialog;
    }

    private static VerticalLayout content(boolean victory, String winnerName, String winnerColor,
                                          GameOutcomeStatistics statistics) {
        VerticalLayout content = new VerticalLayout();
        content.setPadding(false);
        content.addClassName("game-outcome-content");
        H2 title = new H2(I18n.t(victory ? UiTexts.GAME_OUTCOME_VICTORY : UiTexts.GAME_OUTCOME_DEFEAT, winnerName));
        title.addClassName(victory ? "game-outcome-victory" : "game-outcome-defeat");
        Span winner = new Span(winnerName);
        winner.addClassName("game-outcome-winner");
        if (winnerColor != null && !winnerColor.isBlank()) {
            winner.getStyle().set(CssProperties.BORDER_COLOR, winnerColor);
        }
        Span personalResult = new Span(I18n.t(victory
                ? UiTexts.GAME_OUTCOME_PERSONAL_VICTORY : UiTexts.GAME_OUTCOME_PERSONAL_DEFEAT));
        personalResult.addClassName("game-outcome-personal-result");
        Div metrics = new Div(metric("◷", UiTexts.GAME_OUTCOME_ROUNDS, statistics.rounds()),
                metric("✦", UiTexts.GAME_OUTCOME_SYSTEMS, statistics.systems()),
                metric("⬆", UiTexts.GAME_OUTCOME_BUILT, statistics.shipsBuilt()),
                metric("⚔", UiTexts.GAME_OUTCOME_DESTROYED, statistics.shipsDestroyed()),
                metric("✕", UiTexts.GAME_OUTCOME_LOST, statistics.shipsLost()));
        metrics.addClassName("game-outcome-metrics");
        metrics.setWidthFull();
        content.add(title, winner, personalResult, metrics);
        var economy = statistics.economy();
        if (economy != null) { content.add(economy(economy)); }
        var alliance = statistics.alliance();
        if (alliance != null) { content.add(alliance(alliance)); }
        return content;
    }

    /** K11j: every member's share and the alliance's sum against the threshold. */
    private static Div alliance(AllianceOutcome alliance) {
        Div section = new Div();
        section.addClassName("game-outcome-alliance");
        section.setWidthFull();
        section.add(new H3(I18n.t(UiTexts.GAME_OUTCOME_ALLIANCE)));
        for (AllianceOutcome.Member member : alliance.members()) {
            Span name = new Span(member.name());
            name.addClassName("game-outcome-alliance-name");
            String color = member.colorHex();
            if (color != null && !color.isBlank()) {
                name.getStyle().set(CssProperties.BORDER_COLOR, color);
            }
            Span values = new Span(I18n.t(UiTexts.GAME_OUTCOME_ALLIANCE_MEMBER, member.systems(),
                    alliance.percentOf(member), member.shipsBuilt(), member.shipsDestroyed(), member.shipsLost()));
            Div row = new Div(name, values);
            row.addClassName("game-outcome-alliance-member");
            section.add(row);
        }
        String parts = alliance.members().stream().map(member -> String.valueOf(member.systems()))
                .collect(java.util.stream.Collectors.joining(" + "));
        Span sum = new Span(I18n.t(UiTexts.GAME_OUTCOME_ALLIANCE_SUM, parts, alliance.systems(),
                alliance.livingSystems(), alliance.requiredPercent(), alliance.requiredSystems()));
        sum.addClassName("game-outcome-alliance-sum");
        section.add(sum);
        Integer founded = alliance.foundedTurn();
        if (founded != null) {
            Span since = new Span(I18n.t(UiTexts.GAME_OUTCOME_ALLIANCE_SINCE, founded));
            since.addClassName("game-outcome-alliance-since");
            section.add(since);
        }
        return section;
    }

    /** Extended rules only: the industry built over the game. */
    private static Div economy(EconomyTotals economy) {
        Div section = new Div();
        section.addClassName("game-outcome-economy");
        Div metrics = new Div();
        metrics.addClassName("game-outcome-metrics");
        metrics.setWidthFull();
        metrics.add(metric("⚙", UiTexts.GAME_OUTCOME_INDUSTRY_BUILT, economy.industryBuilt()));
        section.add(metrics);
        return section;
    }

    private static Div metric(String icon, String key, long value) {
        Span iconSpan = new Span(icon);
        iconSpan.addClassName("game-outcome-metric-icon");
        Span number = new Span(String.valueOf(value));
        number.addClassName("game-outcome-metric-value");
        Span label = new Span(I18n.t(key, value));
        label.addClassName("game-outcome-metric-label");
        Div metric = new Div(iconSpan, number, label);
        metric.getElement().setAttribute("aria-label", I18n.t(key, value));
        metric.getElement().setAttribute("title", I18n.t(key, value));
        return metric;
    }
}
