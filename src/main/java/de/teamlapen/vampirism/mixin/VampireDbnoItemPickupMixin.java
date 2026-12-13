package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirrors Forge's DBNO-only EntityItemPickupEvent cancellation. */
@Mixin(ItemEntity.class)
public abstract class VampireDbnoItemPickupMixin {

    @Inject(method = "playerTouch(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true)
    private void vampirism$preventPickupWhileDbno(Player player, CallbackInfo ci) {
        ItemEntity item = (ItemEntity) (Object) this;
        if (!item.level().isClientSide
                && VampirePlayer.getOpt(player).map(VampirePlayer::isDBNO).orElse(false)) {
            ci.cancel();
        }
    }
}
