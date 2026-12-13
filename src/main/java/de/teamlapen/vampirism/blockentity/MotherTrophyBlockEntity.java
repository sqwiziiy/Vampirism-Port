package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class MotherTrophyBlockEntity extends BlockEntity {

    public MotherTrophyBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.MOTHER_TROPHY, pos, state);
    }
}
