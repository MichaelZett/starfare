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
        assertThat(MapRenderer.productionLabel(own(3, null, new IndustryView(4, 1, 0, 2, 0, 0)))).isEqualTo("3 ↑1");
        assertThat(MapRenderer.productionLabel(own(3, 2, new IndustryView(4, 1, 0, 2, 0, 0)))).isEqualTo("3 (1) ↑1");
    }

    @Test
    void noMarkerWithoutExpansionOrIndustry() {
        assertThat(MapRenderer.productionLabel(own(4, null, new IndustryView(4, 0, 0, 2, 0, 0)))).isEqualTo("4");
        assertThat(MapRenderer.productionLabel(own(4, 3, null))).isEqualTo("4 (1)");
    }

    @Test
    void theAriaLabelReadsGarrisonAndProductionOutInWords() {
        assertThat(MapRenderer.ariaLabel(own(4, null, null), 3, false)).isEqualTo("Altair, Garnison 3, Produktion 4");
        assertThat(MapRenderer.ariaLabel(own(7, null, null), 19, true)).isEqualTo("Altair, Garnison etwa 19, Produktion etwa 7");
        var unknownProduction = new VisibleSystem(2, "Deneb", 0, 0, 2, 5, null, false, null, 1, true, null, List.of());
        assertThat(MapRenderer.ariaLabel(unknownProduction, 5, true)).isEqualTo("Deneb, Garnison etwa 5");
    }

    private static VisibleSystem own(int production, @Nullable Integer routed, @Nullable IndustryView industry) {
        return new VisibleSystem(1, "Altair", 0, 0, 1, 3, production, true, "#0077bb", 1, false,
                routed, 3, List.of(), industry);
    }
}
