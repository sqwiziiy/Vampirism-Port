package de.teamlapen.vampirism.blockentity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Server-owned counts of completed cauldron cooks awaiting result collection. */
public final class AlchemicalCauldronRecipeUseTracker {
    private static final int MAX_RECIPE_ENTRIES = 1_024;
    private static final Pattern RESOURCE_LOCATION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private final Map<String, Integer> counts = new LinkedHashMap<>();

    public void record(String recipeId) {
        if (!isValidId(recipeId)) {
            return;
        }
        counts.compute(recipeId, (ignored, count) -> count == null ? 1
                : count == Integer.MAX_VALUE ? count : count + 1);
    }

    public boolean isEmpty() {
        return counts.isEmpty();
    }

    /** Returns the current counts and clears them exactly once. */
    public Map<String, Integer> drain() {
        Map<String, Integer> drained = Collections.unmodifiableMap(new LinkedHashMap<>(counts));
        counts.clear();
        return drained;
    }

    public Map<String, Integer> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(counts));
    }

    public void clear() {
        counts.clear();
    }

    /** Ignores malformed, non-positive, or excessive persisted entries. */
    public void loadEntry(String recipeId, int count) {
        if (counts.size() >= MAX_RECIPE_ENTRIES || !isValidId(recipeId) || count <= 0) {
            return;
        }
        counts.put(recipeId, count);
    }

    /** Drops valid-but-unregistered recipe keys before reward processing. */
    public static Map<String, Integer> resolveKnown(Map<String, Integer> persisted,
                                                     Predicate<String> isKnownRecipe) {
        Map<String, Integer> resolved = new LinkedHashMap<>();
        persisted.forEach((rawId, count) -> {
            if (isValidId(rawId) && count != null && count > 0 && isKnownRecipe.test(rawId)) {
                resolved.put(rawId, count);
            }
        });
        return Collections.unmodifiableMap(resolved);
    }

    private static boolean isValidId(String id) {
        return id != null && RESOURCE_LOCATION.matcher(id).matches();
    }
}
