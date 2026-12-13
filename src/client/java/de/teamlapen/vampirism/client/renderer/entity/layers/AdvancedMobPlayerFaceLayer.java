package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.client.renderer.entity.SupporterSkinCache;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

/** Draws a supporter skin over the head of an advanced humanoid mob. */
@Environment(EnvType.CLIENT)
public final class AdvancedMobPlayerFaceLayer<T extends Mob, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private final Function<T, String> textureName;

    public AdvancedMobPlayerFaceLayer(HumanoidMobRenderer<T, M> renderer, Function<T, String> textureName) {
        super(renderer);
        this.textureName = textureName;
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        SupporterSkinCache.Skin skin = SupporterSkinCache.get(textureName.apply(entity));
        VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
        getParentModel().head.visible = true;
        getParentModel().hat.visible = true;
        getParentModel().head.render(poseStack, vertices, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        getParentModel().hat.render(poseStack, vertices, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        getParentModel().head.visible = false;
        getParentModel().hat.visible = false;
    }
}
