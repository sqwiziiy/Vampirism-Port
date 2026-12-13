package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.SunscreenBeaconBlockEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class SunscreenBeaconBlock extends VampirismBlockContainer {
    private static final int DEFAULT_DISTANCE = 32;

    public SunscreenBeaconBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noOcclusion());
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.SUNSCREEN_BEACON, SunscreenBeaconBlockEntity::serverTick);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable BlockGetter world, @NotNull List<Component> tooltip, @NotNull TooltipFlag advanced) {
        super.appendHoverText(stack, world, tooltip, advanced);
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip1").withStyle(ChatFormatting.GRAY));
        if (world != null) {
            tooltip.add(Component.translatable(getDescriptionId() + ".tooltip2", DEFAULT_DISTANCE).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public float getDestroyProgress(@NotNull BlockState state, @NotNull Player player, @NotNull BlockGetter world, @NotNull BlockPos pos) {
        return SunscreenBeaconHarvestPolicy.destroyProgress(VampirismConfig.SERVER.sunscreenBeaconMineable.get());
    }

    @Override
    public float getExplosionResistance() {
        return SunscreenBeaconHarvestPolicy.explosionResistance(VampirismConfig.SERVER.sunscreenBeaconMineable.get());
    }

    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new SunscreenBeaconBlockEntity(pos, state);
    }
}
