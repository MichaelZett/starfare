package de.zettsystems.starfare.economy.values;

import java.util.Map;

/** Stored expansion plans of the human players: the policy per system and the empire's share per player. */
public record ExpansionPlans(Map<Integer, ExpansionPolicy> systems, Map<Integer, Integer> empire) {
    public ExpansionPlans {
        systems = Map.copyOf(systems);
        empire = Map.copyOf(empire);
    }
}
