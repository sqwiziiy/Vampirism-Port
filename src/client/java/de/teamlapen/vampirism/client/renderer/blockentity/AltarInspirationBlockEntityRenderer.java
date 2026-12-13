package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.blockentity.AltarInspirationBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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

/** Renders the current blood surface using the altar's synchronized fluid level. */
@Environment(EnvType.CLIENT)
public class AltarInspirationBlockEntityRenderer implements BlockEntityRenderer<AltarInspirationBlockEntity> {

    private static final int MAX_FLUID_LEVEL = 10;
    private static final ResourceLocation BLOOD_SPRITE = new ResourceLocation("vampirism", "block/blood_still");

    public AltarInspirationBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull AltarInspirationBlockEntity altar, float partialTick,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        int fluidLevel = altar.getFluidLevel();
        if (fluidLevel < 1 || fluidLevel > MAX_FLUID_LEVEL) {
            return;
        }

        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager()
                .getAtlas(TextureAtlas.LOCATION_BLOCKS)
                .getSprite(BLOOD_SPRITE);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.translucent());
        PoseStack.Pose pose = poseStack.last();

        float x0 = 3F / 16F;
        float x1 = 13F / 16F;
        float z0 = 3F / 16F;
        float z1 = 13F / 16F;
        float y = (fluidLevel + 1F) / 16F;
        float u0 = 3F;
        float u1 = 13F;
        float v0 = 3F;
        float v1 = 13F;

        // This is the one upward-facing quad present in each Forge bloodN model.
        vertex(consumer, pose.pose(), pose.normal(), sprite, x0, y, z0, u0, v0,
                packedLight, packedOverlay);
        vertex(consumer, pose.pose(), pose.normal(), sprite, x0, y, z1, u0, v1,
                packedLight, packedOverlay);
        vertex(consumer, pose.pose(), pose.normal(), sprite, x1, y, z1, u1, v1,
                packedLight, packedOverlay);
        vertex(consumer, pose.pose(), pose.normal(), sprite, x1, y, z0, u1, v0,
                packedLight, packedOverlay);
    }

    private static void vertex(@NotNull VertexConsumer consumer, @NotNull Matrix4f pose,
                               @NotNull Matrix3f normal, @NotNull TextureAtlasSprite sprite,
                               float x, float y, float z, float u, float v,
                               int packedLight, int packedOverlay) {
        consumer.vertex(pose, x, y, z)
                .color(255, 255, 255, 255)
                .uv(sprite.getU(u), sprite.getV(v))
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, 0F, 1F, 0F)
                .endVertex();
    }
}
