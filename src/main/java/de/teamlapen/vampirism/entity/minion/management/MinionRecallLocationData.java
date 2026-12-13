package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Persistent owner/entity location index, independent of whether the owner is online. */
public final class MinionRecallLocationData extends SavedData {
    private static final String ID = "vampirism_minion_recall_locations";
    private static final String KEY_LOCATIONS = "locations";
    private static final String KEY_RETIRED = "retired_minions";
    private static final String KEY_OWNER = "owner_uuid";
    private static final String KEY_ENTITY = "entity_uuid";

    private final Map<RecordKey, MinionRecallLocation> locations = new LinkedHashMap<>();
    /** Owner/entity identities whose logical slots were removed while their chunks were unloaded. */
    private final Set<RecordKey> retired = new LinkedHashSet<>();

    public static @NotNull MinionRecallLocationData get(@NotNull ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(MinionRecallLocationData::load, MinionRecallLocationData::new, ID);
    }

    static @NotNull MinionRecallLocationData load(@NotNull CompoundTag tag) {
        MinionRecallLocationData data = new MinionRecallLocationData();
        ListTag list = tag.getList(KEY_LOCATIONS, Tag.TAG_COMPOUND);
        for (Tag value : list) {
            if (!(value instanceof CompoundTag record) || !record.hasUUID(KEY_OWNER) || !record.hasUUID(KEY_ENTITY)) {
                continue;
            }
            MinionRecallLocation.read(record).ifPresent(location -> data.locations.put(
                    new RecordKey(record.getUUID(KEY_OWNER), record.getUUID(KEY_ENTITY)), location));
        }
        ListTag retiredList = tag.getList(KEY_RETIRED, Tag.TAG_COMPOUND);
        for (Tag value : retiredList) {
            if (value instanceof CompoundTag record && record.hasUUID(KEY_OWNER) && record.hasUUID(KEY_ENTITY)) {
                data.retired.add(new RecordKey(record.getUUID(KEY_OWNER), record.getUUID(KEY_ENTITY)));
            }
        }
        return data;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        locations.forEach((key, location) -> {
            CompoundTag record = new CompoundTag();
            record.putUUID(KEY_OWNER, key.ownerUuid());
            record.putUUID(KEY_ENTITY, key.entityUuid());
            location.write(record);
            list.add(record);
        });
        tag.put(KEY_LOCATIONS, list);
        ListTag retiredList = new ListTag();
        retired.forEach(key -> {
            CompoundTag record = new CompoundTag();
            record.putUUID(KEY_OWNER, key.ownerUuid());
            record.putUUID(KEY_ENTITY, key.entityUuid());
            retiredList.add(record);
        });
        tag.put(KEY_RETIRED, retiredList);
        return tag;
    }

    public @NotNull Optional<MinionRecallLocation> find(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        return Optional.ofNullable(locations.get(new RecordKey(ownerUuid, entityUuid)));
    }

    public boolean record(@NotNull UUID ownerUuid,
                          @NotNull UUID entityUuid,
                          @NotNull MinionRecallLocation location) {
        RecordKey key = new RecordKey(ownerUuid, entityUuid);
        if (retired.contains(key)) {
            return false;
        }
        MinionRecallLocation previous = locations.put(key, location);
        if (!location.equals(previous)) {
            setDirty();
            return true;
        }
        return false;
    }

    /** Seed the world index from the old player-component hint without overwriting a newer record. */
    public boolean recordIfAbsent(@NotNull UUID ownerUuid,
                                  @NotNull UUID entityUuid,
                                  @NotNull MinionRecallLocation location) {
        RecordKey key = new RecordKey(ownerUuid, entityUuid);
        if (retired.contains(key) || locations.containsKey(key)) {
            return false;
        }
        locations.put(key, location);
        setDirty();
        return true;
    }

    public void remove(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        if (locations.remove(new RecordKey(ownerUuid, entityUuid)) != null) {
            setDirty();
        }
    }

    /**
     * Remember that a removed logical slot must discard its old entity if an unloaded chunk is
     * visited later. The marker is deliberately separate from recall locations and is persisted.
     */
    public void retire(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        RecordKey key = new RecordKey(ownerUuid, entityUuid);
        boolean changed = retired.add(key);
        changed |= locations.remove(key) != null;
        if (changed) {
            setDirty();
        }
    }

    public boolean isRetired(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        return retired.contains(new RecordKey(ownerUuid, entityUuid));
    }

    public void clearRetired(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        if (retired.remove(new RecordKey(ownerUuid, entityUuid))) {
            setDirty();
        }
    }

    private record RecordKey(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
    }
}
