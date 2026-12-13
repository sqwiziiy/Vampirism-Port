package de.teamlapen.vampirism.blocks;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import org.jetbrains.annotations.NotNull;

public class VampirismLiquidBlock extends LiquidBlock {

    public VampirismLiquidBlock(@NotNull FlowingFluid fluid) {
        super(fluid, BlockBehaviour.Properties.copy(Blocks.WATER).noLootTable());
    }
}
