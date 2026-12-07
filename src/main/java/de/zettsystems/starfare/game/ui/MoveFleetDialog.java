package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import de.zettsystems.starfare.game.application.GameService;
import de.zettsystems.starfare.game.values.Fleet;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.VisibleSystem;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.navigation.ui.RouteStrip;
import de.zettsystems.starfare.navigation.values.RoutePreview;
import java.util.Optional;

/**
 * Sends a fleet docked at an allied system on to a target (K11i). The fleet always flies as a whole, so the dialog
 * only shows the route, the arrival and the choice of Deep Space.
 */
final class MoveFleetDialog {
    private MoveFleetDialog() {
    }

    static void open(GameService game, GameId gameId, int pid, Fleet fleet, VisibleSystem from, VisibleSystem to,
                     SendDialogOutcome outcome) {
        var view = game.viewFor(gameId, pid);
        int turn = view.turn();
        Optional<RoutePreview> roads = game.routeFor(gameId, pid, from.id(), to.id());
        Optional<RoutePreview> direct = game.deepSpaceFor(gameId, pid, from.id(), to.id());

        Dialog dialog = new Dialog();
        dialog.addClassNames("send-fleet-dialog", "move-fleet-dialog");
        dialog.setHeaderTitle(I18n.t(UiTexts.MAP_MOVE_FLEET));
        dialog.setWidth("min(460px, 94vw)");
        dialog.addOpenedChangeListener(event -> {
            if (!event.isOpened()) { outcome.closed(); }
        });

        VerticalLayout body = new VerticalLayout();
        body.setPadding(false);
        body.add(new Span(I18n.t(UiTexts.MAP_MOVE_FLEET_SUMMARY, fleet.localNo(), fleet.ships(), from.name(), to.name())));
        roads.ifPresent(route -> body.add(new RouteStrip(route, view, pid, true)));
        Span arrival = new Span();
        arrival.addClassName("move-fleet-arrival");
        // Kept between dialogs: a new checkbox reported its first state as an extra request (07.12.2026).
        Checkbox deepSpace = KeptCheckboxes.take("move-deep-space", direct.isPresent() && roads.isEmpty());
        deepSpace.addClassName("send-fleet-deep-space");
        KeptCheckboxes.returnAfter(dialog, deepSpace);
        direct.ifPresentOrElse(route -> {
            deepSpace.setLabel(I18n.t(UiTexts.MAP_SEND_DEEP_SPACE, turn + route.rounds(), route.rounds()));
            deepSpace.setTooltipText(I18n.t(UiTexts.MAP_SEND_DEEP_SPACE_HINT));
        }, () -> deepSpace.setVisible(false));
        Runnable showArrival = () -> {
            Optional<RoutePreview> chosen = Boolean.TRUE.equals(deepSpace.getValue()) ? direct : roads;
            arrival.setText(chosen.map(route -> I18n.t(UiTexts.MAP_MOVE_FLEET_ARRIVAL, turn + route.rounds()))
                    .orElseGet(() -> I18n.t(UiTexts.MAP_MOVE_FLEET_NO_ROUTE)));
        };
        deepSpace.addValueChangeListener(_ -> showArrival.run());
        showArrival.run();
        body.add(arrival);
        // With a star-road route Deep Space is a detour, so it waits in the collapsed details (User 04.12.2026).
        if (roads.isPresent() && direct.isPresent()) {
            var details = new QuietDetails(I18n.t(UiTexts.MAP_FLEET_DETAILS), deepSpace);
            details.addClassName("move-fleet-details");
            body.add(details);
        } else {
            body.add(deepSpace);
        }
        dialog.add(body);

        Button cancel = new Button(I18n.t(UiTexts.MAP_DIALOG_CANCEL), _ -> dialog.close());
        Button send = new Button(I18n.t(UiTexts.MAP_SEND_FLEET), _ -> {
            if (game.moveFleet(gameId, pid, turn, fleet.globalId(), to.id(), Boolean.TRUE.equals(deepSpace.getValue()))) {
                outcome.accepted();
                dialog.close();
            } else {
                MapToast.show(I18n.t(UiTexts.MAP_MOVE_FLEET_REJECTED));
            }
        });
        send.addThemeVariants(ButtonVariant.PRIMARY);
        send.setEnabled(roads.isPresent() || direct.isPresent());
        dialog.getFooter().add(cancel, send);
        dialog.open();
    }
}
