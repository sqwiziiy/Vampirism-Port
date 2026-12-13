package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.model.BaronModel;
import de.teamlapen.vampirism.client.model.BaronWrapperModel;
import de.teamlapen.vampirism.client.model.BaronessModel;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class VampireBaronRenderer extends MobRenderer<VampireBaronEntity, BaronWrapperModel> {

    public static final ModelLayerLocation BARON_LAYER = new ModelLayerLocation(
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "baron"), "main");
    public static final ModelLayerLocation BARONESS_LAYER = new ModelLayerLocation(
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "baroness"), "main");

    private static final ResourceLocation TEXTURE_BARON =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/baron.png");
    private static final ResourceLocation TEXTURE_BARONESS =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/baroness.png");
    private static final ResourceLocation TEXTURE_BARON_ENRAGED =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/baron_enraged.png");
    private static final ResourceLocation TEXTURE_BARONESS_ENRAGED =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/baroness_enraged.png");

    public VampireBaronRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new BaronWrapperModel(
                new BaronModel(context.bakeLayer(BARON_LAYER)),
                new BaronessModel(context.bakeLayer(BARONESS_LAYER))), 0.5F);
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull VampireBaronEntity entity) {
        if (entity.isEnraged()) {
            return entity.isLady() ? TEXTURE_BARONESS_ENRAGED : TEXTURE_BARON_ENRAGED;
        }
        return entity.isLady() ? TEXTURE_BARONESS : TEXTURE_BARON;
    }
}
