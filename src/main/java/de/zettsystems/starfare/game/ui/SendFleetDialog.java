package de.zettsystems.starfare.game.ui;

import de.zettsystems.starfare.navigation.values.RoutePreview;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import de.zettsystems.starfare.fleet.values.SendRequest;
import de.zettsystems.starfare.fleet.values.SendResult;
import de.zettsystems.starfare.game.application.GameService;
import de.zettsystems.starfare.game.values.GameId;
import de.zettsystems.starfare.game.values.ProductionFlow;
import de.zettsystems.starfare.game.values.VisibleSystem;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.CssProperties;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.jspecify.annotations.Nullable;

final class SendFleetDialog {
    private static final String ROUTE_PREVIEW_JS = """
            document.querySelector('#route-preview')?.remove();
            if (!$0) return;
            const map = document.querySelector('#map');
            if (!map) return;
            const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            svg.id = 'route-preview';
            svg.dataset.deepSpace = String($3);
            svg.style.cssText = 'position:absolute;inset:0;width:100%;height:100%;pointer-events:none;z-index:4';
            const path = document.createElementNS('http://www.w3.org/2000/svg', 'polyline');
            path.setAttribute('points', $1);
            path.setAttribute('fill', 'none');
            path.setAttribute('stroke', $2);
            path.setAttribute('stroke-width', '4');
            path.setAttribute('stroke-dasharray', '10 6');
            svg.append(path); map.append(svg);
            """;

    private static final String ROAD_PREVIEW_COLOR = "#80c8e8";

    private SendFleetDialog() {
    }

    private record SendContext(GameService game, GameId gameId, int pid,
                               VisibleSystem from, VisibleSystem to, int openedTurn, SendDialogOutcome outcome,
                               Travel travel) {
        SendContext(GameService game, GameId gameId, int pid, VisibleSystem from, VisibleSystem to, int openedTurn,
                    SendDialogOutcome outcome) {
            this(game, gameId, pid, from, to, openedTurn, outcome, new Travel());
        }
    }

    /** The chosen way of flying: star roads with stations, or directly through Deep Space. */
    private static final class Travel {
        private boolean deepSpace;
    }

    private record DialogControls(Input slider, IntegerField shipsInput, Span consequence, Div capacityFill,
                                  Button halfBtn, Button allBtn, Button exceptProductionBtn,
                                  Checkbox standingCheckbox, Checkbox releaseCheckbox, Checkbox deepSpaceCheckbox,
                                  Button sendBtn) {
    }

    private record ConsequenceControls(Span consequence, Div capacityFill, SendContext context,
                                       BooleanSupplier standingSupplier, int routingHeadroom) {
    }

    private static final class AmountState {
        private int current;
        private int sliderMax;
        private int maximum;
        private final ConsequenceControls consequenceControls;

        private AmountState(int current, int sliderMax, ConsequenceControls consequenceControls) {
            this.current = current;
            this.sliderMax = sliderMax;
            this.consequenceControls = consequenceControls;
        }
    }

    /**
     * {@code available} is the free garrison, {@code reserve} the part of it the system's own relocations need;
     * only the rest is sendable unless the player releases the reserve for this round.
     */
    private record DialogParams(int available, int reserve, boolean canSend, int sliderMax, int initial, int openedTurn) {
        static DialogParams from(VisibleSystem source, int reserve, @Nullable Integer initialShips, int openedTurn) {
            Integer free = source.availableShips();
            int available = Math.max(0, free != null ? free : 0);
            int initial = initialShips == null ? 1 : Math.max(1, initialShips);
            int sliderMax = Math.max(1, Math.max(available, initial));
            return new DialogParams(available, Math.clamp(reserve, 0, available), available >= 1, sliderMax, initial, openedTurn);
        }

        int maxShips(boolean released) { return released ? available : available - reserve; }
    }

    private record HeaderLabels(com.vaadin.flow.component.Component route, Span duration, Span available, Span production, com.vaadin.flow.component.details.Details details) {
    }

    static void open(GameService game, GameId gameId, int pid,
                     VisibleSystem from, VisibleSystem to, SendDialogOutcome outcome) {
        open(new SendContext(game, gameId, pid, from, to, game.viewFor(gameId, pid).turn(), outcome), false, null, null);
    }

    static void openRelocation(GameService game, GameId gameId, int pid,
                               VisibleSystem from, VisibleSystem to, SendDialogOutcome outcome) {
        open(new SendContext(game, gameId, pid, from, to, game.viewFor(gameId, pid).turn(), outcome), true, null, null);
    }

    /** An existing relocation with its amount and its way of flying. */
    static void editRelocation(GameService game, GameId gameId, int pid, VisibleSystem from, VisibleSystem to,
                               de.zettsystems.starfare.game.values.StandingOrderView order, SendDialogOutcome outcome) {
        open(new SendContext(game, gameId, pid, from, to, game.viewFor(gameId, pid).turn(), outcome), true, order.ships(),
                order.deepSpace());
    }

    private static void open(SendContext ctx, boolean relocation, @Nullable Integer initialShips,
                             @Nullable Boolean initialDeepSpace) {
        DialogParams params = DialogParams.from(ctx.from(),
                ctx.game().relocationReserve(ctx.gameId(), ctx.pid(), ctx.from().id()), initialShips, ctx.openedTurn());
        Dialog dialog = buildDialog();
        dialog.addOpenedChangeListener(event -> {
            if (!event.isOpened()) { ctx.outcome().closed(); }
        });

        Input slider = buildSlider(params);
        IntegerField shipsInput = buildShipsInput(params);
        Span consequence = new Span();
        consequence.addClassName("send-fleet-consequence");
        Div capacityTrack = new Div();
        capacityTrack.addClassName("send-fleet-capacity-track");
        Div capacityFill = new Div();
        capacityFill.addClassName("send-fleet-capacity-fill");
        capacityTrack.add(capacityFill);

        // Kept between dialogs: a new checkbox reported its first state as an extra request (07.12.2026).
        Checkbox standingCheckbox = KeptCheckboxes.take("send-standing", relocation || !params.canSend());
        standingCheckbox.setLabel(I18n.t(UiTexts.MAP_STANDING_ORDER_CHECKBOX));
        int routingHeadroom = ctx.game().routingHeadroom(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id());
        ConsequenceControls consequenceControls = new ConsequenceControls(consequence, capacityFill, ctx,
                () -> Boolean.TRUE.equals(standingCheckbox.getValue()), routingHeadroom);
        AmountState amountState = new AmountState(params.initial(), params.sliderMax(), consequenceControls);
        wireTwoWaySync(slider, shipsInput, amountState);
        Button halfBtn = buildQuickButton(UiTexts.MAP_SEND_QUICK_HALF,
                _ -> shipsInput.setValue(Math.max(1, amountState.sliderMax / 2)));
        Button allBtn = buildQuickButton(UiTexts.MAP_SEND_QUICK_ALL,
                _ -> shipsInput.setValue(amountState.sliderMax));
        Button exceptProductionBtn = buildQuickButton(UiTexts.MAP_SEND_QUICK_EXCEPT_PRODUCTION,
                _ -> selectExceptProduction(shipsInput, amountState, productionOf(ctx.from())));
        ConquestSelection conquest = new ConquestSelection(ctx.game(), ctx.gameId(), ctx.pid());
        conquest.setVisible(conquest.availableFor(ctx.to().ownerId()) && !standingCheckbox.getValue());
        standingCheckbox.addValueChangeListener(event -> conquest.setVisible(conquest.availableFor(ctx.to().ownerId()) && !event.getValue()));
        Checkbox releaseCheckbox = KeptCheckboxes.take("send-release", false);
        releaseCheckbox.setLabel(I18n.t(UiTexts.MAP_SEND_RELEASE_RELOCATIONS, params.reserve()));
        releaseCheckbox.addClassName("send-fleet-release");
        Checkbox deepSpaceCheckbox = deepSpaceChoice(ctx, initialDeepSpace);
        KeptCheckboxes.returnAfter(dialog, standingCheckbox, releaseCheckbox, deepSpaceCheckbox);
        Button sendBtn = buildSendButton(ctx, shipsInput, standingCheckbox, releaseCheckbox, dialog, conquest);
        Button cancelBtn = new Button(I18n.t(UiTexts.MAP_DIALOG_CANCEL), _ -> dialog.close());

        DialogControls controls = new DialogControls(slider, shipsInput, consequence, capacityFill,
                halfBtn, allBtn, exceptProductionBtn,
                standingCheckbox, releaseCheckbox, deepSpaceCheckbox, sendBtn);
        standingCheckbox.setValue(relocation || !params.canSend());
        wireStandingToggle(controls, params, amountState);
        applyAmountMode(controls, params, amountState);

        layoutDialog(dialog, buildHeaderLabels(ctx, params), controls, capacityTrack, cancelBtn, conquest);
        highlightRoute(dialog, ctx, controls);
        dialog.open();
    }

    /**
     * Deep Space for a fleet or a relocation of the extended rules (relocations since User 04.12.2026), with its own
     * arrival round beside the star-road arrival; chosen from the start when the star roads do not reach the target,
     * and for an edited relocation as it was saved.
     */
    private static Checkbox deepSpaceChoice(SendContext ctx, @Nullable Boolean initial) {
        var direct = ctx.game().deepSpaceFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id());
        boolean roads = ctx.game().routeFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id()).isPresent();
        boolean chosen = direct.isPresent() && (!roads || Boolean.TRUE.equals(initial));
        Checkbox box = KeptCheckboxes.take("send-deep-space", chosen);
        box.addClassName("send-fleet-deep-space");
        if (direct.isEmpty()) {
            box.setVisible(false);
            return box;
        }
        int rounds = direct.orElseThrow().rounds();
        box.setLabel(I18n.t(UiTexts.MAP_SEND_DEEP_SPACE, ctx.openedTurn() + rounds, rounds));
        box.setTooltipText(I18n.t(UiTexts.MAP_SEND_DEEP_SPACE_HINT));
        ctx.travel().deepSpace = chosen;
        return box;
    }

    /**
     * The planned way on the map while the dialog is open: along the star roads, or straight and in the Deep Space
     * colour as soon as Deep Space is ticked (feedback 02.12.2026). The listeners of {@link #wireStandingToggle}
     * were added first, so the chosen travel is up to date when the preview is drawn again.
     */
    private static void highlightRoute(Dialog dialog, SendContext ctx, DialogControls controls) {
        var route = ctx.game().routeFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id());
        var view = ctx.game().viewFor(ctx.gameId(), ctx.pid());
        java.util.List<Integer> direct = java.util.List.of(ctx.from().id(), ctx.to().id());
        String roads = points(view, route.map(RoutePreview::systems).orElse(direct));
        String straight = points(view, direct);
        boolean roadsShown = ctx.from().industry() == null || route.isPresent();
        Runnable draw = () -> {
            boolean deepSpace = ctx.travel().deepSpace;
            dialog.getElement().executeJs(ROUTE_PREVIEW_JS, dialog.isOpened() && (deepSpace || roadsShown),
                    deepSpace ? straight : roads, deepSpace ? MapRenderer.DEEP_SPACE_COLOR : ROAD_PREVIEW_COLOR, deepSpace);
        };
        dialog.addOpenedChangeListener(_ -> draw.run());
        controls.deepSpaceCheckbox().addValueChangeListener(_ -> draw.run());
        controls.standingCheckbox().addValueChangeListener(_ -> draw.run());
    }

    private static String points(de.zettsystems.starfare.game.values.PlayerViewState view, java.util.List<Integer> ids) {
        return ids.stream().map(id -> view.systems().stream().filter(system -> system.id() == id).findFirst().orElseThrow())
                .map(system -> system.x() + "," + system.y()).collect(java.util.stream.Collectors.joining(" "));
    }

    private static Dialog buildDialog() {
        var dialog = new Dialog();
        dialog.addClassName("send-fleet-dialog");
        dialog.setHeaderTitle(I18n.t(UiTexts.MAP_SEND_FLEET));
        dialog.setWidth("min(460px, 94vw)");
        return dialog;
    }

    private static HeaderLabels buildHeaderLabels(SendContext ctx, DialogParams params) {
        var view = ctx.game().viewFor(ctx.gameId(), ctx.pid());
        var route = ctx.game().routeFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id());
        RoutePreview path = route.orElseGet(() -> new RoutePreview(java.util.List.of(ctx.from().id(), ctx.to().id()),
                java.util.List.of(ctx.from().name(), ctx.to().name()), 0, 0));
        var routeLabel = new de.zettsystems.starfare.navigation.ui.RouteStrip(path, view, ctx.pid(), route.isPresent());
        routeLabel.addClassName("send-fleet-route");

        // The star roads' arrival; Deep Space names its own beside its box.
        int travelTurns = ctx.from().industry() == null ? travelRounds(ctx) : route.map(RoutePreview::rounds).orElse(-1);
        var durationLabel = new Span(travelTurns < 0 ? I18n.t(UiTexts.UX_ROUTE_BLOCKED)
                : I18n.t(de.zettsystems.starfare.navigation.ui.RouteKeys.ARRIVAL,
                        params.openedTurn() + travelTurns, travelTurns, Math.max(0, path.systems().size() - 2)));
        durationLabel.addClassName("send-fleet-duration");

        var availableLabel = new Span(params.reserve() > 0
                ? I18n.t(UiTexts.MAP_AVAILABLE_RESERVED, params.maxShips(false), params.reserve())
                : I18n.t(UiTexts.MAP_AVAILABLE, params.maxShips(false)));
        availableLabel.addClassName("send-fleet-available");
        ProductionFlow flow = ProductionFlow.at(ctx.from().id(),
                view.standingOrders());
        Span production = new Span(I18n.t(UiTexts.SYSTEM_PRODUCTION_RATE) + ": "
                + I18n.t(UiTexts.SYSTEM_PRODUCTION_INCOMING, productionOf(ctx.from()), flow.incoming()));
        production.addClassName("send-fleet-production");
        Div itinerary = new Div(new Span(I18n.t(UiTexts.MAP_PRODUCTION_FLOW, productionOf(ctx.from()),
                flow.incoming(), flow.outgoing())));
        route.ifPresent(preview -> {
            for (int index = 0; index < preview.legRounds().size(); index++) {
                itinerary.add(new Div(new Span(I18n.t(de.zettsystems.starfare.navigation.ui.RouteKeys.LEG,
                        preview.names().get(index), preview.names().get(index + 1), preview.legRounds().get(index)))));
                if (index + 1 < preview.legRounds().size()) {
                    itinerary.add(new Div(new Span(I18n.t(de.zettsystems.starfare.navigation.ui.RouteKeys.STAY,
                            preview.names().get(index + 1)))));
                }
            }
        });
        com.vaadin.flow.component.Component routeBlock = routeLabel;
        var reach = ctx.game().rangeFor(ctx.gameId(), ctx.pid(), ctx.from().id())
                .map(range -> range.targets().get(ctx.to().id()));
        if (reach.isPresent()) {
            Span share = new Span(RangeOverlay.describe(reach.orElseThrow()));
            share.addClassName("send-fleet-range");
            routeBlock = new Div(routeLabel, share);
        }
        return new HeaderLabels(routeBlock, durationLabel, availableLabel, production,
                new QuietDetails(I18n.t(UiTexts.UX_TRAVEL_DETAILS), itinerary));
    }

    private static Input buildSlider(DialogParams params) {
        var slider = new Input();
        slider.setType("range");
        slider.getElement().setAttribute("min", "1");
        slider.getElement().setAttribute("max", String.valueOf(params.sliderMax()));
        slider.getElement().setAttribute("step", "1");
        slider.setValue(String.valueOf(params.initial()));
        slider.addClassName("send-fleet-slider");
        slider.getStyle().set(CssProperties.WIDTH, "100%");
        return slider;
    }

    private static IntegerField buildShipsInput(DialogParams params) {
        var shipsInput = new IntegerField(I18n.t(UiTexts.MAP_SHIPS_LABEL));
        shipsInput.setMin(1);
        shipsInput.setMax(params.sliderMax());
        shipsInput.setValue(params.initial());
        shipsInput.setStepButtonsVisible(true);
        shipsInput.addClassName("send-fleet-amount");
        return shipsInput;
    }

    private static void wireTwoWaySync(Input slider, IntegerField shipsInput, AmountState amountState) {
        slider.addValueChangeListener(e -> onSliderChange(e.getValue(), shipsInput, amountState));
        shipsInput.addValueChangeListener(e -> onShipsInputChange(e.getValue(), slider, shipsInput, amountState));
    }

    private static void onSliderChange(String raw, IntegerField shipsInput, AmountState state) {
        tryParseInt(raw).ifPresent(parsed -> {
            int v = clamp(parsed, 1, state.sliderMax);
            if (v != state.current) {
                state.current = v;
                shipsInput.setValue(v);
            }
            ConsequenceControls controls = state.consequenceControls;
            updateConsequence(controls.consequence(), controls.capacityFill(), controls.context(), v,
                    controls.standingSupplier().getAsBoolean(), controls.routingHeadroom());
        });
    }

    private static void onShipsInputChange(Integer v, Input slider, IntegerField shipsInput, AmountState state) {
        if (v == null) {
            return;
        }
        int clamped = clamp(v, 1, state.sliderMax);
        if (clamped != state.current) {
            state.current = clamped;
            slider.setValue(String.valueOf(clamped));
        }
        if (!v.equals(clamped)) {
            shipsInput.setValue(clamped);
        }
        ConsequenceControls controls = state.consequenceControls;
        updateConsequence(controls.consequence(), controls.capacityFill(), controls.context(), clamped,
                controls.standingSupplier().getAsBoolean(), controls.routingHeadroom());
    }

    private static Optional<Integer> tryParseInt(String s) {
        try {
            return Optional.of(Integer.parseInt(s));
        } catch (NumberFormatException _) {
            return Optional.empty();
        }
    }

    private static Button buildQuickButton(String textKey, ComponentEventListener<ClickEvent<Button>> onClick) {
        Button b = new Button(I18n.t(textKey), onClick);
        b.addThemeVariants(ButtonVariant.SMALL, ButtonVariant.TERTIARY);
        return b;
    }

    private static int productionOf(VisibleSystem system) {
        Integer production = system.productionPerTurn();
        return production != null ? production : 0;
    }

    private static void selectExceptProduction(IntegerField shipsInput, AmountState state, int production) {
        int ships = productionFlow(state).sendExceptProduction(state.maximum, production);
        if (ships > 0) {
            shipsInput.setValue(clamp(ships, 1, state.sliderMax));
        }
    }

    private static ProductionFlow productionFlow(AmountState state) {
        SendContext ctx = state.consequenceControls.context();
        return ProductionFlow.at(ctx.from().id(), ctx.game().viewFor(ctx.gameId(), ctx.pid()).standingOrders());
    }

    private static int currentOr(IntegerField shipsInput, int fallback) {
        Integer cur = shipsInput.getValue();
        return cur == null ? fallback : cur;
    }

    private static Button buildSendButton(SendContext ctx, IntegerField shipsInput, Checkbox standingCheckbox,
                                          Checkbox releaseCheckbox, Dialog dialog, ConquestSelection conquest) {
        Button sendBtn = new Button(I18n.t(UiTexts.MAP_SEND_FLEET), _ ->
                onSendClicked(ctx, shipsInput, standingCheckbox, releaseCheckbox, dialog, conquest));
        sendBtn.addThemeVariants(ButtonVariant.PRIMARY);
        return sendBtn;
    }

    private static boolean addStandingOrder(SendContext ctx, IntegerField shipsInput) {
        int routed = shipsInput.getValue() == null ? 0 : shipsInput.getValue();
        boolean accepted = ctx.game().addStandingOrder(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id(), routed,
                ctx.travel().deepSpace);
        if (!accepted) {
            MapToast.show(I18n.t(UiTexts.MAP_ADD_STANDING_ORDER_FAILED));
        }
        return accepted;
    }

    /** An empty or zero ship count is ignored silently; the field already shows why. */
    private static boolean sendOnce(SendContext ctx, IntegerField shipsInput, boolean release, ConquestSelection conquest) {
        Integer ships = shipsInput.getValue();
        if (ships == null || ships < 1) {
            return false;
        }
        // Classic has no conquest partners: its orders carry no claim, as before.
        Integer beneficiary = ctx.from().industry() == null ? null : conquest.beneficiary();
        SendResult result = ctx.game().send(ctx.gameId(), ctx.pid(),
                new SendRequest(ctx.openedTurn(), ctx.from().id(), ctx.to().id(), ships, beneficiary, release,
                        ctx.travel().deepSpace));
        if (!result.accepted()) {
            MapToast.show(rejection(result));
        }
        return result.accepted();
    }

    /** Names why an order was refused, instead of a bare "invalid command". */
    static String rejection(SendResult result) {
        return I18n.t(switch (result) {
            case ROUND_CHANGED -> UiTexts.MAP_SEND_ROUND_CHANGED;
            case LOCKED -> UiTexts.MAP_SEND_REJECTED_LOCKED;
            case INVALID_TARGET -> UiTexts.MAP_SEND_REJECTED_TARGET;
            case NO_ROUTE -> UiTexts.NAV_UNREACHABLE;
            case TOO_MANY_SHIPS -> UiTexts.MAP_SEND_REJECTED_TOO_MANY;
            case RESERVED_FOR_RELOCATIONS -> UiTexts.MAP_SEND_REJECTED_RESERVED;
            case BENEFICIARY_NOT_ALLOWED -> UiTexts.MAP_SEND_REJECTED_BENEFICIARY;
            case ACCEPTED -> UiTexts.MAP_FLEET_QUEUED;
        });
    }

    private static void onSendClicked(SendContext ctx, IntegerField shipsInput, Checkbox standingCheckbox,
                                      Checkbox releaseCheckbox, Dialog dialog, ConquestSelection conquest) {
        if (ctx.game().viewFor(ctx.gameId(), ctx.pid()).turn() != ctx.openedTurn()) {
            MapToast.show(I18n.t(UiTexts.MAP_SEND_ROUND_CHANGED));
            return;
        }
        boolean accepted = Boolean.TRUE.equals(standingCheckbox.getValue())
                ? addStandingOrder(ctx, shipsInput)
                : sendOnce(ctx, shipsInput, Boolean.TRUE.equals(releaseCheckbox.getValue()), conquest);
        if (!accepted) {
            return;
        }
        ctx.outcome().accepted();
        dialog.close();
        MapToast.show(I18n.t(Boolean.TRUE.equals(standingCheckbox.getValue())
                ? UiTexts.MAP_RELOCATION_SAVED : UiTexts.MAP_FLEET_QUEUED));
    }

    private static void wireStandingToggle(DialogControls c, DialogParams params, AmountState state) {
        c.standingCheckbox().addValueChangeListener(_ -> applyAmountMode(c, params, state));
        c.releaseCheckbox().addValueChangeListener(_ -> applyAmountMode(c, params, state));
        c.deepSpaceCheckbox().addValueChangeListener(event -> {
            state.consequenceControls.context().travel().deepSpace = Boolean.TRUE.equals(event.getValue());
            applyAmountMode(c, params, state);
        });
    }

    private static void applyAmountMode(DialogControls c, DialogParams params, AmountState state) {
        boolean standing = Boolean.TRUE.equals(c.standingCheckbox().getValue());
        ConsequenceControls consequence = state.consequenceControls;
        int max = standing ? consequence.routingHeadroom() : params.maxShips(Boolean.TRUE.equals(c.releaseCheckbox().getValue()));
        c.releaseCheckbox().setVisible(!standing && params.reserve() > 0);
        // Relocations fly through Deep Space as well (User 04.12.2026).
        consequence.context().travel().deepSpace = Boolean.TRUE.equals(c.deepSpaceCheckbox().getValue());
        state.maximum = max;
        state.sliderMax = Math.max(1, max);
        c.slider().getElement().setAttribute("max", String.valueOf(state.sliderMax));
        c.shipsInput().setMax(state.sliderMax);
        c.shipsInput().setLabel(I18n.t(standing ? UiTexts.MAP_COLUMN_STANDING_SHIPS : UiTexts.MAP_SHIPS_LABEL));
        int amount = clamp(currentOr(c.shipsInput(), 1), 1, state.sliderMax);
        c.shipsInput().setValue(amount);
        c.slider().setValue(String.valueOf(amount));
        setAmountEnablement(c, max >= 1 && travelRounds(consequence.context()) >= 0);
        ProductionFlow flow = productionFlow(state);
        int production = productionOf(consequence.context().from());
        c.exceptProductionBtn().setEnabled(travelRounds(consequence.context()) >= 0
                && flow.sendExceptProduction(max, production) > 0);
        c.exceptProductionBtn().getElement().setProperty(de.zettsystems.starfare.style.HtmlAttributes.TITLE,
                I18n.t(UiTexts.MAP_SEND_EXCEPT_FLOW, production, flow.incoming(), flow.outgoing(), flow.retainedShips(production)));
        c.exceptProductionBtn().setAriaLabel(I18n.t(UiTexts.MAP_SEND_QUICK_EXCEPT_PRODUCTION) + ". "
                + I18n.t(UiTexts.MAP_SEND_EXCEPT_FLOW, production, flow.incoming(), flow.outgoing(), flow.retainedShips(production)));
        c.sendBtn().setText(I18n.t(standing ? UiTexts.MAP_SAVE_STANDING_ORDER : UiTexts.MAP_SEND_FLEET));
        updateConsequence(c.consequence(), c.capacityFill(), consequence.context(), amount,
                standing, consequence.routingHeadroom());
    }

    private static void updateConsequence(Span consequence, Div capacityFill, SendContext context,
                                          int ships, boolean standing,
                                          int routingHeadroom) {
        int travelTurns = travelRounds(context);
        if (travelTurns < 0) { consequence.setText(I18n.t(UiTexts.NAV_UNREACHABLE)); return; }
        if (standing) {
            consequence.setText(I18n.t(UiTexts.MAP_SEND_RELOCATION_PREVIEW, ships, travelTurns,
                    Math.max(0, routingHeadroom - ships)));
            updateCapacityFill(capacityFill, ships, routingHeadroom);
            return;
        }
        int remaining = Math.max(0, availableShips(context.from()) - ships);
        consequence.setText(I18n.t(UiTexts.MAP_SEND_FLEET_PREVIEW, ships, travelTurns, remaining));
        updateCapacityFill(capacityFill, ships, availableShips(context.from()));
    }

    private static int travelRounds(SendContext ctx) {
        if (ctx.from().industry() == null) { return ctx.game().travelTurns(ctx.gameId(), ctx.from().id(), ctx.to().id()); }
        var route = ctx.travel().deepSpace
                ? ctx.game().deepSpaceFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id())
                : ctx.game().routeFor(ctx.gameId(), ctx.pid(), ctx.from().id(), ctx.to().id());
        return route.map(RoutePreview::rounds).orElse(-1);
    }

    private static void updateCapacityFill(Div fill, int amount, int capacity) {
        int percent = capacity <= 0 ? 0 : (int) Math.round(100.0 * amount / capacity);
        fill.getStyle().set(CssProperties.WIDTH, Math.clamp(percent, 0, 100) + "%");
        fill.getParent().ifPresent(parent -> parent.getElement().setAttribute("aria-valuenow",
                String.valueOf(Math.clamp(percent, 0, 100))));
    }

    private static int availableShips(VisibleSystem system) {
        Integer available = system.availableShips();
        return available == null ? 0 : available;
    }

    private static void setAmountEnablement(DialogControls c, boolean canSend) {
        c.slider().setEnabled(canSend);
        c.shipsInput().setEnabled(canSend);
        c.halfBtn().setEnabled(canSend);
        c.allBtn().setEnabled(canSend);
        c.exceptProductionBtn().setEnabled(canSend);
        c.sendBtn().setEnabled(canSend);
    }

    private static void layoutDialog(Dialog dialog, HeaderLabels labels, DialogControls c,
                                    Div capacityTrack, Button cancelBtn, ConquestSelection conquest) {
        var sliderRow = new HorizontalLayout(c.slider());
        sliderRow.setWidthFull();
        sliderRow.setPadding(false);
        sliderRow.setSpacing(false);

        var quickRow = new HorizontalLayout(c.halfBtn(), c.allBtn(), c.exceptProductionBtn());
        quickRow.addClassName("send-fleet-quick-row");
        quickRow.setWidthFull();
        quickRow.setPadding(false);
        quickRow.setSpacing(true);

        capacityTrack.getElement().setAttribute("role", "progressbar");
        capacityTrack.getElement().setAttribute("aria-valuemin", "0");
        capacityTrack.getElement().setAttribute("aria-valuemax", "100");
        var body = new VerticalLayout(labels.route(), labels.duration(), labels.available(), labels.production(),
                c.consequence(), capacityTrack,
                sliderRow, c.shipsInput(), quickRow);
        // With a star-road route Deep Space is a detour: it waits in the collapsed details; without one it is the
        // only way and stays in front, chosen (User 04.12.2026).
        boolean detour = c.deepSpaceCheckbox().isVisible() && !Boolean.TRUE.equals(c.deepSpaceCheckbox().getValue());
        if (detour) { labels.details().add(c.deepSpaceCheckbox()); } else { body.add(c.deepSpaceCheckbox()); }
        body.add(c.releaseCheckbox(), c.standingCheckbox(), conquest, labels.details());
        body.setPadding(false);
        body.setSpacing(false);
        body.addClassName("send-fleet-body");
        dialog.add(body);
        dialog.getFooter().add(cancelBtn, c.sendBtn());
    }

    private static int clamp(int value, int min, int max) {
        return Math.clamp(value, min, max);
    }
}
