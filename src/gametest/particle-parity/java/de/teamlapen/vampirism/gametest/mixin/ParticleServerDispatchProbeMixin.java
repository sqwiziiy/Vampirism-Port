package de.teamlapen.vampirism.gametest.mixin;

import de.teamlapen.vampirism.gametest.ParticleDispatchProbe;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the real ServerLevel particle fan-out without changing the result or recipients. */
@Mixin(value = ServerLevel.class, remap = false)
public abstract class ParticleServerDispatchProbeMixin {
    @Inject(method = "sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I",
            at = @At("HEAD"), remap = false)
    private <T extends ParticleOptions> void vampirism$observeParticleDispatch(T options,
            double x, double y, double z, int count,
            double xOffset, double yOffset, double zOffset, double speed,
            CallbackInfoReturnable<Integer> cir) {
        ParticleDispatchProbe.server(options, x, y, z, count, xOffset, yOffset, zOffset, speed);
    }
}
