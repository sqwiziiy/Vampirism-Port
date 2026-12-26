package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.client.renderer.IrisVampireFogUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Soft target only: Iris 1.7.6/MC 1.20.1. No Iris classes are resolved on a vanilla client. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisFogUniformMixin {
    @Inject(method = "addDynamicUniforms(Lnet/irisshaders/iris/gl/uniform/DynamicUniformHolder;Lnet/irisshaders/iris/gl/state/FogMode;)V",
            at = @At("TAIL"), remap = false, require = 0)
    private static void vampirism$packFog(@Coerce Object holder, @Coerce Object mode, CallbackInfo ci) {
        IrisVampireFogUniforms.register(holder);
    }
}
