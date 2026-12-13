package de.teamlapen.vampirism.client.core;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

/**
 * Phase 20C: Model layer locations for Task Master entities
 */
@Environment(EnvType.CLIENT)
public class ModEntitiesRender {
    public static final ModelLayerLocation TASK_MASTER = new ModelLayerLocation(new ResourceLocation("vampirism:task_master"), "main");
}
