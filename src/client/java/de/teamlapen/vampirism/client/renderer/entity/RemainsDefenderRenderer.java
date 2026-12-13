package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.model.RemainsDefenderModel;
import de.teamlapen.vampirism.entity.RemainsDefenderEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

public class RemainsDefenderRenderer extends MobRenderer<RemainsDefenderEntity, RemainsDefenderModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "remains_defender"), "main");

    private static final ResourceLocation TEX1 = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE,
            "textures/entity/remains_defender/remains_defender1.png");
    private static final ResourceLocation TEX2 = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE,
            "textures/entity/remains_defender/remains_defender2.png");
    private static final ResourceLocation TEX3 = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE,
            "textures/entity/remains_defender/remains_defender3.png");
    private static final ResourceLocation TEX4 = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE,
            "textures/entity/remains_defender/remains_defender4.png");

    public RemainsDefenderRenderer(EntityRendererProvider.Context context) {
        super(context, new RemainsDefenderModel(context.bakeLayer(LAYER)), 0.0F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull RemainsDefenderEntity entity) {
        int frame = entity.tickCount % 20;
        if (frame > 15) return TEX4;
        if (frame > 10) return TEX3;
        if (frame > 5) return TEX2;
        return TEX1;
    }

    @Override
    protected void setupRotations(RemainsDefenderEntity entity, PoseStack poseStack,
                                  float ageInTicks, float rotationYaw, float partialTicks) {
        poseStack.translate(0.0D, 0.5D, 0.0D);
        poseStack.mulPose(entity.getAttachFace().getOpposite().getRotation());
        poseStack.translate(0.0D, -0.5D, 0.0D);
    }

    @Override
    protected int getBlockLightLevel(RemainsDefenderEntity entity, BlockPos pos) {
        int light = (int) Mth.clampedLerp(0.0F, 15.0F, entity.getLightTicksRemaining() / 10.0F);
        return light == 15 ? 15 : Math.max(light, super.getBlockLightLevel(entity, pos));
    }
}
