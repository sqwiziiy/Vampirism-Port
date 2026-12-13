package de.teamlapen.vampirism.world.gen;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.jetbrains.annotations.Nullable;

public class DarkSpruceTreeGrower extends AbstractTreeGrower {

    public static final DarkSpruceTreeGrower INSTANCE = new DarkSpruceTreeGrower();
    private static final ResourceKey<ConfiguredFeature<?, ?>> DARK_SPRUCE_TREE =
            ResourceKey.create(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
                    new ResourceLocation("vampirism", "dark_spruce_tree"));

    @Nullable
    @Override
    protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean hasBeehive) {
        return DARK_SPRUCE_TREE;
    }
}
