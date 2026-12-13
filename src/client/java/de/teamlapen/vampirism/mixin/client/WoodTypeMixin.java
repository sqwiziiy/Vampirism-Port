package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.core.ModWoodTypes;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phase 14C: Mixin to register custom WoodTypes for sign rendering.
 * 
 * In Minecraft 1.20.1, WoodType.register() is private, so we cannot call it directly.
 * This mixin intercepts WoodType.values() to ensure our custom wood types are registered
 * before the game tries to render signs.
 * 
 * This is the Fabric-compatible approach for registering custom sign textures.
 */
@Mixin(WoodType.class)
public class WoodTypeMixin {
    private static boolean vampirism$registered = false;

    @Inject(method = "method_24026", at = @At("HEAD"), remap = false)
    private static void vampirism$registerCustomWoodTypes(CallbackInfoReturnable<java.util.stream.Stream<WoodType>> cir) {
        if (!vampirism$registered) {
            vampirism$registered = true;
            // Force registration by accessing the WoodType instances
            // This triggers the static initializer in ModWoodTypes which creates the WoodType instances
            WoodType darkSpruce = ModWoodTypes.DARK_SPRUCE;
            WoodType cursedSpruce = ModWoodTypes.CURSED_SPRUCE;
            
            // The WoodType constructor automatically registers itself in the VALUES set
            // So we don't need to call register() explicitly
        }
    }
}
