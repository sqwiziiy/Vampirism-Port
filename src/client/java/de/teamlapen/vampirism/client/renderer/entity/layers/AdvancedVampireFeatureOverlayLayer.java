package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.entity.vampire.AdvancedVampireEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public final class AdvancedVampireFeatureOverlayLayer extends RenderLayer<AdvancedVampireEntity, HumanoidModel<AdvancedVampireEntity>> {
    private static final ResourceLocation[] EYE_OVERLAYS = overlays("eyes");
    private static final ResourceLocation[] FANG_OVERLAYS = overlays("fangs");

    public AdvancedVampireFeatureOverlayLayer(
            RenderLayerParent<AdvancedVampireEntity, HumanoidModel<AdvancedVampireEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull AdvancedVampireEntity entity, float limbSwing, float limbSwingAmount,
                       float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        int eyeType = validType(entity.getEyeType(), EYE_OVERLAYS.length);
        int fangType = validType(entity.getFangType(), FANG_OVERLAYS.length);
        boolean headVisible = getParentModel().head.visible;
        getParentModel().head.visible = true;

        VertexConsumer eyes = buffer.getBuffer(RenderType.entityCutoutNoCull(EYE_OVERLAYS[eyeType]));
        getParentModel().head.render(poseStack, eyes, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        VertexConsumer fangs = buffer.getBuffer(RenderType.entityCutoutNoCull(FANG_OVERLAYS[fangType]));
        getParentModel().head.render(poseStack, fangs, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);

        getParentModel().head.visible = headVisible;
    }

    private static ResourceLocation[] overlays(String name) {
        ResourceLocation[] result = new ResourceLocation[REFERENCE.EYE_TYPE_COUNT];
        for (int i = 0; i < result.length; i++) {
            result[i] = new ResourceLocation(REFERENCE.MODID, "textures/entity/vanilla/" + name + i + ".png");
        }
        return result;
    }

    private static int validType(int type, int count) {
        return type < 0 || type >= count ? 0 : type;
    }
}
