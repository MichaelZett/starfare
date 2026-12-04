package de.zettsystems.starfare.testsupport;

import de.zettsystems.starfare.game.domain.GameState;
import java.util.Objects;

/** Empires added to a running test game hold nothing and count as fallen; this gives each one a system. */
public final class Empires {
    private Empires() { }

    /** Each player takes the first system nobody owns, with five ships. */
    public static GameState settle(GameState state, int... players) {
        for (int player : players) {
            var free = state.systems().stream().filter(system -> system.ownerId() == null).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No free system for empire " + player));
            state.systems().replaceAll(system -> Objects.equals(system.id(), free.id()) ? system.captureBy(player, 5) : system);
        }
        return state;
    }
}
