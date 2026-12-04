package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.diplomacy.values.AllianceGroup;
import de.zettsystems.starfare.diplomacy.values.DiplomacyState;
import de.zettsystems.starfare.economy.domain.Industry;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.CosmicEvent;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.Player;
import de.zettsystems.starfare.game.values.RandomnessLevel;
import de.zettsystems.starfare.game.values.RulesetRef;
import de.zettsystems.starfare.game.values.StarSystem;
import de.zettsystems.starfare.navigation.application.DefaultNavigationService;
import de.zettsystems.starfare.navigation.domain.Routes;
import de.zettsystems.starfare.navigation.values.FlightJourney;
import de.zettsystems.starfare.navigation.values.NavigationSettings;
import de.zettsystems.starfare.report.application.DefaultReportService;
import de.zettsystems.starfare.report.values.CosmicNews;
import de.zettsystems.starfare.report.values.TurnEvent;
import org.junit.jupiter.api.Test;

import java.io.Serial;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * User 04.12.2026: Extended 2.1.0 has the classic events, adapted to industry and stations, and four of its own.
 * Every roll strikes and every random choice takes the first candidate, so each test switches on one event.
 */
class ExtendedCosmicEventsTest {
    /** Every roll strikes and every random choice takes the first candidate. */
    private static final class FirstChoice extends Random {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public double nextDouble() { return 0.0; }

        @Override
        public int nextInt(int bound) { return 0; }
    }

    private final CosmicEvents events = new CosmicEvents(new DefaultReportService(), FirstChoice::new);

    @Test
    void prosperityAddsACapacityPointAndTheProductionFollows() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.PROSPERITY);

        events.resolve(state);

        assertThat(industry(state, 1).capacity()).isEqualTo(11);
        assertThat(state.getSystem(1).productionPerTurn()).isEqualTo(11);
        assertThat(news(state, 1)).containsExactly(new TurnEvent.Cosmic(CosmicNews.CAPACITY_GAIN, 1, "Alpha", 0, 1, 11, 0, ""));
    }

    @Test
    void anIndustrialAccidentTakesTheProgressOfTheCurrentLevel() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.INDUSTRIAL_ACCIDENT);
        state.planIndustrialExpansion(3, industry(state, 3).allocateExpansion(4));
        state.completeIndustrialProduction(3, industry(state, 3).expandForOneTurn(), 0);
        assertThat(industry(state, 3).expansionProgress()).isEqualTo(4);

        events.resolve(state);

        assertThat(industry(state, 3)).isEqualTo(new Industry(8, 4, 0));
        assertThat(news(state, 2)).containsExactly(new TurnEvent.Cosmic(CosmicNews.INDUSTRIAL_ACCIDENT, 3, "Enemy", 0, 4, 8, 0, ""));
        assertThat(news(state, 1)).as("worlds without progress lose nothing").isEmpty();
    }

    @Test
    void aTechnologyBoostFinishesTheCurrentLevelAtOnce() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.TECHNOLOGY_BOOST);
        state.planIndustrialExpansion(3, industry(state, 3).allocateExpansion(3));

        events.resolve(state);

        assertThat(industry(state, 3)).isEqualTo(new Industry(9, 3, 0));
        assertThat(state.getSystem(3).productionPerTurn()).isEqualTo(6);
        assertThat(news(state, 2)).containsExactly(new TurnEvent.Cosmic(CosmicNews.TECHNOLOGY_BOOST, 3, "Enemy", 0, 1, 9, 0, ""));
    }

    @Test
    void aStationOutageHoldsFleetsThereUntilItWorksAgain() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.STATION_OUTAGE);
        int turn = state.turn();

        events.resolve(state);

        assertThat(state.cosmic().stationDown(1, turn + 1)).isTrue();
        assertThat(state.cosmic().stationDown(1, turn + 3)).isFalse();
        assertThat(news(state, 1)).containsExactly(new TurnEvent.Cosmic(CosmicNews.STATION_OUTAGE, 1, "Alpha", 0, 0, 0, turn + 2, ""));
        assertThat(news(state, 2)).as("only the owner and its allies route through it").isEmpty();

        state.nextTurn();
        assertThat(Routes.stationAllowed(state, 1, 1)).as("a fleet may still land and start there").isTrue();
        assertThat(Routes.waypointAllowed(state, 1, 1)).isFalse();
        Fleet waiting = new Fleet(50, 1, 7, 2, 1, 5, turn, state.turn(),
                new FlightJourney(List.of(2, 1, 3), 1, FlightJourney.Phase.STATION, state.turn(), state.turn() + 4));
        state.fleets().add(waiting);
        var navigation = new DefaultNavigationService();
        navigation.departReadyFleets(state);
        assertThat(state.fleets().getFirst().journey()).extracting(FlightJourney::phase).isEqualTo(FlightJourney.Phase.BLOCKED);

        state.nextTurn();
        state.nextTurn();
        assertThat(Routes.waypointAllowed(state, 1, 1)).isTrue();
        // As in a round: the access is refreshed at its end, the fleet departs in the next one.
        navigation.refreshStationAccess(state, state.turn());
        state.nextTurn();
        navigation.departReadyFleets(state);
        assertThat(state.fleets().getFirst().toSystemId()).as("back in service, the fleet flies on").isEqualTo(3);
        assertThat(state.fleets().getFirst().inFlight()).isTrue();
    }

    @Test
    void aWormholeCarriesAFleetPastItsStationsToArriveNextRound() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.WORMHOLE);
        int turn = state.turn();
        state.fleets().add(new Fleet(50, 1, 7, 1, 2, 5, turn, turn + 3,
                new FlightJourney(List.of(1, 2, 3), 1, FlightJourney.Phase.FLYING, 0, turn + 8)));

        events.resolve(state);

        Fleet jumped = state.fleets().getFirst();
        assertThat(jumped.toSystemId()).isEqualTo(3);
        assertThat(jumped.arrivalTurn()).isEqualTo(turn + 2);
        assertThat(jumped.journey()).isEqualTo(new FlightJourney(List.of(1, 3), 1, FlightJourney.Phase.FLYING, 0, turn + 2, null, true));
        assertThat(news(state, 1)).containsExactly(new TurnEvent.Cosmic(CosmicNews.WORMHOLE, 3, "Enemy", 7, 5, 0, turn + 2, ""));
    }

    @Test
    void theFlightEventsPassFleetsWaitingAtAStationBy() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.COSMIC_STORM);
        int turn = state.turn();
        var waitingJourney = new FlightJourney(List.of(2, 1, 3), 1, FlightJourney.Phase.STATION, turn + 1, turn + 6);
        state.fleets().add(new Fleet(50, 1, 7, 2, 1, 5, turn - 2, turn, waitingJourney));
        state.fleets().add(new Fleet(51, 1, 8, 1, 3, 5, turn, turn + 3,
                new FlightJourney(List.of(1, 3), 1, FlightJourney.Phase.FLYING, 0, turn + 3)));

        events.resolve(state);

        assertThat(state.fleets().get(0).journey()).as("waiting at a station, not in hyperspace").isEqualTo(waitingJourney);
        assertThat(state.fleets().get(1).arrivalTurn()).isEqualTo(turn + 4);
        assertThat(state.fleets().get(1).journey()).extracting(FlightJourney::finalArrivalTurn).isEqualTo(turn + 4);
    }

    @Test
    void aSpacetimeQuakeBringsTheWholeItineraryForward() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.SPACETIME_QUAKE);
        int turn = state.turn();
        state.fleets().add(new Fleet(51, 1, 8, 1, 2, 5, turn, turn + 5,
                new FlightJourney(List.of(1, 2, 3), 1, FlightJourney.Phase.FLYING, 0, turn + 9)));

        events.resolve(state);

        assertThat(state.fleets().getFirst().arrivalTurn()).isEqualTo(CosmicEvents.halved(turn + 1, turn + 5));
        assertThat(state.fleets().getFirst().journey()).extracting(FlightJourney::finalArrivalTurn)
                .isEqualTo(turn + 9 - (turn + 5 - CosmicEvents.halved(turn + 1, turn + 5)));
    }

    @Test
    void worldsDefectOnlyToEmpiresWithoutAnAlly() {
        GameState allied = nearNeutral(galaxy(RulesetRef.EXTENDED, CosmicEvent.DEFECTION));
        allied.agreeTreaties(new DiplomacyState(2, List.of(new AllianceGroup(1, Set.of(1, 2), allied.turn(), Map.of())), List.of()));

        events.resolve(allied);

        assertThat(allied.getSystem(4).ownerId()).as("both empires have an ally").isNull();

        GameState alone = nearNeutral(galaxy(RulesetRef.EXTENDED, CosmicEvent.DEFECTION));
        events.resolve(alone);
        assertThat(alone.getSystem(4).ownerId()).isEqualTo(1);
    }

    /** The neutral world next to Alpha, within reach of a defection to the first empire. */
    private static GameState nearNeutral(GameState state) {
        state.systems().set(3, new StarSystem(4, "Neutral", 300, 100, null, 4, 5, true));
        return state;
    }

    @Test
    void aGameOfTheExtendedRulesBeforeTheEventsStaysWithoutThem() {
        GameState state = galaxy(RulesetRef.EXTENDED_WITHOUT_EVENTS, CosmicEvent.PROSPERITY);

        events.resolve(state);

        assertThat(industry(state, 1).capacity()).isEqualTo(10);
        assertThat(news(state, 1)).isEmpty();
    }

    @Test
    void aSupernovaOfAnExtendedWorldKeepsTheStoredIndustryValid() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.SUPERNOVA);
        state.updateCosmic(cosmic -> cosmic.destabilize(2, state.turn()));

        events.resolve(state);

        assertThat(state.destroyed(2)).isTrue();
        assertThat(state.getSystem(2).productionPerTurn()).isZero();
        assertThat(GameState.fromSnapshot(GameState.toSnapshot(state)).destroyed(2)).as("the snapshot still loads").isTrue();
    }

    @Test
    void aSunTurnsUnstableThreeRoundsAheadInExtended() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.SUPERNOVA);
        int explosion = state.turn() + CosmicEvents.EXTENDED_SUPERNOVA_WARNING;

        events.resolve(state);

        assertThat(state.cosmic().unstableSystems()).containsExactly(Map.entry(1, explosion));
        assertThat(news(state, 1)).containsExactly(new TurnEvent.Cosmic(CosmicNews.SUN_UNSTABLE, 1, "Alpha", 0, 0, 0, explosion, ""));
    }

    @Test
    void theLeadingEmpireIsHitThreeTimesAndNeutralWorldsTwiceAsOftenAsTheOthers() {
        GameState state = galaxy(RulesetRef.EXTENDED, CosmicEvent.SUPERNOVA);
        List<StarSystem> candidates = List.of(state.getSystem(2), state.getSystem(3), state.getSystem(4));

        assertThat(CosmicEvents.leaderMoreOften(state, candidates, 0.49).name()).as("3 of 6").isEqualTo("Beta");
        assertThat(CosmicEvents.leaderMoreOften(state, candidates, 0.51).name()).as("1 of 6").isEqualTo("Enemy");
        assertThat(CosmicEvents.leaderMoreOften(state, candidates, 0.67).name()).as("2 of 6").isEqualTo("Neutral");
    }

    /** The galaxy of {@code ExtendedStates} with one event at medium randomness, in rules of the given version. */
    private static GameState galaxy(RulesetRef rules, CosmicEvent event) {
        GameState state = new GameState();
        state.resetForNewGame();
        state.rememberSetup(GameSetup.defaults().selectRuleset(rules).chooseRandomness(RandomnessLevel.MEDIUM)
                .chooseEvents(Set.of(event)));
        state.players().addAll(List.of(new Player(1, "Human", false, "#111111"), new Player(2, "Opponent", true, "#222222")));
        state.systems().add(new StarSystem(1, "Alpha", 100, 100, 1, 12, 10, false));
        state.systems().add(new StarSystem(2, "Beta", 200, 100, 1, 3, 4, false));
        state.systems().add(new StarSystem(3, "Enemy", 3000, 1800, 2, 30, 8, false));
        state.systems().add(new StarSystem(4, "Neutral", 2600, 1500, null, 4, 5, true));
        state.configureNavigation(new NavigationSettings(5000));
        state.initializeIndustry();
        state.start();
        return state;
    }

    private static Industry industry(GameState state, int systemId) {
        return state.industries().get(systemId);
    }

    private static List<TurnEvent.Cosmic> news(GameState state, int player) {
        var report = state.reports().get(player);
        if (report == null) { return List.of(); }
        return report.events().stream().filter(TurnEvent.Cosmic.class::isInstance).map(TurnEvent.Cosmic.class::cast).toList();
    }
}
