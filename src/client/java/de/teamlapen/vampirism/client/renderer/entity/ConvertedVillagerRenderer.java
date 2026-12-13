package de.teamlapen.vampirism.client.renderer.entity;

import de.teamlapen.vampirism.client.renderer.entity.layers.ConvertedVampireEntityLayer;
import de.teamlapen.vampirism.entity.converted.ConvertedVillagerEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class ConvertedVillagerRenderer extends VillagerRenderer {

    public ConvertedVillagerRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context);
        this.addLayer(new ConvertedVampireEntityLayer<>(this, new ResourceLocation(
                "vampirism",
                "textures/entity/vanilla/villager_overlay.png"
        )));
    }
}
