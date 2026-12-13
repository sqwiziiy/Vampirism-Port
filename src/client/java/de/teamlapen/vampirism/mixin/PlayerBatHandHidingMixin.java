package de.teamlapen.vampirism.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Phase 8D: First-person hand hiding during bat mode.
 *
 * When a vampire player is in bat mode, cancels first-person hand rendering
 * so no floating human arm appears while the player looks like a bat.
 * Mirrors Forge's RenderHandler.onRenderHand() (RenderHandEvent).
 */
@Environment(EnvType.CLIENT)
@Mixin(ItemInHandRenderer.class)
public abstract class PlayerBatHandHidingMixin {

    @Inject(
        method = "method_22976",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void vampirism$hideHandInBatMode(
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci) {

        IVampirePlayer iVampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (iVampire != null && BatVampireAction.isBat(iVampire)) {
            ci.cancel();
        }
    }
}
