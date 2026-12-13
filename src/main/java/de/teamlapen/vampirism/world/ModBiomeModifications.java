package de.teamlapen.vampirism.world;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModBiomes;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModFeatures;
import de.teamlapen.vampirism.core.ModTags;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Biome modifications for Vampirism Fabric Port.
 *
 * <p>Phase 10A: Natural spawn registration for BasicVampireEntity (vampirism:vampire).
 * <p>Phase 31: Vampire Forest biome spawn configuration.
 *
 * <p>Deferred: Advanced vampires, hunters, converted creatures.
 */
public final class ModBiomeModifications {

    private static final org.apache.logging.log4j.Logger LOGGER = org.apache.logging.log4j.LogManager.getLogger();

    private ModBiomeModifications() {
    }

    /**
     * Register natural spawn data for Vampirism entities and biome modifications.
     *
     * <p>Phase 10A: Only vampirism:vampire (BasicVampireEntity) in overworld biomes.
     * <ul>
     *   <li>Inclusion: biomes tagged with {@code vampirism:has_spawn/vampire} (= {@code #minecraft:is_overworld})
     *   <li>Exclusion: biomes tagged with {@code vampirism:no_spawn/vampire} (= {@code #vampirism:has_faction}, {@code minecraft:mushroom_fields})
     *   <li>Spawn weight: 80
     *   <li>Min group size: 1
     *   <li>Max group size: 3
     *   <li>Category: {@link VReference#VAMPIRE_CREATURE_TYPE}
     * </ul>
     *
     * <p>Phase 31: Vampire Forest biome spawn configuration.
     * <ul>
     *   <li>Remove vanilla passive animals (cows, pigs, sheep, chickens) from Vampire Forest
     *   <li>Vampire spawns are already configured in the biome JSON
     * </ul>
     *
     * <p>Forge equivalent: {@code VampirismFeatures.createBiomeModifier()} line 120,
     * using {@code ExtendedAddSpawnsBiomeModifier.singleSpawn()}.
     */
    public static void register() {
        LOGGER.info("ModBiomeModifications: Starting biome modifications registration...");
        
        // Phase 10A/10C: Register natural spawn for vampirism:vampire (BasicVampireEntity)
        // Inclusion: #vampirism:has_spawn/vampire (= #minecraft:is_overworld)
        // Exclusion: #vampirism:no_spawn/vampire (= #vampirism:has_faction, minecraft:mushroom_fields, #c:caves)
        // Note: #minecraft:is_overworld includes cave biomes (deep_dark, lush_caves, dripstone_caves),
        //       so explicit cave exclusion via #c:caves is required to match Forge behavior (#forge:is_underground)
        // Spawn data: weight=80, min=1, max=3, category=VAMPIRE_CREATURE_TYPE
        BiomeModifications.addSpawn(
            BiomeSelectors.tag(ModTags.Biomes.HasSpawn.VAMPIRE)
                .and(BiomeSelectors.tag(ModTags.Biomes.NoSpawn.VAMPIRE).negate()),
            VReference.VAMPIRE_CREATURE_TYPE,
            ModEntities.VAMPIRE,
            80,  // weight
            1,   // minGroupSize
            3    // maxGroupSize
        );

        // Forge adds this registered placed feature in UNDERGROUND_STRUCTURES to
        // #vampirism:has_structure/vampire_dungeon. Keep the biome tag as the
        // source of membership rather than widening it in code.
        BiomeModifications.addFeature(
            BiomeSelectors.tag(ModTags.Biomes.HasStructure.VAMPIRE_DUNGEON),
            net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_STRUCTURES,
            ModFeatures.VAMPIRE_DUNGEON_PLACED
        );

        // Forge: VampirismFeatures#createBiomeModifier registers Advanced Vampire
        // with the same biome admission/exclusion tags, weight 30, and groups 1–3.
        BiomeModifications.addSpawn(
            BiomeSelectors.tag(ModTags.Biomes.HasSpawn.ADVANCED_VAMPIRE)
                .and(BiomeSelectors.tag(ModTags.Biomes.NoSpawn.ADVANCED_VAMPIRE).negate()),
            VReference.VAMPIRE_CREATURE_TYPE,
            ModEntities.ADVANCED_VAMPIRE,
            30,
            1,
            3
        );
        
        LOGGER.info("ModBiomeModifications: Registered vampire spawns in overworld biomes");
        
        // Phase 31: Remove vanilla passive animals from Vampire Forest to make it feel dead
        removeVanillaPassiveAnimals();
        
        LOGGER.info("ModBiomeModifications: Successfully completed biome modifications");
    }
    
    /**
     * Remove vanilla passive animals from Vampire Forest biome.
     *
     * <p>Phase 31: Makes the Vampire Forest feel dead and hostile by removing:
     * <ul>
     *   <li>Cows (EntityType.COW)
     *   <li>Pigs (EntityType.PIG)
     *   <li>Sheep (EntityType.SHEEP)
     *   <li>Chickens (EntityType.CHICKEN)
     * </ul>
     */
    private static void removeVanillaPassiveAnimals() {
        BiomeModifications.create(new net.minecraft.resources.ResourceLocation("vampirism", "remove_passive_animals_vampire_forest"))
            .add(ModificationPhase.REMOVALS,
                BiomeSelectors.includeByKey(ModBiomes.VAMPIRE_FOREST),
                context -> {
                    // Remove vanilla passive animals from creature category
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.COW);
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.PIG);
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.SHEEP);
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.CHICKEN);
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.RABBIT);
                    context.getSpawnSettings().removeSpawnsOfEntityType(EntityType.WOLF);
                });
        
        LOGGER.info("ModBiomeModifications: Removed vanilla passive animals from Vampire Forest");
    }
}
