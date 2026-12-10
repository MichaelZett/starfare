package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.dom.Element;
import de.zettsystems.starfare.game.application.GameService;
import de.zettsystems.starfare.game.values.*;
import de.zettsystems.starfare.i18n.I18n;
import de.zettsystems.starfare.style.CssProperties;
import de.zettsystems.starfare.style.HtmlAttributes;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Renders the map content (system dots, fleet lanes, badges, right-click hit areas)
 * into a target Div. All interaction goes through the provided callbacks so the view
 * stays owner of selection state and refresh flow.
 */
final class MapRenderer {
    private static final String FLEET_ROUTE = "fleet-";
    /** Lanes of fleets and orders through Deep Space, from the send preview on (feedback 02.12.2026). */
    static final String DEEP_SPACE_COLOR = "#ff5fcf";
    static final String DEEP_SPACE_CLASS = "fleet-lane-deep-space";
    /** Lane and badge of a later start of a joint attack, reserved until it launches. */
    static final String DEPARTURE_LANE_CLASS = "fleet-lane-departure";
    static final String DEPARTURE_BADGE_CLASS = "departure-badge";
    private static final String PLAIN_LANE_COLOR = "#a9b6c7";
    private static final String STOP_PROPAGATION = "event.stopPropagation()";
    private static final String CLICK = "click";
    private static final String ARRIVAL_CLASS = "sys-arrival";
    private static final String DOCKED_ANCHOR = "⚓ ";
    private static final String JOINT_TARGET_CLASS = "sys-joint-target";
    private static final String JOINT_SOURCE_CLASS = "sys-joint-source";
    private static final String JOINT_SEND_CLASS = "sys-joint-send";
    private static final String JOINT_HINT_CLASS = "sys-joint-hint";
    private static final String SELECTED_CLASS = "sys-selected";
    private static final String CLICKABLE_CLASS = "sys-clickable";
    private static final String TARGET_CLASS = "sys-target";

    private MapRenderer() {
    }

    record Inputs(GameService game, GameId gameId,
                  PlayerViewState view,
                  int playerId, boolean observer,
                  @Nullable VisibleSystem selectedFrom,
                  boolean relocationTargetSelection,
                  @Nullable Integer highlightedFleetId,
                  @Nullable Integer highlightedStandingOrderId,
                  Set<Integer> reportedSystemIds,
                  @Nullable Integer highlightedReportSystemId,
                  RoundWalkthrough.MapMarks eventMarks,
                  Set<Integer> pendingBattleSystemIds,
                  boolean tutorial,
                  Set<Integer> badgesShowingFleetNo,
                  List<VisibleSystem> systems,
                  Consumer<VisibleSystem> onInspectSystem,
                  Consumer<VisibleSystem> onSelectSource,
                  BiConsumer<VisibleSystem, VisibleSystem> onOpenSend,
                  BiConsumer<VisibleSystem, VisibleSystem> onOpenRelocation,
                  IntConsumer onBadgeToggleLabel,
                  IntConsumer onFleetHighlight,
                  IntConsumer onReportSystemSelected,
                  Runnable onRefresh,
                  de.zettsystems.starfare.navigation.values.@Nullable RangeView range,
                  @Nullable JointArrival joint,
                  IntConsumer onJointToggle,
                  Consumer<JointArrival> onJointSend) {
    }

    /** Draws the whole map anew; returns the system dots by system id for {@link #renderJoint}. */
    static Map<Integer, Div> render(Div map, Inputs in) {
        map.removeAll();
        var circle = rangeCircle(in);
        if (circle != null) { map.add(circle); }
        Map<Integer, Div> dots = new java.util.LinkedHashMap<>();
        for (VisibleSystem sys : in.systems()) {
            Div dot = buildSystemDot(sys, in);
            dots.put(sys.id(), dot);
            map.add(dot);
        }
        var attack = jointAttack(in);
        if (attack != null) { map.add(attack); }
        for (PlannedOrder order : in.view().plannedOrders()) {
            renderPlannedOrder(map, order, in);
        }
        for (PlannedDeparture departure : in.view().plannedDepartures()) {
            renderPlannedDeparture(map, departure, in);
        }
        for (StandingOrderView order : in.view().standingOrders()) {
            renderStandingOrder(map, order, in);
        }
        for (Fleet f : in.view().ownFleets()) {
            renderFleet(map, f, in);
        }
        return dots;
    }

    /**
     * Only the marks of a joint attack anew: arrival badges, source and target marks and the attack above the target.
     * Choosing another target or source changes nothing else, so the rest of the map with its tooltips stays and the
     * answer to the click stays small (0.7.0: a click on a foreign system in the extended rules sent 82 instead of
     * 11 KB, because every system offered itself as a source).
     *
     * @param dots the dots of the last {@link #render} by system id
     */
    static void renderJoint(Div map, Map<Integer, Div> dots, Inputs in) {
        map.getChildren().filter(child -> child.hasClassName(JOINT_SEND_CLASS) || child.hasClassName(JOINT_HINT_CLASS))
                .toList().forEach(map::remove);
        for (VisibleSystem sys : in.systems()) {
            Div dot = dots.get(sys.id());
            if (dot == null) { continue; }
            dot.removeClassNames(JOINT_TARGET_CLASS, JOINT_SOURCE_CLASS);
            dot.getChildren().filter(child -> child.hasClassName(ARRIVAL_CLASS)).toList().forEach(dot::remove);
            markJointArrival(dot, sys, in);
        }
        var attack = jointAttack(in);
        if (attack == null) { return; }
        Div last = dots.isEmpty() ? null : dots.values().stream().reduce((first, second) -> second).orElseThrow();
        int index = last == null ? 0 : map.indexOf(last) + 1;
        map.addComponentAtIndex(Math.max(0, index), attack);
    }

    private static com.vaadin.flow.component.@Nullable Component jointAttack(Inputs in) {
        JointArrival joint = in.joint();
        return joint != null && joint.mayDispatch() && !joint.inSidebar() ? jointAttack(joint, in) : null;
    }

    /**
     * Zeichnet einen für diese Runde vorgemerkten Sendebefehl gestrichelt, damit er
     * sich von bereits fliegenden Flotten unterscheidet. Ohne Quelle oder Ziel — etwa
     * bei einem Warte-Befehl — gibt es nichts zu zeichnen.
     */
    private static void renderPlannedOrder(Div map, PlannedOrder order, Inputs in) {
        Integer fromId = order.fromSystemId();
        Integer toId = order.toSystemId();
        if (fromId == null || toId == null) {
            return;
        }
        boolean limited = in.view().systems().stream().anyMatch(system -> system.industry() != null);
        // Deep Space flies straight, without the star roads' stations.
        if (limited && !order.viaDeepSpace()) {
            var route = in.game().routeFor(in.gameId(), in.playerId(), fromId, toId);
            if (route.isPresent()) {
                var path = route.orElseThrow().systems();
                for (int i = 1; i < path.size(); i++) { renderPlannedLeg(map, order, in, path.get(i - 1), path.get(i)); }
            }
        } else { renderPlannedLeg(map, order, in, fromId, toId); }
    }

    private static void renderPlannedLeg(Div map, PlannedOrder order, Inputs in, int fromId, int toId) {
        VisibleSystem a = findSystem(in, fromId).orElse(null);
        VisibleSystem b = findSystem(in, toId).orElse(null);
        if (a == null || b == null) {
            return;
        }
        double len = Math.hypot(b.x() - a.x(), b.y() - a.y());
        if (len < 1) {
            return;
        }
        LaneGeometry geom = computeLaneGeometry(a, b, len);
        String color = order.viaDeepSpace() ? DEEP_SPACE_COLOR : PLAIN_LANE_COLOR;
        String tooltip = I18n.t(UiTexts.MAP_PLANNED_LANE_TOOLTIP,
                order.fromSystem(), order.toSystem(),
                order.ships() == null ? "?" : String.valueOf(order.ships()));

        // Gleiche Geometrie wie eine fliegende Flotte; nur Strichelung und Farbe
        // kommen ueber die zusaetzliche Klasse dazu.
        Div lane = buildLaneDiv(geom, color, tooltip, false);
        routeData(lane, "planned-" + order.index() + "-" + fromId, a, b, geom);
        lane.addClassName("fleet-lane-planned");
        if (order.viaDeepSpace()) { lane.addClassName(DEEP_SPACE_CLASS); }
        lane.getStyle().set("borderTopColor", color);
        map.add(lane);
    }

    /**
     * A later start of a joint attack, dashed like a queued send from its source to the target, with a badge of its
     * ships and start round on the first leg: reserved ships otherwise show nowhere on the map until they launch
     * (User 09.12.2026). Starts planned before 0.7.3 may still need stops and follow their road.
     */
    private static void renderPlannedDeparture(Div map, PlannedDeparture departure, Inputs in) {
        List<Integer> path = departurePath(departure, in);
        for (int i = 1; i < path.size(); i++) {
            renderDepartureLeg(map, departure, in, path.get(i - 1), path.get(i), i == 1);
        }
    }

    /** Source to target; in the extended rules the road, which is empty when none is left. */
    private static List<Integer> departurePath(PlannedDeparture departure, Inputs in) {
        List<Integer> direct = List.of(departure.fromSystemId(), departure.toSystemId());
        boolean limited = in.view().systems().stream().anyMatch(system -> system.industry() != null);
        if (!limited || departure.deepSpace()) { return direct; }
        return in.game().routeFor(in.gameId(), in.playerId(), departure.fromSystemId(), departure.toSystemId())
                .map(de.zettsystems.starfare.navigation.values.RoutePreview::systems).orElse(List.of());
    }

    /** One leg of a later start; the first carries the badge. */
    private static void renderDepartureLeg(Div map, PlannedDeparture departure, Inputs in, int fromId, int toId,
                                           boolean first) {
        VisibleSystem a = findSystem(in, fromId).orElse(null);
        VisibleSystem b = findSystem(in, toId).orElse(null);
        if (a == null || b == null) { return; }
        double len = Math.hypot(b.x() - a.x(), b.y() - a.y());
        if (len < 1) { return; }
        String tooltip = I18n.t(UiTexts.MAP_DEPARTURE_LANE_TOOLTIP, departure.fromSystem(), departure.toSystem(),
                departure.ships(), departure.departureTurn(), departure.arrivalTurn());
        String key = "departure-" + departure.fromSystemId() + "-" + departure.toSystemId() + "-"
                + departure.departureTurn() + "-" + a.id();
        LaneGeometry geom = computeLaneGeometry(a, b, len);
        String color = departure.deepSpace() ? DEEP_SPACE_COLOR : PLAIN_LANE_COLOR;
        Div lane = buildLaneDiv(geom, color, tooltip, false);
        routeData(lane, key, a, b, geom);
        lane.addClassName(DEPARTURE_LANE_CLASS);
        if (departure.deepSpace()) { lane.addClassName(DEEP_SPACE_CLASS); }
        lane.getStyle().set("borderTopColor", color);
        map.add(lane);
        if (first) { map.add(departureBadge(departure, tooltip, key, a, b, geom)); }
    }

    private static Div departureBadge(PlannedDeparture departure, String tooltip, String key, VisibleSystem a,
                                      VisibleSystem b, LaneGeometry geom) {
        Div badge = new Div();
        routeData(badge, key, a, b, geom);
        badge.addClassName(DEPARTURE_BADGE_CLASS);
        if (departure.deepSpace()) { badge.addClassName("fleet-badge-deep-space"); }
        badge.setText(I18n.t(UiTexts.MAP_DEPARTURE_BADGE, departure.ships(), departure.departureTurn()));
        badge.getElement().setProperty(HtmlAttributes.TITLE, tooltip);
        // Near the source: the ships wait there until their start.
        badge.getElement().setAttribute(HtmlAttributes.MAP_PROGRESS, "0.25");
        badge.getStyle().set(CssProperties.LEFT, (a.x() * 3 + b.x()) / 4 + "px");
        badge.getStyle().set(CssProperties.TOP, (a.y() * 3 + b.y()) / 4 + "px");
        return badge;
    }

    private static void renderStandingOrder(Div map, StandingOrderView order, Inputs in) {
        var route = order.route();
        if (order.rangeLimited()) {
            if (route != null) {
                for (int i = 1; i < route.systems().size(); i++) {
                    renderStandingLeg(map, order, in, route.systems().get(i - 1), route.systems().get(i));
                }
            }
            return;
        }
        renderStandingLeg(map, order, in, order.fromSystemId(), order.toSystemId());
    }

    private static void renderStandingLeg(Div map, StandingOrderView order, Inputs in, int from, int to) {
        VisibleSystem source = findSystem(in, from).orElse(null);
        VisibleSystem target = findSystem(in, to).orElse(null);
        if (source == null || target == null) {
            return;
        }
        double length = Math.hypot(target.x() - source.x(), target.y() - source.y());
        if (length < 1) {
            return;
        }
        LaneGeometry geometry = computeLaneGeometry(source, target, length);
        String tooltip = I18n.t(UiTexts.MAP_STANDING_LANE_TOOLTIP,
                order.fromSystem(), order.toSystem(), order.ships());
        boolean highlighted = Objects.equals(order.id(), in.highlightedStandingOrderId());
        Div lane = buildLaneDiv(geometry, "#bc8cff", tooltip, highlighted);
        routeData(lane, "standing-" + order.id() + "-" + from, source, target, geometry);
        lane.addClassName("fleet-lane-standing");
        if (order.deepSpace()) { lane.addClassName(DEEP_SPACE_CLASS); }
        map.add(lane);

        Div badge = new Div();
        routeData(badge, "standing-" + order.id() + "-" + from, source, target, geometry);
        badge.addClassName("standing-order-badge");
        if (highlighted) {
            badge.addClassName("standing-order-badge-highlighted");
        }
        badge.setText("+" + order.ships());
        badge.getElement().setProperty(HtmlAttributes.TITLE, tooltip);
        badge.getStyle().set(CssProperties.LEFT, (source.x() + target.x()) / 2 + "px");
        badge.getStyle().set(CssProperties.TOP, (source.y() + target.y()) / 2 + "px");
        map.add(badge);
    }

    private static Div buildSystemDot(VisibleSystem sys, Inputs in) {
        boolean pendingBattle = in.pendingBattleSystemIds().contains(sys.id());
        VisibleSystem display = pendingBattle ? concealedBattleSystem(sys) : sys;
        Div dot = new Div();
        addStateClasses(dot, display, pendingBattle);

        String hex = display.colorHex();
        if (hex != null) {
            applyColoredDotStyle(dot, display, hex);
        } else {
            applyFogDotStyle(dot, display);
        }

        if (pendingBattle) {
            dot.setText(sys.name() + "\n⚔");
        } else {
            label(dot, display);
        }
        dot.getElement().setProperty(HtmlAttributes.TITLE, pendingBattle
                ? I18n.t(UiTexts.ROUND_EVENT_BATTLE_READY, sys.name())
                : UiMapper.systemTooltip(display, in.view().turn()));
        dot.getStyle().set(CssProperties.LEFT, sys.x() + "px");
        dot.getStyle().set(CssProperties.TOP, sys.y() + "px");
        int size = SystemDisplaySize.pixelsFor(display);
        dot.getStyle().set(CssProperties.WIDTH, size + "px");
        dot.getStyle().set(CssProperties.HEIGHT, size + "px");

        markReportEvent(dot, sys, in, pendingBattle);
        String eventMark = in.eventMarks().systems().get(sys.id());
        if (eventMark != null && !eventMark.isEmpty()) { dot.add(buildEventMark(eventMark)); }
        markSky(dot, sys, in.view().sky());
        if (showsIdleShips(in)) {
            IdleShips.of(sys).ifPresent(ships -> dot.add(buildIdleShipsHint(ships)));
        }
        markJointArrival(dot, sys, in);

        if (!pendingBattle) {
            attachSystemInteraction(dot, sys, in);
        }
        if (!in.observer() && !pendingBattle) {
            attachRelocationDragAndDrop(dot, sys, in);
        }
        return dot;
    }

    /** Supernova marks are public news, so they show regardless of fog. */
    private static void markSky(Div dot, VisibleSystem sys, SkyMarks sky) {
        if (sky.destroyed().contains(sys.id())) {
            dot.addClassName("sys-destroyed");
            dot.getElement().setProperty(HtmlAttributes.TITLE, I18n.t(UiTexts.SECTOR_MAP_DESTROYED, sys.name()));
        } else if (sky.unstable().contains(sys.id())) {
            dot.addClassName("sys-unstable");
            dot.getElement().setProperty(HtmlAttributes.TITLE, I18n.t(UiTexts.SECTOR_MAP_UNSTABLE, sys.name()));
        }
    }

    private static void addStateClasses(Div dot, VisibleSystem display, boolean pendingBattle) {
        dot.addClassName(display.fullyVisible() ? "sys-own" : "sys-fog");
        if (display.availableShips() != null) {
            dot.addClassName("sys-action-source");
        }
        if (display.ownerId() == null) {
            dot.addClassName("sys-neutral");
        }
        if (pendingBattle) {
            dot.addClassName("sys-battle-pending");
        }
    }

    private static void markReportEvent(Div dot, VisibleSystem sys, Inputs in, boolean pendingBattle) {
        boolean selectedFromReport = in.reportedSystemIds().contains(sys.id())
                && Objects.equals(in.highlightedReportSystemId(), sys.id());
        if (pendingBattle || selectedFromReport) {
            dot.addClassName("sys-report-event");
        }
        if (selectedFromReport) {
            dot.addClassName("sys-report-event-active");
        }
        if (pendingBattle) {
            dot.add(buildBattleMarker(sys, in));
        }
    }

    private static VisibleSystem concealedBattleSystem(VisibleSystem system) {
        return new VisibleSystem(system.id(), system.name(), system.x(), system.y(), null, null, null,
                false, null, null, false, null, List.of());
    }

    private static void attachRelocationDragAndDrop(Div dot, VisibleSystem target, Inputs in) {
        if (in.playerId() < 0) {
            return;
        }
        // The drag hint in the tooltip comes from markSelection, which runs for every dot that gets here.
        if (offersRelocationDrag(target, in)) {
            DragSource<Div> source = DragSource.create(dot);
            source.setDragData(target);
            dot.addClassName("sys-relocation-source");
        }
        DropTarget<Div> dropTarget = DropTarget.create(dot);
        dropTarget.addDropListener(event -> event.getDragData()
                .filter(VisibleSystem.class::isInstance)
                .map(VisibleSystem.class::cast)
                .filter(source -> source.id() != target.id())
                .ifPresent(source -> in.onOpenRelocation().accept(source, target)));
    }

    /**
     * Free ships point at a chance the player has not used, so only a tutorial names them (an aid, not state). The
     * hint needs a plan to act on and must not reveal anything before battles are viewed.
     */
    private static boolean showsIdleShips(Inputs in) {
        return in.tutorial() && !in.observer() && !in.view().gameOver() && in.pendingBattleSystemIds().isEmpty();
    }

    /** A tutorial aid: a diamond outside the row of fleet badges, so it never reads as a fleet. */
    private static Div buildIdleShipsHint(int ships) {
        Div hint = new Div();
        hint.addClassName("sys-idle-ships");
        hint.setText(String.valueOf(ships));
        hint.getElement().setAttribute("aria-hidden", "true");
        hint.getElement().setProperty(HtmlAttributes.TITLE, I18n.t(UiTexts.MAP_IDLE_SHIPS_HINT, ships));
        return hint;
    }

    /**
     * Arrival round at the chosen target if this system sent its ships now, against the round to meet there:
     * a tick for together, the rounds it would start later for too early, the plain round otherwise. While the
     * round is open the badge picks the system as a source of a joint attack, or drops it again. The text carries
     * the meaning, the colour only repeats it.
     */
    private static void markJointArrival(Div dot, VisibleSystem sys, Inputs in) {
        JointArrival joint = in.joint();
        if (joint == null) { return; }
        if (sys.id() == joint.targetId()) { dot.addClassName(JOINT_TARGET_CLASS); return; }
        Integer arrival = joint.arrivalFrom(sys.id());
        if (arrival == null) { return; }
        JointArrival.Fit fit = joint.fit(arrival);
        int gap = joint.gap(arrival);
        boolean selected = joint.isSelected(sys.id());
        Div badge = new Div();
        badge.addClassNames(ARRIVAL_CLASS, "sys-arrival-" + fit.name().toLowerCase(java.util.Locale.ROOT));
        // "R39 · 12": arrival round and the ships the system can send (K9).
        String round = I18n.t(UiTexts.MAP_ARRIVAL_ROUND, arrival) + " · " + Objects.requireNonNullElse(sys.availableShips(), 0);
        badge.setText((selected ? "✔ " : "") + switch (fit) {
            case MATCH -> round + " ✓";
            case EARLY -> round + " · +" + gap + " ⏸";
            default -> round;
        });
        String target = in.systems().stream().filter(system -> system.id() == joint.targetId())
                .map(VisibleSystem::name).findFirst().orElse("?");
        String tooltip = switch (fit) {
            case MATCH -> I18n.t(UiTexts.MAP_ARRIVAL_MATCH, target, arrival);
            case EARLY -> I18n.t(UiTexts.MAP_ARRIVAL_EARLY, target, arrival, gap);
            case LATE -> I18n.t(UiTexts.MAP_ARRIVAL_LATE, target, arrival, gap);
            default -> I18n.t(UiTexts.MAP_ARRIVAL_OPEN, target, arrival);
        };
        if (joint.viaDeepSpace(sys.id())) {
            badge.addClassName("sys-arrival-deep-space");
            tooltip += " · " + I18n.t(UiTexts.JOINT_PLAN_DEEP_SPACE);
        }
        if (joint.mayDispatch()) {
            if (selected) {
                dot.addClassName(JOINT_SOURCE_CLASS);
                badge.addClassName("sys-arrival-selected");
            }
            tooltip += " — " + I18n.t(selected ? UiTexts.MAP_JOINT_DROP : UiTexts.MAP_JOINT_PICK);
            KeyboardActions.enable(badge);
            badge.getElement().setAttribute(HtmlAttributes.ARIA_PRESSED, String.valueOf(selected));
            badge.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, sys.name() + ": " + tooltip);
            badge.getElement().addEventListener(CLICK, _ -> in.onJointToggle().accept(sys.id()))
                    .addEventData(STOP_PROPAGATION);
        } else {
            badge.getElement().addEventListener(CLICK, _ -> { }).addEventData(STOP_PROPAGATION);
        }
        badge.getElement().setProperty(HtmlAttributes.TITLE, tooltip);
        dot.add(badge);
    }

    /**
     * Above the target: before any pick a hint how to pick sources; afterwards the joint attack with its common
     * arrival, which opens the confirmation.
     */
    private static com.vaadin.flow.component.@Nullable Component jointAttack(JointArrival joint, Inputs in) {
        VisibleSystem target = in.systems().stream().filter(system -> system.id() == joint.targetId()).findFirst().orElse(null);
        if (target == null) { return null; }
        Integer common = joint.commonArrival();
        com.vaadin.flow.component.Component control;
        String label;
        if (common == null) {
            // How to pick sources is an explanation, so only a tutorial shows it (User 04.12.2026).
            if (!in.tutorial()) { return null; }
            label = I18n.t(UiTexts.MAP_JOINT_HINT);
            var hint = new com.vaadin.flow.component.html.Span(label);
            hint.addClassName(JOINT_HINT_CLASS);
            control = hint;
        } else {
            label = I18n.t(Objects.equals(target.ownerId(), in.playerId()) ? UiTexts.MAP_JOINT_SEND : UiTexts.MAP_JOINT_ATTACK,
                    common);
            List<String> sources = joint.selectedArrivals().stream().map(entry -> in.systems().stream()
                    .filter(system -> system.id() == entry.getKey()).map(VisibleSystem::name).findFirst().orElse("?")).toList();
            var attack = new com.vaadin.flow.component.button.Button(label, _ -> in.onJointSend().accept(joint));
            attack.addClassName(JOINT_SEND_CLASS);
            attack.setAriaLabel(I18n.t(UiTexts.MAP_JOINT_ATTACK_TO, target.name(), String.join(", ", sources), common));
            control = attack;
        }
        double half = label.length() * 3.4 + 12;
        double left = Math.clamp(target.x(), half, Math.max(half, in.view().extent().width() - half));
        control.getElement().getStyle().set(CssProperties.LEFT, left + "px")
                .set(CssProperties.TOP, (target.y() - SystemDisplaySize.pixelsFor(target) / 2.0 - 8) + "px");
        return control;
    }

    /** The effect of the open walkthrough event at a system or fleet, such as "−3" or "+1" (K8e). */
    private static Div buildEventMark(String label) {
        Div mark = new Div();
        mark.addClassName("map-event-mark");
        mark.setText(label);
        mark.getElement().setAttribute(HtmlAttributes.ARIA_HIDDEN, "true");
        return mark;
    }

    /** Where the badge of a fleet sits on the map in the given round: on its route by elapsed flight time. */
    static Optional<double[]> fleetPosition(Fleet f, List<VisibleSystem> systems, int currentTurn) {
        Optional<VisibleSystem> from = systems.stream().filter(system -> system.id() == f.fromSystemId()).findFirst();
        Optional<VisibleSystem> to = systems.stream().filter(system -> system.id() == f.toSystemId()).findFirst();
        if (from.isEmpty() || to.isEmpty()) {
            return Optional.empty();
        }
        VisibleSystem a = from.get();
        VisibleSystem b = to.get();
        double progress = etaProgress(f, currentTurn);
        return Optional.of(new double[]{a.x() + (b.x() - a.x()) * progress, a.y() + (b.y() - a.y()) * progress});
    }

    /** Only unseen battles earn a marker; seen ones stay in the report list for rewatching. */
    private static Div buildBattleMarker(VisibleSystem sys, Inputs in) {
        Div marker = new Div();
        marker.addClassName("sys-report-marker");
        marker.setText("⚔");
        marker.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, sys.name() + ": " + I18n.t(UiTexts.MAP_REPORT_MARKER_HINT));
        KeyboardActions.enable(marker);
        marker.getElement().setProperty(HtmlAttributes.TITLE, I18n.t(UiTexts.MAP_REPORT_MARKER_HINT));
        marker.getElement().addEventListener(CLICK, _ -> in.onReportSystemSelected().accept(sys.id()))
                .addEventData(STOP_PROPAGATION);
        return marker;
    }

    private static void applyColoredDotStyle(Div dot, VisibleSystem sys, String hex) {
        dot.getStyle().set(CssProperties.BORDER_COLOR, hex);
        dot.getStyle().set(CssProperties.BACKGROUND, sys.fullyVisible() ? hex : hex + "33");
        boolean light = isLightHex(hex);
        dot.getStyle().set(CssProperties.COLOR, light ? "#0b1020" : "#e8eefc");
        dot.getStyle().set(CssProperties.TEXT_SHADOW,
                light ? "0 1px 0 rgba(255,255,255,0.45)" : "0 1px 2px rgba(0,0,0,0.5)");
    }

    private static void applyFogDotStyle(Div dot, VisibleSystem sys) {
        boolean visible = sys.fullyVisible();
        dot.getStyle().set(CssProperties.BORDER_COLOR, visible ? "#f3f6ff" : "rgba(243,246,255,0.7)");
        dot.getStyle().set(CssProperties.BACKGROUND, visible ? "rgba(243,246,255,0.35)" : "rgba(243,246,255,0.22)");
        boolean neutralFog = !visible && sys.ownerId() == null;
        dot.getStyle().set(CssProperties.COLOR, neutralFog ? "#f7fbff" : "#0b1020");
        dot.getStyle().set(CssProperties.TEXT_SHADOW,
                neutralFog ? "0 2px 3px rgba(0,0,0,0.75)" : "0 1px 0 rgba(255,255,255,0.6)");
    }

    /**
     * The name stays the first text node (tests and the map script find systems by it); garrison and production
     * follow as two plain elements whose shield and cog symbols come from CSS, so the map builds no extra
     * components (K11f). The aria label reads the values out in words.
     */
    private static void label(Div dot, VisibleSystem sys) {
        dot.setText(sys.name());
        Integer garrison = sys.garrison();
        if (garrison == null) { return; }
        // A garrison counted in a battle is exact although the production stays an estimate (User 04.12.2026).
        boolean estimated = sys.garrisonEstimated() && !sys.fullyVisible();
        dot.getElement().appendChild(stat("sys-garrison", (estimated ? "~" : "") + garrison));
        String production = productionLabel(sys);
        if (!production.isEmpty()) { dot.getElement().appendChild(stat("sys-production", production)); }
        labelForScreenReaders(dot, sys);
    }

    /** The aria label of {@link #label}; a reach mark replaces it while a source is chosen. */
    private static void labelForScreenReaders(Div dot, VisibleSystem sys) {
        Integer garrison = sys.garrison();
        if (garrison == null) {
            dot.getElement().removeAttribute(HtmlAttributes.ARIA_LABEL);
            return;
        }
        boolean estimated = sys.garrisonEstimated() && !sys.fullyVisible();
        dot.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, ariaLabel(sys, garrison, estimated));
    }

    private static Element stat(String kind, String text) {
        Element stat = new Element("span");
        stat.getClassList().add("sys-stat");
        stat.getClassList().add(kind);
        stat.setText(text);
        return stat;
    }

    static String ariaLabel(VisibleSystem sys, int garrison, boolean estimated) {
        String ships = estimated ? I18n.t(UiTexts.MAP_SYSTEM_ABOUT, garrison) : String.valueOf(garrison);
        Integer production = sys.productionPerTurn();
        if (production == null) { return I18n.t(UiTexts.MAP_SYSTEM_ARIA_GARRISON, sys.name(), ships); }
        String rate = sys.approximate() && !sys.fullyVisible() ? I18n.t(UiTexts.MAP_SYSTEM_ABOUT, production)
                : String.valueOf(production);
        return I18n.t(UiTexts.MAP_SYSTEM_ARIA, sys.name(), ships, rate);
    }

    /**
     * Produktion und — sofern Verlegungen bestehen — der noch freie Teil davon.
     * Ohne die Angabe verplant man dieselbe Produktion versehentlich mehrfach.
     * In Erweitert folgen die Kapazitätspunkte im Ausbau („↑1“), sonst sähe Ausbau wie gesunkene Produktion aus.
     */
    static String productionLabel(VisibleSystem sys) {
        Integer production = sys.productionPerTurn();
        if (production == null) {
            return "";
        }
        if (sys.approximate()) {
            return "~" + production;
        }
        Integer routed = sys.routedProduction();
        String label = routed == null || routed <= 0 ? String.valueOf(production)
                : production + " (" + Math.max(0, production - routed) + ")";
        var industry = sys.industry();
        return industry == null || industry.expansionAllocation() == 0 ? label
                : label + " ↑" + industry.expansionAllocation();
    }

    private static void attachSystemInteraction(Div dot, VisibleSystem sys, Inputs in) {
        markSelection(dot, sys, in);
        KeyboardActions.enable(dot);
        // The choice of a source changes without a new dot (renderSelection), so the click reads the latest inputs.
        dot.addClickListener(_ -> clickSystem(sys, latest(dot, in)));
        if (!in.observer() && in.playerId() >= 0 && sys.fullyVisible()) {
            dot.getElement().addEventListener("contextmenu", _ -> in.onSelectSource().accept(sys))
                    .addEventData("event.preventDefault()")
                    .addEventData(STOP_PROPAGATION);
        }
    }

    /**
     * What the choice of a source changes at a dot: classes, tooltip and the reach mark of a target. Drawn with the dot
     * and alone again by {@link #renderSelection}, which first takes back what an earlier choice set.
     */
    private static void markSelection(Div dot, VisibleSystem sys, Inputs in) {
        VisibleSystem selected = in.selectedFrom();
        boolean isSelected = selected != null && selected.id() == sys.id();
        // Switched, not removed and added, so an unchanged class sends nothing.
        dot.setClassName(SELECTED_CLASS, isSelected);
        dot.setClassName(CLICKABLE_CLASS, selected == null);
        dot.setClassName(TARGET_CLASS, selected != null);
        String hint = I18n.t(selected == null ? UiTexts.MAP_HINT_INSPECT_SYSTEM : UiTexts.MAP_HINT_PICK_TARGET);
        var range = in.range();
        if (selected != null && range != null && !isSelected && range.targets().containsKey(sys.id())) {
            hint = RangeOverlay.markTarget(dot, range.target(sys.id())) + " — " + hint;
        }
        String title = UiMapper.systemTooltip(sys, in.view().turn()) + " — " + hint;
        if (offersRelocationDrag(sys, in)) { title += " — " + I18n.t(UiTexts.MAP_HINT_DRAG_RELOCATION); }
        dot.getElement().setProperty(HtmlAttributes.TITLE, title);
    }

    /**
     * Only the choice of a source anew: the range circle and the marks of {@link #markSelection} at the dots of the last
     * {@link #render}. Choosing or dropping a source changes nothing else, yet redrawing the whole map sent 85 to 93 KB
     * and rebuilt 144 nodes per choice on a large galaxy (probe 10.12.2026).
     *
     * @param dots the dots of the last {@link #render} by system id
     */
    static void renderSelection(Div map, Map<Integer, Div> dots, Inputs in) {
        map.getChildren().filter(child -> child.hasClassName(RangeOverlay.CIRCLE_CLASS)).toList().forEach(map::remove);
        var circle = rangeCircle(in);
        if (circle != null) { map.addComponentAtIndex(0, circle); }
        for (VisibleSystem sys : in.systems()) {
            Div dot = dots.get(sys.id());
            // A pending battle conceals the system and offers no interaction, so it carries no selection marks.
            if (dot == null || in.pendingBattleSystemIds().contains(sys.id())) { continue; }
            RangeOverlay.unmarkTarget(dot);
            labelForScreenReaders(dot, sys);
            markSelection(dot, sys, in);
        }
    }

    private static com.vaadin.flow.component.@Nullable Component rangeCircle(Inputs in) {
        var range = in.range();
        VisibleSystem source = in.selectedFrom();
        return range != null && source != null ? RangeOverlay.circle(source, range, in.systems()) : null;
    }

    /** Keeps the inputs of the last render at the map for handlers of dots drawn before. */
    static void remember(Div map, Inputs in) { ComponentUtil.setData(map, Inputs.class, in); }

    private static Inputs latest(Div dot, Inputs drawn) {
        return dot.getParent().map(map -> ComponentUtil.getData(map, Inputs.class)).orElse(drawn);
    }

    private static boolean offersRelocationDrag(VisibleSystem sys, Inputs in) {
        return !in.observer() && in.playerId() >= 0 && sys.fullyVisible() && Objects.equals(sys.ownerId(), in.playerId());
    }

    private static void clickSystem(VisibleSystem sys, Inputs in) {
        VisibleSystem from = in.selectedFrom();
        if (from == null) {
            in.onInspectSystem().accept(sys);
        } else if (from.id() == sys.id()) {
            in.onSelectSource().accept(sys);
        } else if (in.relocationTargetSelection()) {
            in.onOpenRelocation().accept(from, sys);
        } else {
            in.onOpenSend().accept(from, sys);
        }
    }

    private static void renderFleet(Div map, Fleet f, Inputs in) {
        VisibleSystem a = findSystem(in, f.fromSystemId()).orElse(null);
        VisibleSystem b = findSystem(in, f.toSystemId()).orElse(null);
        if (a == null || b == null) {
            return;
        }

        double len = Math.hypot(b.x() - a.x(), b.y() - a.y());
        if (len < 1) {
            return;
        }

        LaneGeometry geom = computeLaneGeometry(a, b, len);
        String color = resolveFleetColor(in, f.ownerId());
        String empire = in.view().players().stream().filter(player -> player.id() == f.ownerId())
                .map(Player::empireNameOrName).findFirst().orElse("");
        String tooltip = empire + " · " + (f.journey() == null ? fleetTooltip(f, in.view().turn()) : NavigationDisplay.status(f, in.view()));
        Integer highlightedFleetId = in.highlightedFleetId();
        boolean highlighted = highlightedFleetId != null && highlightedFleetId == f.globalId();

        Div lane = buildLaneDiv(geom, f.viaDeepSpace() ? DEEP_SPACE_COLOR : PLAIN_LANE_COLOR, tooltip, highlighted);
        routeData(lane, FLEET_ROUTE + f.globalId(), a, b, geom);
        map.add(lane);
        if (!f.inFlight()) { lane.addClassName("fleet-lane-orbiting"); }
        Div badge = buildFleetBadge(f, a, b, color, tooltip, in, highlighted);
        if (!f.inFlight()) {
            // Docked or at a station, the lane is hidden: the anchor ties the badge to the system it waits at.
            badge.addClassName("fleet-badge-docked");
            badge.setText(DOCKED_ANCHOR + badge.getText());
        }
        if (f.viaDeepSpace()) { lane.addClassName(DEEP_SPACE_CLASS); badge.addClassName("fleet-badge-deep-space"); }
        routeData(badge, FLEET_ROUTE + f.globalId(), a, b, geom);
        badge.getElement().setAttribute(HtmlAttributes.MAP_PROGRESS, Double.toString(etaProgress(f, in.view().turn())));
        map.add(badge);
        markFleetEvent(map, f, badge, in);

        if (!in.observer() && in.playerId() >= 0 && f.inFlight()) {
            Div hit = buildFleetHitArea(f, a.x(), a.y(), len, geom.angle, in);
            routeData(hit, FLEET_ROUTE + f.globalId(), a, b, geom);
            hit.getElement().setAttribute(HtmlAttributes.ARIA_LABEL, tooltip);
            map.add(hit);
        }
    }

    /** Highlights a fleet the open walkthrough event is about and puts its effect next to the badge (K8e). */
    private static void markFleetEvent(Div map, Fleet f, Div badge, Inputs in) {
        String label = in.eventMarks().fleets().get(f.globalId());
        if (label == null) {
            return;
        }
        badge.addClassName("fleet-badge-highlighted");
        if (Objects.equals(in.eventMarks().focusFleet(), f.globalId())) {
            badge.addClassName("map-event-focus");
        }
        if (label.isEmpty()) {
            return;
        }
        Div mark = buildEventMark(label);
        mark.addClassName("map-event-mark-fleet");
        mark.getStyle().set(CssProperties.LEFT, badge.getStyle().get("left"))
                .set(CssProperties.TOP, badge.getStyle().get("top"));
        map.add(mark);
    }

    /**
     * Linear ETA-progress along the launch→arrival span, clamped to [0, 1].
     * Fresh fleets sit at the source; arriving fleets sit at the target.
     */
    private static double etaProgress(Fleet f, int currentTurn) {
        int total = f.arrivalTurn() - f.launchTurn();
        if (total <= 0) {
            return 1.0;
        }
        int elapsed = currentTurn - f.launchTurn();
        return Math.clamp((double) elapsed / total, 0.0, 1.0);
    }

    private static Optional<VisibleSystem> findSystem(Inputs in, int systemId) {
        return in.systems().stream().filter(ss -> ss.id() == systemId).findFirst();
    }

    private static String resolveFleetColor(Inputs in, int ownerId) {
        return in.view().players().stream()
                .filter(p -> p.id() == ownerId)
                .map(Player::colorHex)
                .findFirst().orElse("#58a6ff");
    }

    private record LaneGeometry(double x1, double y1, double laneLen, double angle) {
    }

    private static LaneGeometry computeLaneGeometry(VisibleSystem a, VisibleSystem b, double len) {
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double ux = dx / len;
        double uy = dy / len;
        double offset = 0;
        double laneLen = Math.max(1, len - 2 * offset);
        double x1 = a.x() + ux * offset;
        double y1 = a.y() + uy * offset;
        double angle = Math.toDegrees(Math.atan2(dy, dx));
        return new LaneGeometry(x1, y1, laneLen, angle);
    }

    private static void routeData(Div node, String key, VisibleSystem a, VisibleSystem b, LaneGeometry geometry) {
        node.getElement().setAttribute(HtmlAttributes.MAP_ROUTE, key);
        node.getElement().setAttribute(HtmlAttributes.MAP_PAIR, Math.min(a.id(), b.id()) + "-" + Math.max(a.id(), b.id()));
        node.getElement().setAttribute(HtmlAttributes.MAP_REVERSE, String.valueOf(a.id() > b.id()));
        node.getElement().setAttribute(HtmlAttributes.MAP_X, Double.toString(a.x()));
        node.getElement().setAttribute(HtmlAttributes.MAP_Y, Double.toString(a.y()));
        node.getElement().setAttribute(HtmlAttributes.MAP_LENGTH, Double.toString(geometry.laneLen()));
        node.getElement().setAttribute(HtmlAttributes.MAP_ANGLE, Double.toString(Math.toRadians(geometry.angle())));
    }

    private static Div buildLaneDiv(LaneGeometry geom, String color, String tooltip, boolean highlighted) {
        Div lane = new Div();
        lane.addClassName("fleet-lane");
        if (highlighted) {
            lane.addClassName("fleet-lane-highlighted");
        }
        lane.getElement().setProperty(HtmlAttributes.TITLE, tooltip);
        lane.getStyle()
                .set("position", "absolute")
                .set("left", geom.x1 + "px")
                .set("top", geom.y1 + "px")
                .set("width", geom.laneLen + "px")
                .set("background", color)
                .set("transform", "rotate(" + geom.angle + "deg)");
        return lane;
    }

    private static Div buildFleetBadge(Fleet f, VisibleSystem a, VisibleSystem b, String color, String tooltip,
                                       Inputs in, boolean highlighted) {
        double progress = etaProgress(f, in.view().turn());
        double mx = a.x() + (b.x() - a.x()) * progress;
        double my = a.y() + (b.y() - a.y()) * progress;
        boolean showFleetNo = in.badgesShowingFleetNo().contains(f.globalId());

        Div badge = new Div();
        badge.addClassName("fleet-badge");
        if (highlighted) {
            badge.addClassName("fleet-badge-highlighted");
        }
        if (showFleetNo) {
            badge.addClassName("fleet-badge-fleetno");
        }
        badge.setText(showFleetNo ? "#" + f.localNo() : String.valueOf(f.ships()));
        badge.getElement().setProperty(HtmlAttributes.TITLE, tooltip);
        badge.getStyle()
                .set("left", mx + "px")
                .set("top", my + "px")
                .set("borderColor", color)
                .set("color", color);

        final int fleetId = f.globalId();
        // Left-click highlights (mirrors the lane behaviour); right-click toggles the
        // ship-count vs fleet-number label and suppresses the browser context menu.
        KeyboardActions.enable(badge);
        badge.addClickListener(_ -> {
            in.onFleetHighlight().accept(fleetId);
            in.onRefresh().run();
        });
        if (!f.inFlight() && !in.observer() && in.playerId() >= 0) {
            attachFleetActions(badge, f, in); return badge;
        }
        badge.getElement().addEventListener("contextmenu", _ -> {
            in.onBadgeToggleLabel().accept(fleetId);
            in.onRefresh().run();
        }).addEventData("event.preventDefault()");
        return badge;
    }

    private static Div buildFleetHitArea(Fleet f, double ax, double ay, double len, double angle, Inputs in) {
        final int fleetId = f.globalId();

        Div hitArea = new Div();
        hitArea.addClassName("fleet-lane-hit");
        hitArea.getElement().setProperty(HtmlAttributes.TITLE, I18n.t(UiTexts.MAP_HINT_FLEET_LANE));
        hitArea.getStyle()
                .set("position", "absolute")
                .set("left", ax + "px")
                .set("top", (ay - 6) + "px")
                .set("width", len + "px")
                .set("transform", "rotate(" + angle + "deg)");
        KeyboardActions.enable(hitArea);
        hitArea.addClickListener(_ -> {
            in.onFleetHighlight().accept(fleetId);
            in.onRefresh().run();
        });

        attachFleetActions(hitArea, f, in);
        return hitArea;
    }

    private static void attachFleetActions(Div target, Fleet f, Inputs in) {
        final int pid = in.playerId();
        final int fleetId = f.globalId();
        boolean launchedThisTurn = f.launchTurn() == in.view().turn() || (!f.inFlight()
                && findSystem(in, f.toSystemId()).map(system -> Objects.equals(system.ownerId(), f.ownerId())).orElse(false));
        boolean waitPending = in.view().waitingFleetIds().contains(fleetId);
        ContextMenu cm = new ContextMenu(target);
        var waitItem = cm.addItem(I18n.t(waitPending ? UiTexts.MAP_ACTION_WAITING : UiTexts.MAP_ACTION_WAIT), _ -> {
            boolean ok = in.game().setFleetWait(in.gameId(), pid, fleetId);
            if (!ok) {
                MapToast.show(I18n.t(UiTexts.MAP_WAIT_FAILED));
            }
            in.onRefresh().run();
        });
        waitItem.setEnabled(!waitPending && !f.evacuating());
        var disbandItem = cm.addItem(I18n.t(UiTexts.MAP_ACTION_DISBAND), _ -> {
            boolean ok = in.game().disbandFleet(in.gameId(), pid, fleetId);
            if (!ok) {
                MapToast.show(I18n.t(UiTexts.MAP_DISBAND_FAILED));
            }
            in.onRefresh().run();
        });
        disbandItem.setEnabled(launchedThisTurn && !f.evacuating() && findSystem(in, f.inFlight() ? f.fromSystemId() : f.toSystemId()).map(system -> Objects.equals(system.ownerId(), f.ownerId())).orElse(false));
    }

    private static String fleetTooltip(Fleet f, int currentTurn) {
        int etaTurns = f.arrivalTurn() - currentTurn;
        String etaSuffix;
        if (etaTurns <= 0) {
            etaSuffix = I18n.t(UiTexts.MAP_FLEET_BADGE_ETA_THIS_TURN);
        } else if (etaTurns == 1) {
            etaSuffix = I18n.t(UiTexts.MAP_FLEET_BADGE_ETA_IN_SINGULAR, etaTurns);
        } else {
            etaSuffix = I18n.t(UiTexts.MAP_FLEET_BADGE_ETA_IN_PLURAL, etaTurns);
        }
        return I18n.t(UiTexts.MAP_FLEET_BADGE_BASE, f.ships(), f.arrivalTurn()) + etaSuffix;
    }

    private static boolean isLightHex(String hex) {
        if (hex == null || hex.length() != 7 || hex.charAt(0) != '#') {
            return false;
        }
        try {
            int r = Integer.parseInt(hex.substring(1, 3), 16);
            int g = Integer.parseInt(hex.substring(3, 5), 16);
            int b = Integer.parseInt(hex.substring(5, 7), 16);
            double luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
            return luminance > 0.7;
        } catch (NumberFormatException _) {
            return false;
        }
    }
}
