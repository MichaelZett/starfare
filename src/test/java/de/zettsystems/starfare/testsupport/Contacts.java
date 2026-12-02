package de.zettsystems.starfare.testsupport;

import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.Player;

/** Alliances need empires that have met; tests about treaties start with everyone acquainted. */
public final class Contacts {
    private Contacts() { }

    /** Lets every pair of current players meet, without report lines. */
    public static GameState meetEveryone(GameState state) {
        for (Player left : state.players()) {
            for (Player right : state.players()) {
                state.meet(left.id(), right.id());
            }
        }
        return state;
    }
}
