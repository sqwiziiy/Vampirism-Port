package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.entity.converted.ConvertedSheepEntity;
import de.teamlapen.vampirism.client.renderer.entity.layers.ConvertedVampireEntityLayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class ConvertedSheepRenderer extends MobRenderer<ConvertedSheepEntity, SheepModel<ConvertedSheepEntity>> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/entity/sheep/sheep.png");
    private static final ResourceLocation OVERLAY = new ResourceLocation("vampirism", "textures/entity/vanilla/sheep_overlay.png");

    public ConvertedSheepRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new SheepModel<>(context.bakeLayer(ModelLayers.SHEEP)), 0.7F);
        this.addLayer(new ConvertedVampireEntityLayer<>(this, OVERLAY));
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull ConvertedSheepEntity entity) {
        return TEXTURE;
    }
}
