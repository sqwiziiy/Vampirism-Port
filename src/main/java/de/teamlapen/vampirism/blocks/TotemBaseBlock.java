package de.teamlapen.vampirism.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class TotemBaseBlock extends Block {
    private static final VoxelShape SHAPE = makeShape();

    private static @NotNull VoxelShape makeShape() {
        VoxelShape a = Block.box(1, 0, 1, 15, 1, 15);
        VoxelShape b = Block.box(2, 1, 2, 14, 2, 14);
        VoxelShape c = Block.box(3, 2, 3, 13, 3, 13);
        VoxelShape d1 = Block.box(4, 3, 4, 7, 16, 7);
        VoxelShape d2 = Block.box(9, 3, 4, 12, 16, 7);
        VoxelShape d3 = Block.box(4, 3, 9, 7, 16, 12);
        VoxelShape d4 = Block.box(9, 3, 9, 12, 16, 12);
        VoxelShape e = Block.box(5, 3, 5, 11, 16, 11);
        return Shapes.or(a, b, c, d1, d2, d3, d4, e);
    }

    public TotemBaseBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(40.0F, 2000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull Player player) {
        BlockPos topPos = pos.above();
        if (level.getBlockState(topPos).getBlock() instanceof TotemTopBlock) {
            level.destroyBlock(topPos, TotemBreakPolicy.shouldDropUpperPart(player.getAbilities().instabuild), player);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
