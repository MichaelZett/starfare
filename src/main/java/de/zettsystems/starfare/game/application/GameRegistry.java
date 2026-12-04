package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.game.domain.GameSession;
import de.zettsystems.starfare.game.domain.GameState;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.GameSetup;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.time.Duration;
import java.util.function.Function;

public interface GameRegistry {
    default de.zettsystems.starfare.game.values.RulesetCatalog rulesets() {
        return de.zettsystems.starfare.game.values.RulesetCatalog.builtIn();
    }


    GameId createGame(GameSetup requestedSetup, @Nullable String hostPlayerId, String name);

    GameId createGame(GameSetup setup);

    /**
     * Creates a game, seats its host, opens it to all if asked and starts a game against the computer, all in one
     * state that is saved once (measurement 04.12.2026: creating and joining one by one wrote it three times).
     */
    de.zettsystems.starfare.game.values.HostedGame createHostedGame(GameSetup requestedSetup, String hostPlayerId,
            String name, String playerName, String empireName, boolean openToAll);

    List<GameId> listIds();

    /** See {@link GameSessionStore#version()}: unchanged while no game was saved, deleted or unloaded. */
    long version();

    default List<GameId> loadedIds() {
        return listIds();
    }

    Optional<GameSession> find(GameId id);

    /** Summary of an unloaded game, without loading it; empty for loaded or unknown games. */
    default Optional<de.zettsystems.starfare.game.values.GameSummary> parkedSummary(GameId id) {
        return Optional.empty();
    }

    GameSession require(GameId id);

    void touch(GameId id);

    <T> T readState(GameId id, Function<GameState, T> fn);

    <T> T writeState(GameId id, Function<GameState, T> fn);

    Optional<Integer> claimSeat(GameId id, @Nullable String playerId);

    Optional<Integer> claimSeat(GameId id, @Nullable String playerId, String playerName, String empireName);

    Optional<Integer> seatOf(GameId id, @Nullable String playerId);

    boolean joinHumanPlayer(GameId id, int playerId);

    boolean canStartGame(GameId id);

    boolean startGame(GameId id);

    void abortGame(GameId id);

    int unloadInactiveSingleHumanGames(Duration inactivity);
}
