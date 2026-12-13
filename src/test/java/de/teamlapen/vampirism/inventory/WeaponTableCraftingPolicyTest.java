package de.teamlapen.vampirism.inventory;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponTableCraftingPolicyTest {

    @Test
    void resultUsesTheRecipeHolderGateOutcomeForLimitedCraftingScenarios() {
        // RecipeHolder.setRecipeUsed returns true when limited crafting is off.
        assertResultGate(true, "rule off, recipe unknown");
        // With the rule on, unlocked and special recipes both pass the same vanilla gate.
        assertResultGate(true, "rule on, recipe known");
        assertResultGate(true, "rule on, special recipe");
        // The mapped 1.20.1 gate returns false for a locked, non-special recipe.
        assertResultGate(false, "rule on, recipe unknown");
    }

    @Test
    void missingRecipeHunterRequirementOrLavaCannotExposeOutput() {
        AtomicBoolean recipeBookGateCalled = new AtomicBoolean();
        assertFalse(WeaponTableCraftingPolicy.canPresentResult(false,
                () -> {
                    recipeBookGateCalled.set(true);
                    return true;
                }, true, true));
        assertFalse(WeaponTableCraftingPolicy.canPresentResult(true,
                () -> {
                    recipeBookGateCalled.set(true);
                    return true;
                }, false, true));
        assertFalse(WeaponTableCraftingPolicy.canPresentResult(true,
                () -> {
                    recipeBookGateCalled.set(true);
                    return true;
                }, true, false));
        assertFalse(recipeBookGateCalled.get(), "do not mutate RecipeHolder until all other craft gates pass");
    }

    @Test
    void pickAllCannotCollectFromTheRecipeResultContainer() {
        assertFalse(WeaponTableCraftingPolicy.canTakeItemForPickAll(true, true));
        assertTrue(WeaponTableCraftingPolicy.canTakeItemForPickAll(false, true));
        assertFalse(WeaponTableCraftingPolicy.canTakeItemForPickAll(false, false));
    }

    private static void assertResultGate(boolean recipeHolderAllows, String scenario) {
        assertEquals(recipeHolderAllows, WeaponTableCraftingPolicy.canPresentResult(true,
                () -> recipeHolderAllows, true, true), scenario);
    }
}
