package de.zettsystems.starfare.game.values;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Immutable, extensible catalog used by creation, restoration and rule dispatch. */
public record RulesetCatalog(List<RulesetDefinition> definitions) {
    public RulesetCatalog {
        definitions = List.copyOf(definitions);
        Set<String> variants = new HashSet<>();
        for (RulesetDefinition definition : definitions) {
            if (!variants.add(definition.defaultRef().variant())) {
                throw new IllegalArgumentException("Duplicate game variant: " + definition.defaultRef().variant());
            }
        }
    }

    /**
     * Classic 1.0.0 and Extended 2.1.0 for new games; Extended 2.0.0 only for games stored before the events
     * (User 04.12.2026).
     */
    public static RulesetCatalog builtIn() {
        return new RulesetCatalog(List.of(
                new RulesetDefinition(RulesetRef.SECTOR_FORCES, RulesetDefinition.SECTOR_FORCES_NAME,
                        RulesetDefinition.SECTOR_FORCES_DESCRIPTION, Set.of(RulesetRef.SECTOR_FORCES.version()), true),
                new RulesetDefinition(RulesetRef.EXTENDED, RulesetDefinition.EXTENDED_NAME,
                        RulesetDefinition.EXTENDED_DESCRIPTION,
                        Set.of(RulesetRef.EXTENDED.version(), RulesetRef.EXTENDED_WITHOUT_EVENTS.version()), true,
                        Set.of(RulesetRef.EXTENDED.version()))));
    }

    public Optional<RulesetDefinition> find(String variant) {
        return definitions.stream().filter(entry -> entry.defaultRef().variant().equals(variant)).findFirst();
    }


    public void requireSupported(RulesetRef ref) {
        if (find(ref.variant()).filter(entry -> entry.supports(ref)).isEmpty()) {
            throw new IllegalArgumentException("Unsupported ruleset: " + ref.variant() + " / " + ref.version());
        }
    }

    public void requireCreatable(RulesetRef ref) {
        requireSupported(ref);
        if (!find(ref.variant()).orElseThrow().creationChoices().contains(ref)) {
            throw new IllegalArgumentException("Ruleset is not available for new games: " + ref.variant() + " / " + ref.version());
        }
    }
}
