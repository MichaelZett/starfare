package de.zettsystems.starfare.game.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import de.zettsystems.starfare.game.values.VisibleSystem;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** User 04.12.2026: a source no star road connects joins the joint attack through Deep Space, and the plan says so. */
class JointAttackPlanDeepSpaceTest {
    private static final VisibleSystem TARGET = new VisibleSystem(9, "Themis", 0, 0, null, 3, 16, false, null, 9, true,
            null, null, List.of(), null, null);
    private static final List<JointAttackPlan.Source> SOURCES = List.of(
            new JointAttackPlan.Source(1, "Alpha", 12, 5),
            new JointAttackPlan.Source(2, "Beta", 16, 4, true));

    @BeforeEach
    void german() {
        UI ui = new UI();
        ui.setLocale(Locale.GERMAN);
        UI.setCurrent(ui);
    }

    @AfterEach
    void clear() {
        UI.setCurrent(null);
    }

    @Test
    void aPossibleSourceNamesDeepSpace() {
        assertThat(texts(plan(Set.of()), Checkbox.class).map(Checkbox::getLabel))
                .containsExactly("Alpha · R12 · 5 Schiffe", "Beta · R16 · 4 Schiffe · über Deep Space");
    }

    @Test
    void aChosenSourceNamesDeepSpaceAtItsStart() {
        assertThat(texts(plan(Set.of(1, 2)), Span.class).filter(span -> span.hasClassName("joint-plan-start"))
                .map(Span::getText))
                .anyMatch(text -> text.endsWith("· über Deep Space"))
                .noneMatch(text -> text.contains("R12") && text.contains("Deep Space"));
    }

    private static JointAttackPlan plan(Set<Integer> chosen) {
        return new JointAttackPlan(TARGET, false, SOURCES, chosen, 9, new java.util.HashMap<>(Map.of()), _ -> { },
                _ -> true, () -> { }, TutorialHints.NONE);
    }

    private static <T extends Component> Stream<T> texts(Component root, Class<T> type) {
        return descendants(root).filter(type::isInstance).map(type::cast);
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(JointAttackPlanDeepSpaceTest::descendants));
    }
}
