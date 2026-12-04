package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.IntegerField;
import de.zettsystems.starfare.testsupport.FleetUiStates;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationJourneyTest extends AbstractMapJourneyTest {
    @Test
    void routePreviewRefuellingAndStationLossPersistWithoutInventingAnArrival() {
        openGame(FleetUiStates.navigation(), "Navigation Browserless");
        int arrival = 1 + games.routeFor(id, player, 1, 4).orElseThrow().rounds();
        assertThat(text("app-header-empire")).isEqualTo("Navigation Empire");
        assertThat(games.addStandingOrder(id, player, 2, 1, 2)).isTrue();
        reloadMap();
        select("Alpha");
        assertThat(text("system-metric-rate")).contains("4 (+2/Runde)");
        assertThat(text("system-details-owner")).contains("Navigation Empire").doesNotContain("Navigator");
        cardAction("system-transfer-row", "Beta → Alpha", "Aufheben");
        assertThat(view().standingOrders()).singleElement().satisfies(route -> assertThat(route.toSystemId()).isEqualTo(4));
        assertThat(text("system-metric-rate")).contains("4 (+0/Runde)");
        assertPreview(arrival);
        openSend("Alpha", "Delta", false);
        enterAmount(10);
        dialogClick("Flotte senden");
        assertThat(view().plannedOrders()).hasSize(1);
        assertThat(find(Div.class).withClassName("fleet-lane-planned").all()).hasSize(3)
                .noneMatch(lane -> lane.getClassNames().contains(MapRenderer.DEEP_SPACE_CLASS));
        assertThat(find(Div.class).withClassName("fleet-lane-standing").all()).hasSize(3);
        assertRefuellingAndBlock(arrival);
    }

    private void assertPreview(int arrival) {
        select("Alpha");
        click("Flotte senden");
        assertThat(find(Div.class).withClassName("map-range-circle").all()).hasSize(1);
        assertThat(mapSystem("Beta").getElement().getAttribute("data-reach")).isEqualTo("direct");
        assertThat(mapSystem("Delta").getElement().getAttribute("data-reach")).isEqualTo("stations");
        assertThat(mapSystem("Remote 5").getElement().getAttribute("data-reach")).isEqualTo("none");
        assertThat(mapSystem("Beta").getElement().getProperty("title")).contains("Direkt erreichbar").doesNotContain("%");
        assertThat(mapSystem("Delta").getElement().getProperty("title")).contains("Über 2 Stationen");
        select("Delta");
        assertThat(find(Button.class, openedDialog()).withClassName("route-stop").all())
                .extracting(Button::getText).containsExactly("Alpha", "Beta", "Gamma", "Delta");
        int amount = find(IntegerField.class, openedDialog()).single().getValue();
        test(find(Button.class, openedDialog()).withAttribute("data-route-system", "2").single()).click();
        assertThat(find(IntegerField.class, openedDialog()).single().getValue()).isEqualTo(amount);
        assertThat(view().plannedOrders()).isEmpty();
        assertThat(text("send-fleet-duration")).contains("2 Aufenthalten", "Ankunft Runde " + arrival);
        assertThat(text("send-fleet-range")).isEqualTo("Über 2 Stationen");
        // User 04.12.2026: with a star-road route Deep Space waits, unchosen, in the collapsed details.
        Checkbox detour = find(Checkbox.class, openedDialog()).withClassName("send-fleet-deep-space").single();
        assertThat(detour.getValue()).isFalse();
        var details = detour.findAncestor(com.vaadin.flow.component.details.Details.class);
        assertThat(details).isNotNull();
        assertThat(java.util.Objects.requireNonNull(details).isOpened()).isFalse();
        dialogClick("Abbrechen");
        openSend("Alpha", "Remote 5", false);
        assertThat(text("send-fleet-duration")).contains("Kein erreichbarer Weg");
        assertThat(text("send-fleet-range")).isEqualTo("Nur über Deep Space");
        // Without star roads Deep Space is chosen at once; without it the target cannot be reached.
        Checkbox deepSpace = find(Checkbox.class, openedDialog()).withClassName("send-fleet-deep-space").single();
        int direct = games.deepSpaceFor(id, player, 1, 5).orElseThrow().rounds();
        assertThat(deepSpace.getValue()).isTrue();
        assertThat(deepSpace.findAncestor(com.vaadin.flow.component.details.Details.class))
                .as("the only way stays in front").isNull();
        assertThat(deepSpace.getLabel()).contains("Ankunft Runde " + (1 + direct));
        assertThat(find(Button.class, openedDialog()).withText("Flotte senden").single().isEnabled()).isTrue();
        test(deepSpace).click();
        assertThat(find(Button.class, openedDialog()).withText("Flotte senden").single().isEnabled()).isFalse();
        dialogClick("Abbrechen");
    }

    @Test
    void deepSpaceFliesDirectlyAtHalfSpeedWithoutStations() {
        openGame(FleetUiStates.navigation(), "Deep Space Browserless");
        int direct = games.travelTurns(id, 1, 5);
        assertThat(games.deepSpaceFor(id, player, 1, 5).orElseThrow().rounds()).isEqualTo(2 * direct);
        assertThat(games.routeFor(id, player, 1, 5)).isEmpty();

        openSend("Alpha", "Remote 5", false);
        enterAmount(3);
        dialogClick("Flotte senden");
        assertThat(view().plannedOrders()).singleElement().satisfies(order -> {
            assertThat(order.type()).isEqualTo("map.orderType.deepSpace");
            assertThat(order.arrivalTurn()).isEqualTo(1 + 2 * direct);
        });
        // Feedback 02.12.2026: straight and in its own colour already when planned, also without star roads.
        assertThat(find(Div.class).withClassName("fleet-lane-planned").all()).singleElement().satisfies(lane -> {
            assertThat(lane.getClassNames()).contains(MapRenderer.DEEP_SPACE_CLASS);
            assertThat(lane.getStyle().get("borderTopColor")).isEqualTo(MapRenderer.DEEP_SPACE_COLOR);
        });
        advance();
        var fleet = registry.<de.zettsystems.starfare.game.values.Fleet>readState(id, state -> state.fleets().getFirst());
        assertThat(fleet.viaDeepSpace()).isTrue();
        assertThat(fleet.toSystemId()).isEqualTo(5);
        assertThat(fleet.arrivalTurn()).isEqualTo(1 + 2 * direct);
        reloadMap();
        selectTab("Flotten");
        assertThat(viewText()).contains("Durch Deep Space nach Remote 5");
        assertThat(find(Div.class).withClassName(MapRenderer.DEEP_SPACE_CLASS).all()).singleElement()
                .satisfies(lane -> assertThat(lane.getStyle().get("background")).isEqualTo(MapRenderer.DEEP_SPACE_COLOR));
        assertThat(find(Div.class).withClassName("fleet-badge-deep-space").all()).hasSize(1);
        assertThat(games.viewFor(id, 2).ownFleets()).as("the opponent does not see it").isEmpty();
    }

    /** User 04.12.2026: a relocation may fly through Deep Space too; editing it keeps the choice. */
    @Test
    void aRelocationThroughDeepSpaceIsSavedEditedAndDrawnInItsColour() {
        openGame(FleetUiStates.navigation(), "Deep Space Relocation Browserless");
        openSend("Alpha", "Gamma", true);
        Checkbox deepSpace = find(Checkbox.class, openedDialog()).withClassName("send-fleet-deep-space").single();
        assertThat(deepSpace.getValue()).as("a star road leads there").isFalse();
        test(deepSpace).click();
        dialogClick("Verlegung speichern");

        assertThat(registry.<java.util.List<de.zettsystems.starfare.game.values.StandingOrder>>readState(id,
                state -> state.standingOrders().get(player))).filteredOn(order -> order.toSystemId() == 3).singleElement()
                .matches(de.zettsystems.starfare.game.values.StandingOrder::viaDeepSpace);
        assertThat(find(Div.class).withClassName("fleet-lane-standing").all())
                .filteredOn(lane -> lane.getClassNames().contains(MapRenderer.DEEP_SPACE_CLASS))
                .as("one straight leg, the road relocation of the fixture keeps its colour").hasSize(1);

        selectTab("Verlegungen");
        cardAction("fleet-travel-card-relocation", "Alpha → Gamma", "Bearbeiten");
        assertThat(find(Checkbox.class, openedDialog()).withClassName("send-fleet-deep-space").single().getValue())
                .as("the saved choice").isTrue();
        dialogClick("Abbrechen");
    }

    private void assertRefuellingAndBlock(int arrival) {
        advance();
        int stop = registry.readState(id, state -> state.fleets().getFirst().arrivalTurn());
        while (view().turn() < stop) { advance(); }
        reloadMap();
        selectTab("Flotten");
        assertThat(viewText()).contains("Auftanken in Beta", "Ankunftsrunde: " + arrival);
        find(Details.class).all().forEach(details -> details.setOpened(true));
        assertThat(elementText(card("fleet-travel-card", "✦ #1").getElement())).contains("Gamma");
        assertThat(registry.<Boolean>readState(id, state -> state.fleets().getFirst().inFlight())).isFalse();
        advance();
        assertThat(registry.<Boolean>readState(id, state -> state.fleets().getFirst().inFlight())).isFalse();
        registry.writeState(id, state -> { state.updateSystem(2, system -> system.captureBy(2, 1)); return null; });
        advance();
        reloadMap();
        selectTab("Flotten");
        assertThat(viewText()).contains("Weiterreise aus Beta unterbrochen", "Ankunft offen");
        selectCard("fleet-travel-card", "✦ #1");
        assertThat(viewText()).contains("Weiterreise aus Beta unterbrochen");
        assertThat(registry.<Boolean>readState(id, state -> state.fleets().getFirst().journey().blocked())).isTrue();
        selectTab("Verlegungen");
        assertThat(viewText()).contains("Verlegung pausiert");
        reloadMap();
        selectTab("Verlegungen");
        assertThat(viewText()).contains("Verlegung pausiert");
    }

    private void advance() {
        assertThat(games.submitTurn(id, 1)).isTrue();
        assertThat(games.submitTurn(id, 2)).isTrue();
        runPendingUiAccess();
    }
}
