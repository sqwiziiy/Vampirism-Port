package de.teamlapen.vampirism.client.renderer.entity;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.IVampirismBoat;
import net.minecraft.client.model.BoatModel;
import net.minecraft.client.model.ChestBoatModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.WaterPatchModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.stream.Stream;

public class VampirismBoatRenderer extends BoatRenderer {

    private final Map<IVampirismBoat.BoatType, Pair<ResourceLocation, ListModel<Boat>>> boatResources;

    public VampirismBoatRenderer(EntityRendererProvider.@NotNull Context context, boolean hasChest) {
        super(context, hasChest);
        this.boatResources = Stream.of(IVampirismBoat.BoatType.values()).collect(ImmutableMap.toImmutableMap(
                type -> type,
                type -> Pair.of(texture(type, hasChest), createBoatModel(context, type, hasChest))));
    }

    private @NotNull ListModel<Boat> createBoatModel(EntityRendererProvider.@NotNull Context context,
                                                     IVampirismBoat.@NotNull BoatType type,
                                                     boolean hasChest) {
        return hasChest
                ? new ChestBoatModel(context.bakeLayer(createChestBoatModelName(type)))
                : new BoatModel(context.bakeLayer(createBoatModelName(type)));
    }

    private static @NotNull ResourceLocation texture(IVampirismBoat.@NotNull BoatType type, boolean hasChest) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE,
                hasChest ? "textures/entity/chest_boat/" + type.getName() + ".png"
                        : "textures/entity/boat/" + type.getName() + ".png");
    }

    @Override
    public void render(@NotNull Boat boat, float yaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.375F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));

        float hurtTime = boat.getHurtTime() - partialTicks;
        float damage = Math.max(0.0F, boat.getDamage() - partialTicks);
        if (hurtTime > 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(
                    Mth.sin(hurtTime) * hurtTime * damage / 10.0F * boat.getHurtDir()));
        }

        float bubbleAngle = boat.getBubbleAngle(partialTicks);
        if (!Mth.equal(bubbleAngle, 0.0F)) {
            poseStack.mulPose(new Quaternionf().setAngleAxis(
                    bubbleAngle * ((float) Math.PI / 180F), 1.0F, 0.0F, 1.0F));
        }

        Pair<ResourceLocation, ListModel<Boat>> pair = this.boatResources.get(((IVampirismBoat) boat).getBType());
        ListModel<Boat> model = pair.getSecond();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        model.setupAnim(boat, partialTicks, 0.0F, -0.1F, 0.0F, 0.0F);
        VertexConsumer vertexConsumer = bufferSource.getBuffer(model.renderType(pair.getFirst()));
        model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, 1.0F);

        if (!boat.isUnderWater() && model instanceof WaterPatchModel waterPatchModel) {
            VertexConsumer waterMask = bufferSource.getBuffer(RenderType.waterMask());
            waterPatchModel.waterPatch().render(poseStack, waterMask, packedLight, OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull Boat boat) {
        return this.boatResources.get(((IVampirismBoat) boat).getBType()).getFirst();
    }

    public static @NotNull ModelLayerLocation createBoatModelName(IVampirismBoat.@NotNull BoatType type) {
        return new ModelLayerLocation(
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "boat/" + type.getName()),
                "main");
    }

    public static @NotNull ModelLayerLocation createChestBoatModelName(IVampirismBoat.@NotNull BoatType type) {
        return new ModelLayerLocation(
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "chest_boat/" + type.getName()),
                "main");
    }
}
