package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModWoodTypes;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * Mixin to register custom sign materials for dark_spruce and cursed_spruce wood types.
 * This is required for SignEditScreen to render the sign background without crashing.
 */
@Mixin(Sheets.class)
public class SheetsMixin {
    
    @Shadow
    @Final
    public static ResourceLocation SIGN_SHEET;
    
    @Shadow
    @Final
    private static Map<WoodType, Material> SIGN_MATERIALS;
    
    @Shadow
    @Final
    private static Map<WoodType, Material> HANGING_SIGN_MATERIALS;
    
    private static boolean vampirism$initialized = false;
    
    /**
     * Inject into getSignMaterial to ensure our custom materials are registered.
     * This is called when SignEditScreen tries to render the sign background.
     */
    @Inject(method = "method_33082", at = @At("HEAD"), remap = false)
    private static void vampirism$ensureSignMaterialsRegistered(WoodType woodType, CallbackInfoReturnable<Material> cir) {
        if (!vampirism$initialized) {
            vampirism$initialized = true;
            vampirism$registerCustomSignMaterials();
        }
    }
    
    /**
     * Inject into getHangingSignMaterial to ensure our custom materials are registered.
     */
    @Inject(method = "method_45781", at = @At("HEAD"), remap = false)
    private static void vampirism$ensureHangingSignMaterialsRegistered(WoodType woodType, CallbackInfoReturnable<Material> cir) {
        if (!vampirism$initialized) {
            vampirism$initialized = true;
            vampirism$registerCustomSignMaterials();
        }
    }
    
    /**
     * Register custom sign materials for our wood types.
     * This adds Material entries to the SIGN_MATERIALS and HANGING_SIGN_MATERIALS maps.
     */
    private static void vampirism$registerCustomSignMaterials() {
        // Register dark_spruce sign materials
        SIGN_MATERIALS.put(
            ModWoodTypes.DARK_SPRUCE,
            new Material(
                SIGN_SHEET,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "entity/signs/dark_spruce")
            )
        );
        
        HANGING_SIGN_MATERIALS.put(
            ModWoodTypes.DARK_SPRUCE,
            new Material(
                SIGN_SHEET,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "entity/signs/hanging/dark_spruce")
            )
        );
        
        // Register cursed_spruce sign materials
        SIGN_MATERIALS.put(
            ModWoodTypes.CURSED_SPRUCE,
            new Material(
                SIGN_SHEET,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "entity/signs/cursed_spruce")
            )
        );
        
        HANGING_SIGN_MATERIALS.put(
            ModWoodTypes.CURSED_SPRUCE,
            new Material(
                SIGN_SHEET,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "entity/signs/hanging/cursed_spruce")
            )
        );
        
        VampirismModFabric.LOGGER.info("Registered custom sign materials for {} wood types", 2);
    }
}
