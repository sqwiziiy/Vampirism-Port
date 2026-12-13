package de.teamlapen.vampirism.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class FactionVillageData extends SavedData {
    private static final Logger LOGGER = LogManager.getLogger(FactionVillageData.class);
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final String ID = "vampirism_villages";
    private static final String TAG_VILLAGES = "villages";

    private final Map<Long, VillageEntry> villages = new HashMap<>();

    public static @NotNull FactionVillageData get(@NotNull ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FactionVillageData::load, FactionVillageData::new, ID);
    }

    private static @NotNull FactionVillageData load(@NotNull CompoundTag tag) {
        FactionVillageData data = new FactionVillageData();
        ListTag list = tag.getList(TAG_VILLAGES, Tag.TAG_COMPOUND);
        for (Tag entryTag : list) {
            VillageEntry entry = VillageEntry.load((CompoundTag) entryTag);
            if (entry != null) {
                data.villages.put(entry.pos.asLong(), entry);
            }
        }
        long converted = data.villages.values().stream().filter(VillageEntry::isPopulationConverted).count();
        debug("loaded entries={} populationConverted={}", data.villages.size(), converted);
        return data;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        for (VillageEntry entry : villages.values()) {
            list.add(entry.save());
        }
        tag.put(TAG_VILLAGES, list);
        long converted = villages.values().stream().filter(VillageEntry::isPopulationConverted).count();
        debug("saved entries={} populationConverted={}", villages.size(), converted);
        return tag;
    }

    public @NotNull VillageEntry getOrCreate(@NotNull BlockPos pos) {
        return villages.computeIfAbsent(pos.asLong(), ignored -> new VillageEntry(pos));
    }

    public @NotNull Optional<VillageEntry> getVillage(@NotNull BlockPos pos) {
        return Optional.ofNullable(villages.get(pos.asLong()));
    }

    public @NotNull Optional<VillageEntry> findVillageContaining(@NotNull Vec3 position) {
        return villages.values().stream().filter(entry -> entry.area.contains(position)).findFirst();
    }

    public void remove(@NotNull BlockPos pos) {
        if (villages.remove(pos.asLong()) != null) {
            debug("removed pos={}", pos);
            setDirty();
        }
    }

    public void updateOwner(@NotNull BlockPos pos, @Nullable ResourceLocation owner) {
        VillageEntry entry = getOrCreate(pos);
        ResourceLocation previous = entry.owner;
        entry.owner = owner;
        if (!Objects.equals(previous, owner)) {
            entry.populationConverted = false;
            debug("owner updated pos={} previous={} owner={}", pos, previous, owner);
        }
        setDirty();
    }

    public void updateArea(@NotNull BlockPos pos, @NotNull AABB area) {
        VillageEntry entry = getOrCreate(pos);
        entry.area = area;
        setDirty();
    }

    public boolean isPopulationConvertedFor(@NotNull BlockPos pos, @Nullable ResourceLocation owner) {
        VillageEntry entry = getOrCreate(pos);
        if (owner == null) {
            return false;
        }
        return entry.populationConverted && owner.equals(entry.populationConvertedForOwner);
    }

    public @Nullable ResourceLocation getPopulationConvertedForOwner(@NotNull BlockPos pos) {
        return getOrCreate(pos).populationConvertedForOwner;
    }

    public void markPopulationConverted(@NotNull BlockPos pos, @Nullable ResourceLocation owner) {
        VillageEntry entry = getOrCreate(pos);
        entry.populationConverted = owner != null;
        entry.populationConvertedForOwner = owner;
        debug("population converted mark pos={} owner={} converted={}", pos, owner, entry.populationConverted);
        setDirty();
    }

    public boolean startCapture(@NotNull BlockPos pos, @Nullable ResourceLocation currentOwner,
                                @NotNull ResourceLocation attacker, int duration) {
        Vec3 center = Vec3.atCenterOf(pos);
        for (VillageEntry other : villages.values()) {
            if (other.pos.equals(pos) || !other.area.contains(center)) {
                continue;
            }
            if (attacker.equals(other.owner)) {
                debug("capture start rejected overlapping-owner pos={} overlapPos={} overlapOwner={} attacker={}",
                        pos, other.pos, other.owner, attacker);
                return false;
            }
            if (other.capturing != null) {
                debug("capture start rejected overlapping-capture pos={} overlapPos={} overlapCapturing={} attacker={}",
                        pos, other.pos, other.capturing, attacker);
                return false;
            }
        }
        VillageEntry entry = getOrCreate(pos);
        if (attacker.equals(entry.owner) || entry.capturing != null) {
            debug("capture start rejected pos={} owner={} capturing={} attacker={}",
                    pos, entry.owner, entry.capturing, attacker);
            return false;
        }
        entry.owner = currentOwner;
        entry.capturing = attacker;
        entry.captureProgress = 0;
        entry.captureDuration = Math.max(1, duration);
        debug("capture started pos={} owner={} attacker={} duration={}", pos, currentOwner, attacker, entry.captureDuration);
        setDirty();
        return true;
    }

    public boolean tickCapture(@NotNull BlockPos pos) {
        VillageEntry entry = getOrCreate(pos);
        if (entry.capturing == null) {
            return false;
        }
        entry.captureProgress++;
        if (entry.captureProgress >= entry.captureDuration) {
            entry.owner = entry.capturing;
            entry.capturing = null;
            entry.captureProgress = 0;
            entry.captureDuration = 0;
            debug("capture completed pos={} owner={}", pos, entry.owner);
            setDirty();
            return true;
        }
        setDirty();
        return false;
    }

    public void abortCapture(@NotNull BlockPos pos) {
        getVillage(pos).ifPresent(entry -> {
            entry.capturing = null;
            entry.captureProgress = 0;
            entry.captureDuration = 0;
            debug("capture aborted pos={} owner={}", pos, entry.owner);
            setDirty();
        });
    }

    public int abortCapturesForFaction(@NotNull ResourceLocation faction, @NotNull String reason) {
        int changed = 0;
        for (VillageEntry entry : villages.values()) {
            if (faction.equals(entry.capturing)) {
                entry.capturing = null;
                entry.captureProgress = 0;
                entry.captureDuration = 0;
                changed++;
                debug("capture aborted pos={} owner={} faction={} reason={}", entry.pos, entry.owner, faction, reason);
            }
        }
        if (changed > 0) {
            setDirty();
        }
        return changed;
    }

    public @NotNull List<VillageEntry> getEntriesSnapshot() {
        return List.copyOf(villages.values());
    }

    private static void debug(@NotNull String message, Object... args) {
        if (VILLAGE_DEBUG || JOIN_DEBUG) {
            LOGGER.info("[VAMPIRISM VILLAGE DEBUG] FactionVillageData " + message, args);
        }
    }

    public static class VillageEntry {
        private final BlockPos pos;
        private @Nullable ResourceLocation owner;
        private @Nullable ResourceLocation capturing;
        private int captureProgress;
        private int captureDuration;
        private AABB area;
        private boolean populationConverted;
        private @Nullable ResourceLocation populationConvertedForOwner;

        private VillageEntry(@NotNull BlockPos pos) {
            this.pos = pos.immutable();
            this.area = new AABB(pos).inflate(48.0D, 16.0D, 48.0D);
        }

        private static @Nullable VillageEntry load(@NotNull CompoundTag tag) {
            VillageEntry entry = new VillageEntry(BlockPos.of(tag.getLong("pos")));
            if (tag.contains("owner")) {
                entry.owner = safeResourceLocation(tag.getString("owner"), "owner", entry.pos);
            }
            if (tag.contains("capturing")) {
                entry.capturing = safeResourceLocation(tag.getString("capturing"), "capturing", entry.pos);
                entry.captureProgress = tag.getInt("captureProgress");
                entry.captureDuration = tag.getInt("captureDuration");
                if (entry.capturing == null || entry.captureDuration <= 0) {
                    debug("capture cleared during load pos={} capturing={} duration={} reason=invalid_saved_capture",
                            entry.pos, entry.capturing, entry.captureDuration);
                    entry.capturing = null;
                    entry.captureProgress = 0;
                    entry.captureDuration = 0;
                }
            }
            if (tag.contains("area")) {
                int[] area = tag.getIntArray("area");
                if (area.length == 6) {
                    entry.area = new AABB(area[0], area[1], area[2], area[3], area[4], area[5]);
                }
            }
            entry.populationConverted = tag.getBoolean("population_converted");
            if (tag.contains("population_converted_for_owner")) {
                entry.populationConvertedForOwner = safeResourceLocation(tag.getString("population_converted_for_owner"),
                        "population_converted_for_owner", entry.pos);
            }
            return entry;
        }

        private static @Nullable ResourceLocation safeResourceLocation(@NotNull String value,
                                                                       @NotNull String key,
                                                                       @NotNull BlockPos pos) {
            try {
                return new ResourceLocation(value);
            } catch (RuntimeException exception) {
                LOGGER.warn("[Vampirism] Invalid village {} id '{}' at {}. The saved value will be ignored.", key, value, pos);
                return null;
            }
        }

        private @NotNull CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", pos.asLong());
            if (owner != null) {
                tag.putString("owner", owner.toString());
            }
            if (capturing != null) {
                tag.putString("capturing", capturing.toString());
                tag.putInt("captureProgress", captureProgress);
                tag.putInt("captureDuration", captureDuration);
            }
            tag.putIntArray("area", new int[]{
                    (int) Math.floor(area.minX),
                    (int) Math.floor(area.minY),
                    (int) Math.floor(area.minZ),
                    (int) Math.ceil(area.maxX),
                    (int) Math.ceil(area.maxY),
                    (int) Math.ceil(area.maxZ)
            });
            tag.putBoolean("population_converted", populationConverted);
            if (populationConvertedForOwner != null) {
                tag.putString("population_converted_for_owner", populationConvertedForOwner.toString());
            }
            return tag;
        }

        public @NotNull BlockPos getPos() {
            return pos;
        }

        public @Nullable ResourceLocation getOwner() {
            return owner;
        }

        public @Nullable ResourceLocation getCapturing() {
            return capturing;
        }

        public int getCaptureProgress() {
            return captureProgress;
        }

        public int getCaptureDuration() {
            return captureDuration;
        }

        public @NotNull AABB getArea() {
            return area;
        }

        public boolean isPopulationConverted() {
            return populationConverted;
        }

        public @Nullable ResourceLocation getPopulationConvertedForOwner() {
            return populationConvertedForOwner;
        }
    }
}
