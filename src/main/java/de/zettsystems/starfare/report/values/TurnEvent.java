package de.zettsystems.starfare.report.values;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import de.zettsystems.starfare.game.values.GameConfig;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Structured event emitted during a turn advance. Each subtype captures
 * one atomic occurrence that can be displayed visually in the round report.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = TurnEvent.Production.class, name = "production"),
        @JsonSubTypes.Type(value = TurnEvent.EconomySummary.class, name = "economySummary"),
        @JsonSubTypes.Type(value = TurnEvent.Reinforcement.class, name = "reinforcement"),
        @JsonSubTypes.Type(value = TurnEvent.BattleWon.class, name = "battleWon"),
        @JsonSubTypes.Type(value = TurnEvent.BattleLost.class, name = "battleLost"),
        @JsonSubTypes.Type(value = TurnEvent.SystemLost.class, name = "systemLost"),
        @JsonSubTypes.Type(value = TurnEvent.DefenseHeld.class, name = "defenseHeld"),
        @JsonSubTypes.Type(value = TurnEvent.CoalitionBattle.class, name = "coalitionBattle"),
        @JsonSubTypes.Type(value = TurnEvent.Victory.class, name = "victory"),
        @JsonSubTypes.Type(value = TurnEvent.Defeat.class, name = "defeat"),
        @JsonSubTypes.Type(value = TurnEvent.Cosmic.class, name = "cosmic"),
        @JsonSubTypes.Type(value = TurnEvent.FinalScore.class, name = "finalScore"),
        @JsonSubTypes.Type(value = TurnEvent.JointDeparture.class, name = "jointDeparture"),
        @JsonSubTypes.Type(value = TurnEvent.EmpireMet.class, name = "empireMet"),
        @JsonSubTypes.Type(value = TurnEvent.AllianceChanged.class, name = "allianceChanged"),
        @JsonSubTypes.Type(value = TurnEvent.FleetDocked.class, name = "fleetDocked"),
        @JsonSubTypes.Type(value = TurnEvent.EmpireFate.class, name = "empireFate")
})
public sealed interface TurnEvent {

    /** Returns the system affected by this event, if it has one. */
    default OptionalInt affectedSystemId() {
        return switch (this) {
            case Production event -> OptionalInt.of(event.systemId());
            case Reinforcement event -> OptionalInt.of(event.systemId());
            case BattleWon event -> OptionalInt.of(event.systemId());
            case BattleLost event -> OptionalInt.of(event.systemId());
            case SystemLost event -> OptionalInt.of(event.systemId());
            case DefenseHeld event -> OptionalInt.of(event.systemId());
            case CoalitionBattle event -> OptionalInt.of(event.systemId());
            case Cosmic event -> event.system();
            case JointDeparture event -> OptionalInt.of(event.systemId());
            case EmpireMet event -> OptionalInt.of(event.systemId());
            case FleetDocked event -> OptionalInt.of(event.systemId());
            case Victory _, Defeat _, EconomySummary _, FinalScore _, AllianceChanged _, EmpireFate _ -> OptionalInt.empty();
        };
    }

    /** Returns the system for events that deserve a map marker: resolved combat only. */
    default OptionalInt battleSystemId() {
        return battleSite().map(site -> OptionalInt.of(site.systemId())).orElseGet(OptionalInt::empty);
    }

    /** Returns where a resolved battle took place; empty for every other event. */
    default Optional<BattleSite> battleSite() {
        return switch (this) {
            case BattleWon event -> Optional.of(new BattleSite(event.systemId(), event.systemName()));
            case BattleLost event -> Optional.of(new BattleSite(event.systemId(), event.systemName()));
            case SystemLost event -> Optional.of(new BattleSite(event.systemId(), event.systemName()));
            case DefenseHeld event -> Optional.of(new BattleSite(event.systemId(), event.systemName()));
            case CoalitionBattle event -> Optional.of(new BattleSite(event.systemId(), event.systemName()));
            case Production _, Reinforcement _, Victory _, Defeat _, EconomySummary _, Cosmic _, FinalScore _,
                 JointDeparture _, EmpireMet _, AllianceChanged _, FleetDocked _, EmpireFate _ -> Optional.empty();
        };
    }

    /** The system of a resolved battle, as shown on the map and in the replay. */
    record BattleSite(int systemId, String systemName) { }

    record Production(int playerId, int systemId, String systemName, int amount)
            implements TurnEvent {}

    /**
     * One player's industry in one resolved round, captured at the production step before combat:
     * the capacity that construction finished. Recorded even when it is zero, so missing history
     * differs from a true zero. Not shown as a report line; only the final summary reads it.
     */
    record EconomySummary(int playerId, int capacityGained) implements TurnEvent {}

    record Reinforcement(int playerId, int systemId, String systemName, int ships, int totalGarrison, String fleetLabel)
            implements TurnEvent {

        /**
         * Backwards-compatible factory: pre-{@code totalGarrison} JSON snapshots stored in
         * the DB lack the field, so Jackson would coerce {@code null} into the primitive
         * and fail. Map missing values to {@code 0} on read.
         */
        @JsonCreator
        public static Reinforcement of(
                @JsonProperty("playerId") int playerId,
                @JsonProperty("systemId") int systemId,
                @JsonProperty("systemName") String systemName,
                @JsonProperty("ships") int ships,
                @JsonProperty("totalGarrison") @Nullable Integer totalGarrison,
                @JsonProperty("fleetLabel") String fleetLabel) {
            return new Reinforcement(playerId, systemId, systemName, ships,
                    totalGarrison != null ? totalGarrison : 0, fleetLabel);
        }
    }

    record BattleWon(int attackerId, int systemId, String systemName,
                     int attacking, int defending, int remaining, boolean wasNeutral,
                     double attackerStrength, double defenderStrength, String attackerName, String defenderName) implements TurnEvent {
        public BattleWon(int attackerId, int systemId, String systemName,
                         int attacking, int defending, int remaining, boolean wasNeutral) {
            this(attackerId, systemId, systemName, attacking, defending, remaining, wasNeutral, attacking, defending, "", "");
        }

        public BattleWon(int attackerId, int systemId, String systemName, int attacking, int defending, int remaining,
                         boolean wasNeutral, double attackerStrength, double defenderStrength) {
            this(attackerId, systemId, systemName, attacking, defending, remaining, wasNeutral,
                    attackerStrength, defenderStrength, "", "");
        }

        @JsonCreator
        public static BattleWon of(
                @JsonProperty("attackerId") int attackerId, @JsonProperty("systemId") int systemId,
                @JsonProperty("systemName") String systemName, @JsonProperty("attacking") int attacking,
                @JsonProperty("defending") int defending, @JsonProperty("remaining") int remaining,
                @JsonProperty("wasNeutral") boolean wasNeutral,
                @JsonProperty("attackerStrength") @Nullable Double attackerStrength,
                @JsonProperty("defenderStrength") @Nullable Double defenderStrength,
                @JsonProperty("attackerName") @Nullable String attackerName,
                @JsonProperty("defenderName") @Nullable String defenderName) {
            return new BattleWon(attackerId, systemId, systemName, attacking, defending, remaining, wasNeutral,
                    attackerStrength != null ? attackerStrength : attacking,
                    defenderStrength != null ? defenderStrength : defending,
                    Objects.requireNonNullElse(attackerName, ""), Objects.requireNonNullElse(defenderName, ""));
        }
    }

    record BattleLost(int attackerId, int systemId, String systemName,
                      int attacking, int defending, int defendersLeft,
                      double attackerStrength, double defenderStrength, String attackerName, String defenderName) implements TurnEvent {
        public BattleLost(int attackerId, int systemId, String systemName,
                          int attacking, int defending, int defendersLeft) {
            this(attackerId, systemId, systemName, attacking, defending, defendersLeft, attacking, defending, "", "");
        }

        public BattleLost(int attackerId, int systemId, String systemName, int attacking, int defending, int defendersLeft,
                          double attackerStrength, double defenderStrength) {
            this(attackerId, systemId, systemName, attacking, defending, defendersLeft,
                    attackerStrength, defenderStrength, "", "");
        }

        @JsonCreator
        public static BattleLost of(
                @JsonProperty("attackerId") int attackerId, @JsonProperty("systemId") int systemId,
                @JsonProperty("systemName") String systemName, @JsonProperty("attacking") int attacking,
                @JsonProperty("defending") int defending, @JsonProperty("defendersLeft") int defendersLeft,
                @JsonProperty("attackerStrength") @Nullable Double attackerStrength,
                @JsonProperty("defenderStrength") @Nullable Double defenderStrength,
                @JsonProperty("attackerName") @Nullable String attackerName,
                @JsonProperty("defenderName") @Nullable String defenderName) {
            return new BattleLost(attackerId, systemId, systemName, attacking, defending, defendersLeft,
                    attackerStrength != null ? attackerStrength : attacking,
                    defenderStrength != null ? defenderStrength : defending,
                    Objects.requireNonNullElse(attackerName, ""), Objects.requireNonNullElse(defenderName, ""));
        }
    }

    /**
     * The defender's side of a conquest.
     *
     * @param production what the system produced while the defender still held it; the defender no longer sees it
     *                   on the map afterwards. Null in reports stored before it was recorded.
     */
    record SystemLost(int defenderId, int attackerId, int systemId, String systemName,
                      int attacking, int defending, int attackersRemaining,
                      double attackerStrength, double defenderStrength, String attackerName, String defenderName,
                      @Nullable Integer production)
            implements TurnEvent {
        public SystemLost(int defenderId, int attackerId, int systemId, String systemName) {
            this(defenderId, attackerId, systemId, systemName, 0, 0, 0, 0, 0, "", "");
        }

        public SystemLost(int defenderId, int attackerId, int systemId, String systemName,
                          int attacking, int defending, int attackersRemaining,
                          double attackerStrength, double defenderStrength, String attackerName, String defenderName) {
            this(defenderId, attackerId, systemId, systemName, attacking, defending, attackersRemaining,
                    attackerStrength, defenderStrength, attackerName, defenderName, null);
        }

        public SystemLost(int defenderId, int attackerId, int systemId, String systemName,
                          int attacking, int defending, int attackersRemaining) {
            this(defenderId, attackerId, systemId, systemName, attacking, defending, attackersRemaining,
                    attacking, defending, "", "");
        }

        public SystemLost(int defenderId, int attackerId, int systemId, String systemName, int attacking, int defending,
                          int attackersRemaining, double attackerStrength, double defenderStrength) {
            this(defenderId, attackerId, systemId, systemName, attacking, defending, attackersRemaining,
                    attackerStrength, defenderStrength, "", "");
        }

        @JsonCreator
        public static SystemLost of(
                @JsonProperty("defenderId") int defenderId, @JsonProperty("attackerId") int attackerId,
                @JsonProperty("systemId") int systemId, @JsonProperty("systemName") String systemName,
                @JsonProperty("attacking") @Nullable Integer attacking,
                @JsonProperty("defending") @Nullable Integer defending,
                @JsonProperty("attackersRemaining") @Nullable Integer attackersRemaining,
                @JsonProperty("attackerStrength") @Nullable Double attackerStrength,
                @JsonProperty("defenderStrength") @Nullable Double defenderStrength,
                @JsonProperty("attackerName") @Nullable String attackerName,
                @JsonProperty("defenderName") @Nullable String defenderName,
                @JsonProperty("production") @Nullable Integer production) {
            int actualAttacking = Objects.requireNonNullElse(attacking, 0);
            int actualDefending = Objects.requireNonNullElse(defending, 0);
            return new SystemLost(defenderId, attackerId, systemId, systemName,
                    actualAttacking, actualDefending, Objects.requireNonNullElse(attackersRemaining, 0),
                    attackerStrength != null ? attackerStrength : actualAttacking,
                    defenderStrength != null ? defenderStrength : actualDefending,
                    Objects.requireNonNullElse(attackerName, ""), Objects.requireNonNullElse(defenderName, ""), production);
        }
    }

    record DefenseHeld(int defenderId, int systemId, String systemName,
                       int attacking, int defending, int defendersLeft,
                       double attackerStrength, double defenderStrength, String attackerName, String defenderName)
            implements TurnEvent {
        public DefenseHeld(int defenderId, int systemId, String systemName,
                           int attacking, int defendersLeft) {
            this(defenderId, systemId, systemName, attacking, 0, defendersLeft, attacking, 0, "", "");
        }

        public DefenseHeld(int defenderId, int systemId, String systemName,
                           int attacking, int defending, int defendersLeft) {
            this(defenderId, systemId, systemName, attacking, defending, defendersLeft, attacking, defending, "", "");
        }

        public DefenseHeld(int defenderId, int systemId, String systemName, int attacking, int defending,
                           int defendersLeft, double attackerStrength, double defenderStrength) {
            this(defenderId, systemId, systemName, attacking, defending, defendersLeft,
                    attackerStrength, defenderStrength, "", "");
        }

        @JsonCreator
        public static DefenseHeld of(
                @JsonProperty("defenderId") int defenderId, @JsonProperty("systemId") int systemId,
                @JsonProperty("systemName") String systemName, @JsonProperty("attacking") @Nullable Integer attacking,
                @JsonProperty("defending") @Nullable Integer defending,
                @JsonProperty("defendersLeft") @Nullable Integer defendersLeft,
                @JsonProperty("attackerStrength") @Nullable Double attackerStrength,
                @JsonProperty("defenderStrength") @Nullable Double defenderStrength,
                @JsonProperty("attackerName") @Nullable String attackerName,
                @JsonProperty("defenderName") @Nullable String defenderName) {
            int actualAttacking = Objects.requireNonNullElse(attacking, 0);
            int actualDefending = Objects.requireNonNullElse(defending, 0);
            return new DefenseHeld(defenderId, systemId, systemName, actualAttacking, actualDefending,
                    Objects.requireNonNullElse(defendersLeft, 0),
                    attackerStrength != null ? attackerStrength : actualAttacking,
                    defenderStrength != null ? defenderStrength : actualDefending,
                    Objects.requireNonNullElse(attackerName, ""), Objects.requireNonNullElse(defenderName, ""));
        }
    }

    record CoalitionBattle(int systemId, String systemName, @Nullable Integer previousOwner,
                           @Nullable Integer owner, String ownerName, List<CoalitionSide> sides,
                           List<Integer> fleetIds) implements TurnEvent {
        public CoalitionBattle(int systemId, String systemName, @Nullable Integer previousOwner,
                               @Nullable Integer owner, String ownerName, List<CoalitionSide> sides) {
            this(systemId, systemName, previousOwner, owner, ownerName, sides, List.of());
        }
        public CoalitionBattle { sides = List.copyOf(sides); fleetIds = List.copyOf(fleetIds); }
        @JsonCreator
        public static CoalitionBattle of(@JsonProperty("systemId") int systemId, @JsonProperty("systemName") String systemName,
                                         @JsonProperty("previousOwner") @Nullable Integer previousOwner, @JsonProperty("owner") @Nullable Integer owner,
                                         @JsonProperty("ownerName") String ownerName, @JsonProperty("sides") List<CoalitionSide> sides,
                                         @JsonProperty("fleetIds") @Nullable List<Integer> fleetIds) {
            return new CoalitionBattle(systemId, systemName, previousOwner, owner, ownerName, sides,
                    fleetIds == null ? List.of() : fleetIds);
        }
        public boolean wonBy(int player) { return sides.stream().anyMatch(side -> side.contains(player) && side.remaining() > 0); }
        public int lostBy(int player) {
            return sides.stream().flatMap(side -> side.members().stream()).filter(member -> member.playerId() == player)
                    .mapToInt(member -> member.ships() - member.remaining()).sum();
        }
        public int destroyedBy(int player) {
            return sides.stream().flatMap(side -> side.members().stream()).filter(member -> member.playerId() == player)
                    .mapToInt(CoalitionSide.Member::destroyed).sum();
        }
    }

    record Victory(int winnerId, int systemPercent, @Nullable Integer allianceId,
                   @Nullable List<String> winnerNames) implements TurnEvent {
        /** Threshold of a victory decided by the score after the last round, not by systems. */
        public static final int BY_SCORE = 0;
        public Victory { winnerNames = winnerNames == null ? List.of() : List.copyOf(winnerNames); }
        public boolean byScore() { return systemPercent == BY_SCORE; }
        public Victory(int winnerId, int systemPercent) { this(winnerId, systemPercent, null, List.of()); }
        public Victory(int winnerId) {
            this(winnerId, GameConfig.VICTORY_SYSTEM_PERCENT);
        }

        /** Historical reports without a threshold retain the original 70 percent rule. */
        @JsonCreator
        public static Victory of(@JsonProperty("winnerId") int winnerId,
                                 @JsonProperty("systemPercent") @Nullable Integer systemPercent,
                                 @JsonProperty("allianceId") @Nullable Integer allianceId,
                                 @JsonProperty("winnerNames") @Nullable List<String> winnerNames) {
            return new Victory(winnerId, systemPercent != null ? systemPercent : GameConfig.VICTORY_SYSTEM_PERCENT, allianceId, winnerNames);
        }
    }

    /**
     * SectorForces news after Galactic Empire's ticker: storms, quakes, supernovae, pirates and the coming end.
     * Which fields matter depends on {@link CosmicNews}; unused numbers are 0 and unused names empty.
     *
     * @param fleetNo    the owner's fleet number, 0 without a fleet
     * @param ships      ships involved: lost, fleeing, attacking pirates
     * @param remaining  ships left afterwards
     * @param round      round of an announced explosion, arrival or end of the game
     * @param targetName where refugees, pirates or a panicking fleet are heading
     */
    record Cosmic(CosmicNews news, @Nullable Integer systemId, String systemName, int fleetNo, int ships,
                  int remaining, int round, String targetName) implements TurnEvent {
        public Cosmic {
            systemName = Objects.requireNonNullElse(systemName, "");
            targetName = Objects.requireNonNullElse(targetName, "");
        }

        public OptionalInt system() {
            Integer id = systemId;
            return id == null ? OptionalInt.empty() : OptionalInt.of(id);
        }

        /** News about the whole galaxy, without a system. */
        public static Cosmic news(CosmicNews news) {
            return new Cosmic(news, null, "", 0, 0, 0, 0, "");
        }
    }

    /**
     * Score after the last round of a game with a round limit, best first.
     *
     * @param round the last round
     */
    record FinalScore(int round, List<ScoreLine> lines) implements TurnEvent {
        public FinalScore { lines = List.copyOf(lines); }
    }

    /** One empire's score: 400 per system, 25 per stationed ship, 20 per ship in flight. */
    record ScoreLine(int playerId, String name, int systems, int stationed, int inFlight, int points) {
    }

    /**
     * A planned later start of a joint attack that could not launch as planned: cancelled, or launched with fewer
     * ships than planned.
     *
     * @param systemId   the source system
     * @param targetId   the target system
     * @param planned    ships planned to launch
     * @param sent       ships actually launched; zero when cancelled
     */
    record JointDeparture(int playerId, int systemId, String systemName, int targetId, String targetName,
                          int planned, int sent, Outcome outcome) implements TurnEvent {
        /** Why the planned start changed. */
        public enum Outcome {
            /** The source changed hands before the start; nothing launched. */
            SOURCE_LOST,
            /** No ships were left at the source; nothing launched. */
            NO_SHIPS,
            /** The target can no longer be reached from the source; nothing launched. */
            NO_ROUTE,
            /** Fewer ships than planned were left; those launched. */
            REDUCED
        }
    }

    /**
     * First contact with another empire: one of its systems came into sight, or its fleet reached one of ours.
     * Alliances need it; it is reported once per pair and to both sides.
     *
     * @param systemId where the other empire was seen first
     */
    record EmpireMet(int playerId, int otherId, String otherName, int systemId, String systemName) implements TurnEvent {
    }

    /**
     * A change of the player's alliance (K11g), told to every party involved. {@code subjectId} is the empire that
     * acted (the founder's partner, the new member, who refused, withdrew, gave notice or left); it is the player
     * when the change concerns themselves.
     *
     * @param partners      the other members (or voters) of the alliance, comma-separated
     * @param effectiveTurn the round a departure takes effect; 0 for every other change
     */
    record AllianceChanged(int playerId, Change change, int groupId, int subjectId, String subjectName,
                           String partners, int effectiveTurn) implements TurnEvent {
        /** What happened to the alliance. */
        public enum Change { FOUNDED, JOINED, REJECTED, WITHDRAWN, ANNOUNCED, LEFT, DISSOLVED }

        public AllianceChanged {
            java.util.Objects.requireNonNull(change);
        }

        /** Whether the player did it themselves. */
        public boolean ownAction() { return subjectId == playerId; }
    }

    /**
     * An own fleet docked at an allied system (K11i): it waits there, keeps its ships and can be sent on or home.
     *
     * @param hostName the empire that owns the system
     */
    record FleetDocked(int playerId, int systemId, String systemName, String hostName, int ships, String fleetLabel)
            implements TurnEvent {
    }

    /**
     * An empire went under or nearly so (User 04.12.2026). {@code subjectId} is the empire concerned: the player itself
     * for {@link Fate#LAST_SYSTEM_LOST} and {@link Fate#FALLEN}, another empire the player has met for
     * {@link Fate#ELIMINATED}.
     */
    record EmpireFate(int playerId, Fate fate, int subjectId, String subjectName) implements TurnEvent {
        /** What happened to the empire. */
        public enum Fate { LAST_SYSTEM_LOST, FALLEN, ELIMINATED }

        public EmpireFate {
            Objects.requireNonNull(fate);
        }
    }

    /** End-of-game notice sent to every player other than the winner. */
    record Defeat(int winnerId, String winnerName, @Nullable List<Integer> winnerIds,
                  @Nullable Integer allianceId) implements TurnEvent {
        public Defeat(int winnerId, String winnerName) { this(winnerId, winnerName, List.of(winnerId), null); }
        public Defeat { winnerIds = winnerIds == null ? List.of(winnerId) : List.copyOf(winnerIds); }
        @Override public List<Integer> winnerIds() { return java.util.Objects.requireNonNull(winnerIds); }
    }
}
