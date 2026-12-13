package de.teamlapen.vampirism.world.gen;

import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import org.jetbrains.annotations.Nullable;

/**
 * Safe no-op tree grower for Phase 52C.
 * Returns null so saplings never attempt to grow a tree.
 * Full tree generation is deferred until worldgen features are ported.
 */
public class NoOpTreeGrower extends AbstractTreeGrower {

    public static final NoOpTreeGrower INSTANCE = new NoOpTreeGrower();

    @Nullable
    @Override
    protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean hasBeehive) {
        return null;
    }
}
