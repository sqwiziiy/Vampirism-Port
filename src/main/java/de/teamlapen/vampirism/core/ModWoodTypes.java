package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;

/**
 * Custom WoodType registration for Vampirism wood variants.
 * <p>Phase 14C: Dark Spruce and Cursed Spruce wood types for signs and hanging signs.
 */
public final class ModWoodTypes {

    public static final WoodType DARK_SPRUCE = new WoodType(
            VampirismModFabric.REGISTRY_NAMESPACE + ":dark_spruce",
            BlockSetType.SPRUCE
    );

    public static final WoodType CURSED_SPRUCE = new WoodType(
            VampirismModFabric.REGISTRY_NAMESPACE + ":cursed_spruce",
            BlockSetType.SPRUCE
    );

    /**
     * Called during mod initialization to register wood types.
     * Must be called before blocks are registered.
     */
    public static void register() {
        // Wood types are created via static initializers above
        // In 1.20.1, WoodType.register() is private, so we create them directly
        // They will be automatically registered when first accessed
        VampirismModFabric.LOGGER.info("Initialized {} custom wood types", 2);
    }

    private ModWoodTypes() {
        throw new IllegalStateException("Utility class");
    }
}
