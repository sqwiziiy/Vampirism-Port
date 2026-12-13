package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.client.renderer.ArtificialFogRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {

    @Inject(method = "setupFog", at = @At("TAIL"), require = 0)
    private static void vampirism$applyArtificialVampireFogNamed(Camera camera, FogRenderer.FogMode fogMode,
                                                                float farPlaneDistance, boolean thickFog,
                                                                float partialTick, CallbackInfo ci) {
        vampirism$applyArtificialVampireFog("named", camera, fogMode, farPlaneDistance);
    }

    @Inject(method = "method_3211(Lnet/minecraft/class_4184;Lnet/minecraft/class_758$class_4596;FZF)V", at = @At("TAIL"), remap = false, require = 0)
    private static void vampirism$applyArtificialVampireFogIntermediary(Camera camera, FogRenderer.FogMode fogMode,
                                                                       float farPlaneDistance, boolean thickFog,
                                                                       float partialTick, CallbackInfo ci) {
        vampirism$applyArtificialVampireFog("intermediary", camera, fogMode, farPlaneDistance);
    }

    private static void vampirism$applyArtificialVampireFog(String hook, Camera camera, FogRenderer.FogMode fogMode,
                                                           float farPlaneDistance) {
        ArtificialFogRenderer.recordMixinApplyProbe(hook, fogMode);
        ArtificialFogRenderer.applyFog(camera, fogMode, farPlaneDistance);
    }
}
