package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.model.GhostModel;
import de.teamlapen.vampirism.client.renderer.blockentity.MotherTrophyBlockEntityRendererLayers;
import de.teamlapen.vampirism.entity.GhostEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GhostRenderer extends MobRenderer<GhostEntity, GhostModel> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/ghost.png");

    public GhostRenderer(EntityRendererProvider.Context context) {
        super(context, new GhostModel(context.bakeLayer(MotherTrophyBlockEntityRendererLayers.GHOST)), 0.1F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull GhostEntity entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(@NotNull GhostEntity entity, boolean bodyVisible,
                                                  boolean translucent, boolean glowing) {
        return super.getRenderType(entity, bodyVisible, true, glowing);
    }
}
