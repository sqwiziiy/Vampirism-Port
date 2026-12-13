package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 25N: Render layer for vampire player appearance (eyes, fangs).
 * Reads eyeType and fangType from VampirePlayer CCA component and renders corresponding overlays.
 */
@Environment(EnvType.CLIENT)
public class VampirePlayerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation[] EYE_OVERLAYS = new ResourceLocation[REFERENCE.EYE_TYPE_COUNT];
    private static final ResourceLocation[] FANG_OVERLAYS = new ResourceLocation[REFERENCE.FANG_TYPE_COUNT];

    static {
        for (int i = 0; i < EYE_OVERLAYS.length; i++) {
            EYE_OVERLAYS[i] = new ResourceLocation(REFERENCE.MODID + ":textures/entity/vanilla/eyes" + i + ".png");
        }
        for (int i = 0; i < FANG_OVERLAYS.length; i++) {
            FANG_OVERLAYS[i] = new ResourceLocation(REFERENCE.MODID + ":textures/entity/vanilla/fangs" + i + ".png");
        }
    }

    public VampirePlayerLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(
            @NotNull PoseStack poseStack,
            @NotNull MultiBufferSource buffer,
            int packedLight,
            @NotNull AbstractClientPlayer player,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (player.isInvisible()) {
            return;
        }
        if (PlayerStealthHelper.hasDisguiseVisual(player)) {
            return;
        }
        VampirePlayer vampire = VampirePlayer.getOpt(player).orElse(null);
        if (vampire == null || vampire.getLevel() <= 0) {
            return;
        }

        int eyeType = clampAppearanceType(vampire.getEyeType(), EYE_OVERLAYS.length);
        int fangType = clampAppearanceType(vampire.getFangType(), FANG_OVERLAYS.length);

        ModelPart head = this.getParentModel().head;
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        if (VampirismConfig.CLIENT.renderVampireEyes.get()) {
            VertexConsumer eyeBuffer = buffer.getBuffer(vampire.getGlowingEyes()
                    ? RenderType.eyes(EYE_OVERLAYS[eyeType])
                    : RenderType.entityCutoutNoCull(EYE_OVERLAYS[eyeType]));
            head.render(poseStack, eyeBuffer, vampire.getGlowingEyes() ? 15728880 : packedLight, overlay);
            VertexConsumer fangBuffer = buffer.getBuffer(RenderType.entityCutoutNoCull(FANG_OVERLAYS[fangType]));
            head.render(poseStack, fangBuffer, packedLight, overlay);
        }
    }

    private static int clampAppearanceType(int value, int count) {
        if (count <= 0) return 0;
        return Math.max(0, Math.min(value, count - 1));
    }
}
