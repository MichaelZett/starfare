package de.zettsystems.starfare.game.values;

/**
 * How often random cosmic events strike a SectorForces game; the randomness level of the game chooses it. With all
 * events on, a game sees about 0.8 / 1.6 / 2.6 of them in ten rounds (K10a: the user found 1.3 / 2.6 / 5.2 too many).
 */
public enum EventFrequency {
    OFF(0.0),
    RARE(0.3),
    NORMAL(0.6),
    /** The base chance of every event. */
    FREQUENT(1.0);

    private final double factor;

    EventFrequency(double factor) {
        this.factor = factor;
    }

    /** Scales the base chance of an event per round. */
    public double scale(double baseChance) {
        return baseChance * factor;
    }
}
