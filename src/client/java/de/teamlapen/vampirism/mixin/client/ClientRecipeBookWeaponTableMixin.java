package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.inventory.WeaponTableRecipeBookPolicy;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the custom recipes out of vanilla crafting/furnace recipe-book tabs. */
@Mixin(ClientRecipeBook.class)
public abstract class ClientRecipeBookWeaponTableMixin {

    @Inject(method = "getCategory(Lnet/minecraft/world/item/crafting/Recipe;)Lnet/minecraft/client/RecipeBookCategories;",
            at = @At("RETURN"), cancellable = true)
    private static void vampirism$excludeWeaponTableRecipes(Recipe<?> recipe,
                                                            CallbackInfoReturnable<RecipeBookCategories> cir) {
        if (WeaponTableRecipeBookPolicy.isWeaponTableRecipe(recipe)) {
            cir.setReturnValue(RecipeBookCategories.UNKNOWN);
        }
    }
}
