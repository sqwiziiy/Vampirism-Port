package de.teamlapen.vampirism.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.stream.Stream;

/** Pinned Forge voxel geometry used by the bounded RC2-A5 parity fixes. */
public final class VampirismVoxelShapes {
    public static final VoxelShape VAMPIRE_RACK = Block.box(3, 0, 0, 13, 15.55, 3.23);

    public static final VoxelShape GRAVE_CAGE = union(
            Block.box(0, 0, 0, 2, 10, 2), Block.box(0, 0, 6, 2, 10, 8), Block.box(0, 0, 12, 2, 10, 14),
            Block.box(14, 0, 0, 16, 10, 2), Block.box(14, 0, 6, 16, 10, 8), Block.box(14, 0, 12, 16, 10, 14),
            Block.box(9, 0, 0, 11, 10, 2), Block.box(5, 0, 0, 7, 10, 2), Block.box(0, 10, 0, 16, 12, 2),
            Block.box(14, 10, 2, 16, 12, 16), Block.box(0, 10, 2, 2, 12, 16), Block.box(0, 4, 2, 2, 6, 6),
            Block.box(0, 4, 8, 2, 6, 12), Block.box(0, 4, 14, 2, 6, 16), Block.box(14, 4, 2, 16, 6, 6),
            Block.box(14, 4, 8, 16, 6, 12), Block.box(14, 4, 14, 16, 6, 16), Block.box(9, 10, 6, 14, 12, 8),
            Block.box(2, 10, 6, 7, 12, 8), Block.box(7, 10, 2, 9, 12, 16), Block.box(9, 10, 12, 14, 12, 14),
            Block.box(2, 10, 12, 7, 12, 14), Block.box(11, 4, 0, 14, 6, 2), Block.box(2, 4, 0, 5, 6, 2),
            Block.box(7, 4, 0, 9, 6, 2));

    public static final VoxelShape CROSS_MAIN = union(
            Block.box(1, 0, 1, 15, 2, 15), Block.box(3, 2, 3, 13, 3, 13), Block.box(6, 3, 6, 10, 16, 10));
    public static final VoxelShape CROSS_SUB = union(
            Block.box(6, 0, 6, 10, 14, 10), Block.box(10, 3, 6, 16, 7, 10), Block.box(0, 3, 6, 6, 7, 10));

    private VampirismVoxelShapes() {
    }

    private static VoxelShape union(VoxelShape... shapes) {
        return Stream.of(shapes).reduce((left, right) -> Shapes.join(left, right, BooleanOp.OR)).orElseGet(Shapes::empty);
    }
}
