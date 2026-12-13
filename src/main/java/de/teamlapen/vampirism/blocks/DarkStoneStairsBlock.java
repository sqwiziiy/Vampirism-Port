package de.teamlapen.vampirism.blocks;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Dark Stone stairs preserving Forge's tag-gated spawn tooltip. */
public class DarkStoneStairsBlock extends StairBlock {
    public DarkStoneStairsBlock(BlockState baseState, Properties properties) {
        super(baseState, properties);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable BlockGetter world,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag advanced) {
        super.appendHoverText(stack, world, tooltip, advanced);
        DarkStoneTooltip.append(stack, tooltip);
    }
}
