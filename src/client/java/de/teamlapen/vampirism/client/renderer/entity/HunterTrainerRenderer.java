package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.VampirismModFabric;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class HunterTrainerRenderer extends HumanoidMobRenderer<Mob, PlayerModel<Mob>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/hunter_trainer.png");

    public HunterTrainerRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull Mob entity) {
        return TEXTURE;
    }

    @Override
    protected void renderNameTag(@NotNull Mob entity, @NotNull Component displayName,
                                 @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer,
                                 int packedLight) {
        if (this.entityRenderDispatcher.distanceToSqr(entity) <= 128) {
            super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
        }
    }
}
