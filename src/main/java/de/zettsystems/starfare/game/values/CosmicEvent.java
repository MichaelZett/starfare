package de.zettsystems.starfare.game.values;

/**
 * Random events after Galactic Empire (1983). Each has its own chance per round; {@link EventFrequency} scales all of
 * them. The base chances add up to 0.26 per round in both rules: the gains of K10 (reinforcements, prosperity,
 * defection) took their share from the older losses, and the extended rules (User 04.12.2026) give part of every
 * share to four events of their own, which need industry and stations and so only exist there.
 */
public enum CosmicEvent {
    /** Every fleet in hyperspace arrives one round later. */
    COSMIC_STORM(0.07, 0.05),
    /** Every fleet in hyperspace has its remaining travel time halved. */
    SPACETIME_QUAKE(0.035, 0.025),
    /** One fleet in hyperspace loses up to half of its ships. */
    DISAPPEARANCE(0.035, 0.025),
    /** One world loses part of its garrison. */
    SPACEPORT_QUAKE(0.03, 0.02),
    /**
     * A sun turns unstable and explodes one round later (three in Extended), destroying its world. In Extended it never
     * splits an empire's star roads and prefers the leading empire's worlds.
     */
    SUPERNOVA(0.025, 0.02),
    /** The neutral garrison of an exploding world flees as pirates. Needs {@link #SUPERNOVA}. */
    PIRATES(0.0, 0.0),
    /** A world of a random empire gains two or three rounds of its production as extra ships at once. */
    REINFORCEMENTS(0.03, 0.02),
    /** A world of a random empire produces one ship more per round for good; in Extended it gains a capacity point. */
    PROSPERITY(0.02, 0.015),
    /**
     * A neutral world near an empire joins it with its garrison; weak empires are chosen more often. In Extended only
     * empires without an ally receive one.
     */
    DEFECTION(0.015, 0.01),
    /** Extended: a world of a random empire loses the progress of its current expansion level. */
    INDUSTRIAL_ACCIDENT(0.0, 0.02),
    /** Extended: a system of an empire serves as no intermediate station for two or three rounds. */
    STATION_OUTAGE(0.0, 0.02),
    /** Extended: one fleet in hyperspace skips its remaining stations and arrives in the next round. */
    WORMHOLE(0.0, 0.02),
    /** Extended: a world of a random empire finishes its current expansion level at once. */
    TECHNOLOGY_BOOST(0.0, 0.015);

    private final double classicChance;
    private final double extendedChance;

    CosmicEvent(double classicChance, double extendedChance) {
        this.classicChance = classicChance;
        this.extendedChance = extendedChance;
    }

    /** Chance per round at the normal frequency under the given rules. */
    public double baseChance(RulesetRef rules) {
        return rules.isExtended() ? extendedChance : classicChance;
    }

    /** Whether the event exists under the given rules; pirates follow the supernova. */
    public boolean availableIn(RulesetRef rules) {
        return this == PIRATES || baseChance(rules) > 0;
    }
}
