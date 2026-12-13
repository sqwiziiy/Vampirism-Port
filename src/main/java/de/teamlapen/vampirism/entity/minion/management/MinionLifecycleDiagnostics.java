package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Bounded, opt-in diagnostics for authoritative minion removal transitions. */
public final class MinionLifecycleDiagnostics {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final String PROPERTY = "vampirism.minionDebug";
    private static final int MAX_REMOVAL_LOGS_PER_PROCESS = 256;
    private static final AtomicInteger LOGGED_REMOVALS = new AtomicInteger();

    private MinionLifecycleDiagnostics() {
    }

    public static void logRemoval(@NotNull Entity entity,
                                  @NotNull MinionInventoryAccess minion,
                                  @NotNull Entity.RemovalReason reason,
                                  @NotNull String phase) {
        if (!Boolean.getBoolean(PROPERTY) || entity.level().isClientSide) {
            return;
        }
        int logIndex = LOGGED_REMOVALS.getAndIncrement();
        if (logIndex >= MAX_REMOVAL_LOGS_PER_PROCESS) {
            if (logIndex == MAX_REMOVAL_LOGS_PER_PROCESS) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] minion_removal_logs_suppressed limit={} reason=process_log_cap",
                        MAX_REMOVAL_LOGS_PER_PROCESS);
            }
            return;
        }

        UUID ownerUuid = minion.getOwnerUUID().orElse(null);
        String ownerResolution = ownerUuid == null ? "missing_uuid" : "offline";
        String slotState = "unavailable";
        if (ownerUuid != null && entity.level() instanceof ServerLevel serverLevel) {
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner != null) {
                ownerResolution = "online";
                slotState = PlayerMinionStorage.getOpt(owner)
                        .flatMap(storage -> storage.getMinionByEntityUuid(entity.getUUID()))
                        .map(entry -> entry.minionId() + ":" + entry.lifecycle())
                        .orElse("no_matching_slot");
            } else {
                slotState = "owner_offline";
            }
        }

        LOGGER.info("[VAMPIRISM MINION DEBUG] minion_removal phase={} reason={} entity={} type={} owner={} owner_resolution={} slot={} dimension={} chunk={},{} alive={} health={} command={} task_locked={}",
                phase,
                reason,
                entity.getUUID(),
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                ownerUuid,
                ownerResolution,
                slotState,
                entity.level().dimension().location(),
                entity.chunkPosition().x,
                entity.chunkPosition().z,
                minion.asLivingEntity().isAlive(),
                minion.asLivingEntity().getHealth(),
                minion.getCommandState(),
                minion.isTaskLocked());
    }
}
