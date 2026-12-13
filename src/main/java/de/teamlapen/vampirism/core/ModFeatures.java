package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.world.gen.feature.VampireDungeonFeature;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Registers the custom Feature type referenced by the vampire dungeon datapack resources. */
public final class ModFeatures {
    public static final ResourceKey<ConfiguredFeature<?, ?>> VAMPIRE_DUNGEON = ResourceKey.create(
        Registries.CONFIGURED_FEATURE, new ResourceLocation("vampirism", "vampire_dungeon"));
    public static final ResourceKey<PlacedFeature> VAMPIRE_DUNGEON_PLACED = ResourceKey.create(
        Registries.PLACED_FEATURE, new ResourceLocation("vampirism", "vampire_dungeon"));

    public static Feature<NoneFeatureConfiguration> VAMPIRE_DUNGEON_FEATURE;

    public static void register() {
        VAMPIRE_DUNGEON_FEATURE = Registry.register(
            BuiltInRegistries.FEATURE,
            new ResourceLocation("vampirism", "vampire_dungeon"),
            new VampireDungeonFeature(NoneFeatureConfiguration.CODEC)
        );
    }

    private ModFeatures() {
    }
}
