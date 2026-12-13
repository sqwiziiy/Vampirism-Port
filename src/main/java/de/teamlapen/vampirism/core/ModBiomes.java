package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.ApiStatus;

/**
 * Biome registration for Vampirism Fabric Port.
 *
 * <p>Phase 31: Vampire Forest biome registration.
 * The biome data is defined in {@code data/vampirism/worldgen/biome/vampire_forest.json}.
 *
 * <p>Phase 32C-fix-2: TerraBlender region registration has been moved to
 * {@code VampirismTerraBlenderPlugin} (the "terrablender" fabric.mod.json entrypoint).
 * Calling {@code Regions.register()} here caused an ExceptionInInitializerError
 * because TerraBlender's internals are not yet ready during standard mod init.
 */
@ApiStatus.Internal
public class ModBiomes {

    /**
     * Vampire Forest biome - a dark, foggy forest inhabited by vampires.
     *
     * <p>Features:
     * <ul>
     *   <li>Sky color: #131313 = 1250067
     *   <li>Fog color: #171717 = 1513239
     *   <li>Grass/Foliage color: #101010 (Dark/Dead) = 1052688
     *   <li>Water color: #670717 (Blood Red) = 6752023
     *   <li>No precipitation, temperature 0.3, downfall 0.0
     *   <li>Vampire spawns (weight 80, 1-3 per group)
     * </ul>
     */
    public static final ResourceKey<Biome> VAMPIRE_FOREST = ResourceKey.create(
        Registries.BIOME,
        new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "vampire_forest")
    );
}
