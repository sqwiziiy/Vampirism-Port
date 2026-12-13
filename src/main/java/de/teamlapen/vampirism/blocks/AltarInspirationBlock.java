package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.AltarInspirationBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Altar of Inspiration - used for vampire levels 1-4.
 *
 * <p>Phase 13A7f: Ported from Forge {@code AltarInspirationBlock}.
 *
 * <p>Fabric adaptations:
 * <ul>
 *   <li>Removed Forge FluidHandler interaction - using direct {@link BloodBottleItem} interaction</li>
 *   <li>Removed ModStats (deferred TODO)</li>
 *   <li>Empty hand: starts ritual</li>
 *   <li>Blood bottle in hand: fills altar</li>
 * </ul>
 */
public class AltarInspirationBlock extends VampirismBlockContainer {

    protected static final VoxelShape ALTAR_SHAPE = makeShape();

    private static @NotNull VoxelShape makeShape() {
        VoxelShape shape = Shapes.empty();
        shape = Shapes.join(shape, Shapes.box(0.25, 0, 0.25, 0.75, 0.0625, 0.75), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.75, 0, 0.1875, 0.875, 0.75, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.13125, 0, 0.125, 0.86875, 0.75, 0.25), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.13125, 0, 0.75, 0.86875, 0.75, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0, 0.1875, 0.25, 0.75, 0.8125), BooleanOp.OR);
        return shape;
    }

    public AltarInspirationBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2f, 3f).noOcclusion());
    }

    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new AltarInspirationBlockEntity(pos, state);
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                               @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return ALTAR_SHAPE;
    }

    @NotNull
    @Override
    public InteractionResult use(@NotNull BlockState state, @NotNull Level level,
                                  @NotNull BlockPos pos, @NotNull Player player,
                                  @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        
        if (!(blockEntity instanceof AltarInspirationBlockEntity altar)) {
            return InteractionResult.PASS;
        }

        // Handle blood bottle interaction
        if (stack.getItem() instanceof BloodBottleItem) {
            if (!player.isShiftKeyDown()) {
                int bloodInBottle = BloodBottleItem.getBlood(stack);
                if (bloodInBottle > 0) {
                    int filled = altar.fillBlood(bloodInBottle);
                    if (filled > 0) {
                        BloodBottleItem.drain(stack, filled, false);
                        BloodBottleItem.replaceEmptyBottleIfNeeded(stack, player, hand);
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            return InteractionResult.PASS;
        }

        // Empty hand: start ritual
        if (stack.isEmpty()) {
            altar.startRitual(player);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level,
                                                                    @NotNull BlockState state,
                                                                    @NotNull BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ModBlockEntities.ALTAR_INSPIRATION,
                        AltarInspirationBlockEntity::serverTick);
    }
}
