package de.zettsystems.starfare.game.values;

/**
 * Random events of the SectorForces variant, after Galactic Empire (1983). Each has its own chance per
 * round; {@link EventFrequency} scales all of them. The base chances add up to 0.26 per round; the gains of K10
 * (reinforcements, prosperity, defection) took their share from the older losses instead of adding to it.
 */
public enum CosmicEvent {
    /** Every fleet in hyperspace arrives one round later. */
    COSMIC_STORM(0.07),
    /** Every fleet in hyperspace has its remaining travel time halved. */
    SPACETIME_QUAKE(0.035),
    /** One fleet in hyperspace loses up to half of its ships. */
    DISAPPEARANCE(0.035),
    /** One world loses part of its garrison. */
    SPACEPORT_QUAKE(0.03),
    /** A sun turns unstable and explodes one round later, destroying its world. */
    SUPERNOVA(0.025),
    /** The neutral garrison of an exploding world flees as pirates. Needs {@link #SUPERNOVA}. */
    PIRATES(0.0),
    /** A world of a random empire gains two or three rounds of its production as extra ships at once. */
    REINFORCEMENTS(0.03),
    /** A world of a random empire produces one ship more per round for good. */
    PROSPERITY(0.02),
    /** A neutral world near an empire joins it with its garrison; weak empires are chosen more often. */
    DEFECTION(0.015);

    private final double baseChance;

    CosmicEvent(double baseChance) {
        this.baseChance = baseChance;
    }

    public double baseChance() {
        return baseChance;
    }
}
