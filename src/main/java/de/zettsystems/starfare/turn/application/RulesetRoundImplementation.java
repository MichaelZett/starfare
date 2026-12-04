package de.zettsystems.starfare.turn.application;

import de.zettsystems.starfare.game.values.RulesetRef;

/** A registered round implementation for one immutable rule version. */
public interface RulesetRoundImplementation extends TurnEngine {
    RulesetRef ruleset();

    /** Every stored version this implementation resolves; the current one by default. */
    default java.util.Set<RulesetRef> rulesets() {
        return java.util.Set.of(ruleset());
    }
}
