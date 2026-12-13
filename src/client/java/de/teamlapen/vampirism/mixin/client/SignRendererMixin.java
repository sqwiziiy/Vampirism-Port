package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModWoodTypes;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
/**
 * Mixin to add custom sign models to SignRenderer dynamically.
 * Since WoodTypes are registered after SignRenderer is created, we need to add models on-demand.
 */
@Environment(EnvType.CLIENT)
@Mixin(SignRenderer.class)
public class SignRendererMixin {
    @Unique
    private static boolean vampirism$modelsAdded = false;
    
    private EntityModelSet vampirism$entityModelSet;
    @Shadow
    @Final
    @Mutable
    private Map<WoodType, SignRenderer.SignModel> signModels;
    /**
     * Capture EntityModelSet from constructor and replace ImmutableMap with HashMap.
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vampirism$captureEntityModelSet(BlockEntityRendererProvider.Context context, CallbackInfo ci) {
        this.vampirism$entityModelSet = context.getModelSet();
        // Replace ImmutableMap with HashMap so we can add custom models
        this.signModels = new HashMap<>(this.signModels);
    }
    
    /**
     * Inject before render to ensure custom sign models are loaded.
     * This is called every frame, but we only add models once.
     *
     * Target: method_23083 = render(SignBlockEntity, float, PoseStack, MultiBufferSource, int, int)
     * in net.minecraft.class_837 (SignRenderer).
     *
     * Confirmed via javap on minecraft-merged-intermediary-1.20.1.jar:
     *   public void method_23083(class_2625, float, class_4587, class_4597, int, int)
     *
     * remap=false because the name is already the stable 1.20.1 intermediary identifier.
     * Using the Mojmap descriptor here fails in production (class_837 has no Mojmap names).
     */
    @Inject(method = "method_23083", at = @At("HEAD"), remap = false)
    private void vampirism$ensureCustomSignModels(SignBlockEntity signBlockEntity, float partialTick,
                                                   PoseStack poseStack, MultiBufferSource bufferSource,
                                                   int packedLight, int packedOverlay, CallbackInfo ci) {
        if (!vampirism$modelsAdded && vampirism$entityModelSet != null) {
            vampirism$modelsAdded = true;
            
            // Add dark_spruce sign model
            // Use the same ModelLayerLocation format as registered in VampirismModFabricClient
            if (!signModels.containsKey(ModWoodTypes.DARK_SPRUCE)) {
                ModelLayerLocation darkSpruceLayer = new ModelLayerLocation(
                    new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "sign/dark_spruce"),
                    "main"
                );
                signModels.put(ModWoodTypes.DARK_SPRUCE, new SignRenderer.SignModel(
                    vampirism$entityModelSet.bakeLayer(darkSpruceLayer)
                ));
            }
            // Add cursed_spruce sign model
            if (!signModels.containsKey(ModWoodTypes.CURSED_SPRUCE)) {
                ModelLayerLocation cursedSpruceLayer = new ModelLayerLocation(
                    new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "sign/cursed_spruce"),
                    "main"
                );
                signModels.put(ModWoodTypes.CURSED_SPRUCE, new SignRenderer.SignModel(
                    vampirism$entityModelSet.bakeLayer(cursedSpruceLayer)
                ));
            }
        }
    }
}
