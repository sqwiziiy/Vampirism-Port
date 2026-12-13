package de.teamlapen.vampirism.mixin;

/**
 * Phase 25J: DEPRECATED - This mixin has been removed.
 * 
 * CRITICAL BUG: The custom jump velocity manipulation caused client-side rubberbanding
 * because the velocity was stripped by client prediction. The client and server were
 * constantly fighting over the player's position.
 * 
 * SOLUTION: JumpBoostAction now uses vanilla MobEffects.JUMP instead of custom velocity.
 * Vanilla handles client-server sync flawlessly, so we don't need to reinvent the wheel.
 * 
 * See: JumpBoostAction.java for the new implementation using StatusEffectInstance.
 * 
 * This file is kept as a tombstone to document why the mixin approach failed.
 * The mixin registration has been removed from vampirism_port.mixins.json.
 */
@Deprecated
public class LivingEntityJumpMixin {
    // Mixin removed - see class javadoc for explanation
}
