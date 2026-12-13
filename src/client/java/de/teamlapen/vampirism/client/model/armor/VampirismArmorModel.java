package de.teamlapen.vampirism.client.model.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;

public class VampirismArmorModel extends Model {
    public VampirismArmorModel() {
        super(RenderType::entityCutoutNoCull);
    }

    public void copyFromHumanoid(@NotNull HumanoidModel<?> wearerModel) {
        getBodyModels().forEach(part -> part.copyFrom(wearerModel.body));
        getHeadModels().forEach(part -> part.copyFrom(wearerModel.head));
        getRightLegModels().forEach(part -> part.copyFrom(wearerModel.rightLeg));
        getLeftLegModels().forEach(part -> part.copyFrom(wearerModel.leftLeg));
        getRightArmModels().forEach(part -> part.copyFrom(wearerModel.rightArm));
        getLeftArmModels().forEach(part -> part.copyFrom(wearerModel.leftArm));
    }

    @Override
    public void renderToBuffer(@NotNull PoseStack poseStack, @NotNull VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        this.getBodyModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
        this.getHeadModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
        this.getLeftLegModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
        this.getRightLegModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
        this.getLeftArmModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
        this.getRightArmModels().forEach(part -> part.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha));
    }

    protected @NotNull Iterable<ModelPart> getBodyModels() {
        return Collections.emptyList();
    }

    protected @NotNull Iterable<ModelPart> getHeadModels() {
        return Collections.emptyList();
    }

    protected @NotNull Iterable<ModelPart> getLeftLegModels() {
        return Collections.emptyList();
    }

    protected @NotNull Iterable<ModelPart> getRightLegModels() {
        return Collections.emptyList();
    }

    protected @NotNull Iterable<ModelPart> getLeftArmModels() {
        return Collections.emptyList();
    }

    protected @NotNull Iterable<ModelPart> getRightArmModels() {
        return Collections.emptyList();
    }
}
