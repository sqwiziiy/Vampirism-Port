package de.teamlapen.vampirism.client.renderer.blockentity;

import de.teamlapen.vampirism.VampirismModFabric;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public final class MotherTrophyBlockEntityRendererLayers {

    public static final ModelLayerLocation GHOST = new ModelLayerLocation(
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "ghost"), "main");

    private MotherTrophyBlockEntityRendererLayers() {
    }
}
