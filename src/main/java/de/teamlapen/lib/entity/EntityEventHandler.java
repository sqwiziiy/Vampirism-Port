package de.teamlapen.lib.entity;

import de.teamlapen.lib.HelperRegistry;
import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.lib.entity.IEntityComponentKey;
import de.teamlapen.lib.lib.entity.IPlayerEventListener;
import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.lib.network.ClientboundUpdateEntityPacket;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Library entity event handler. Replaces Forge @SubscribeEvent pattern with Fabric events.
 * Note: player tick events and start-tracking are registered via mixin in Phase 7.
 */
public class EntityEventHandler {
    private static final Logger LOGGER = LogManager.getLogger(EntityEventHandler.class);
    private static final boolean PLAYERDATA_DEBUG = Boolean.getBoolean("vampirism.playerDataDebug")
            || Boolean.getBoolean("vampirism.playerdataHardeningDebug");

    public static void register(IEntityComponentKey<IPlayerEventListener>[] listeners) {

        // PlayerChangedDimensionEvent → ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            for (IEntityComponentKey<IPlayerEventListener> key : listeners) {
                key.get(player).ifPresent(cap -> cap.onChangedDimension(origin.dimension(), destination.dimension()));
            }
        });

        // EntityJoinLevelEvent (for players) → ServerEntityEvents.ENTITY_LOAD
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof Player) {
                for (IEntityComponentKey<IPlayerEventListener> key : listeners) {
                    key.get(entity).ifPresent(IPlayerEventListener::onJoinWorld);
                }
            }
        });

        // LivingAttackEvent (players) → ServerLivingEntityEvents.ALLOW_DAMAGE
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof Player) {
                for (IEntityComponentKey<IPlayerEventListener> key : listeners) {
                    boolean cancel = key.get(entity).map(cap -> cap.onEntityAttacked(source, amount)).orElse(false);
                    if (cancel) return false;
                }
            }
            return true;
        });

        // LivingDeathEvent → ServerLivingEntityEvents.AFTER_DEATH
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Player) {
                for (IEntityComponentKey<IPlayerEventListener> key : listeners) {
                    key.get(entity).ifPresent(cap -> cap.onDeath(source));
                }
            }
            if (source.getEntity() instanceof Player) {
                for (IEntityComponentKey<IPlayerEventListener> key : listeners) {
                    key.get(source.getEntity()).ifPresent(cap -> cap.onEntityKilled(entity, source));
                }
            }
        });

        // Phase 64YH: COPY_FROM, JOIN, and DISCONNECT are no longer registered here.
        // VampirismPlayerLifecycleCoordinator is the single owner of those three events.
        // Registering them here produced duplicate callbacks that caused:
        //   - VampirePlayer copied 3x per respawn (triple copy via CCA auto + EEH + VLE)
        //   - VampirePlayer.onPlayerLoggedIn() called 2x per alive login
        //   - actionHandler.reactivateActiveActions() called 2x → action state corruption
        // ALLOW_DAMAGE (onEntityAttacked / half_invulnerable) and AFTER_DEATH (onDeath) are
        // intentionally kept here because VampirismLifecycleEvents does not cover them.
    }

    /**
     * Called when a player starts tracking an entity (from mixin in Phase 7).
     */
    public static void onStartTracking(@NotNull Player observer, @NotNull net.minecraft.world.entity.Entity target) {
        if ((target instanceof PathfinderMob && !HelperRegistry.getSyncableEntityCaps().isEmpty())
                || target instanceof ISyncable
                || (target instanceof Player && !HelperRegistry.getSyncablePlayerCaps().isEmpty())) {
            ClientboundUpdateEntityPacket packet = ClientboundUpdateEntityPacket.createJoinWorldPacket(target);
            if (packet != null) {
                VampLib.dispatcher.sendTo(packet, (ServerPlayer) observer);
            }
        }
    }

    /**
     * Called from player tick mixin in Phase 7 (START/END phase).
     */
    public static void onPlayerTick(Player player, IPlayerEventListener.Phase phase) {
        for (IEntityComponentKey<IPlayerEventListener> key : HelperRegistry.getEventListenerCaps()) {
            key.get(player).ifPresent(cap -> {
                if (phase == IPlayerEventListener.Phase.START) {
                    cap.onUpdatePlayer(IPlayerEventListener.Phase.START);
                } else {
                    cap.onUpdate();
                    cap.onUpdatePlayer(IPlayerEventListener.Phase.END);
                }
            });
        }
    }

    private static void playerdataDebug(@NotNull String message, Object... args) {
        if (PLAYERDATA_DEBUG) {
            LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] " + message, args);
        }
    }
}
