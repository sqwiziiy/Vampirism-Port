package de.teamlapen.vampirism.client.renderer.blockentity;

import com.google.common.collect.Streams;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.blockentity.GarlicDiffuserBlockEntity;
import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 42: Fabric port of GarlicDiffuserBESR.
 * Renders a spinning garlic item in-world when the player holds a garlic finder nearby.
 * This is purely cosmetic — the block renders via its static JSON model regardless.
 */
public class GarlicDiffuserBlockEntityRenderer implements BlockEntityRenderer<GarlicDiffuserBlockEntity> {

    @SuppressWarnings("unused")
    public GarlicDiffuserBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull GarlicDiffuserBlockEntity blockEntity, float partialTicks,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource,
                       int combinedLight, int combinedOverlay) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) return;

        boolean holdingFinder = Streams.stream(camera.getHandSlots())
                .map(ItemStack::getItem)
                .anyMatch(item -> item == ModItems.GARLIC_FINDER);

        if (!holdingFinder || !blockEntity.isInRange(camera.blockPosition())) return;

        long gameTime = blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() : 0L;
        float dist = (float) Math.sqrt(blockEntity.getBlockPos().distSqr(camera.blockPosition()));
        float scale = (float) Mth.clamp(dist / 16.0, 1.0, 3.0);

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Axis.YP.rotationDegrees((gameTime + partialTicks) % 360));
        poseStack.translate(-0.5, 0, -0.5);

        Minecraft.getInstance().getItemRenderer().renderStatic(
                new ItemStack(ModItems.ITEM_GARLIC),
                ItemDisplayContext.FIXED,
                combinedLight,
                combinedOverlay,
                poseStack,
                bufferSource,
                null,
                0
        );

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull GarlicDiffuserBlockEntity blockEntity) {
        return true;
    }
}
