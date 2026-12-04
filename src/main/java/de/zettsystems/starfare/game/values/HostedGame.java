package de.zettsystems.starfare.game.values;

import org.jspecify.annotations.Nullable;

/**
 * A game created by its host in one step: the host's seat, if one was free, and whether a game against the computer
 * started at once.
 */
public record HostedGame(GameId id, @Nullable Integer seat, boolean started) {
}
