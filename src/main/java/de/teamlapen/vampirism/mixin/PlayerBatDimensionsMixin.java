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
 * Phase 66C: Safe bat dimensions rewrite.
 *
 * <p>Replaces the player's entity dimensions with bat-form dimensions when the player is in bat form.
 * Guards against component/playerdata access during early ServerPlayer construction and respawn,
 * which caused a ServerboundClientCommandPacket NPE in Phase 64YH.
 *
 * <p>Safety design:
 * - vampirism$isSafeForBatDimensionQuery is checked FIRST, before any Vampirism component access.
 * - If unsafe, returns without setting a value (vanilla dimensions are used).
 * - A defensive try-catch wraps the bat-state query as a last-resort fallback only.
 *   It is NOT the primary safety mechanism.
 * - Debug logs are gated behind the "vampirism.batDimensionsDebug" system property.
 *
 * <p>Eye-height/camera fix is deferred to Phase 66D. EntityBatEyeHeightMixin remains disabled.
 */
@Mixin(Player.class)
public abstract class PlayerBatDimensionsMixin {
    @Unique
    private static final Logger VAMPIRISM$LOGGER = LogManager.getLogger(PlayerBatDimensionsMixin.class);

    @Inject(
            method = "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void vampirism$batDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player player = (Player) (Object) this;

        // Primary safety gate: do not access Vampirism components/playerdata when the player
        // is not in a safe state (e.g. during ServerPlayer construction or respawn allocation).
        if (!vampirism$isSafeForBatDimensionQuery(player)) {
            return;
        }

        // Bat-state query, with a defensive try-catch as a last-resort fallback.
        // The explicit guard above is the real protection; this catch handles any remaining edge cases.
        boolean bat;
        try {
            bat = BatVampireAction.isBatDimensionsActive(player);
        } catch (RuntimeException e) {
            if (Boolean.getBoolean("vampirism.batDimensionsDebug")) {
                VAMPIRISM$LOGGER.warn("[VAMPIRISM BAT DIM] unexpected exception in bat state query, using vanilla dimensions", e);
            }
            return;
        }

        if (bat) {
            if (Boolean.getBoolean("vampirism.batDimensionsDebug")) {
                VAMPIRISM$LOGGER.info(
                        "[VAMPIRISM BAT DIM] returning BAT_SIZE for player={} pose={}",
                        player.getGameProfile().getName(), pose
                );
            }
            cir.setReturnValue(BatVampireAction.BAT_SIZE);
        }
    }

    /**
     * Returns true only when it is safe to access Vampirism CCA components for this player.
     *
     * <p>Unsafe states (minimum required by Phase 66C spec):
     * - player is null
     * - player is marked removed
     * - player is dead (deathTime > 0) — bat dimensions not needed during death animation
     * - player is a ServerPlayer whose connection is null (construction or pre-login)
     *
     * <p>Note: connection == null alone was proven insufficient in Hotfix5 when used as the sole guard.
     * Combined with the other checks and the defensive try-catch above, this set is sufficient.
     */
    @Unique
    private static boolean vampirism$isSafeForBatDimensionQuery(Player player) {
        if (player == null) return false;
        if (player.isRemoved()) return false;
        // Skip dead players — dimensions during death animation don't need bat-form overrides.
        if (player.deathTime > 0) return false;
        // For ServerPlayer: connection is null during constructor execution and before login completes.
        // This is the critical guard for the respawn-construction NPE window.
        if (player instanceof ServerPlayer sp) {
            if (sp.connection == null) return false;
        }
        return true;
    }
}
