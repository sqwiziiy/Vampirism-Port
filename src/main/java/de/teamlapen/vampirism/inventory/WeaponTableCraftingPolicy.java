package de.teamlapen.vampirism.inventory;

import java.util.function.BooleanSupplier;

/** Small server-side result gates shared by the weapon table and JVM tests. */
public final class WeaponTableCraftingPolicy {

    private WeaponTableCraftingPolicy() {
    }

    public static boolean canPresentResult(boolean recipeMatched, BooleanSupplier recipeBookAllows,
                                           boolean hunterRequirementsMet, boolean lavaAvailable) {
        return recipeMatched && hunterRequirementsMet && lavaAvailable && recipeBookAllows.getAsBoolean();
    }

    public static boolean canTakeItemForPickAll(boolean isRecipeResultContainer, boolean vanillaAllows) {
        return !isRecipeResultContainer && vanillaAllows;
    }
}
