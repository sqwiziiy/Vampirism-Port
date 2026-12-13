package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.blockentity.AltarInfusionBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class AltarInfusionBlockEntityRenderer implements BlockEntityRenderer<AltarInfusionBlockEntity> {

    private static final ResourceLocation INFUSION_BEAM_TEXTURE =
            new ResourceLocation("vampirism", "textures/entity/infusion_beam.png");
    private static final ResourceLocation BEACON_BEAM_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/beacon_beam.png");

    public AltarInfusionBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull AltarInfusionBlockEntity altar, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        AltarInfusionBlockEntity.PHASE phase = altar.getCurrentPhase();
        if (phase != AltarInfusionBlockEntity.PHASE.BEAM1 && phase != AltarInfusionBlockEntity.PHASE.BEAM2) {
            return;
        }

        BlockPos[] tips = altar.getTips();
        if (tips == null) {
            return;
        }

        float centerX = altar.getBlockPos().getX() + 0.5F;
        float centerY = altar.getBlockPos().getY() + 3F;
        float centerZ = altar.getBlockPos().getZ() + 0.5F;
        float animationTick = -(altar.getRunningTick() + partialTick);

        poseStack.pushPose();
        poseStack.translate(0.5D, 3D, 0.5D);

        for (BlockPos tip : tips) {
            renderBeam(poseStack, bufferSource, animationTick,
                    tip.getX() + 0.5F - centerX,
                    tip.getY() + 0.5F - centerY,
                    tip.getZ() + 0.5F - centerZ,
                    packedLight, true);
        }

        if (phase == AltarInfusionBlockEntity.PHASE.BEAM2) {
            Player player = altar.getPlayer();
            if (player != null) {
                renderBeam(poseStack, bufferSource, animationTick,
                        (float) player.getX() - centerX,
                        (float) player.getY() + 1.2F - centerY,
                        (float) player.getZ() - centerZ,
                        packedLight, false);
            }
        }

        poseStack.popPose();
    }

    private static void renderBeam(@NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource,
                                   float partialTicks, float dx, float dy, float dz,
                                   int packedLight, boolean beacon) {
        float distFlat = Mth.sqrt(dx * dx + dz * dz);
        float dist = Mth.sqrt(dx * dx + dy * dy + dz * dz);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotation(((float) (-Math.atan2(dz, dx)) - ((float) Math.PI / 2F))));
        poseStack.mulPose(Axis.XP.rotation((float) (-Math.atan2(distFlat, dy)) - ((float) Math.PI / 2F)));

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entitySmoothCutout(beacon ? BEACON_BEAM_TEXTURE : INFUSION_BEAM_TEXTURE));
        float v0 = partialTicks * 0.05F;
        float v1 = dist / 32.0F + partialTicks * 0.05F;
        float previousX = 0.0F;
        float previousY = 0.2F;
        float previousU = 0.0F;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();
        Matrix3f normal = pose.normal();

        for (int j = 1; j <= 8; ++j) {
            float nextX = Mth.sin((float) j * ((float) Math.PI * 2F) / 8.0F) * 0.2F;
            float nextY = Mth.cos((float) j * ((float) Math.PI * 2F) / 8.0F) * 0.2F;
            float nextU = (float) j / 8.0F;

            consumer.vertex(matrix, previousX, previousY, 0.0F).color(75, 0, 0, 255).uv(previousU, v0)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(normal, 0.0F, -1.0F, 0.0F).endVertex();
            consumer.vertex(matrix, previousX * 0.5F, previousY * 0.5F, dist).color(255, 0, 0, 255).uv(previousU, v1)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(normal, 0.0F, -1.0F, 0.0F).endVertex();
            consumer.vertex(matrix, nextX * 0.5F, nextY * 0.5F, dist).color(255, 0, 0, 255).uv(nextU, v1)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(normal, 0.0F, -1.0F, 0.0F).endVertex();
            consumer.vertex(matrix, nextX, nextY, 0.0F).color(75, 0, 0, 255).uv(nextU, v0)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(normal, 0.0F, -1.0F, 0.0F).endVertex();

            previousX = nextX;
            previousY = nextY;
            previousU = nextU;
        }

        poseStack.popPose();
    }
}
