package de.teamlapen.vampirism.entity;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

public interface IRemainsEntity {

    @Nullable BlockPos getOwnerLocation();

    default boolean isOwnedBy(BlockPos ownerPos) {
        BlockPos location = getOwnerLocation();
        return location != null && location.equals(ownerPos);
    }
}
