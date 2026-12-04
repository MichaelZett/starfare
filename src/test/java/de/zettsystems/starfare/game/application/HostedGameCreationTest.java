package de.zettsystems.starfare.game.application;

import de.zettsystems.starfare.AbstractIntegrationTest;
import de.zettsystems.starfare.game.values.GameSetup;
import de.zettsystems.starfare.game.values.GameVisibility;
import de.zettsystems.starfare.game.values.HostedGame;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The new-game wizard creates, seats the host, opens to all and starts in one save: one by one these steps wrote the
 * game three times in the request that opens its map (platform measurement 04.12.2026).
 */
class HostedGameCreationTest extends AbstractIntegrationTest {
    @Autowired private GameService games;

    @Test
    void aGameAgainstTheComputerIsCreatedSeatedAndStartedWithOneSave() {
        long before = registry.version();

        HostedGame created = games.newHostedGame(GameSetup.defaults(), "alice", "Solo", "Alice", "Vega Union", false);

        assertThat(registry.version() - before).as("saves").isOne();
        assertThat(created.started()).isTrue();
        Integer seat = created.seat();
        assertThat(seat).isNotNull();
        registry.readState(created.id(), state -> {
            assertThat(state.started()).isTrue();
            assertThat(state.seatByUser()).containsEntry("alice", seat);
            assertThat(state.joinedHumanPlayerIds()).containsExactly(seat);
            var host = state.players().stream().filter(player -> player.id() == seat).findFirst().orElseThrow();
            assertThat(host.name()).isEqualTo("Alice");
            assertThat(host.empireName()).isEqualTo("Vega Union");
            return null;
        });
        assertThat(registry.require(created.id()).hostPlayerId()).isEqualTo("alice");
    }

    @Test
    void aGameForSeveralPeopleOpensToAllAndWaitsForThem() {
        long before = registry.version();

        HostedGame created = games.newHostedGame(GameSetup.defaults().seatPlayers(2, 1), "alice", "Open", "Alice", "",
                true);

        assertThat(registry.version() - before).as("saves").isOne();
        assertThat(created.started()).isFalse();
        assertThat(created.seat()).isNotNull();
        registry.readState(created.id(), state -> {
            assertThat(state.started()).isFalse();
            assertThat(state.visibility()).isEqualTo(GameVisibility.PUBLIC);
            assertThat(state.seatByUser()).containsKey("alice");
            return null;
        });
        assertThat(games.canStartGame(created.id(), "alice")).as("the second seat is still free").isFalse();
    }
}
