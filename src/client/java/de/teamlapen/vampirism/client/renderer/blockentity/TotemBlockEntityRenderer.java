package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class TotemBlockEntityRenderer implements BlockEntityRenderer<TotemBlockEntity> {

    private static final ResourceLocation TOTEM_BEAM_TEXTURE =
            new ResourceLocation("vampirism", "textures/entity/totem_beam.png");
    private static final int HEIGHT = 100;

    public TotemBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull TotemBlockEntity totem, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        float textureScale = totem.shouldRenderBeam();
        if (textureScale > 0.0F && totem.getLevel() != null) {
            long gameTime = totem.getLevel().getGameTime();
            int captureProgress = totem.getCaptureProgress();
            int offset = 0;
            if (captureProgress > 0) {
                offset = (captureProgress * HEIGHT) / 100;
                BeaconRenderer.renderBeaconBeam(poseStack, bufferSource, TOTEM_BEAM_TEXTURE, partialTick,
                        textureScale, gameTime, 0, offset, totem.getCapturingColors(), 0.2F, 0.25F);
            }
            BeaconRenderer.renderBeaconBeam(poseStack, bufferSource, TOTEM_BEAM_TEXTURE, partialTick,
                    textureScale, gameTime, offset, HEIGHT - offset, totem.getBaseColors(), 0.2F, 0.25F);
            return;
        }

        IFaction<?> faction = totem.getControllingFaction();
        if (faction != null) {
            renderFactionName(faction, poseStack, bufferSource, packedLight);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull TotemBlockEntity blockEntity) {
        return true;
    }

    private static void renderFactionName(@NotNull IFaction<?> faction, @NotNull PoseStack poseStack,
                                          @NotNull MultiBufferSource bufferSource, int packedLight) {
        Component displayName = faction.getNamePlural().plainCopy()
                .withStyle(style -> style.withColor(faction.getChatColor()));
        poseStack.pushPose();
        poseStack.translate(0.5D, 1.0D, 0.5D);
        poseStack.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        poseStack.scale(-0.025F, -0.025F, -0.025F);
        Matrix4f matrix = poseStack.last().pose();
        Font font = Minecraft.getInstance().font;
        float x = -font.width(displayName) / 2.0F;
        font.drawInBatch(displayName, x, 0.0F, 553648127, false, matrix, bufferSource,
                Font.DisplayMode.SEE_THROUGH, 0, packedLight);
        font.drawInBatch(displayName, x, 0.0F, -1, false, matrix, bufferSource,
                Font.DisplayMode.SEE_THROUGH, 0, packedLight);
        poseStack.popPose();
    }
}
