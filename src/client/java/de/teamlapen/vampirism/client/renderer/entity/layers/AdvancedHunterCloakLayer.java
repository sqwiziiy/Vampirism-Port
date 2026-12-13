package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.model.armor.CloakModel;
import de.teamlapen.vampirism.entity.hunter.AdvancedHunterEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public final class AdvancedHunterCloakLayer extends RenderLayer<AdvancedHunterEntity, PlayerModel<AdvancedHunterEntity>> {
    private static final ResourceLocation CLOAK_TEXTURE = new ResourceLocation(
            VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/hunter_cloak.png");

    public AdvancedHunterCloakLayer(RenderLayerParent<AdvancedHunterEntity, PlayerModel<AdvancedHunterEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull AdvancedHunterEntity entity, float limbSwing, float limbSwingAmount,
                       float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !entity.hasCloak()) {
            return;
        }
        poseStack.pushPose();
        VertexConsumer vertices = buffer.getBuffer(RenderType.entitySolid(CLOAK_TEXTURE));
        CloakModel.getAdjustedCloak(getParentModel(), entity).renderToBuffer(
                poseStack, vertices, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        poseStack.popPose();
    }
}
