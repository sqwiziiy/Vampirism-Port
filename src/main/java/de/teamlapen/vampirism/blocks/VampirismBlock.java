package de.teamlapen.vampirism.blocks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Vampirism default block with set creative tab, registry name and unloc name
 */
public class VampirismBlock extends Block {

    private boolean isDecorativeBlock;

    public VampirismBlock(Block.@NotNull Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable BlockGetter world, @NotNull List<Component> tooltip, @NotNull TooltipFlag advanced) {
        super.appendHoverText(stack, world, tooltip, advanced);
        if (isDecorativeBlock) {
            tooltip.add(Component.translatable("text.vampirism.decorative_only").withStyle(ChatFormatting.GRAY));
        }
    }

    public @NotNull VampirismBlock markDecorativeBlock() {
        this.isDecorativeBlock = true;
        return this;
    }
}
