package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phase 24B: Override sun damage detection to make Sunscreen action work.
 *
 * This is the foolproof way to prevent sun damage in Fabric - we intercept
 * the isGettingSundamage() check and force it to return false when Sunscreen effect is active.
 */
@Mixin(VampirePlayer.class)
public abstract class VampirePlayerSunscreenMixin {
    
    private static final Logger LOGGER = LoggerFactory.getLogger("VampirismSunscreen");
    
    @Shadow
    private Player player;
    
    /**
     * Phase 24B: Intercept sun damage check and block it if Sunscreen effect is active.
     *
     * This injection happens at the HEAD (before any logic runs) and cancels
     * the method if Sunscreen is active, forcing it to return false.
     *
     * We check for the SUNSCREEN MobEffect which is applied by SunscreenVampireAction.
     */
    @Inject(method = "isGettingSundamage", at = @At("HEAD"), cancellable = true)
    private void vampirism$blockSunDamageWithSunscreen(LevelAccessor world, CallbackInfoReturnable<Boolean> cir) {
        // Check if player has SUNSCREEN effect (applied by SunscreenVampireAction)
        boolean hasSunscreen = player.hasEffect(ModEffects.SUNSCREEN.get());
        
        // Phase 24B: Add logging to verify the mixin is being called
        if (hasSunscreen) {
            LOGGER.info("Sunscreen Mixin: Blocking sun damage (SUNSCREEN effect active)");
            cir.setReturnValue(false);  // Force return false - no sun damage
        }
    }
}
