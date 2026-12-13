package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Fabric equivalent for Forge LivingVisibilityEvent used by hunter disguise.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDisguiseVisibilityMixin {

    @Inject(method = "getVisibilityPercent", at = @At("RETURN"), cancellable = true)
    private void vampirism$applyHunterDisguiseVisibility(Entity lookingEntity, CallbackInfoReturnable<Double> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player)) {
            return;
        }
        if (PlayerStealthHelper.isVampireInvisible(player)) {
            cir.setReturnValue(0.0D);
            return;
        }
        if (!(VampirismComponentKeys.HUNTER_PLAYER.getNullable(player) instanceof HunterPlayer hunter)
                || !hunter.getSpecialAttributes().isDisguised()) {
            return;
        }

        double modifier = VampirismConfig.BALANCE.haDisguiseVisibilityMod.get();
        if (hunter.getSpecialAttributes().fullHunterCoat != null) {
            modifier *= 0.5D;
        }
        cir.setReturnValue(cir.getReturnValue() * modifier);
    }
}
