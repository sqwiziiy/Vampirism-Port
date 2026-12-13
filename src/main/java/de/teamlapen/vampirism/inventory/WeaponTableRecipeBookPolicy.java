package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;

/** Shared, deliberately narrow policy for the Weapon Table recipe book. */
public final class WeaponTableRecipeBookPolicy {

    public static final int RESULT_SLOT = 0;
    public static final int FIRST_GRID_SLOT = 1;
    public static final int GRID_WIDTH = 4;
    public static final int GRID_HEIGHT = 4;
    public static final int MENU_SIZE = 1 + GRID_WIDTH * GRID_HEIGHT;

    private WeaponTableRecipeBookPolicy() {
    }

    public static boolean isWeaponTableRecipe(Recipe<?> recipe) {
        return recipe instanceof IWeaponTableRecipe
                && recipe.getType() == ModRecipes.WEAPONTABLE_CRAFTING_TYPE;
    }

    public static boolean isHunterFactionPlayer(Player player) {
        return FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.getCurrentFaction() == VReference.HUNTER_FACTION)
                .orElse(false);
    }

    public static boolean shouldShowRecipe(boolean known, boolean correctType, boolean hunter, boolean requiredSkillsEnabled) {
        return known && correctType && hunter && requiredSkillsEnabled;
    }

    public static boolean mayPlaceRecipe(boolean activeWeaponTableMenu, boolean stillValid, boolean known,
                                         boolean hunter, boolean requiredSkillsEnabled, boolean correctType) {
        return activeWeaponTableMenu && stillValid && known && hunter && requiredSkillsEnabled && correctType;
    }

    public static boolean isSafePlacementSource(boolean sameItem, boolean damaged, boolean enchanted, boolean customName) {
        return sameItem && !damaged && !enchanted && !customName;
    }

    public static int gridMenuSlot(int row, int column) {
        if (row < 0 || row >= GRID_HEIGHT || column < 0 || column >= GRID_WIDTH) {
            throw new IndexOutOfBoundsException("Weapon Table grid cell outside 4x4: " + row + "," + column);
        }
        return FIRST_GRID_SLOT + row * GRID_WIDTH + column;
    }
}
