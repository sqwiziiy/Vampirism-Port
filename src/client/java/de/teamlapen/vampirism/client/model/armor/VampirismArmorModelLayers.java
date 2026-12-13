package de.teamlapen.vampirism.client.model.armor;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

public final class VampirismArmorModelLayers {
    public static final ModelLayerLocation HUNTER_HAT0 = layer("hunter_hat0");
    public static final ModelLayerLocation HUNTER_HAT1 = layer("hunter_hat1");
    public static final ModelLayerLocation CLOAK = layer("cloak");
    public static final ModelLayerLocation CLOTHING_BOOTS = layer("clothing_boots");
    public static final ModelLayerLocation CLOTHING_CROWN = layer("clothing_crown");
    public static final ModelLayerLocation CLOTHING_HAT = layer("clothing_hat");
    public static final ModelLayerLocation CLOTHING_PANTS = layer("clothing_pants");

    private VampirismArmorModelLayers() {
    }

    private static ModelLayerLocation layer(String path) {
        return new ModelLayerLocation(new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path), "main");
    }
}
