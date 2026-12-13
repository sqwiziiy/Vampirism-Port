package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Phase 66D: Safe bat eye-height / first-person camera rewrite.
 *
 * <p>Lowers the player's eye-height to bat-form height when in bat form.
 * Guards against component/playerdata access during early ServerPlayer construction and respawn,
 * using the identical safety design as Phase 66C PlayerBatDimensionsMixin.
 *
 * <p>Safety design:
 * - vampirism$isSafeForBatEyeHeightQuery is checked FIRST, before any Vampirism component access.
 * - If unsafe, returns without setting a value (vanilla eye-height is used).
 * - A defensive try-catch wraps the bat-state query as a last-resort fallback only.
 *   It is NOT the primary safety mechanism.
 * - Debug logs are gated behind the "vampirism.batEyeHeightDebug" system property.
 *
 * <p>Bat dimensions/hitbox are managed by PlayerBatDimensionsMixin (Phase 66C, preserved).
 */
@Mixin(Player.class)
public abstract class EntityBatEyeHeightMixin {
    @Unique
    private static final Logger VAMPIRISM$LOGGER = LogManager.getLogger(EntityBatEyeHeightMixin.class);

    @Inject(
            method = "getStandingEyeHeight(Lnet/minecraft/world/entity/Pose;Lnet/minecraft/world/entity/EntityDimensions;)F",
            at = @At("HEAD"),
            cancellable = true
    )
    private void vampirism$batEyeHeight(Pose pose, EntityDimensions dimensions, CallbackInfoReturnable<Float> cir) {
        Player player = (Player) (Object) this;

        // Primary safety gate: do not access Vampirism components/playerdata when the player
        // is not in a safe state (e.g. during ServerPlayer construction or respawn allocation).
        if (!vampirism$isSafeForBatEyeHeightQuery(player)) {
            return;
        }

        // Bat-state query, with a defensive try-catch as a last-resort fallback.
        // The explicit guard above is the real protection; this catch handles any remaining edge cases.
        boolean bat;
        try {
            bat = BatVampireAction.isBatDimensionsActive(player);
        } catch (RuntimeException e) {
            if (Boolean.getBoolean("vampirism.batEyeHeightDebug")) {
                VAMPIRISM$LOGGER.warn("[VAMPIRISM BAT EYE] unexpected exception in bat state query, using vanilla eye-height", e);
            }
            return;
        }

        if (bat) {
            if (Boolean.getBoolean("vampirism.batEyeHeightDebug")) {
                VAMPIRISM$LOGGER.info(
                        "[VAMPIRISM BAT EYE] returning BAT_EYE_HEIGHT={} for player={} pose={}",
                        BatVampireAction.BAT_EYE_HEIGHT, player.getGameProfile().getName(), pose
                );
            }
            cir.setReturnValue(BatVampireAction.BAT_EYE_HEIGHT);
        }
    }

    /**
     * Returns true only when it is safe to access Vampirism CCA components for this player.
     *
     * <p>Unsafe states (identical to Phase 66C PlayerBatDimensionsMixin):
     * - player is null
     * - player is marked removed
     * - player is dead (deathTime > 0)
     * - player is a ServerPlayer whose connection is null (construction or pre-login)
     */
    @Unique
    private static boolean vampirism$isSafeForBatEyeHeightQuery(Player player) {
        if (player == null) return false;
        if (player.isRemoved()) return false;
        if (player.deathTime > 0) return false;
        if (player instanceof ServerPlayer sp) {
            if (sp.connection == null) return false;
        }
        return true;
    }
}
