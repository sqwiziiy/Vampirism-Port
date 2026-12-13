package de.teamlapen.vampirism.world.gen;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.jetbrains.annotations.Nullable;

public class CursedSpruceTreeGrower extends AbstractTreeGrower {

    public static final CursedSpruceTreeGrower INSTANCE = new CursedSpruceTreeGrower();
    private static final ResourceKey<ConfiguredFeature<?, ?>> CURSED_SPRUCE_TREE =
            ResourceKey.create(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
                    new ResourceLocation("vampirism", "cursed_tree_red"));

    @Nullable
    @Override
    protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean hasBeehive) {
        return CURSED_SPRUCE_TREE;
    }
}
