package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Temporarily loads only a recorded source chunk to recall the real minion entity. */
public final class MinionRecallService {
    private static final int MAX_PENDING_PER_SERVER = 8;
    private static final int MAX_WAIT_TICKS = 100;
    private static final TicketType<UUID> RECALL_TICKET = TicketType.<UUID>create(
            "vampirism_minion_recall", Comparator.comparing(UUID::toString));
    private static final Map<MinecraftServer, Map<UUID, PendingRecall>> PENDING = new IdentityHashMap<>();

    private MinionRecallService() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(MinionRecallService::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(MinionRecallService::clearServer);
    }

    /** True while this owner's recall is being revalidated against its current eligibility. */
    public static boolean hasPendingForOwner(@NotNull MinecraftServer server, @NotNull UUID ownerUuid) {
        Map<UUID, PendingRecall> requests = PENDING.get(server);
        return requests != null && requests.values().stream().anyMatch(pending -> ownerUuid.equals(pending.ownerUuid()));
    }

    /**
     * Request a bounded recall. A request never creates an entity: it loads the recorded chunk and
     * relocates the same UUID after validating the authoritative ACTIVE owner record.
     */
    public static @NotNull RequestResult request(@NotNull ServerPlayer player,
                                                 @NotNull PlayerMinionStorage.MinionEntry entry,
                                                 boolean allowTaskLocked,
                                                 @NotNull String reason) {
        if (!player.getUUID().equals(entry.owner())) {
            return rejectRequest(player, entry, "owner_mismatch");
        }
        if (!hasCurrentRecallEligibility(player, entry)) {
            return rejectRequest(player, entry, "owner_faction_or_lord_ineligible");
        }
        if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
            return rejectRequest(player, entry, "lifecycle_not_active");
        }
        if (entry.entityUuid() == null) {
            return rejectRequest(player, entry, "missing_entity_uuid");
        }
        if (!allowTaskLocked && entry.taskLocked()) {
            return rejectRequest(player, entry, "task_locked");
        }

        MinecraftServer server = player.getServer();
        if (server == null) {
            return rejectRequest(player, entry, "server_unavailable");
        }
        Map<UUID, PendingRecall> serverRequests = PENDING.computeIfAbsent(server, ignored -> new HashMap<>());
        PendingRecall alreadyPending = serverRequests.get(entry.minionId());
        if (alreadyPending != null) {
            debug("minion_recall_request_reject owner={} entry={} entity={} reason=already_pending",
                    player.getUUID(), entry.minionId(), entry.entityUuid());
            return RequestResult.ALREADY_PENDING;
        }
        if (serverRequests.size() >= MAX_PENDING_PER_SERVER) {
            return rejectRequest(player, entry, "pending_capacity_reached");
        }

        MinionRecallLocationData locationData = MinionRecallLocationData.get(player.serverLevel());
        MinionRecallLocation location = locationData.find(player.getUUID(), entry.entityUuid())
                .orElseGet(entry::lastKnownLocation);
        if (location == null) {
            return rejectRequest(player, entry, "missing_last_known_location");
        }
        if (locationData.find(player.getUUID(), entry.entityUuid()).isEmpty()) {
            locationData.recordIfAbsent(player.getUUID(), entry.entityUuid(), location);
            debug("minion_recall_location_migrate owner={} entry={} entity={} dimension={} chunk={},{} source=legacy_player_component",
                    player.getUUID(), entry.minionId(), entry.entityUuid(), location.dimension(), location.chunkX(), location.chunkZ());
        }
        ResourceKey<net.minecraft.world.level.Level> dimension = ResourceKey.create(Registries.DIMENSION, location.dimension());
        ServerLevel sourceLevel = server.getLevel(dimension);
        ChunkPos chunkPos = new ChunkPos(location.chunkX(), location.chunkZ());
        if (sourceLevel == null) {
            return rejectRequest(player, entry, "source_dimension_unavailable");
        }
        if (!sourceLevel.getWorldBorder().isWithinBounds(chunkPos)) {
            return rejectRequest(player, entry, "source_chunk_outside_world_border");
        }

        PendingRecall pending = new PendingRecall(player.getUUID(), entry.minionId(), entry.entityUuid(),
                sourceLevel, chunkPos, allowTaskLocked, reason);
        sourceLevel.getChunkSource().addRegionTicket(RECALL_TICKET, chunkPos, 0, entry.minionId());
        serverRequests.put(entry.minionId(), pending);
        player.displayClientMessage(Component.translatable("text.vampirism.minion.command.recall_queued"), true);
        debug("minion_recall_ticket_add owner={} entry={} entity={} dimension={} chunk={},{} reason={}",
                player.getUUID(), entry.minionId(), entry.entityUuid(), location.dimension(), chunkPos.x, chunkPos.z, reason);
        return RequestResult.QUEUED;
    }

    private static void tick(MinecraftServer server) {
        Map<UUID, PendingRecall> requests = PENDING.get(server);
        if (requests == null || requests.isEmpty()) {
            return;
        }
        for (PendingRecall pending : new ArrayList<>(requests.values())) {
            ServerPlayer player = findLoadedPlayer(server, pending.ownerUuid());
            if (player == null || player.isRemoved()) {
                finish(server, pending, false, "owner_offline");
                continue;
            }

            PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
            PlayerMinionStorage.MinionEntry current = storage == null
                    ? null
                    : storage.getMinionById(pending.minionId()).orElse(null);
            if (current == null || !hasCurrentRecallEligibility(player, current)
                    || current.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE
                    || !pending.ownerUuid().equals(current.owner())
                    || !pending.expectedEntityUuid().equals(current.entityUuid())
                    || (!pending.allowTaskLocked() && current.taskLocked())) {
                finish(server, pending, false, "owner_record_changed");
                continue;
            }

            Entity entity = findLoadedEntity(server, pending.expectedEntityUuid());
            if (entity != null) {
                finish(server, pending, recallLoadedEntity(player, storage, current, entity,
                        pending.allowTaskLocked(), pending.reason()), "entity_loaded");
                continue;
            }

            if (++pending.waitedTicks >= MAX_WAIT_TICKS) {
                finish(server, pending, false, "timeout");
            }
        }
    }

    public static boolean recallLoadedEntity(@NotNull ServerPlayer player,
                                             @NotNull PlayerMinionStorage storage,
                                             @NotNull PlayerMinionStorage.MinionEntry entry,
                                             @NotNull Entity entity,
                                             boolean allowTaskLocked,
                                             @NotNull String reason) {
        if (!(entity instanceof MinionInventoryAccess)) {
            debug("minion_recall_reject owner={} entry={} entity={} reason=not_a_minion",
                    player.getUUID(), entry.minionId(), entry.entityUuid());
            return false;
        }
        MinionInventoryAccess minion = (MinionInventoryAccess) entity;
        PlayerMinionStorage.MinionEntry currentEntry = storage.getMinionById(entry.minionId()).orElse(null);
        if (currentEntry == null || currentEntry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE
                || !hasCurrentRecallEligibility(player, currentEntry)
                || !player.getUUID().equals(currentEntry.owner())
                || entry.entityUuid() == null || !entry.entityUuid().equals(currentEntry.entityUuid())
                || (!allowTaskLocked && currentEntry.taskLocked())
                || !entity.getUUID().equals(entry.entityUuid())
                || !entry.entityType().equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))
                || !entry.faction().equals(minion.getMinionFaction().getID())
                || !minion.getOwnerUUID().filter(player.getUUID()::equals).isPresent()
                || !minion.isOwnedBy(player)
                || !minion.canEditMinion(player)
                || !minion.asLivingEntity().isAlive()
                || (!allowTaskLocked && minion.isTaskLocked())) {
            debug("minion_recall_reject owner={} entry={} entity={} reason=loaded_entity_validation_failed",
                    player.getUUID(), entry.minionId(), entry.entityUuid());
            return false;
        }
        if (!storage.canCompleteRecall(entry.minionId(), entry.entityUuid(), entity.getUUID())) {
            debug("minion_recall_reject owner={} entry={} entity={} reason=storage_claim_precondition_failed",
                    player.getUUID(), entry.minionId(), entity.getUUID());
            return false;
        }
        storage.reconcileMinionName(minion, "before_loaded_recall");

        ServerLevel originLevel = (ServerLevel) entity.level();
        Vec3 originPosition = entity.position();
        float originYaw = entity.getYRot();
        float originPitch = entity.getXRot();
        boolean moved;
        if (entity.level() == player.level()) {
            entity.teleportTo(player.getX(), player.getY(), player.getZ());
            moved = true;
        } else {
            moved = entity.teleportTo(player.serverLevel(), player.getX(), player.getY(), player.getZ(),
                    java.util.Set.of(), player.getYRot(), player.getXRot());
        }
        if (!moved) {
            debug("minion_recall_reject owner={} entry={} entity={} reason=relocation_failed",
                    player.getUUID(), entry.minionId(), entry.entityUuid());
            return false;
        }

        Entity relocated = findLoadedEntity(player.getServer(), entry.entityUuid());
        if (!(relocated instanceof MinionInventoryAccess relocatedMinion)
                || relocated.level() != player.serverLevel()
                || !relocatedMinion.isOwnedBy(player)
                || !entry.entityType().equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(relocated.getType()))
                || !entry.faction().equals(relocatedMinion.getMinionFaction().getID())
                || countLoadedEntities(player.getServer(), entry.entityUuid()) != 1) {
            boolean restored = rollbackRelocation(player, entity, relocated, originLevel, originPosition, originYaw, originPitch);
            debug("minion_recall_reject owner={} entry={} entity={} reason=destination_validation_failed rollback={}",
                    player.getUUID(), entry.minionId(), entry.entityUuid(), restored);
            if (!restored) {
                reconcileObservedLocation(player, storage, entry, findLoadedEntity(player.getServer(), entry.entityUuid()));
            }
            return false;
        }

        MinionRecallLocation destination = MinionRecallLocation.at(player.serverLevel(), relocated);
        boolean committed = storage.completeRecall(entry.minionId(), entry.entityUuid(), relocated.getUUID(), destination, reason);
        if (committed) {
            MinionRecallLocationData.get(player.serverLevel()).record(player.getUUID(), relocated.getUUID(), destination);
            // Match Forge's recall reset only after the owner slot accepted the returned entity.
            relocatedMinion.setCommandState(MinionCommandState.FOLLOW_LORD, "unloaded_recall_anchor_reset");
            relocatedMinion.setCommandState(MinionCommandState.STAY, "unloaded_recall");
            debug("minion_recall_complete owner={} entry={} entity={} dimension={} pos={},{},{}",
                    player.getUUID(), entry.minionId(), relocated.getUUID(), player.serverLevel().dimension().location(),
                    relocated.getX(), relocated.getY(), relocated.getZ());
        } else {
            boolean restored = rollbackRelocation(player, entity, relocated, originLevel, originPosition, originYaw, originPitch);
            debug("minion_recall_reject owner={} entry={} entity={} reason=storage_commit_failed rollback={}",
                    player.getUUID(), entry.minionId(), relocated.getUUID(), restored);
            if (!restored) {
                reconcileObservedLocation(player, storage, entry, findLoadedEntity(player.getServer(), entry.entityUuid()));
            }
        }
        return committed;
    }

    private static boolean rollbackRelocation(ServerPlayer player, Entity original, Entity relocated,
                                              ServerLevel originLevel, Vec3 originPosition,
                                              float originYaw, float originPitch) {
        Entity current = relocated != null ? relocated : findLoadedEntity(player.getServer(), original.getUUID());
        if (current == null && !original.isRemoved()) {
            current = original;
        }
        if (current == null || current.isRemoved()) {
            return false;
        }
        if (current.level() == originLevel) {
            current.teleportTo(originPosition.x, originPosition.y, originPosition.z);
        } else if (!(current instanceof MinionInventoryAccess)
                || !current.teleportTo(originLevel, originPosition.x, originPosition.y, originPosition.z,
                java.util.Set.of(), originYaw, originPitch)) {
            return false;
        }
        Entity restored = findLoadedEntity(player.getServer(), original.getUUID());
        return restored != null && restored.level() == originLevel
                && restored.distanceToSqr(originPosition) < 0.25D
                && countLoadedEntities(player.getServer(), original.getUUID()) == 1;
    }

    private static void reconcileObservedLocation(ServerPlayer player, PlayerMinionStorage storage,
                                                  PlayerMinionStorage.MinionEntry entry, Entity observed) {
        if (!(observed instanceof MinionInventoryAccess minion)
                || !observed.getUUID().equals(entry.entityUuid())
                || !minion.getOwnerUUID().filter(player.getUUID()::equals).isPresent()
                || !entry.entityType().equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(observed.getType()))
                || !entry.faction().equals(minion.getMinionFaction().getID())) {
            debug("minion_recall_reconcile_failed owner={} entry={} entity={} reason=authoritative_entity_missing",
                    player.getUUID(), entry.minionId(), entry.entityUuid());
            return;
        }
        MinionRecallLocation location = MinionRecallLocation.at((ServerLevel) observed.level(), observed);
        boolean updated = storage.updateLastKnownLocation(observed.getUUID(), location, "recall_rollback_unavailable");
        MinionRecallLocationData.get(player.serverLevel()).record(player.getUUID(), observed.getUUID(), location);
        debug("minion_recall_reconcile_location owner={} entry={} entity={} dimension={} chunk={},{} updated={}",
                player.getUUID(), entry.minionId(), observed.getUUID(), location.dimension(), location.chunkX(), location.chunkZ(), updated);
    }

    private static Entity findLoadedEntity(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static int countLoadedEntities(MinecraftServer server, UUID uuid) {
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(uuid) != null) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasCurrentRecallEligibility(ServerPlayer player,
                                                       PlayerMinionStorage.MinionEntry entry) {
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        return handler != null
                && handler.getLordLevel() > 0
                && handler.getCurrentFaction() != null
                && entry.faction().equals(handler.getCurrentFaction().getID());
    }

    private static ServerPlayer findLoadedPlayer(MinecraftServer server, UUID uuid) {
        ServerPlayer listed = server.getPlayerList().getPlayer(uuid);
        if (listed != null) {
            return listed;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity instanceof ServerPlayer player) {
                return player;
            }
        }
        return null;
    }

    private static void finish(MinecraftServer server, PendingRecall pending, boolean success, String result) {
        Map<UUID, PendingRecall> requests = PENDING.get(server);
        if (requests == null || requests.remove(pending.minionId()) != pending) {
            return;
        }
        pending.sourceLevel().getChunkSource().removeRegionTicket(RECALL_TICKET, pending.chunkPos(), 0, pending.minionId());
        if (requests.isEmpty()) {
            PENDING.remove(server);
        }
        ServerPlayer owner = server.getPlayerList().getPlayer(pending.ownerUuid());
        if (owner != null) {
            owner.displayClientMessage(Component.translatable(success
                    ? "text.vampirism.minion.command.recall_complete"
                    : "text.vampirism.minion.command.recall_unavailable"), true);
        }
        debug("minion_recall_ticket_remove owner={} entry={} entity={} result={} success={}",
                pending.ownerUuid(), pending.minionId(), pending.expectedEntityUuid(), result, success);
    }

    private static void clearServer(MinecraftServer server) {
        Map<UUID, PendingRecall> requests = PENDING.remove(server);
        if (requests == null) {
            return;
        }
        for (PendingRecall pending : requests.values()) {
            pending.sourceLevel().getChunkSource().removeRegionTicket(RECALL_TICKET, pending.chunkPos(), 0, pending.minionId());
        }
        debug("minion_recall_shutdown_cleanup requests={}", requests.size());
    }

    public enum RequestResult {
        QUEUED,
        ALREADY_PENDING,
        UNAVAILABLE
    }

    private static final class PendingRecall {
        private final UUID ownerUuid;
        private final UUID minionId;
        private final UUID expectedEntityUuid;
        private final ServerLevel sourceLevel;
        private final ChunkPos chunkPos;
        private final boolean allowTaskLocked;
        private final String reason;
        private int waitedTicks;

        private PendingRecall(UUID ownerUuid, UUID minionId, UUID expectedEntityUuid,
                              ServerLevel sourceLevel, ChunkPos chunkPos,
                              boolean allowTaskLocked, String reason) {
            this.ownerUuid = ownerUuid;
            this.minionId = minionId;
            this.expectedEntityUuid = expectedEntityUuid;
            this.sourceLevel = sourceLevel;
            this.chunkPos = chunkPos;
            this.allowTaskLocked = allowTaskLocked;
            this.reason = reason;
        }

        UUID ownerUuid() { return ownerUuid; }
        UUID minionId() { return minionId; }
        UUID expectedEntityUuid() { return expectedEntityUuid; }
        ServerLevel sourceLevel() { return sourceLevel; }
        ChunkPos chunkPos() { return chunkPos; }
        boolean allowTaskLocked() { return allowTaskLocked; }
        String reason() { return reason; }
    }

    private static void debug(String message, Object... args) {
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            org.apache.logging.log4j.LogManager.getLogger(MinionRecallService.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private static RequestResult rejectRequest(@NotNull ServerPlayer player,
                                               @NotNull PlayerMinionStorage.MinionEntry entry,
                                               @NotNull String reason) {
        debug("minion_recall_request_reject owner={} entry={} entity={} reason={}",
                player.getUUID(), entry.minionId(), entry.entityUuid(), reason);
        return RequestResult.UNAVAILABLE;
    }
}
