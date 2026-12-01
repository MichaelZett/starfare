package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.fleet.values.SendResult;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** A refused send names its reason instead of a bare "invalid command". */
class SendRejectionTextTest {

    @Test
    void everyResultHasItsOwnText() {
        assertThat(SendFleetDialog.rejection(SendResult.TOO_MANY_SHIPS)).contains("Schiffe");
        assertThat(SendFleetDialog.rejection(SendResult.NO_ROUTE)).isEqualTo("Kein erreichbarer Weg über eigene Systeme");
        assertThat(Arrays.stream(SendResult.values()).map(SendFleetDialog::rejection).distinct())
                .hasSize(SendResult.values().length)
                .allSatisfy(text -> assertThat(text).isNotBlank().doesNotStartWith("map.").doesNotStartWith("navigation."));
    }
}
