package de.teamlapen.vampirism.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.client.renderer.CoffinPlayerRenderOffset;
import de.teamlapen.vampirism.client.renderer.BloodVisionRenderer;
import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Phase 21Y: Mixin to handle Vampirism invisibility rendering.
 * Phase 25R: Added failsafe to prevent canceling inventory/GUI renders.
 * Cancels rendering of the player model, armor and held-item layers when Vampirism invisibility is active.
 */
@Environment(EnvType.CLIENT)
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Unique
    private static final Logger LOGGER = LogManager.getLogger();
    
    @Unique
    private boolean vampirism$wasInvisibleLastFrame = false;

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void vampirism$cancelInvisibleRender(
            LivingEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) {
            return;
        }

        // Match Forge RenderHandler.onRenderPlayer: coffin sleepers are slightly
        // scaled so the sleeping player fits the coffin model.
        if (player.isSleeping() && player.getSleepingPos()
                .map(pos -> player.level().getBlockState(pos).getBlock() instanceof CoffinBlock)
                .orElse(false)) {
            poseStack.scale(0.8F, 0.95F, 0.8F);
        }
        
        // Phase 25R FAILSAFE: Never cancel inventory/GUI renders
        // Check if this is the local player being rendered in inventory screen
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player == mc.player && mc.screen != null) {
            // Player is being rendered in a GUI (inventory, etc.) - NEVER cancel
            return;
        }
        
        boolean isInvisible = PlayerStealthHelper.isVampireInvisible(player);
        
        // Debug logging (only log state changes to avoid spam)
        if (isInvisible != vampirism$wasInvisibleLastFrame) {
            if (isInvisible) {
                LOGGER.debug("Vampirism: Cancelling render for invisible player: {}", player.getName().getString());
            } else {
                LOGGER.debug("Vampirism: Player no longer invisible: {}", player.getName().getString());
            }
            vampirism$wasInvisibleLastFrame = isInvisible;
        }
        
        if (isInvisible) {
            ci.cancel();
        }
    }

    /**
     * Vertical coffin sleepers deliberately keep Pose.STANDING, so vanilla skips its
     * horizontal bed rotations. This runs after the body-yaw rotation but before the
     * renderer's Y inversion/model pivot; local Y is invariant under the facing yaw.
     */
    @Inject(
            method = "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("TAIL")
    )
    private void vampirism$alignVerticalCoffinSleeper(
            LivingEntity entity,
            PoseStack poseStack,
            float ageInTicks,
            float bodyYaw,
            float partialTick,
            CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) {
            return;
        }

        BlockPos sleepingPos = player.getSleepingPos().orElse(null);
        if (sleepingPos == null) {
            return;
        }

        BlockState sleepingState = player.level().getBlockState(sleepingPos);
        boolean coffin = sleepingState.getBlock() instanceof CoffinBlock;
        boolean verticalCoffin = coffin && sleepingState.getValue(CoffinBlock.VERTICAL);
        CoffinPlayerRenderOffset.Offset offset = CoffinPlayerRenderOffset.forSleepingPlayer(
                true,
                player.isSleeping(),
                player.isSpectator(),
                player.getPose() == Pose.STANDING,
                coffin,
                verticalCoffin,
                coffin ? sleepingState.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getName() : ""
        );
        poseStack.translate(offset.x(), offset.y(), offset.z());
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL")
    )
    @SuppressWarnings("rawtypes")
    private void vampirism$renderBloodVisionOutline(
            LivingEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        BloodVisionRenderer.renderLivingEntityOutline((LivingEntityRenderer) (Object) this,
                entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

}
