package de.teamlapen.vampirism.world;

import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public final class VillageCaptureLifecycle {
    private static final Logger LOGGER = LogManager.getLogger(VillageCaptureLifecycle.class);
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");

    private VillageCaptureLifecycle() {
    }

    public static void onFactionChange(@NotNull ServerPlayer player,
                                       @Nullable IPlayableFaction<?> oldFaction,
                                       @Nullable IPlayableFaction<?> newFaction) {
        ResourceLocation oldId = oldFaction == null ? null : oldFaction.getID();
        ResourceLocation newId = newFaction == null ? null : newFaction.getID();
        if (Objects.equals(oldId, newId)) {
            return;
        }
        cleanupBossbars(player, "faction_change");
        if (oldId != null) {
            abortCapturesForFaction(player.server, oldId, "faction_change");
        }
        debug("faction change cleanup player={} old={} new={}",
                player.getGameProfile().getName(), oldId, newId);
    }

    public static void onLogout(@NotNull ServerPlayer player) {
        cleanupBossbars(player, "logout");
    }

    public static void onDeath(@NotNull ServerPlayer player) {
        cleanupBossbars(player, "death");
    }

    public static void onRespawnCopy(@NotNull ServerPlayer oldPlayer, @NotNull ServerPlayer newPlayer) {
        cleanupBossbars(oldPlayer, "respawn_old_player");
        cleanupBossbars(newPlayer, "respawn_new_player");
    }

    public static void onJoinRepair(@NotNull ServerPlayer player) {
        cleanupBossbars(player, "join_repair");
        debug("join repair player={} uuid={} pos={} level={}",
                player.getGameProfile().getName(), player.getUUID(), player.blockPosition(), player.serverLevel().dimension().location());
    }

    public static int abortCapturesForFaction(@NotNull MinecraftServer server,
                                              @NotNull ResourceLocation faction,
                                              @NotNull String reason) {
        int changed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            FactionVillageData data = FactionVillageData.get(level);
            changed += data.abortCapturesForFaction(faction, reason);
            for (FactionVillageData.VillageEntry entry : data.getEntriesSnapshot()) {
                BlockPos pos = entry.getPos();
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof TotemBlockEntity totem && totem.abortCaptureIfAttacker(faction, reason)) {
                    changed++;
                }
            }
        }
        if (changed > 0) {
            debug("aborted captures faction={} reason={} count={}", faction, reason, changed);
        }
        return changed;
    }

    private static void cleanupBossbars(@NotNull ServerPlayer player, @NotNull String reason) {
        int removed = 0;
        for (ServerLevel level : player.server.getAllLevels()) {
            FactionVillageData data = FactionVillageData.get(level);
            for (FactionVillageData.VillageEntry entry : data.getEntriesSnapshot()) {
                BlockPos pos = entry.getPos();
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof TotemBlockEntity totem && totem.removeBossbarPlayer(player, reason)) {
                    removed++;
                }
            }
        }
        if (removed > 0) {
            debug("bossbar cleanup player={} reason={} removed={}", player.getGameProfile().getName(), reason, removed);
        }
    }

    private static void debug(@NotNull String message, Object... args) {
        if (JOIN_DEBUG || VILLAGE_DEBUG) {
            LOGGER.info("[VAMPIRISM JOIN DEBUG] village lifecycle " + message, args);
        }
    }
}
