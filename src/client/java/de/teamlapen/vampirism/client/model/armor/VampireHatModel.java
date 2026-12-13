package de.teamlapen.vampirism.client.model.armor;

import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import org.jetbrains.annotations.NotNull;

public class VampireHatModel extends VampirismArmorModel {
    private static final String BASE = "base";
    private static final String TOP = "top";
    private static VampireHatModel instance;
    public final @NotNull ModelPart base;

    public VampireHatModel(@NotNull ModelPart part) {
        super();
        base = part.getChild(BASE);
    }

    public static @NotNull LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();
        CubeDeformation def = new CubeDeformation(0.25F);
        PartDefinition base = part.addOrReplaceChild(BASE,
                CubeListBuilder.create().texOffs(16, 0).addBox(-4.5F, -8.4F, -3.5F, 7, 0.4F, 7, def),
                PartPose.ZERO);
        base.addOrReplaceChild(TOP,
                CubeListBuilder.create().addBox(-0.6F, -14.5F, -3, 4, 7, 4, def),
                PartPose.rotation(-0.22217305F, 0.0F, -0.27750734F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static VampireHatModel getAdjustedInstance(HumanoidModel<?> wearerModel) {
        if (instance == null) {
            instance = new VampireHatModel(Minecraft.getInstance().getEntityModels().bakeLayer(VampirismArmorModelLayers.CLOTHING_HAT));
        }
        instance.copyFromHumanoid(wearerModel);
        return instance;
    }

    @Override
    protected @NotNull Iterable<ModelPart> getHeadModels() {
        return ImmutableList.of(this.base);
    }
}
