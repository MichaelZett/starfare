package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.economy.values.IndustryView;
import de.zettsystems.starfare.game.values.VisibleSystem;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MapRendererLabelTest {

    @Test
    void expansionShareFollowsTheShipProduction() {
        assertThat(MapRenderer.productionLabel(own(3, null, new IndustryView(4, 1, 0, 2, 0, false)))).isEqualTo("P:3 ↑1");
        assertThat(MapRenderer.productionLabel(own(3, 2, new IndustryView(4, 1, 0, 2, 0, false)))).isEqualTo("P:3 (1) ↑1");
    }

    @Test
    void noMarkerWithoutExpansionOrIndustry() {
        assertThat(MapRenderer.productionLabel(own(4, null, new IndustryView(4, 0, 0, 2, 0, false)))).isEqualTo("P:4");
        assertThat(MapRenderer.productionLabel(own(4, 3, null))).isEqualTo("P:4 (1)");
    }

    private static VisibleSystem own(int production, @Nullable Integer routed, @Nullable IndustryView industry) {
        return new VisibleSystem(1, "Altair", 0, 0, 1, 3, production, true, "#0077bb", 1, false,
                routed, 3, List.of(), industry);
    }
}
