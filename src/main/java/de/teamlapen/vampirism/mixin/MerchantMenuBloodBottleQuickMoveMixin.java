package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.items.BloodBottleMerchantTransfer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantMenu.class)
public abstract class MerchantMenuBloodBottleQuickMoveMixin {
    @Shadow
    private void playTradeSound() {
        throw new AssertionError();
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void vampirism$rejectPartialBloodBottleQuickMove(Player player, int slotIndex,
                                                              CallbackInfoReturnable<ItemStack> cir) {
        if (!BloodBottleMerchantTransfer.allowQuickMove((MerchantMenu) (Object) this, slotIndex)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack handled = BloodBottleMerchantTransfer.quickMove((MerchantMenu) (Object) this, player, slotIndex,
                this::playTradeSound);
        if (handled != null) {
            cir.setReturnValue(handled);
        }
    }
}
