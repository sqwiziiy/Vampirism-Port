package de.teamlapen.vampirism.inventory;

import java.util.Optional;

/** Exact-item predicate for the current Hunter Trainer Intel requirement. */
public final class HunterTrainerIntelPolicy {

    private HunterTrainerIntelPolicy() {
    }

    public static <T> boolean accepts(Optional<T> requiredItem, T offeredItem) {
        return requiredItem.filter(required -> required.equals(offeredItem)).isPresent();
    }
}
