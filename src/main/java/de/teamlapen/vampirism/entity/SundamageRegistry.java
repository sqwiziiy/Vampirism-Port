package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.ISundamageRegistry;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.network.ClientboundSundamagePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Fabric port of Forge SundamageRegistry.
 *
 * <p>Default no-sundamage dimension types (matching Forge datapack {@code SundamageProvider}):
 * <ul>
 *   <li>{@link BuiltinDimensionTypes#NETHER}</li>
 *   <li>{@link BuiltinDimensionTypes#END}</li>
 * </ul>
 *
 * <p>Datapack-driven reload ({@code SundamageReloadListener}) is deferred.
 * Phase 6 added the Fabric {@code ClientboundSundamagePacket} sync adapter.
 */
public class SundamageRegistry implements ISundamageRegistry {

    /** Dimension types where sundamage is disabled (Nether + End pre-registered). */
    private final Set<ResourceKey<DimensionType>> noSundamageDimensionTypes = new HashSet<>();

    /** Explicit per-level overrides added via API. */
    private final Set<ResourceKey<Level>> noSundamageLevels = new HashSet<>();
    private final Set<ResourceKey<Level>> sunDamageLevels   = new HashSet<>();

    /** Biomes where sundamage is disabled (API-registered). */
    private final Set<ResourceKey<Biome>> noSundamageBiomes = new HashSet<>();

    public SundamageRegistry() {
        // Mirror Forge SundamageProvider.registerNoSundamageBiomes():
        //   consumer.addDimension(BuiltinDimensionTypes.NETHER);
        //   consumer.addDimension(BuiltinDimensionTypes.END);
        noSundamageDimensionTypes.add(BuiltinDimensionTypes.NETHER);
        noSundamageDimensionTypes.add(BuiltinDimensionTypes.END);
    }

    // ── ISundamageRegistry — registration ────────────────────────────────────

    @Deprecated
    @Override
    public void addNoSundamageBiomes(ResourceLocation... biomes) {
        for (ResourceLocation rl : biomes) {
            noSundamageBiomes.add(ResourceKey.create(Registries.BIOME, rl));
        }
    }

    @SafeVarargs
    @Override
    public final void addNoSundamageBiomes(ResourceKey<Biome>... biomes) {
        noSundamageBiomes.addAll(Arrays.asList(biomes));
    }

    @Override
    public void specifySundamageForDim(ResourceKey<Level> dimension, boolean sundamage) {
        if (sundamage) {
            sunDamageLevels.add(dimension);
            noSundamageLevels.remove(dimension);
        } else {
            noSundamageLevels.add(dimension);
            sunDamageLevels.remove(dimension);
        }
    }

    @Override
    public void addNoSundamageDimensionType(ResourceKey<DimensionType> dimensionType) {
        noSundamageDimensionTypes.add(dimensionType);
    }

    public @NotNull ClientboundSundamagePacket createNetworkPacket() {
        return new ClientboundSundamagePacket(
                List.copyOf(noSundamageDimensionTypes),
                List.copyOf(noSundamageBiomes),
                List.copyOf(noSundamageLevels),
                List.copyOf(sunDamageLevels)
        );
    }

    public void applyNetworkData(@NotNull ClientboundSundamagePacket packet) {
        noSundamageDimensionTypes.clear();
        noSundamageDimensionTypes.addAll(packet.dimensions());
        noSundamageBiomes.clear();
        noSundamageBiomes.addAll(packet.biomes());
        noSundamageLevels.clear();
        noSundamageLevels.addAll(packet.noSunDamageLevels());
        sunDamageLevels.clear();
        sunDamageLevels.addAll(packet.sunDamageLevels());
    }

    // ── ISundamageRegistry — query ────────────────────────────────────────────

    @Deprecated
    @Override
    public boolean getSundamageInBiome(ResourceLocation registryName) {
        return !noSundamageBiomes.contains(ResourceKey.create(Registries.BIOME, registryName));
    }

    @Override
    public boolean hasBiomeSundamage(ResourceKey<Biome> biome) {
        return !noSundamageBiomes.contains(biome);
    }

    @Override
    public boolean hasDimensionTypeSundamage(ResourceKey<DimensionType> dimensionType) {
        return !noSundamageDimensionTypes.contains(dimensionType);
    }

    @Override
    public boolean getSundamageInDim(ResourceKey<Level> dim) {
        if (sunDamageLevels.contains(dim)) return true;
        if (noSundamageLevels.contains(dim)) return false;
        return true; // default: yes sundamage
    }

    /**
     * Checks whether the given position in the given world is subject to sundamage.
     *
     * <p>Logic (mirrors Forge SundamageRegistry.hasSunDamage):
     * <ol>
     *   <li>Level-specific overrides ({@link #sunDamageLevels} / {@link #noSundamageLevels})</li>
     *   <li>Dimension-type exemptions ({@link #noSundamageDimensionTypes}: Nether + End)</li>
     *   <li>Biome exemptions ({@link #noSundamageBiomes})</li>
     * </ol>
     */
    @Override
    public boolean hasSunDamage(@NotNull LevelAccessor levelAccessor, @NotNull BlockPos pos) {
        if (levelAccessor instanceof Level level) {
            ResourceKey<Level> dim = level.dimension();

            // Explicit per-level override wins first
            if (sunDamageLevels.contains(dim))  return true;
            if (noSundamageLevels.contains(dim)) return false;

            // Dimension-type exemption (covers Nether + End by default)
            java.util.Optional<ResourceKey<DimensionType>> dimTypeKey =
                    level.dimensionTypeRegistration().unwrapKey();
            if (dimTypeKey.filter(noSundamageDimensionTypes::contains).isPresent()) {
                return false;
            }

            // Biome exemption
            Holder<Biome> biome = levelAccessor.getBiome(pos);
            // true (has sundamage) when the biome is NOT in the no-sun list
            return biome.unwrapKey().filter(noSundamageBiomes::contains).isEmpty();
        }
        // WorldGenRegion or similar — assume sundamage (conservative)
        return true;
    }

    /**
     * Checks whether the entity at its current position is receiving sundamage.
     * Mirrors Forge {@code Helper.gettingSundamge()}.
     *
     * <p>Note: VampirePlayer uses its own {@code computeSundamage()} which calls
     * {@link #hasSunDamage} directly. This method is used by vampire mob entities (Phase 6+).
     */
    @Override
    public boolean isGettingSundamage(LivingEntity entity, LevelAccessor world) {
        if (entity instanceof net.minecraft.world.entity.player.Player && entity.isSpectator()) {
            return false;
        }
        if (!hasSunDamage(world, entity.blockPosition())) return false;
        if (world instanceof Level level && level.isRaining()) return false;
        if (!isDay(world)) return false;
        BlockPos checkPos = new BlockPos(
                (int) entity.getX(),
                (int) (entity.getY() + Mth.clamp(entity.getBbHeight() / 2.0F, 0F, 2F)),
                (int) entity.getZ());
        if (!canBlockSeeSun(world, checkPos)) return false;
        if (world instanceof Level level) {
            BlockPos fogPos = new BlockPos((int) entity.getX(), (int) (entity.getY() + 1), (int) entity.getZ());
            return VampirismAPI.getVampirismWorld(level)
                    .map(vw -> !vw.isInsideArtificialVampireFogArea(fogPos))
                    .orElse(true);
        }
        return true;
    }

    // ── Helpers (ported from Forge Helper) ───────────────────────────────────

    private static boolean isDay(LevelAccessor level) {
        float angle = level.getTimeOfDay(1.0F);
        return angle > 0.78F || angle < 0.24F;
    }

    private static boolean canBlockSeeSun(@NotNull LevelAccessor world, @NotNull BlockPos pos) {
        if (pos.getY() >= world.getSeaLevel()) return world.canSeeSky(pos);
        BlockPos seaPos = new BlockPos(pos.getX(), world.getSeaLevel(), pos.getZ());
        if (!world.canSeeSky(seaPos)) return false;
        final int maxWater = VampirismConfig.BALANCE.vpSundamageWaterblocks.get();
        int liquidBlocks = 0;
        for (BlockPos check = seaPos.below(); check.getY() > pos.getY(); check = check.below()) {
            BlockState state = world.getBlockState(check);
            if (state.liquid()) {
                if (++liquidBlocks >= maxWater) return false;
            } else if (state.canOcclude()
                    && (state.isFaceSturdy(world, pos, net.minecraft.core.Direction.DOWN)
                    || state.isFaceSturdy(world, pos, net.minecraft.core.Direction.UP))) {
                return false;
            } else if (state.getLightBlock(world, check) > 0) {
                return false;
            }
        }
        return true;
    }
}
