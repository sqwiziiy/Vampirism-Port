package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {
    @Shadow public abstract ItemStack getItem(int slot);

    @Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
    private void vampirism$allowHolyWaterAsBrewingInput(int slot, ItemStack stack,
                                                         CallbackInfoReturnable<Boolean> cir) {
        if (slot >= 0 && slot < 3 && !stack.isEmpty()
                && (stack.is(ModItems.HOLY_WATER_BOTTLE_NORMAL)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ENHANCED)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ULTIMATE))) {
            cir.setReturnValue(getItem(slot).isEmpty());
        }
    }
}
