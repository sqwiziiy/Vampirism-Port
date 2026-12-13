package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Intercepts only the final death boundary, after vanilla has had a chance to use a totem. */
@Mixin(ServerPlayer.class)
public abstract class VampireDbnoDeathMixin {

    @Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("HEAD"), cancellable = true)
    private void vampirism$enterDbnoInsteadOfDying(DamageSource source, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.level().isClientSide) {
            return;
        }
        if (VampirePlayer.getOpt(player).map(vampire -> vampire.onDeadlyHit(source)).orElse(false)) {
            ci.cancel();
        }
    }
}
