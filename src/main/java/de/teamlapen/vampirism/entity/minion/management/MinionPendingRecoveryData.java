package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class MinionPendingRecoveryData extends SavedData {
    private static final Logger LOGGER = LogManager.getLogger(MinionPendingRecoveryData.class);
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final String ID = "vampirism_minion_pending_recovery";
    private static final String KEY_RECORDS = "records";
    private static final String KEY_SCHEMA = "schema";
    private static final String KEY_OWNER_UUID = "owner_uuid";
    private static final String KEY_ENTITY_UUID = "entity_uuid";
    private static final String KEY_ENTITY_TYPE = "entity_type";
    private static final String KEY_FACTION = "faction";
    private static final String KEY_RECOVERING_NAME = "recovering_name";
    private static final String KEY_DEATH_GAME_TIME = "death_game_time";
    private static final String KEY_RESPAWN_SNAPSHOT = "respawn_snapshot";
    private static final String KEY_DIMENSION = "dimension";
    private static final String KEY_POS_X = "pos_x";
    private static final String KEY_POS_Y = "pos_y";
    private static final String KEY_POS_Z = "pos_z";
    private static final String KEY_COMMAND_STATE = "command_state";
    private static final String KEY_TASK_LOCKED = "task_locked";
    private static final String KEY_ACTIVE_TASK = "active_task";
    private static final String KEY_TASK_COOLDOWN = "task_cooldown";
    private static final int SCHEMA_VERSION = 1;

    private final Map<RecordKey, PendingRecoveryRecord> records = new LinkedHashMap<>();

    public static @NotNull MinionPendingRecoveryData get(@NotNull ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(MinionPendingRecoveryData::load, MinionPendingRecoveryData::new, ID);
    }

    private static @NotNull MinionPendingRecoveryData load(@NotNull CompoundTag tag) {
        MinionPendingRecoveryData data = new MinionPendingRecoveryData();
        ListTag list = tag.getList(KEY_RECORDS, Tag.TAG_COMPOUND);
        for (Tag recordTag : list) {
            if (!(recordTag instanceof CompoundTag compound)) {
                continue;
            }
            try {
                PendingRecoveryRecord record = PendingRecoveryRecord.load(compound);
                if (record != null) {
                    data.records.put(RecordKey.of(record.ownerUuid(), record.entityUuid()), record);
                }
            } catch (Exception ex) {
                debug("pending_recovery_load_skip reason={}", ex.toString());
            }
        }
        debug("pending_recovery_load count={}", data.records.size());
        return data;
    }

    public boolean addOrUpdate(@NotNull PendingRecoveryRecord record) {
        RecordKey key = RecordKey.of(record.ownerUuid(), record.entityUuid());
        PendingRecoveryRecord previous = records.put(key, record.copy());
        boolean changed = !record.equals(previous);
        if (changed) {
            setDirty();
        }
        debug("pending_recovery_record owner={} entity={} changed={} total={}", record.ownerUuid(), record.entityUuid(), changed, records.size());
        return changed;
    }

    public @NotNull List<PendingRecoveryRecord> getForOwner(@NotNull UUID ownerUuid) {
        List<PendingRecoveryRecord> matches = new ArrayList<>();
        records.values().stream()
                .filter(record -> ownerUuid.equals(record.ownerUuid()))
                .map(PendingRecoveryRecord::copy)
                .forEach(matches::add);
        return matches;
    }

    public void remove(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        if (records.remove(RecordKey.of(ownerUuid, entityUuid)) != null) {
            setDirty();
            debug("pending_recovery_remove owner={} entity={} remaining={}", ownerUuid, entityUuid, records.size());
        }
    }

    public int applyForOwner(@NotNull ServerPlayer player, @NotNull PlayerMinionStorage storage, long gameTime, @NotNull String reason) {
        int applied = 0;
        for (PendingRecoveryRecord record : getForOwner(player.getUUID())) {
            PlayerMinionStorage.PendingRecoveryApplyResult result = storage.applyPendingRecoveryByEntityUuid(
                    record.entityUuid(),
                    record.recoveringName(),
                    record.respawnSnapshot(),
                    record.deathGameTime(),
                    gameTime,
                    reason + "_pending_recovery");
            debug("pending_recovery_apply owner={} entity={} result={} reason={}",
                    record.ownerUuid(), record.entityUuid(), result, reason);
            if (result.removePendingRecord()) {
                remove(record.ownerUuid(), record.entityUuid());
                applied++;
            }
        }
        return applied;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        for (PendingRecoveryRecord record : records.values()) {
            list.add(record.save());
        }
        tag.put(KEY_RECORDS, list);
        debug("pending_recovery_save count={}", records.size());
        return tag;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private record RecordKey(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        private static @NotNull RecordKey of(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
            return new RecordKey(ownerUuid, entityUuid);
        }
    }

    public record PendingRecoveryRecord(
            int schemaVersion,
            @NotNull UUID ownerUuid,
            @NotNull UUID entityUuid,
            @NotNull ResourceLocation entityType,
            @Nullable ResourceLocation factionId,
            @NotNull String recoveringName,
            long deathGameTime,
            @NotNull CompoundTag respawnSnapshot,
            @NotNull ResourceLocation dimensionId,
            @NotNull BlockPos position,
            @Nullable MinionCommandState commandState,
            boolean taskLocked,
            @Nullable ResourceLocation activeTaskId,
            int taskCooldown
    ) {
        public PendingRecoveryRecord {
            recoveringName = Objects.requireNonNullElse(MinionInventoryAccess.getSafeCustomMinionName(recoveringName), "");
            respawnSnapshot = respawnSnapshot.copy();
            taskCooldown = Math.max(0, taskCooldown);
        }

        private static @Nullable PendingRecoveryRecord load(@NotNull CompoundTag tag) {
            if (!tag.hasUUID(KEY_OWNER_UUID) || !tag.hasUUID(KEY_ENTITY_UUID)) {
                return null;
            }
            ResourceLocation entityType = safeId(tag.getString(KEY_ENTITY_TYPE));
            ResourceLocation dimension = safeId(tag.getString(KEY_DIMENSION));
            if (entityType == null || dimension == null) {
                return null;
            }
            ResourceLocation faction = tag.contains(KEY_FACTION, Tag.TAG_STRING) ? safeId(tag.getString(KEY_FACTION)) : null;
            ResourceLocation activeTask = tag.contains(KEY_ACTIVE_TASK, Tag.TAG_STRING) ? safeId(tag.getString(KEY_ACTIVE_TASK)) : null;
            MinionCommandState commandState = tag.contains(KEY_COMMAND_STATE, Tag.TAG_STRING)
                    ? MinionCommandState.byName(tag.getString(KEY_COMMAND_STATE))
                    : null;
            CompoundTag snapshot = tag.contains(KEY_RESPAWN_SNAPSHOT, Tag.TAG_COMPOUND)
                    ? tag.getCompound(KEY_RESPAWN_SNAPSHOT)
                    : new CompoundTag();
            return new PendingRecoveryRecord(
                    Math.max(0, tag.getInt(KEY_SCHEMA)),
                    tag.getUUID(KEY_OWNER_UUID),
                    tag.getUUID(KEY_ENTITY_UUID),
                    entityType,
                    faction,
                    tag.getString(KEY_RECOVERING_NAME),
                    tag.getLong(KEY_DEATH_GAME_TIME),
                    snapshot,
                    dimension,
                    new BlockPos(tag.getInt(KEY_POS_X), tag.getInt(KEY_POS_Y), tag.getInt(KEY_POS_Z)),
                    commandState,
                    tag.getBoolean(KEY_TASK_LOCKED),
                    activeTask,
                    tag.getInt(KEY_TASK_COOLDOWN));
        }

        private @NotNull PendingRecoveryRecord copy() {
            return new PendingRecoveryRecord(schemaVersion, ownerUuid, entityUuid, entityType, factionId, recoveringName,
                    deathGameTime, respawnSnapshot.copy(), dimensionId, position, commandState, taskLocked, activeTaskId, taskCooldown);
        }

        private @NotNull CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt(KEY_SCHEMA, SCHEMA_VERSION);
            tag.putUUID(KEY_OWNER_UUID, ownerUuid);
            tag.putUUID(KEY_ENTITY_UUID, entityUuid);
            tag.putString(KEY_ENTITY_TYPE, entityType.toString());
            if (factionId != null) {
                tag.putString(KEY_FACTION, factionId.toString());
            }
            String safeRecoveringName = MinionInventoryAccess.getSafeCustomMinionName(recoveringName);
            if (safeRecoveringName != null) {
                tag.putString(KEY_RECOVERING_NAME, safeRecoveringName);
            }
            tag.putLong(KEY_DEATH_GAME_TIME, deathGameTime);
            tag.put(KEY_RESPAWN_SNAPSHOT, respawnSnapshot.copy());
            tag.putString(KEY_DIMENSION, dimensionId.toString());
            tag.putInt(KEY_POS_X, position.getX());
            tag.putInt(KEY_POS_Y, position.getY());
            tag.putInt(KEY_POS_Z, position.getZ());
            if (commandState != null) {
                tag.putString(KEY_COMMAND_STATE, commandState.name());
            }
            tag.putBoolean(KEY_TASK_LOCKED, taskLocked);
            if (activeTaskId != null) {
                tag.putString(KEY_ACTIVE_TASK, activeTaskId.toString());
            }
            tag.putInt(KEY_TASK_COOLDOWN, Math.max(0, taskCooldown));
            return tag;
        }

        private static @Nullable ResourceLocation safeId(@NotNull String value) {
            if (value.isBlank()) {
                return null;
            }
            try {
                return new ResourceLocation(value);
            } catch (Exception ex) {
                debug("pending_recovery_invalid_id value={} reason={}", value, ex.toString());
                return null;
            }
        }
    }
}
