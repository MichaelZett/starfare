package de.zettsystems.starfare.game.values;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SectorOptionsTest {

    @Test
    void everythingIsOffByDefaultButEveryEventIsPreselected() {
        SectorOptions none = SectorOptions.none();
        assertThat(none.isDefault()).isTrue();
        assertThat(none.activeEvents()).isEmpty();
        assertThat(none.enabledEvents()).containsExactlyInAnyOrder(CosmicEvent.values());
        assertThat(none.chance(CosmicEvent.COSMIC_STORM, RulesetRef.SECTOR_FORCES)).isZero();
        assertThat(SectorOptions.orNone(null)).isEqualTo(none);
    }

    @Test
    void aGameSeesFewEventsInTenRounds() {
        for (RulesetRef rules : java.util.List.of(RulesetRef.SECTOR_FORCES, RulesetRef.EXTENDED)) {
            assertThat(eventsInTenRounds(EventFrequency.RARE, rules)).as(rules.variant()).isCloseTo(0.78, within(1e-9));
            assertThat(eventsInTenRounds(EventFrequency.NORMAL, rules)).as(rules.variant()).isCloseTo(1.56, within(1e-9));
            assertThat(eventsInTenRounds(EventFrequency.FREQUENT, rules)).as(rules.variant()).isCloseTo(2.6, within(1e-9));
        }
    }

    /** User 04.12.2026: Extended has four events of its own, Classic keeps exactly its nine. */
    @Test
    void eachRuleOffersItsOwnEvents() {
        var extendedOnly = EnumSet.of(CosmicEvent.INDUSTRIAL_ACCIDENT, CosmicEvent.STATION_OUTAGE, CosmicEvent.WORMHOLE,
                CosmicEvent.TECHNOLOGY_BOOST);
        for (CosmicEvent event : CosmicEvent.values()) {
            assertThat(event.availableIn(RulesetRef.EXTENDED)).as(event.name()).isTrue();
            assertThat(event.availableIn(RulesetRef.SECTOR_FORCES)).as(event.name()).isEqualTo(!extendedOnly.contains(event));
        }
    }

    private static double eventsInTenRounds(EventFrequency frequency, RulesetRef rules) {
        var options = new SectorOptions(frequency, EnumSet.allOf(CosmicEvent.class), false, 0);
        double perRound = 0;
        for (CosmicEvent event : CosmicEvent.values()) { perRound += options.chance(event, rules); }
        return 10 * perRound;
    }

    @Test
    void theMasterSwitchScalesEveryEnabledEvent() {
        var events = EnumSet.of(CosmicEvent.COSMIC_STORM, CosmicEvent.SUPERNOVA);
        var rare = new SectorOptions(EventFrequency.RARE, events, false, 0);
        var normal = new SectorOptions(EventFrequency.NORMAL, events, false, 0);
        assertThat(normal.chance(CosmicEvent.COSMIC_STORM, RulesetRef.SECTOR_FORCES)).isCloseTo(0.042, within(1e-9));
        assertThat(rare.chance(CosmicEvent.COSMIC_STORM, RulesetRef.SECTOR_FORCES)).isCloseTo(0.021, within(1e-9));
        assertThat(normal.chance(CosmicEvent.SPACEPORT_QUAKE, RulesetRef.SECTOR_FORCES)).as("switched off").isZero();
        assertThat(normal.activeEvents()).containsExactly(CosmicEvent.COSMIC_STORM, CosmicEvent.SUPERNOVA);
        assertThat(normal.isDefault()).isFalse();
    }

    @Test
    void piratesNeedTheSupernova() {
        var withoutSupernova = new SectorOptions(EventFrequency.NORMAL, Set.of(CosmicEvent.PIRATES), false, 0);
        var withSupernova = new SectorOptions(EventFrequency.NORMAL,
                Set.of(CosmicEvent.PIRATES, CosmicEvent.SUPERNOVA), false, 0);
        assertThat(withoutSupernova.enabled(CosmicEvent.PIRATES)).isFalse();
        assertThat(withSupernova.enabled(CosmicEvent.PIRATES)).isTrue();
    }

    @Test
    void theRoundLimitIsClampedAndZeroMeansNoLimit() {
        assertThat(new SectorOptions(EventFrequency.OFF, Set.of(), false, 3).roundLimit())
                .isEqualTo(SectorOptions.MIN_ROUND_LIMIT);
        assertThat(new SectorOptions(EventFrequency.OFF, Set.of(), false, 9999).roundLimit())
                .isEqualTo(SectorOptions.MAX_ROUND_LIMIT);
        var none = new SectorOptions(EventFrequency.OFF, Set.of(), false, -4);
        assertThat(none.hasRoundLimit()).isFalse();
        assertThat(new SectorOptions(null, null, true, 0).eventFrequency()).isEqualTo(EventFrequency.OFF);
    }

    @Test
    void onlySectorForcesKeepsBalanceAndRoundLimitWhileExtendedKeepsTheEvents() {
        var chosen = new SectorOptions(EventFrequency.NORMAL, Set.of(CosmicEvent.SUPERNOVA), true, 40);
        GameSetup sector = GameSetup.defaults().chooseRandomness(RandomnessLevel.MEDIUM)
                .chooseEvents(Set.of(CosmicEvent.SUPERNOVA)).limitRounds(40);
        assertThat(sector.sectorOptions()).isEqualTo(chosen);
        assertThat(sector.selectRuleset(RulesetRef.EXTENDED).sectorOptions())
                .isEqualTo(new SectorOptions(EventFrequency.NORMAL, Set.of(CosmicEvent.SUPERNOVA), false, 0));
        assertThat(sector.selectRuleset(RulesetRef.EXTENDED_WITHOUT_EVENTS).sectorOptions()).isEqualTo(SectorOptions.none());
        assertThat(sector.chooseComputerStrength(ComputerStrength.EASY).sectorOptions()).isEqualTo(chosen);
    }
}
