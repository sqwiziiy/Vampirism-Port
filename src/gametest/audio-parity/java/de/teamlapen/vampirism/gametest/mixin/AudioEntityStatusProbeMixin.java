package de.teamlapen.vampirism.gametest.mixin;

import de.teamlapen.vampirism.gametest.AudioSoundDispatchProbe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only observer of server EntityEvent dispatch used by vanilla LivingEntity sound hooks. */
@Mixin(value = ServerLevel.class, remap = false)
public abstract class AudioEntityStatusProbeMixin {
    @Inject(method = "broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V", at = @At("HEAD"), remap = false)
    private void vampirism$observeEntityStatus(Entity entity, byte status, CallbackInfo ci) {
        if ((Object) this instanceof ServerLevel) {
            AudioSoundDispatchProbe.entityStatus(entity, status);
        }
    }
}
