package de.teamlapen.vampirism.world;

import de.teamlapen.vampirism.core.ModBiomes;
import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.jetbrains.annotations.NotNull;
import terrablender.api.SurfaceRuleManager;

/**
 * Surface rules for Vampirism biomes (Fabric port).
 * 
 * <p>Phase 31: Vampire Forest surface rules.
 * Replaces grass/dirt with cursed_grass/cursed_earth in the Vampire Forest biome.
 * 
 * <p>Forge equivalent: {@code OverworldModifications.buildOverworldSurfaceRules()}.
 */
public class VampirismSurfaceRules {

    /**
     * Build surface rules for Vampirism biomes.
     * 
     * <p>Vampire Forest:
     * <ul>
     *   <li>Top layer (ON_FLOOR): cursed_grass
     *   <li>Base layer (UNDER_FLOOR): cursed_earth
     * </ul>
     * 
     * @return Surface rule source for Vampirism biomes
     */
    public static SurfaceRules.@NotNull RuleSource makeRules() {
        // Surface blocks for Vampire Forest
        SurfaceRules.RuleSource cursedEarth = makeStateRule(ModBlocks.CURSED_EARTH);
        SurfaceRules.RuleSource cursedGrass = makeStateRule(ModBlocks.CURSED_GRASS);
        
        // Condition: in Vampire Forest biome
        SurfaceRules.ConditionSource inVampireForest = SurfaceRules.isBiome(ModBiomes.VAMPIRE_FOREST);
        
        // Top layer: cursed_grass (only on floor, above water)
        SurfaceRules.RuleSource vampireForestTopLayer = SurfaceRules.ifTrue(
            inVampireForest, 
            cursedGrass
        );
        
        // Base layer: cursed_earth (under floor, above water)
        SurfaceRules.RuleSource vampireForestBaseLayer = SurfaceRules.ifTrue(
            inVampireForest, 
            cursedEarth
        );
        
        // Combine rules: apply above preliminary surface, check water level
        return SurfaceRules.sequence(
            SurfaceRules.ifTrue(
                SurfaceRules.abovePreliminarySurface(),
                SurfaceRules.sequence(
                    // Top layer (grass replacement)
                    SurfaceRules.ifTrue(
                        SurfaceRules.ON_FLOOR,
                        SurfaceRules.ifTrue(
                            SurfaceRules.waterBlockCheck(-1, 0),
                            vampireForestTopLayer
                        )
                    ),
                    // Base layer (dirt replacement)
                    SurfaceRules.ifTrue(
                        SurfaceRules.UNDER_FLOOR,
                        SurfaceRules.ifTrue(
                            SurfaceRules.waterBlockCheck(-1, 0),
                            vampireForestBaseLayer
                        )
                    )
                )
            )
        );
    }
    
    /**
     * Helper to create a block state rule source.
     */
    private static SurfaceRules.RuleSource makeStateRule(Block block) {
        return SurfaceRules.state(block.defaultBlockState());
    }
    
    /** Register the forest surface rule through TerraBlender, matching Forge's path. */
    public static void register() {
        SurfaceRuleManager.addSurfaceRules(
            SurfaceRuleManager.RuleCategory.OVERWORLD,
            "vampirism",
            makeRules()
        );
    }
}
