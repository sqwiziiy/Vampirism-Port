package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.items.BloodBottleMerchantTransfer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class MerchantBloodBottleTransferMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void vampirism$guardMultistackBloodBottleTrade(int slotIndex, int button, ClickType clickType,
                                                            Player player, CallbackInfo ci) {
        if (!BloodBottleMerchantTransfer.allowClick((AbstractContainerMenu) (Object) this,
                slotIndex, clickType, player)) {
            ci.cancel();
        }
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void vampirism$splitPickedUpBloodBottleTrade(int slotIndex, int button, ClickType clickType,
                                                          Player player, CallbackInfo ci) {
        BloodBottleMerchantTransfer.splitPickedUpResult((AbstractContainerMenu) (Object) this,
                slotIndex, clickType, player);
    }
}
