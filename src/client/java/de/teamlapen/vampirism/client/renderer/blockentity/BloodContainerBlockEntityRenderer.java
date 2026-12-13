package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.core.ModFluids;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renderer for Blood Container block entity.
 *
 * <p>Phase 13A7f: Created for visual authenticity of blood levels (0-14).
 *
 * <p>Note: This is a minimal renderer. The actual blood rendering is handled by the block model
 * with translucent RenderLayer. This renderer exists for future enhancements (particles, glow, etc.).
 *
 * <p>Forge used ModelData to pass fluid level to the model. Fabric uses BlockEntityRenderer
 * for dynamic rendering, but for static fluid levels, the block model is sufficient.
 */
@Environment(EnvType.CLIENT)
public class BloodContainerBlockEntityRenderer implements BlockEntityRenderer<BloodContainerBlockEntity> {

    private static final ResourceLocation BLOOD_SPRITE = new ResourceLocation("vampirism", "block/blood_still");
    private static final ResourceLocation IMPURE_BLOOD_SPRITE = new ResourceLocation("vampirism", "block/impure_blood_still");

    public BloodContainerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull BloodContainerBlockEntity blockEntity, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        int fluidLevel = blockEntity.getFluidLevel();
        if (fluidLevel <= 0) {
            return;
        }

        FluidVariant fluid = blockEntity.getStoredFluidVariant();
        ResourceLocation spriteLocation;
        if (ModFluids.isBlood(fluid)) {
            spriteLocation = BLOOD_SPRITE;
        } else if (ModFluids.isImpureBlood(fluid)) {
            spriteLocation = IMPURE_BLOOD_SPRITE;
        } else {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager()
                .getAtlas(TextureAtlas.LOCATION_BLOCKS)
                .getSprite(spriteLocation);

        float x0 = 3F / 16F;
        float x1 = 13F / 16F;
        float z0 = 3F / 16F;
        float z1 = 13F / 16F;
        float y0 = 1F / 16F;
        float y1 = (1F + fluidLevel) / 16F;

        poseStack.pushPose();
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.cutout());
        renderBox(consumer, pose.pose(), pose.normal(), sprite, fluidLevel,
                x0, y0, z0, x1, y1, z1, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderBox(@NotNull VertexConsumer consumer, @NotNull Matrix4f pose, @NotNull Matrix3f normal,
                                  @NotNull TextureAtlasSprite sprite, int fluidLevel,
                                  float x0, float y0, float z0, float x1, float y1, float z1,
                                  int packedLight, int packedOverlay) {
        float uMin = 3.0005F;
        float uMax = 12.9995F;
        float sideVMin = 15F - fluidLevel;
        float sideVMax = 15F;

        vertex(consumer, pose, normal, sprite, x0, y1, z1, uMax, uMin, packedLight, packedOverlay, 0, 1, 0);
        vertex(consumer, pose, normal, sprite, x1, y1, z1, uMax, uMax, packedLight, packedOverlay, 0, 1, 0);
        vertex(consumer, pose, normal, sprite, x1, y1, z0, uMin, uMax, packedLight, packedOverlay, 0, 1, 0);
        vertex(consumer, pose, normal, sprite, x0, y1, z0, uMin, uMin, packedLight, packedOverlay, 0, 1, 0);

        vertex(consumer, pose, normal, sprite, x1, y0, z0, uMax, sideVMin, packedLight, packedOverlay, 0, 0, -1);
        vertex(consumer, pose, normal, sprite, x0, y0, z0, uMax, sideVMax, packedLight, packedOverlay, 0, 0, -1);
        vertex(consumer, pose, normal, sprite, x0, y1, z0, uMin, sideVMax, packedLight, packedOverlay, 0, 0, -1);
        vertex(consumer, pose, normal, sprite, x1, y1, z0, uMin, sideVMin, packedLight, packedOverlay, 0, 0, -1);

        vertex(consumer, pose, normal, sprite, x0, y0, z1, uMax, sideVMin, packedLight, packedOverlay, 0, 0, 1);
        vertex(consumer, pose, normal, sprite, x1, y0, z1, uMax, sideVMax, packedLight, packedOverlay, 0, 0, 1);
        vertex(consumer, pose, normal, sprite, x1, y1, z1, uMin, sideVMax, packedLight, packedOverlay, 0, 0, 1);
        vertex(consumer, pose, normal, sprite, x0, y1, z1, uMin, sideVMin, packedLight, packedOverlay, 0, 0, 1);

        vertex(consumer, pose, normal, sprite, x0, y0, z0, uMin, sideVMax, packedLight, packedOverlay, -1, 0, 0);
        vertex(consumer, pose, normal, sprite, x0, y0, z1, uMax, sideVMax, packedLight, packedOverlay, -1, 0, 0);
        vertex(consumer, pose, normal, sprite, x0, y1, z1, uMax, sideVMin, packedLight, packedOverlay, -1, 0, 0);
        vertex(consumer, pose, normal, sprite, x0, y1, z0, uMin, sideVMin, packedLight, packedOverlay, -1, 0, 0);

        vertex(consumer, pose, normal, sprite, x1, y0, z1, uMin, sideVMax, packedLight, packedOverlay, 1, 0, 0);
        vertex(consumer, pose, normal, sprite, x1, y0, z0, uMax, sideVMax, packedLight, packedOverlay, 1, 0, 0);
        vertex(consumer, pose, normal, sprite, x1, y1, z0, uMax, sideVMin, packedLight, packedOverlay, 1, 0, 0);
        vertex(consumer, pose, normal, sprite, x1, y1, z1, uMin, sideVMin, packedLight, packedOverlay, 1, 0, 0);
    }

    private static void vertex(@NotNull VertexConsumer consumer, @NotNull Matrix4f pose, @NotNull Matrix3f normal,
                               @NotNull TextureAtlasSprite sprite,
                               float x, float y, float z, float u, float v, int packedLight, int packedOverlay,
                               float normalX, float normalY, float normalZ) {
        consumer.vertex(pose, x, y, z)
                .color(255, 255, 255, 255)
                .uv(sprite.getU(u), sprite.getV(v))
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, normalX, normalY, normalZ)
                .endVertex();
    }
}
