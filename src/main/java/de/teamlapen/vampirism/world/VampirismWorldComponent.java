package de.teamlapen.vampirism.world;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.world.IVampirismWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Fabric CCA component attached to each Level (world).
 *
 * Replaces Forge capability WORLD / REFERENCE.WORLD_CAP_KEY.
 *
 * This is RUNTIME-ONLY data — the Forge implementation had an empty saveNBTData/loadNBTData.
 * readFromNbt/writeToNbt are no-ops because all data is recalculated from world state.
 *
 * Phase 24O: Added heartbeat logging to track world component initialization during 5% load phase.
 *
 * TODO Phase 5 full: implement garlic chunk map, vampire fog tracking
 */
public class VampirismWorldComponent implements IVampirismWorld {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean SUN_VILLAGE_DEBUG = Boolean.getBoolean("vampirism.sunVillageDebug");

    private final Level level;

    // Runtime garlic map: ChunkPos hashCode → EnumStrength
    // Garlic strength is updated by garlic blocks ticking and removed when blocks are broken.
    // Not persisted — rebuilt from block state on world load.
    private final Map<Long, EnumStrength> garlicChunks = new HashMap<>();
    private final Map<Long, BoundingBox> artificialFogAreas = new HashMap<>();
    private final Map<Long, BoundingBox> temporaryFogAreas = new HashMap<>();

    private int nextGarlicId = 1;
    private final Map<Integer, ChunkPos[]> garlicRegistrations = new HashMap<>();
    private final Map<Integer, EnumStrength> garlicStrengths = new HashMap<>();

    private ModDamageSources damageSources;

    public VampirismWorldComponent(Level level) {
        this.level = level;
        LOGGER.info("VampirismWorld: Component initialized for level: {}", level.dimension().location());
    }

    public ModDamageSources damageSources() {
        if (damageSources == null) {
            damageSources = new ModDamageSources(level.registryAccess());
        }
        return damageSources;
    }

    // ─── IGarlicChunkHandler ─────────────────────────────────────────────────────

    @Override
    public @NotNull EnumStrength getStrengthAtChunk(ChunkPos pos) {
        return garlicChunks.getOrDefault(pos.toLong(), EnumStrength.NONE);
    }

    public void printDebug(@NotNull CommandSourceStack sender) {
        garlicRegistrations.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            String detail = "Emitter{pos=" + java.util.Arrays.toString(entry.getValue())
                    + ", strength=" + garlicStrengths.getOrDefault(entry.getKey(), EnumStrength.NONE) + '}';
            sender.sendSuccess(() -> Component.literal("E: " + detail), true);
        });
        garlicChunks.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                sender.sendSuccess(() -> Component.literal("S: "
                        + new ChunkPos(entry.getKey()) + "=" + entry.getValue()), true));
    }

    @Override
    public int registerGarlicBlock(EnumStrength strength, ChunkPos... pos) {
        int id = nextGarlicId++;
        garlicRegistrations.put(id, pos);
        garlicStrengths.put(id, strength);
        for (ChunkPos cp : pos) {
            EnumStrength current = garlicChunks.getOrDefault(cp.toLong(), EnumStrength.NONE);
            if (strength.isStrongerThan(current)) {
                garlicChunks.put(cp.toLong(), strength);
            }
        }
        return id;
    }

    @Override
    public void removeGarlicBlock(int id) {
        ChunkPos[] positions = garlicRegistrations.remove(id);
        garlicStrengths.remove(id);
        if (positions == null) return;
        // Rebuild affected chunks from remaining registrations
        for (ChunkPos cp : positions) {
            EnumStrength best = EnumStrength.NONE;
            for (Map.Entry<Integer, ChunkPos[]> entry : garlicRegistrations.entrySet()) {
                EnumStrength s = garlicStrengths.get(entry.getKey());
                for (ChunkPos rp : entry.getValue()) {
                    if (rp.toLong() == cp.toLong() && s != null && s.isStrongerThan(best)) {
                        best = s;
                    }
                }
            }
            if (best == EnumStrength.NONE) {
                garlicChunks.remove(cp.toLong());
            } else {
                garlicChunks.put(cp.toLong(), best);
            }
        }
    }

    // ─── IVampirismWorld ─────────────────────────────────────────────────────────

    @Override
    public void clearCaches() {
        garlicChunks.clear();
        artificialFogAreas.clear();
        temporaryFogAreas.clear();
        garlicRegistrations.clear();
        garlicStrengths.clear();
    }

    @Override
    public boolean isInsideArtificialVampireFogArea(BlockPos blockPos) {
        for (BoundingBox box : artificialFogAreas.values()) {
            if (box.isInside(blockPos)) {
                sunVillageDebug("fog query pos={} matched=true type=permanent min=({}, {}, {}) max=({}, {}, {})",
                        blockPos, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
                return true;
            }
        }
        for (BoundingBox box : temporaryFogAreas.values()) {
            if (box.isInside(blockPos)) {
                sunVillageDebug("fog query pos={} matched=true type=temporary min=({}, {}, {}) max=({}, {}, {})",
                        blockPos, box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
                return true;
            }
        }
        sunVillageDebug("fog query pos={} matched=false permanentCount={} temporaryCount={}",
                blockPos, artificialFogAreas.size(), temporaryFogAreas.size());
        return false;
    }

    @Override
    public void updateArtificialFogBoundingBox(@NotNull BlockPos sourcePos, @Nullable AABB area) {
        long key = sourcePos.asLong();
        if (area == null) {
            artificialFogAreas.remove(key);
            sunVillageDebug("fog update key={} action=clear type=permanent", sourcePos);
        } else {
            BoundingBox box = UtilLib.AABBtoMB(area);
            artificialFogAreas.put(key, box);
            sunVillageDebug("fog update key={} action=register type=permanent min=({}, {}, {}) max=({}, {}, {}) size=({}, {}, {})",
                    sourcePos,
                    box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ(),
                    box.getXSpan(), box.getYSpan(), box.getZSpan());
        }
    }

    @Override
    public void updateTemporaryArtificialFog(@NotNull BlockPos sourcePos, @Nullable AABB area) {
        long key = sourcePos.asLong();
        if (area == null) {
            temporaryFogAreas.remove(key);
            sunVillageDebug("fog update key={} action=clear type=temporary", sourcePos);
        } else {
            BoundingBox box = UtilLib.AABBtoMB(area);
            temporaryFogAreas.put(key, box);
            sunVillageDebug("fog update key={} action=register type=temporary min=({}, {}, {}) max=({}, {}, {}) size=({}, {}, {})",
                    sourcePos,
                    box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ(),
                    box.getXSpan(), box.getYSpan(), box.getZSpan());
        }
    }

    private static void sunVillageDebug(@NotNull String message, Object... args) {
        if (SUN_VILLAGE_DEBUG) {
            LOGGER.info("[VAMPIRISM SUN VILLAGE DEBUG] " + message, args);
        }
    }

    // ─── CCA Component / NBT ─────────────────────────────────────────────────────
    // World data is runtime-only — the original Forge implementation had empty NBT methods.

    @Override
    public void readFromNbt(@NotNull CompoundTag tag) {
        // Intentionally empty — runtime data only, no persistence
        LOGGER.debug("VampirismWorld.readFromNbt called for level: {}", level.dimension().location());
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag) {
        // Intentionally empty — runtime data only, no persistence
        LOGGER.debug("VampirismWorld.writeToNbt called for level: {}", level.dimension().location());
    }
}
