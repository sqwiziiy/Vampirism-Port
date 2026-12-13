package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Phase 23B: Reduces fall damage for vampire players with Jump Boost active.
 * 
 * Forge equivalent: ModPlayerEventHandler.onLivingFall() using LivingFallEvent
 * 
 * This mixin intercepts the calculateFallDamage() method to reduce the fall distance
 * by the jump boost value, effectively negating fall damage from boosted jumps.
 */
@Mixin(Player.class)
public abstract class PlayerFallDamageMixin {
    
    /**
     * Modify the fall distance parameter before damage calculation.
     * 
     * Forge code (line 338):
     * event.setDistance(event.getDistance() - jumpBoost);
     * 
     * We intercept the fallDistance parameter in calculateFallDamage() and reduce it
     * by the jump boost value to prevent fall damage from enhanced jumps.
     */
    @ModifyVariable(
        method = "causeFallDamage",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0
    )
    private float vampirism$reduceJumpBoostFallDistance(float fallDistance) {
        Player player = (Player) (Object) this;
        
        // Get vampire player component
        IVampirePlayer vampireInterface = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (!(vampireInterface instanceof VampirePlayer vampire)) {
            return fallDistance;
        }
        
        // Get jump boost value from special attributes
        int jumpBoost = vampire.getSpecialAttributes().getJumpBoost();
        if (jumpBoost <= 0) {
            return fallDistance;
        }
        
        // Reduce fall distance by jump boost amount
        // This matches Forge's formula exactly
        return Math.max(0.0F, fallDistance - jumpBoost);
    }
}
