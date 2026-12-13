package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.management.MinionPendingRecoveryData;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.inventory.WeaponTableRecipeBookSync;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.world.VillageCaptureLifecycle;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Phase 64YH — Playerdata Lifecycle Ownership Rewrite.
 *
 * Single owner for all server-side player lifecycle events:
 *   COPY_FROM   — one callback; field copy via CCA ALWAYS_COPY only; guarded deferred sync
 *   JOIN        — one callback; dead-screen guard; each component hook called exactly once
 *   DISCONNECT  — one callback; each component hook called exactly once
 *
 * WHY this coordinator exists:
 *   Previously EntityEventHandler and VampirismLifecycleEvents both registered COPY_FROM,
 *   JOIN and DISCONNECT for VampirePlayer, causing:
 *     - VampirePlayer copied 3× per respawn (CCA auto + EEH.onPlayerClone + VLE explicit)
 *     - VampirePlayer.onPlayerLoggedIn() called 2× per alive login (EEH + VLE)
 *     - actionHandler.reactivateActiveActions() called 2× → action state corruption
 *     - Deferred sync in VLE had no connection-null guard → NPE when player disconnects before next tick
 *
 * Registration order in VampirismModFabric.onInitialize():
 *   1. VampLib.onCommonInit()                      — EntityEventHandler.register (ALLOW_DAMAGE, AFTER_DEATH, etc.)
 *   2. VampirismPlayerLifecycleCoordinator.register() — COPY_FROM, JOIN, DISCONNECT (this class)
 *   3. VampirismLifecycleEvents.register()         — AFTER_DEATH, dim-change, disguise, tick, etc.
 *
 * EntityEventHandler NO LONGER registers COPY_FROM, JOIN, or DISCONNECT.
 * VampirismLifecycleEvents NO LONGER registers JOIN or the COPY_FROM player-data block.
 */
public class VampirismPlayerLifecycleCoordinator {

    private static final Logger LOGGER = LogManager.getLogger(VampirismPlayerLifecycleCoordinator.class);
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final boolean RESPAWN_DEBUG = Boolean.getBoolean("vampirism.respawnDebug");
    private static final boolean PLAYERDATA_DEBUG = Boolean.getBoolean("vampirism.playerDataDebug")
            || Boolean.getBoolean("vampirism.playerdataHardeningDebug");
    private static final Set<UUID> pendingDeadScreenLoginRepair = ConcurrentHashMap.newKeySet();

    /**
     * Register all three lifecycle events exactly once.
     * Call from VampirismModFabric.onInitialize(), after VampLib.onCommonInit().
     */
    public static void register() {
        ServerPlayerEvents.COPY_FROM.register(VampirismPlayerLifecycleCoordinator::onCopyFrom);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onDisconnect(handler.player));
    }

    // ─── COPY_FROM ────────────────────────────────────────────────────────────────

    /**
     * Single COPY_FROM owner.
     *
     * CCA ALWAYS_COPY already ran writeToNbt/readFromNbt for ALL four player components
     * before any ServerPlayerEvents.COPY_FROM callback fires.
     *
     * Phase 64YH Hotfix1 — why synchronous FPH + HP copy is required:
     *   CCA ALWAYS_COPY only copies raw NBT fields. It does NOT call notifyFaction, which
     *   triggers onLevelChanged on VampirePlayer / HunterPlayer. Without onLevelChanged,
     *   level-based attribute modifiers (MAX_HEALTH, MOVEMENT_SPEED, etc.) are not applied
     *   to the new player entity before vanilla Minecraft's post-respawn code runs. On the
     *   second respawn in the same session this causes a NullPointerException inside
     *   ServerboundClientCommandPacket handling (JVM fast-throw, no stack trace).
     *
     * What we do:
     *  1. VillageCaptureLifecycle.onRespawnCopy — synchronous, no state mutation
     *  2. Synchronous FPH copy — fph.copyFrom(oldPlayer) copies fields AND calls
     *     notifyFaction(null, 0) → onLevelChanged on VP/HP → attribute modifiers applied.
     *     At COPY_FROM time newPlayer is not yet placed in the world (no trackers), so
     *     the CCA sync calls inside onLevelChanged are no-ops (no packets sent yet).
     *  3. Synchronous HP copy — hp.copyFrom(oldHp) does a full NBT round-trip to ensure
     *     actionHandler + skillHandler are initialized from the old player's exact state.
     *  4. Deferred server.execute() with connection guard:
     *       - FactionPlayerHandler.restoreAfterRespawnCopy() → notifyFaction again
     *         (idempotent — same faction/level) → syncToClients (connection now set)
     *       - VP/HP/Minion CCA sync so client HUD updates
     *
     * VampirePlayer.copyFrom is intentionally NOT called — VP data is correct from
     * CCA ALWAYS_COPY, and onLevelChanged handles VP attribute/skill initialization
     * transitively via fph.copyFrom → notifyFaction → VP.onLevelChanged.
     *
     * Guard: `!newPlayer.isRemoved() && newPlayer.connection != null` prevents NPE when
     * player disconnects between the COPY_FROM event and the next server tick.
     */
    private static void onCopyFrom(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        respawnDebug("lifecycle_coordinator copy_from old={} new={} alive={}",
                oldPlayer.getUUID(), newPlayer.getUUID(), alive);

        // Village capture state must be copied synchronously before player placement.
        VillageCaptureLifecycle.onRespawnCopy(oldPlayer, newPlayer);

        // Synchronous FPH copy: copies fields + calls notifyFaction(null, 0) which triggers
        // VP.onLevelChanged + HP.onLevelChanged → attribute modifiers applied to newPlayer
        // before vanilla Minecraft's post-respawn code runs in the same server tick.
        // newPlayer is not yet tracked at this point, so CCA sync calls are safe no-ops.
        VampirismComponentKeys.FACTION_HANDLER.maybeGet(newPlayer).ifPresent(h -> {
            if (h instanceof FactionPlayerHandler fph) {
                fph.copyFrom(oldPlayer); // copies fields + notifyFaction(null, 0)
                respawnDebug("lifecycle_coordinator copy_from_fph_sync player={} result=ok", newPlayer.getUUID());
            }
        });

        // Synchronous HP copy: full NBT round-trip ensures actionHandler + skillHandler
        // are initialized from old player's exact state (action timers, spent skill points).
        VampirismComponentKeys.HUNTER_PLAYER.maybeGet(newPlayer).ifPresent(h -> {
            if (h instanceof HunterPlayer hp) {
                VampirismComponentKeys.HUNTER_PLAYER.maybeGet(oldPlayer).ifPresent(old -> {
                    if (old instanceof HunterPlayer oldHp) {
                        hp.copyFrom(oldHp);
                        respawnDebug("lifecycle_coordinator copy_from_hp_sync player={} result=ok", newPlayer.getUUID());
                    }
                });
            }
        });

        boolean armorRegenerationPending = VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(oldPlayer)
                .filter(VampirePlayer.class::isInstance)
                .map(v -> ((VampirePlayer) v).consumeArmorRegenerationPendingAfterDeath())
                .orElse(false);
        if (!alive && armorRegenerationPending) {
            VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(newPlayer).ifPresent(v -> {
                if (v instanceof VampirePlayer vampirePlayer) {
                    // FPH copy above has restored the new player's faction and level synchronously.
                    vampirePlayer.applyArmorRegenerationAfterDeath();
                }
            });
        }

        boolean repairDeadScreenLogin = consumeDeadScreenLoginRepairPending(newPlayer);

        // Deferred: send sync packets once connection is established + repeat notifyFaction
        // (idempotent — same faction/level) to guarantee client HUD is up to date.
        newPlayer.server.execute(() -> {
            if (newPlayer.isRemoved() || newPlayer.connection == null) {
                respawnDebug("lifecycle_coordinator copy_from_deferred_skip player={} reason=removed_or_disconnected",
                        newPlayer.getUUID());
                return;
            }
            // FPH: repeat notifyFaction (idempotent) + sync to client now that connection is set
            VampirismComponentKeys.FACTION_HANDLER.maybeGet(newPlayer).ifPresent(h -> {
                if (h instanceof FactionPlayerHandler fph) {
                    fph.restoreAfterRespawnCopy();
                    respawnDebug("lifecycle_coordinator copy_from_fph_restore player={} result=ok", newPlayer.getUUID());
                }
            });
            // VP/HP: sync client HUD (state already correct from CCA ALWAYS_COPY + onLevelChanged)
            VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(newPlayer)
                    .ifPresent(v -> VampirismComponentKeys.VAMPIRE_PLAYER.sync(newPlayer));
            VampirismComponentKeys.HUNTER_PLAYER.maybeGet(newPlayer)
                    .ifPresent(h -> VampirismComponentKeys.HUNTER_PLAYER.sync(newPlayer));
            // Minion: sync restored minions to client
            VampirismComponentKeys.MINION_STORAGE.maybeGet(newPlayer).ifPresent(storage -> {
                storage.syncMinions();
                VampirismComponentKeys.MINION_STORAGE.sync(newPlayer);
            });
            respawnDebug("lifecycle_coordinator copy_from_deferred_complete player={}", newPlayer.getUUID());
            if (repairDeadScreenLogin) {
                schedulePostDeadScreenRespawnLoginRepair(newPlayer);
            }
        });
    }

    // ─── JOIN ─────────────────────────────────────────────────────────────────────

    /**
     * Single JOIN owner.
     *
     * Dead-screen rejoin guard: if the player is still in the dead state (health <= 0 or
     * deathTime > 0), return immediately. The player will click Respawn, which fires
     * COPY_FROM; component login hooks should not run until the player is alive.
     *
     * Each component hook is called exactly once per login.
     */
    private static void onJoin(ServerPlayer player) {
        joinDebug("lifecycle_coordinator join player={} alive={} health={} deathTime={}",
                player.getGameProfile().getName(), player.isAlive(), player.getHealth(), player.deathTime);

        if (isDeadPlayer(player)) {
            markDeadScreenLoginRepairPending(player);
            joinDebug("lifecycle_coordinator join_dead_guard player={} action=skip", player.getGameProfile().getName());
            return;
        }

        pendingDeadScreenLoginRepair.remove(player.getUUID());
        runAliveLoginRepair(player, "login");

        joinDebug("lifecycle_coordinator join_complete player={}", player.getGameProfile().getName());
    }

    private static void runAliveLoginRepair(ServerPlayer player, String minionReason) {
        VampirismComponentKeys.FACTION_HANDLER.maybeGet(player).ifPresent(h -> {
            if (h instanceof FactionPlayerHandler fph) {
                fph.onPlayerLoggedIn();
            }
        });

        VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player).ifPresent(v -> {
            if (v instanceof VampirePlayer vp) {
                vp.onPlayerLoggedIn();
            }
        });

        VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).ifPresent(h -> {
            if (h instanceof HunterPlayer hp) {
                hp.onPlayerLoggedIn();
            }
        });

        WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);

        VampirismComponentKeys.MINION_STORAGE.maybeGet(player).ifPresent(storage -> {
            long gameTime = player.serverLevel().getGameTime();
            int appliedPendingRecoveries = MinionPendingRecoveryData.get(player.serverLevel())
                    .applyForOwner(player, storage, gameTime, minionReason);
            joinDebug("lifecycle_coordinator minion_pending_recovery player={} applied={} reason={}",
                    player.getGameProfile().getName(), appliedPendingRecoveries, minionReason);
            storage.catchUpBackground(player, gameTime, minionReason);
            int reconciledNames = storage.reconcileLoadedMinionNames(minionReason + "_loaded_minions");
            joinDebug("lifecycle_coordinator minion_names_reconciled player={} count={} reason={}",
                    player.getGameProfile().getName(), reconciledNames, minionReason);
            storage.syncMinions();
        });

        VillageCaptureLifecycle.onJoinRepair(player);
        refreshVampireSwordCaches(player);
    }

    // ─── DISCONNECT ───────────────────────────────────────────────────────────────

    /**
     * Single DISCONNECT owner.
     *
     * Each cleanup hook is called exactly once per logout.
     */
    private static void onDisconnect(ServerPlayer player) {
        joinDebug("lifecycle_coordinator disconnect player={}", player.getGameProfile().getName());

        // Village capture: clean up capture participation state
        VillageCaptureLifecycle.onLogout(player);

        // VampirePlayer: stop feeding sound, clear feeding state
        VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player).ifPresent(v -> {
            if (v instanceof VampirePlayer vp) {
                vp.onPlayerLoggedOut();
            }
        });

        // HunterPlayer: cleanup action state
        VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).ifPresent(h -> {
            if (h instanceof HunterPlayer hp) {
                hp.onPlayerLoggedOut();
            }
        });
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────────

    /**
     * Returns true if the player is in the dead state.
     * Dead-screen rejoin: player reconnects while in the death screen without clicking Respawn.
     * In this state health <= 0 or deathTime > 0. Component lifecycle hooks must be skipped
     * until COPY_FROM fires (when they click Respawn).
     */
    private static boolean isDeadPlayer(ServerPlayer player) {
        return !player.isAlive() || player.getHealth() <= 0.0F || player.deathTime > 0;
    }

    private static void markDeadScreenLoginRepairPending(ServerPlayer player) {
        pendingDeadScreenLoginRepair.add(player.getUUID());
        joinDebug("lifecycle_coordinator dead_screen_login_repair_mark player={}", player.getGameProfile().getName());
    }

    private static boolean consumeDeadScreenLoginRepairPending(ServerPlayer player) {
        boolean removed = pendingDeadScreenLoginRepair.remove(player.getUUID());
        if (removed) {
            respawnDebug("lifecycle_coordinator dead_screen_login_repair_consume player={}", player.getUUID());
        }
        return removed;
    }

    private static void schedulePostDeadScreenRespawnLoginRepair(ServerPlayer player) {
        player.server.execute(() -> runPostDeadScreenRespawnLoginRepair(player));
    }

    private static void runPostDeadScreenRespawnLoginRepair(ServerPlayer player) {
        boolean guardPass = player.server != null && !player.isRemoved() && player.connection != null && player.isAlive() && player.getHealth() > 0.0F;
        if (!guardPass) {
            respawnDebug("lifecycle_coordinator dead_screen_login_repair_skip player={} reason=invalid_post_respawn_state",
                    player.getUUID());
            return;
        }
        VampirismComponentKeys.FACTION_HANDLER.maybeGet(player).ifPresent(h -> {
            if (h instanceof FactionPlayerHandler fph) {
                fph.onPlayerLoggedIn();
            }
        });
        WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);
        respawnDebug("lifecycle_coordinator dead_screen_login_repair_complete player={}", player.getUUID());
    }

    /**
     * Refresh cached NBT state for all VampirismVampireSwordItems in the player's inventory.
     * Must be called after login to ensure item attribute caches reflect the current player state.
     */
    private static void refreshVampireSwordCaches(ServerPlayer player) {
        boolean changed = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof VampirismVampireSwordItem sword) {
                changed |= sword.refreshCachedState(stack, player);
            }
        }
        if (changed) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }

    // ─── Debug helpers ────────────────────────────────────────────────────────────

    private static void joinDebug(String message, Object... args) {
        if (JOIN_DEBUG) {
            LOGGER.info("[VAMPIRISM JOIN DEBUG] lifecycle_coordinator " + message, args);
        }
    }

    private static void respawnDebug(String message, Object... args) {
        if (RESPAWN_DEBUG) {
            LOGGER.info("[VAMPIRISM RESPAWN DEBUG] lifecycle_coordinator " + message, args);
        }
    }

}
