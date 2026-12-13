package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonObject;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.core.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.NotNull;

public class ShapedItemWithTierRepair extends ShapedRecipe {

    public ShapedItemWithTierRepair(@NotNull ShapedRecipe shaped) {
        super(shaped.getId(), shaped.getGroup(), shaped.category(), shaped.getWidth(), shaped.getHeight(),
                shaped.getIngredients(), shaped.getResultItem(RegistryAccess.EMPTY).copy(), shaped.showNotification());
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull CraftingContainer inv, @NotNull RegistryAccess registryAccess) {
        ItemStack repairTarget = ItemStack.EMPTY;
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.getItem() instanceof IItemWithTier) {
                repairTarget = stack;
                break;
            }
        }

        ItemStack result = super.assemble(inv, registryAccess);
        if (!repairTarget.isEmpty()) {
            result.setTag(repairTarget.hasTag() ? repairTarget.getTag().copy() : null);
            result.setDamageValue(0);
        }
        return result;
    }

    @Override
    public @NotNull RecipeSerializer<?> getSerializer() {
        return ModRecipes.REPAIR_IITEMWITHTIER;
    }

    public static class Serializer extends ShapedRecipe.Serializer {
        @Override
        public @NotNull ShapedRecipe fromJson(@NotNull ResourceLocation recipeId, @NotNull JsonObject json) {
            return new ShapedItemWithTierRepair(super.fromJson(recipeId, json));
        }

        @Override
        public ShapedRecipe fromNetwork(@NotNull ResourceLocation recipeId, @NotNull FriendlyByteBuf buffer) {
            return new ShapedItemWithTierRepair(super.fromNetwork(recipeId, buffer));
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, @NotNull ShapedRecipe recipe) {
            super.toNetwork(buffer, recipe);
        }
    }
}
