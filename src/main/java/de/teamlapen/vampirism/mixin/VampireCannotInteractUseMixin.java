package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforces Forge's LivingEntityUseItemEvent.Start restriction on both logical sides. */
@Mixin(LivingEntity.class)
public abstract class VampireCannotInteractUseMixin {
    @Inject(method = "startUsingItem", at = @At("HEAD"), cancellable = true)
    private void vampirism$denyRestrictedItemUse(InteractionHand hand, CallbackInfo callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity instanceof Player player
                && VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player) instanceof VampirePlayer vampire
                && vampire.getSpecialAttributes().isCannotInteract()) {
            callback.cancel();
        }
    }
}
