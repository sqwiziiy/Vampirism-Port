package de.teamlapen.vampirism.blockentity;

import de.teamlapen.lib.lib.util.SimpleSpawnerLogic;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.hunter.AdvancedHunterEntity;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * spawns hunters for tents
 */
public class TentBlockEntity extends BlockEntity {

    // Phase 67C Hotfix2: gated debug logger — activate with -Dvampirism.tentDebug=true
    private static final Logger TENT_DEBUG_LOG = LogManager.getLogger("Vampirism/TentDebug");
    private static final boolean TENT_DEBUG = Boolean.getBoolean("vampirism.tentDebug");

    private final @NotNull SimpleSpawnerLogic<BasicHunterEntity> spawnerLogicHunter;
    private final @NotNull SimpleSpawnerLogic<AdvancedHunterEntity> spawnerLogicAdvancedHunter;
    private boolean spawn = false;
    private boolean advanced = false;

    public TentBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.TENT, pos, state);
        this.spawnerLogicHunter = new SimpleSpawnerLogic<>(ModEntities.HUNTER).setActivateRange(64).setSpawnRange(6).setMinSpawnDelay(600).setMaxSpawnDelay(1000).setMaxNearbyEntities(2).setDailyLimit(VampirismConfig.BALANCE.hunterTentMaxSpawn.get()).setLimitTotalEntities(VReference.HUNTER_CREATURE_TYPE).setOnSpawned(hunter -> hunter.makeCampHunter(this.worldPosition));
        this.spawnerLogicAdvancedHunter = new SimpleSpawnerLogic<>(ModEntities.ADVANCED_HUNTER).setActivateRange(64).setSpawnRange(6).setMinSpawnDelay(1200).setMaxSpawnDelay(2000).setMaxNearbyEntities(1).setDailyLimit(1).setLimitTotalEntities(VReference.HUNTER_CREATURE_TYPE).setOnSpawned(hunter -> hunter.makeCampHunter(this.worldPosition));
    }

    public boolean isSpawner() {
        return spawn;
    }

    @Override
    public void load(@NotNull CompoundTag nbt) {
        super.load(nbt);
        if (nbt.contains("spawner_logic_1")) {
            spawnerLogicHunter.readFromNbt(nbt.getCompound("spawner_logic_1"));
        }
        if (nbt.contains("spawner_logic_2")) {
            spawnerLogicAdvancedHunter.readFromNbt(nbt.getCompound("spawner_logic_2"));
        }
        if (nbt.contains("advanced")) {
            advanced = nbt.getBoolean("advanced");
        }
        spawn = nbt.getBoolean("spawn");
    }

    @Override
    public void saveAdditional(@NotNull CompoundTag compound) {
        super.saveAdditional(compound);
        CompoundTag logic1 = new CompoundTag();
        CompoundTag logic2 = new CompoundTag();
        this.spawnerLogicHunter.writeToNbt(logic1);
        this.spawnerLogicAdvancedHunter.writeToNbt(logic2);
        compound.put("spawner_logic_1", logic1);
        compound.put("spawner_logic_2", logic2);
        compound.putBoolean("spawn", this.spawn);
        compound.putBoolean("advanced", this.advanced);
    }

    public void setAdvanced(boolean advanced) {
        this.advanced = advanced;
    }

    public void setSpawn(boolean spawn) {
        this.spawn = spawn;
        if (TENT_DEBUG) TENT_DEBUG_LOG.info("[TentBlockEntity] setSpawn({}) at {}", spawn, this.worldPosition);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, BlockState state, @NotNull TentBlockEntity blockEntity) {
        if (blockEntity.spawn) {
            if (level.getGameTime() % 64 == 0) {
                boolean inVillage = UtilLib.isInsideStructure(level, pos, StructureTags.VILLAGE);
                if (TENT_DEBUG) TENT_DEBUG_LOG.info("[TentBlockEntity] tick@{} spawn=true advanced={} inVillage={} difficulty={}", 
                        pos, blockEntity.advanced, inVillage, level.getDifficulty());
                if (inVillage) {
                    blockEntity.spawn = false; //Disable spawning inside villages
                    if (TENT_DEBUG) TENT_DEBUG_LOG.info("[TentBlockEntity] Spawning DISABLED — inside village at {}", pos);
                }
            }
            if (TENT_DEBUG && level.getGameTime() % 20 == 0) {
                TENT_DEBUG_LOG.info("[TentBlockEntity] spawnerLogicHunter ticking at {}", pos);
            }
            blockEntity.spawnerLogicHunter.serverTick(level, pos);
            if (blockEntity.advanced) {
                blockEntity.spawnerLogicAdvancedHunter.serverTick(level, pos);
            }
        }
    }
}
