package de.teamlapen.vampirism.gametest.mixin;

import de.teamlapen.vampirism.gametest.ParticleDispatchProbe;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes Level.addParticle calls, including the totem's production client-tick method in the server fixture. */
@Mixin(value = Level.class, remap = false)
public abstract class ParticleLevelDispatchProbeMixin {
    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
            at = @At("HEAD"), remap = false)
    private void vampirism$observeLocalParticle(ParticleOptions options, double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed, CallbackInfo ci) {
        ParticleDispatchProbe.local(options, x, y, z, xSpeed, ySpeed, zSpeed);
    }
}
