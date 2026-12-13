package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Matches Forge's registered-recipe admission for the three custom vanilla-stand inputs. */
@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
public abstract class BrewingStandPotionSlotMixin {
    @Inject(method = "mayPlaceItem(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private static void vampirism$allowRegisteredHolyWaterInputs(ItemStack stack,
                                                                  CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(ModItems.HOLY_WATER_BOTTLE_NORMAL)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ENHANCED)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ULTIMATE)) {
            cir.setReturnValue(true);
        }
    }
}
