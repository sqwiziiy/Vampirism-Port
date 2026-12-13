package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.core.ModBiomes;
import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * Cursed Grass Block for Vampirism Fabric Port.
 *
 * <p>Phase 31C1: Basic implementation with spreading and decay logic.
 *
 * <p>Features:
 * <ul>
 *   <li>Spreading: Spreads to nearby dirt/cursed_earth when light level is sufficient
 *   <li>Decay: Turns into cursed_earth when light is too bright (unless in vampire_forest)
 *   <li>Vampire Forest immunity: Never decays in vampire_forest biome
 * </ul>
 *
 * <p>Deferred to Phase 31C5:
 * <ul>
 *   <li>Holy Water interaction (requires HolyWaterBottleItem port)
 *   <li>Bonemeal with Vampire Orchid (requires VampireOrchid port)
 *   <li>Plant sustainability (Forge IPlantable API)
 * </ul>
 */
public class CursedGrassBlock extends SpreadingSnowyDirtBlock {

    public CursedGrassBlock(Properties properties) {
        super(properties);
    }

    /**
     * Random tick for spreading and decay logic.
     * 
     * <p>Spreading: If light level ≥ 9, attempts to spread to nearby dirt/cursed_earth blocks.
     * <p>Decay: If light is too bright AND not in vampire_forest, turns into cursed_earth.
     * 
     * <p>Forge equivalent: {@code CursedGrass.randomTick()} in Vampirism/src/main/java/de/teamlapen/vampirism/blocks/CursedGrass.java
     */
    @Override
    public void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        // Check if this block should decay into cursed_earth
        if (!canBeGrass(state, level, pos)) {
            // Decay: turn into cursed_earth
            level.setBlockAndUpdate(pos, ModBlocks.CURSED_EARTH.defaultBlockState());
        } else {
            // Only spread if light level is sufficient
            if (level.getMaxLocalRawBrightness(pos.above()) >= 9) {
                BlockState grassState = this.defaultBlockState();
                
                // Try to spread to 4 random nearby blocks
                for (int i = 0; i < 4; ++i) {
                    // Random offset: x/z in [-1, 1], y in [-3, 1]
                    BlockPos targetPos = pos.offset(
                        random.nextInt(3) - 1,  // x: -1, 0, 1
                        random.nextInt(5) - 3,  // y: -3, -2, -1, 0, 1
                        random.nextInt(3) - 1   // z: -1, 0, 1
                    );
                    
                    BlockState targetState = level.getBlockState(targetPos);
                    
                    // Spread to cursed_earth or dirt
                    if ((targetState.is(ModBlocks.CURSED_EARTH) || targetState.is(Blocks.DIRT))
                        && canPropagate(grassState, level, targetPos)) {
                        // Set to cursed_grass, with SNOWY property if snow is above
                        level.setBlockAndUpdate(targetPos,
                            grassState.setValue(SNOWY, level.getBlockState(targetPos.above()).is(Blocks.SNOW)));
                    }
                }
            }
        }
    }

    /**
     * Check if this block can remain as grass.
     * 
     * <p>Conditions:
     * <ul>
     *   <li>In vampire_forest biome: Always true (never decays)
     *   <li>Outside vampire_forest: Requires light level ≥ 4 above the block
     * </ul>
     * 
     * @param state Current block state
     * @param level Server level
     * @param pos Block position
     * @return true if can remain grass, false if should decay to cursed_earth
     */
    private boolean canBeGrass(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos) {
        // Check biome: in vampire_forest, grass never decays
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(ModBiomes.VAMPIRE_FOREST)) {
            return true; // Immune to decay in vampire forest
        }
        
        // Outside vampire_forest: check light level
        // Requires at least light level 4 above the block to survive
        BlockPos abovePos = pos.above();
        return level.getRawBrightness(abovePos, 0) >= 4;
    }

    /**
     * Check if grass can propagate to the target position.
     * 
     * <p>Copied from vanilla {@link SpreadableSnowyDirtBlock} logic.
     * Requires sufficient light and no full block above.
     * 
     * @param state Grass block state
     * @param level Server level
     * @param pos Target position
     * @return true if can propagate
     */
    private static boolean canPropagate(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos) {
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        
        // Check light level: needs at least 4 light above, and 9 light at the position
        if (level.getMaxLocalRawBrightness(abovePos) >= 9) {
            // Check if block above is not fully solid (allows light through)
            return !aboveState.isSolidRender(level, abovePos);
        }
        
        return false;
    }
}
