package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.core.ModEntities;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.ChestedHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;

import java.util.Map;

/** Vanilla chested-horse rendering with texture lookup for the dedicated Vampirism entity types. */
public final class ConvertedChestedHorseRenderer<T extends AbstractChestedHorse> extends ChestedHorseRenderer<T> {
    private static final Map<EntityType<?>, ResourceLocation> TEXTURES = Map.of(
            ModEntities.CONVERTED_DONKEY, new ResourceLocation("minecraft", "textures/entity/horse/donkey.png"),
            ModEntities.CONVERTED_MULE, new ResourceLocation("minecraft", "textures/entity/horse/mule.png")
    );

    public ConvertedChestedHorseRenderer(EntityRendererProvider.Context context, float shadowRadius, ModelLayerLocation layer) {
        super(context, shadowRadius, layer);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TEXTURES.get(entity.getType());
    }
}
