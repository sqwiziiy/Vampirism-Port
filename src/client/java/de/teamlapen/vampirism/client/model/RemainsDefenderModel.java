package de.teamlapen.vampirism.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.entity.RemainsDefenderEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public class RemainsDefenderModel extends EntityModel<RemainsDefenderEntity> {
    private static final String PART1 = "part1";
    private static final String PART2 = "part2";

    private final ModelPart part1;
    private final ModelPart part2;

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(PART1,
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -12.0F, 0.0F,
                        12.0F, 12.0F, 0.01F),
                PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, 0.0F, -0.7854F, 0.0F));
        root.addOrReplaceChild(PART2,
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -12.0F, 0.0F,
                        12.0F, 12.0F, 0.01F),
                PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, 0.0F, 0.7854F, 0.0F));
        return LayerDefinition.create(mesh, 24, 24);
    }

    public RemainsDefenderModel(ModelPart root) {
        part1 = root.getChild(PART1);
        part2 = root.getChild(PART2);
    }

    @Override
    public void setupAnim(RemainsDefenderEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        part1.render(poseStack, buffer, packedLight, packedOverlay);
        part2.render(poseStack, buffer, packedLight, packedOverlay);
    }
}
