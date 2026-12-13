package de.teamlapen.vampirism.world;

import com.mojang.datafixers.util.Pair;
import de.teamlapen.vampirism.core.ModBiomes;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.worldgen.RegionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * TerraBlender overworld region that injects {@code vampirism:vampire_forest}
 * into natural world generation.
 *
 * <p>Phase 31C4: replaces the unreliable {@code is_overworld.json} tag approach.
 *
 * <p>Replaces the vanilla Taiga and Forest climate parameter points, matching
 * Forge's TerraBlender registration and default region weight of 2.
 */
public class VampirismTerraBlenderRegion extends Region {

    public VampirismTerraBlenderRegion() {
        super(
            new ResourceLocation("vampirism", "overworld"),
            RegionType.OVERWORLD,
            2
        );
    }

    @Override
    public void addBiomes(Registry<Biome> registry,
                          Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        this.addModifiedVanillaOverworldBiomes(mapper, builder -> {
            List<Climate.ParameterPoint> points = new ArrayList<>(RegionUtils.getVanillaParameterPoints(Biomes.TAIGA));
            points.addAll(RegionUtils.getVanillaParameterPoints(Biomes.FOREST));
            points.forEach(point -> builder.replaceBiome(point, ModBiomes.VAMPIRE_FOREST));
        });
    }
}
