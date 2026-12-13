package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.items.RefinementItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps refinement enchantment compatibility aligned with Forge's item-specific policy. */
@Mixin(Enchantment.class)
public abstract class RefinementEnchantmentMixin {
    @Inject(method = "canEnchant(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void vampirism$restrictRefinementEnchantments(ItemStack stack,
                                                           CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof RefinementItem) {
            cir.setReturnValue((Object) this == Enchantments.UNBREAKING);
        }
    }
}
