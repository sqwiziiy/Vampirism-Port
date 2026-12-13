package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mirrors Forge's EntityMountEvent restriction for players who cannot interact. */
@Mixin(Entity.class)
public abstract class VampireMountRestrictionMixin {

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z", at = @At("HEAD"), cancellable = true)
    private void vampirism$preventMountWhileInteractionBlocked(Entity vehicle, boolean force,
                                                                CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && cannotInteract(player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "removeVehicle()V", at = @At("HEAD"), cancellable = true)
    private void vampirism$preventDismountWhileInteractionBlocked(CallbackInfo ci) {
        if ((Object) this instanceof Player player && cannotInteract(player)) {
            ci.cancel();
        }
    }

    private static boolean cannotInteract(Player player) {
        return VampirePlayer.getOpt(player)
                .map(vampire -> vampire.getSpecialAttributes().isCannotInteract())
                .orElse(false);
    }
}
