package de.teamlapen.vampirism.inventory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponTableRecipeBookPolicyTest {

    @Test
    void menuContractMapsAllSixteenGridCellsWithoutResultOrInventorySlots() {
        assertEquals(17, WeaponTableRecipeBookPolicy.MENU_SIZE);
        assertEquals(0, WeaponTableRecipeBookPolicy.RESULT_SLOT);
        assertEquals(1, WeaponTableRecipeBookPolicy.gridMenuSlot(0, 0));
        assertEquals(4, WeaponTableRecipeBookPolicy.gridMenuSlot(0, 3));
        assertEquals(13, WeaponTableRecipeBookPolicy.gridMenuSlot(3, 0));
        assertEquals(16, WeaponTableRecipeBookPolicy.gridMenuSlot(3, 3));
        assertThrows(IndexOutOfBoundsException.class, () -> WeaponTableRecipeBookPolicy.gridMenuSlot(4, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> WeaponTableRecipeBookPolicy.gridMenuSlot(0, 4));
    }

    @Test
    void listingRequiresKnownWeaponTableRecipeHunterAndRequiredSkills() {
        assertTrue(WeaponTableRecipeBookPolicy.shouldShowRecipe(true, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.shouldShowRecipe(false, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.shouldShowRecipe(true, false, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.shouldShowRecipe(true, true, false, true));
        assertFalse(WeaponTableRecipeBookPolicy.shouldShowRecipe(true, true, true, false));
    }

    @Test
    void placementRequiresCurrentValidKnownHunterRequestWithTheRightRecipeAndSkills() {
        assertTrue(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, true, true, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(false, true, true, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, false, true, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, true, false, true, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, true, true, false, true, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, true, true, true, false, true));
        assertFalse(WeaponTableRecipeBookPolicy.mayPlaceRecipe(true, true, true, true, true, false));
    }

    @Test
    void nbtAgnosticSourceMatchingStillRejectsProtectedStacks() {
        assertTrue(WeaponTableRecipeBookPolicy.isSafePlacementSource(true, false, false, false));
        assertFalse(WeaponTableRecipeBookPolicy.isSafePlacementSource(false, false, false, false));
        assertFalse(WeaponTableRecipeBookPolicy.isSafePlacementSource(true, true, false, false));
        assertFalse(WeaponTableRecipeBookPolicy.isSafePlacementSource(true, false, true, false));
        assertFalse(WeaponTableRecipeBookPolicy.isSafePlacementSource(true, false, false, true));
    }
}
