package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.entity.converted.ConvertedCowEntity;
import de.teamlapen.vampirism.client.renderer.entity.layers.ConvertedVampireEntityLayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class ConvertedCowRenderer extends MobRenderer<ConvertedCowEntity, CowModel<ConvertedCowEntity>> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/entity/cow/cow.png");
    private static final ResourceLocation OVERLAY = new ResourceLocation("vampirism", "textures/entity/vanilla/cow_overlay.png");

    public ConvertedCowRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new CowModel<>(context.bakeLayer(ModelLayers.COW)), 0.7F);
        this.addLayer(new ConvertedVampireEntityLayer<>(this, OVERLAY));
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull ConvertedCowEntity entity) {
        return TEXTURE;
    }
}
