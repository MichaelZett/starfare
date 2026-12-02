package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.i18n.I18n;

/** The phone's map help: the legend as a dialog, since the phone layout has no room for the desktop's help panel. */
final class MapLegend {
    private MapLegend() { }

    /** {@code routeRules}: the game limits flight range, so the help also explains stations. */
    static void open(boolean routeRules) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t(UiTexts.MAP_HELP));
        dialog.add(text(UiTexts.MAP_LEGEND_TEXT_TOUCH));
        if (routeRules) { dialog.add(new Paragraph(I18n.t(de.zettsystems.starfare.navigation.ui.RouteKeys.RULES))); }
        dialog.getFooter().add(new Button(I18n.t(UiTexts.MAP_MOBILE_CLOSE), _ -> dialog.close()));
        dialog.open();
    }

    /** The legend text behind the two map symbols for garrison and production, as they appear on the systems. */
    static Paragraph text(String key) {
        return new Paragraph(symbol("sys-garrison"), new Text(" " + I18n.t(UiTexts.MAP_LEGEND_GARRISON) + " · "),
                symbol("sys-production"), new Text(" " + I18n.t(UiTexts.MAP_LEGEND_PRODUCTION) + " · " + I18n.t(key)));
    }

    private static Span symbol(String kind) {
        Span symbol = new Span();
        symbol.addClassNames("sys-stat", "map-legend-symbol", kind);
        symbol.getElement().setAttribute("aria-hidden", "true");
        return symbol;
    }
}
