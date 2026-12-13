package de.teamlapen.vampirism.client.model.armor;

import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

public class CloakModel extends VampirismArmorModel {
    private static final String CLOAK_BACK = "cloak_back";
    private static final String LEFT_LONG = "left_long";
    private static final String RIGHT_MEDIUM = "right_medium";
    private static final String LEFT_MEDIUM = "left_medium";
    private static final String RIGHT_SHORT = "right_short";
    private static final String LEFT_SHORT = "left_short";
    private static final String RIGHT_LONG = "right_long";
    private static final String SHOULDER_LEFT = "shoulder_left";
    private static final String SHOULDER_RIGHT = "shoulder_right";
    private static CloakModel instance;

    private final @NotNull ModelPart cloakBack;
    private final @NotNull ModelPart leftLong;
    private final @NotNull ModelPart rightMedium;
    private final @NotNull ModelPart leftMedium;
    private final @NotNull ModelPart rightShort;
    private final @NotNull ModelPart leftShort;
    private final @NotNull ModelPart rightLong;
    private final @NotNull ModelPart shoulderRight;
    private final @NotNull ModelPart shoulderLeft;

    public CloakModel(@NotNull ModelPart part) {
        cloakBack = part.getChild(CLOAK_BACK);
        leftLong = part.getChild(LEFT_LONG);
        rightMedium = part.getChild(RIGHT_MEDIUM);
        leftMedium = part.getChild(LEFT_MEDIUM);
        rightShort = part.getChild(RIGHT_SHORT);
        rightLong = part.getChild(RIGHT_LONG);
        leftShort = part.getChild(LEFT_SHORT);
        shoulderLeft = part.getChild(SHOULDER_LEFT);
        shoulderRight = part.getChild(SHOULDER_RIGHT);
    }

    public static CloakModel getAdjustedCloak(HumanoidModel<?> wearerModel, LivingEntity entity) {
        if (instance == null) {
            instance = new CloakModel(Minecraft.getInstance().getEntityModels().bakeLayer(VampirismArmorModelLayers.CLOAK));
        }
        instance.copyFromHumanoid(wearerModel);
        instance.setupAnimation(entity);
        return instance;
    }

    public static @NotNull LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();
        part.addOrReplaceChild(CLOAK_BACK, CubeListBuilder.create().texOffs(0, 48).mirror().addBox(-4, 0, 2, 8, 15, 1), PartPose.offsetAndRotation(0, 0.2F, 2, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(LEFT_LONG, CubeListBuilder.create().texOffs(18, 48).mirror().addBox(4, 0, 2, 1, 15, 1), PartPose.offsetAndRotation(0, 0.2F, 2, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(RIGHT_MEDIUM, CubeListBuilder.create().texOffs(22, 50).addBox(-5, 0, 1, 1, 13, 1), PartPose.offsetAndRotation(0, 0.2F, 2F, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(LEFT_MEDIUM, CubeListBuilder.create().texOffs(22, 50).mirror().addBox(4, 0, 1, 1, 13, 1), PartPose.offsetAndRotation(0, 0.2F, 2, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(RIGHT_SHORT, CubeListBuilder.create().texOffs(26, 52).addBox(-5, 0, 0, 1, 11, 1), PartPose.offsetAndRotation(0, 0.2F, 2, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(LEFT_SHORT, CubeListBuilder.create().texOffs(26, 52).addBox(4, 0, 0, 1, 11, 1), PartPose.offsetAndRotation(0, 0.2F, 2, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(RIGHT_LONG, CubeListBuilder.create().texOffs(18, 48).addBox(-5, 0, 2, 1, 15, 1), PartPose.offsetAndRotation(0, 0.2F, 2F, 0.0872665F, 0F, 0F));
        part.addOrReplaceChild(SHOULDER_RIGHT, CubeListBuilder.create().texOffs(30, 60).addBox(-4, 0, 0, 1, 1, 3), PartPose.offset(-5, 0, 0));
        part.addOrReplaceChild(SHOULDER_LEFT, CubeListBuilder.create().texOffs(30, 60).mirror().addBox(3, 0, 0, 1, 1, 3), PartPose.offset(-5, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private void setupAnimation(LivingEntity entity) {
        float partialTicks = Minecraft.getInstance().getFrameTime();
        boolean shouldSit = entity.isPassenger() && entity.getVehicle() instanceof LivingEntity;
        float bodyRot = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
        float headRot = Mth.rotLerp(partialTicks, entity.yHeadRotO, entity.yHeadRot);
        float netHeadYaw = headRot - bodyRot;
        float headPitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());

        if (shouldSit && entity.getVehicle() instanceof LivingEntity vehicle) {
            bodyRot = Mth.rotLerp(partialTicks, vehicle.yBodyRotO, vehicle.yBodyRot);
            netHeadYaw = headRot - bodyRot;
            float wrapped = Mth.wrapDegrees(netHeadYaw);
            wrapped = Mth.clamp(wrapped, -85.0F, 85.0F);
            bodyRot = headRot - wrapped;
            if (wrapped * wrapped > 2500.0F) {
                bodyRot += wrapped * 0.2F;
            }
            netHeadYaw = headRot - bodyRot;
        }

        if (LivingEntityRenderer.isEntityUpsideDown(entity)) {
            headPitch *= -1.0F;
            netHeadYaw *= -1.0F;
        }

        float speed = 0.0F;
        float position = 0.0F;
        if (!shouldSit && entity.isAlive()) {
            speed = Math.min(entity.walkAnimation.speed(partialTicks), 1.0F);
            position = entity.walkAnimation.position(partialTicks);
            if (entity.isBaby()) {
                position *= 3.0F;
            }
        }
        setupAnim(entity, position, speed, entity.tickCount + partialTicks, netHeadYaw, headPitch);
    }

    public void setupAnim(@NotNull LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        boolean fallFlying = entity.getFallFlyingTicks() > 4;
        float flightScale = 1.0F;
        if (fallFlying) {
            flightScale = (float) entity.getDeltaMovement().lengthSqr();
            flightScale = flightScale / 0.2F;
            flightScale = flightScale * flightScale * flightScale;
        }
        if (flightScale < 1.0F) {
            flightScale = 1.0F;
        }
        float rotation = Math.abs(Mth.cos(limbSwing * 0.6662F) * 1.4F * (limbSwingAmount / 1.8F) / flightScale);
        this.cloakBack.xRot = 0.0872665F + rotation / 3;
        this.leftLong.xRot = 0.0872665F + rotation / 3;
        this.rightLong.xRot = 0.0872665F + rotation / 3;
        this.leftMedium.xRot = 0.0872665F + rotation / 3;
        this.rightMedium.xRot = 0.0872665F + rotation / 3;
        this.rightShort.xRot = 0.0872665F + rotation / 3;
        this.leftShort.xRot = 0.0872665F + rotation / 3;

        if (entity.isCrouching()) {
            this.cloakBack.xRot += 0.5F;
            this.leftLong.xRot += 0.5F;
            this.rightLong.xRot += 0.5F;
            this.leftMedium.xRot += 0.5F;
            this.rightMedium.xRot += 0.5F;
            this.leftShort.xRot += 0.5F;
            this.rightShort.xRot += 0.5F;
        }
    }

    @Override
    protected @NotNull Iterable<ModelPart> getBodyModels() {
        return ImmutableList.of(cloakBack, leftLong, rightMedium, leftMedium, rightShort, leftShort, rightLong, shoulderRight, shoulderLeft);
    }
}
