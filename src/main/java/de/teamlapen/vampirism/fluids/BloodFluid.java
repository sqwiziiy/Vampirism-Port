package de.teamlapen.vampirism.fluids;

import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/**
 * Blood fluid - still/source variant
 */
public class BloodFluid extends Fluid {

    @Override
    public int getAmount(@NotNull FluidState state) {
        return 8;
    }

    @Override
    public boolean isSource(@NotNull FluidState state) {
        return true;
    }

    @NotNull
    @Override
    public Item getBucket() {
        return ModItems.BLOOD_BUCKET;
    }

    @Override
    protected boolean canBeReplacedWith(@NotNull FluidState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull Fluid fluid,
                                        @NotNull Direction direction) {
        return false;
    }

    @Override
    protected @NotNull Vec3 getFlow(@NotNull BlockGetter level, @NotNull BlockPos pos,
                                    @NotNull FluidState state) {
        return Vec3.ZERO;
    }

    @Override
    public int getTickDelay(@NotNull LevelReader level) {
        return 5;
    }

    @Override
    protected float getExplosionResistance() {
        return 100.0F;
    }

    @Override
    public float getHeight(@NotNull FluidState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 1.0F;
    }

    @Override
    public float getOwnHeight(@NotNull FluidState state) {
        return 1.0F;
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull FluidState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected @NotNull BlockState createLegacyBlock(@NotNull FluidState state) {
        return ModBlocks.BLOOD_BLOCK.defaultBlockState();
    }
}
