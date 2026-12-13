package de.teamlapen.vampirism.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.recipebook.ServerPlaceRecipe;

/**
 * Forge's Weapon Table adapter: retain vanilla transaction/layout behavior, but
 * select a source stack by item while still excluding protected stacks.
 */
final class NbtAgnosticServerPlaceRecipe<C extends Container> extends ServerPlaceRecipe<C> {

    NbtAgnosticServerPlaceRecipe(RecipeBookMenu<C> menu) {
        super(menu);
    }

    @Override
    protected void moveItemToGrid(Slot target, ItemStack ingredient) {
        int sourceSlot = findSlotMatchingUnusedItem(ingredient);
        if (sourceSlot < 0) {
            return;
        }

        ItemStack source = this.inventory.getItem(sourceSlot).copy();
        if (source.isEmpty()) {
            return;
        }
        if (source.getCount() > 1) {
            this.inventory.removeItem(sourceSlot, 1);
        } else {
            this.inventory.removeItemNoUpdate(sourceSlot);
        }

        source.setCount(1);
        if (target.getItem().isEmpty()) {
            target.set(source);
        } else {
            target.getItem().grow(1);
        }
    }

    private int findSlotMatchingUnusedItem(ItemStack ingredient) {
        for (int i = 0; i < this.inventory.items.size(); i++) {
            ItemStack candidate = this.inventory.items.get(i);
            if (!candidate.isEmpty() && WeaponTableRecipeBookPolicy.isSafePlacementSource(
                    ingredient.is(candidate.getItem()), candidate.isDamaged(), candidate.isEnchanted(),
                    candidate.hasCustomHoverName())) {
                return i;
            }
        }
        return -1;
    }
}
