package de.teamlapen.vampirism.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.entity.GhostEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class GhostModel extends EntityModel<GhostEntity> {

    private static final String HEAD = "head";
    private static final String BODY = "body";
    private static final String RIGHT_ARM = "right_arm";
    private static final String LEFT_ARM = "left_arm";

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private boolean aggressive;

    public GhostModel(@NotNull ModelPart part) {
        super(RenderType::entityTranslucent);
        this.body = part.getChild(BODY);
        this.head = this.body.getChild(HEAD);
        this.rightArm = this.body.getChild(RIGHT_ARM);
        this.leftArm = this.body.getChild(LEFT_ARM);
    }

    public static @NotNull LayerDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild(BODY, CubeListBuilder.create()
                        .texOffs(0, 12).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 17.0F, 0.0F));
        body.addOrReplaceChild(HEAD, CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        body.addOrReplaceChild(LEFT_ARM, CubeListBuilder.create()
                        .texOffs(16, 12).addBox(-2.0F, 0.0F, -1.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-2.0F, -3.0F, 0.0F, 0.0F, 0.0F, 0.1745F));
        body.addOrReplaceChild(RIGHT_ARM, CubeListBuilder.create()
                        .texOffs(24, 12).addBox(0.0F, 0.0F, -1.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(2.0F, -3.0F, 0.0F, 0.0F, 0.0F, -0.1745F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(@NotNull GhostEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.body.getAllParts().forEach(ModelPart::resetPose);
        this.head.yRot = netHeadYaw / (180F / (float) Math.PI);
        this.head.xRot = headPitch / (180F / (float) Math.PI);
        this.aggressive = entity.isAggressive();
        if (this.aggressive) {
            float swing = net.minecraft.util.Mth.sin(limbSwingAmount * (float) Math.PI);
            float attack = net.minecraft.util.Mth.sin((1.0F - (1.0F - limbSwingAmount) * (1.0F - limbSwingAmount)) * (float) Math.PI);
            this.rightArm.yRot = -(0.1F - swing * 0.6F);
            this.leftArm.yRot = 0.1F - swing * 0.6F;
            this.rightArm.xRot = -((float) Math.PI / 2F) - swing * 1.2F + attack * 0.4F;
            this.leftArm.xRot = -((float) Math.PI / 2F) - swing * 1.2F + attack * 0.4F;
            this.rightArm.zRot += net.minecraft.util.Mth.cos(limbSwing * 0.09F) * 0.05F + 0.05F;
            this.leftArm.zRot -= net.minecraft.util.Mth.cos(limbSwing * 0.09F) * 0.05F + 0.05F;
            this.rightArm.xRot += net.minecraft.util.Mth.sin(limbSwing * 0.067F) * 0.05F;
            this.leftArm.xRot -= net.minecraft.util.Mth.sin(limbSwing * 0.067F) * 0.05F;
        }
        float wave = ageInTicks * 5.0F * ((float) Math.PI / 180F);
        float movement = Math.min(limbSwingAmount / 0.3F, 1.0F);
        this.body.y += (float) Math.cos(wave) * 0.25F * (1.0F - movement);
    }

    public void setupTrophyAnim(float ageInTicks) {
        this.body.getAllParts().forEach(ModelPart::resetPose);
        float wave = ageInTicks * 5.0F * ((float) Math.PI / 180F);
        this.body.y += (float) Math.cos(wave) * 0.25F;
    }

    @Override
    public void renderToBuffer(@NotNull PoseStack poseStack, @NotNull VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        poseStack.pushPose();
        poseStack.scale(0.5F, 0.5F, 0.5F);
        poseStack.translate(0.0F, 1.5F, 0.0F);
        if (!this.aggressive) {
            alpha *= 0.5F;
        }
        this.body.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        poseStack.popPose();
    }
}
