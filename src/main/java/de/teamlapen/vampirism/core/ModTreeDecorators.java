package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.world.gen.feature.treedecorators.TrunkCursedVineDecorator;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

/** Registers custom tree-decorator codecs before worldgen datapacks are decoded. */
public final class ModTreeDecorators {
    public static final TreeDecoratorType<TrunkCursedVineDecorator> TRUNK_CURSED_VINE = Registry.register(
            BuiltInRegistries.TREE_DECORATOR_TYPE,
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "trunk_cursed_vine"),
            new TreeDecoratorType<>(TrunkCursedVineDecorator.CODEC));

    private ModTreeDecorators() {
    }

    public static void register() {
        // Invoking this method forces the registry entry above to initialize.
    }
}
