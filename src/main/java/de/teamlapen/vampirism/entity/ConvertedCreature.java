package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.NotNull;

/**
 * Shared helpers for converted creature implementations.
 */
public interface ConvertedCreature<T extends PathfinderMob> extends IConvertedCreature<T> {

    class Data<T> extends IConvertedCreature.Data<T> {
    }

    @Override
    Data<T> data();

    default void tickC() {
    }

    default void readAdditionalSaveDataC(@NotNull CompoundTag compound) {
    }

    default void addAdditionalSaveDataC(@NotNull CompoundTag compound) {
    }
}
