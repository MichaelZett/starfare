package de.zettsystems.starfare.report.application;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.report.values.TurnEvent;
import de.zettsystems.starfare.report.values.TurnReport;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class DefaultReportService implements ReportService {

    @Override
    public void appendEvent(GameState state, int playerId, TurnEvent event) {
        appendRaw(state, playerId, textFor(event), event);
    }

    @Override
    public void appendReport(GameState state, int playerId, String line) {
        appendRaw(state, playerId, line, null);
    }

    @Override
    public boolean hasSignificantEventsFor(GameState state, int playerId) {
        var rep = state.reports().get(playerId);
        return rep != null && rep.turn() == state.turn() - 1 && !rep.lines().isEmpty();
    }

    private void appendRaw(GameState state, int playerId, @Nullable String line, @Nullable TurnEvent event) {
        var prev = state.reports().get(playerId);
        var lines = new ArrayList<String>();
        var events = new ArrayList<TurnEvent>();
        if (prev != null && prev.turn() == state.turn()) {
            lines.addAll(prev.lines());
            events.addAll(prev.events());
        }
        if (line != null) {
            lines.add(line);
        }
        if (event != null) {
            events.add(event);
        }
        state.reports().put(playerId, new TurnReport(state.turn(), List.copyOf(lines), List.copyOf(events)));
    }

    /** Economy summaries are statistics only and add no report line, so they never count as news. */
    private static @Nullable String textFor(TurnEvent e) {
        return switch (e) {
            case TurnEvent.Production p -> "Produktion: %s +%d".formatted(p.systemName(), p.amount());
            case TurnEvent.Reinforcement r ->
                    "Verstärkung: %s +%d (%s)".formatted(r.systemName(), r.ships(), r.fleetLabel());
            case TurnEvent.BattleWon b -> "Sieg bei %s: %d eigene, %d %s. %d verbleiben.".formatted(
                    b.systemName(), b.attacking(), b.defending(),
                    b.wasNeutral() ? "neutrale" : "feindliche", b.remaining());
            case TurnEvent.BattleLost b -> "Niederlage bei %s: %d eigene, %d Verteidiger. %d verbleiben.".formatted(
                    b.systemName(), b.attacking(), b.defending(), b.defendersLeft());
            case TurnEvent.SystemLost l -> "Verloren: %s fällt.".formatted(l.systemName());
            case TurnEvent.DefenseHeld d ->
                    "Gehalten: %s. %d Verteidiger verbleiben.".formatted(d.systemName(), d.defendersLeft());
            case TurnEvent.CoalitionBattle battle -> "Schlacht bei %s: %d Seiten.".formatted(battle.systemName(), battle.sides().size());
            case TurnEvent.Victory victory when victory.byScore() -> "Sieg nach Wertung: die meisten Punkte nach der letzten Runde.";
            case TurnEvent.Victory victory -> victory.allianceId() == null
                    ? "Sieg: mindestens %d%% Systeme unter Kontrolle.".formatted(victory.systemPercent())
                    : "Bündnissieg %d: %s, mindestens %d%% Systeme unter Kontrolle."
                            .formatted(victory.allianceId(), String.join(", ", victory.winnerNames()), victory.systemPercent());
            case TurnEvent.Defeat defeat -> "Niederlage: %s gewinnt die Partie.".formatted(defeat.winnerName());
            case TurnEvent.EconomySummary _ -> null;
            case TurnEvent.Cosmic(var kind, _, var systemName, _, _, _, _, _) ->
                    "Hyperraum-Ticker: %s %s".formatted(kind, systemName).strip();
            case TurnEvent.JointDeparture departure -> "Geplanter Start %s → %s: %d von %d Schiffen.".formatted(
                    departure.systemName(), departure.targetName(), departure.sent(), departure.planned());
            case TurnEvent.EmpireMet met -> "Getroffen: %s bei %s.".formatted(met.otherName(), met.systemName());
            case TurnEvent.AllianceChanged changed -> allianceText(changed);
            case TurnEvent.FleetDocked docked -> "%s mit %d Schiffen angedockt bei %s (%s).".formatted(
                    docked.fleetLabel(), docked.ships(), docked.systemName(), docked.hostName());
            case TurnEvent.EmpireFate fate -> switch (fate.fate()) {
                case LAST_SYSTEM_LOST -> "Letztes System verloren.";
                case FALLEN -> "Reich untergegangen.";
                case ELIMINATED -> "%s ist ausgeschieden.".formatted(fate.subjectName());
            };
            case TurnEvent.FinalScore(var round, var lines) -> "Wertung nach Runde %d: %s".formatted(round, lines.stream()
                    .map(line -> line.name() + " " + line.points()).collect(java.util.stream.Collectors.joining(", ")));
        };
    }

    private static String allianceText(TurnEvent.AllianceChanged changed) {
        String subject = changed.subjectName();
        return switch (changed.change()) {
            case FOUNDED -> "Bündnis mit %s geschlossen.".formatted(changed.partners());
            case JOINED -> changed.ownAction() ? "Bündnis mit %s beigetreten.".formatted(changed.partners())
                    : "%s ist dem Bündnis beigetreten.".formatted(subject);
            case REJECTED -> "%s hat die Bündnisanfrage abgelehnt.".formatted(subject);
            case WITHDRAWN -> "%s hat die Bündnisanfrage zurückgezogen.".formatted(subject);
            case ANNOUNCED -> "%s hat das Bündnis gekündigt, Austritt in Runde %d.".formatted(subject, changed.effectiveTurn());
            case LEFT -> changed.ownAction() ? "Bündnis mit %s verlassen.".formatted(changed.partners())
                    : "%s hat das Bündnis verlassen.".formatted(subject);
            case DISSOLVED -> "Bündnis aufgelöst: %s ist ausgetreten.".formatted(subject);
        };
    }
}
