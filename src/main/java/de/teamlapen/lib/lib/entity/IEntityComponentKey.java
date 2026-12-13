package de.teamlapen.lib.lib.entity;

import net.minecraft.world.entity.Entity;

import java.util.Optional;

/**
 * Functional interface that serves as a lookup key for entity components.
 * Replaces Forge's {@code Capability<T>} pattern.
 * In Phase 5, implementations will delegate to CCA {@code ComponentKey<T>}.
 */
@FunctionalInterface
public interface IEntityComponentKey<T> {
    /**
     * Try to get the component {@code T} from the given entity.
     */
    Optional<T> get(Entity entity);
}
