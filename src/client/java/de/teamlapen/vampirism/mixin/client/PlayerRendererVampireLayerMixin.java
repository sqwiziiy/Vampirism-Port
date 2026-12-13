package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.client.renderer.entity.layers.VampirePlayerLayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Phase 25N: Inject VampirePlayerLayer into PlayerRenderer to render vampire appearance.
 * This mixin adds the custom render layer during PlayerRenderer construction.
 */
@Environment(EnvType.CLIENT)
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererVampireLayerMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /**
     * Constructor required by Mixin (never called, just for type compatibility)
     */
    public PlayerRendererVampireLayerMixin(EntityRendererProvider.Context context, PlayerModel<AbstractClientPlayer> model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    /**
     * Inject VampirePlayerLayer after PlayerRenderer constructor completes.
     * This ensures the layer is added to all player renderers (normal and slim models).
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(EntityRendererProvider.Context context, boolean useSlimModel, CallbackInfo ci) {
        this.addLayer(new VampirePlayerLayer((PlayerRenderer) (Object) this));
    }
}
