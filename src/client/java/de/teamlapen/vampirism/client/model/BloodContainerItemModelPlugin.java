package de.teamlapen.vampirism.client.model;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Registers inventory-only fluid overlay models and wraps the Blood Container item model after each bake. */
public final class BloodContainerItemModelPlugin {
    private static final ModelResourceLocation ITEM_MODEL = new ModelResourceLocation(
            new ResourceLocation("vampirism", "blood_container"), "inventory");

    private BloodContainerItemModelPlugin() {
    }

    public static void register() {
        ModelLoadingPlugin.register(context -> {
            List<ResourceLocation> overlayIds = new ArrayList<>(28);
            for (int level = 1; level <= 14; level++) {
                overlayIds.add(new ResourceLocation("vampirism", "block/blood_container/blood_" + level));
                overlayIds.add(new ResourceLocation("vampirism", "block/blood_container/impure_blood_" + level));
            }
            context.addModels(overlayIds);
            context.modifyModelAfterBake().register(ModelModifier.WRAP_PHASE, (model, bakeContext) -> {
                if (model == null || !ITEM_MODEL.equals(bakeContext.id())
                        || !(bakeContext.sourceModel() instanceof BlockModel sourceModel)) {
                    return model;
                }

                BakedModel[] overlays = new BakedModel[28];
                for (int level = 1; level <= 14; level++) {
                    ResourceLocation clean = overlayIds.get((level - 1) * 2);
                    ResourceLocation impure = overlayIds.get((level - 1) * 2 + 1);
                    overlays[level - 1] = bakeContext.baker().bake(clean, bakeContext.settings());
                    overlays[14 + level - 1] = bakeContext.baker().bake(impure, bakeContext.settings());
                }
                return BloodContainerItemBakedModel.wrap(model, sourceModel, bakeContext.baker(), overlays);
            });
        });
    }
}
