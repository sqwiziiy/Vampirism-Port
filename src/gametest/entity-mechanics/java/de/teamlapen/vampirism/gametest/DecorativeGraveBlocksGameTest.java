package de.teamlapen.vampirism.gametest;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.blocks.Tombstone3Block;
import de.teamlapen.vampirism.blocks.VampirismHorizontalBlock;
import de.teamlapen.vampirism.blocks.VampirismVoxelShapes;
import de.teamlapen.vampirism.core.ModBlocks;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;

/** Native checks for registered block states, placement, collision and the old-save contract. */
public final class DecorativeGraveBlocksGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void graveSelectionCollisionAndSupportMatchTheModelShapes(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        Map<Block, VoxelShape> blocks = Map.of(
                ModBlocks.TOMBSTONE1, VampirismVoxelShapes.TOMBSTONE1,
                ModBlocks.TOMBSTONE2, VampirismVoxelShapes.TOMBSTONE2,
                ModBlocks.GRAVE_CAGE, VampirismVoxelShapes.GRAVE_CAGE);
        for (var block : blocks.entrySet()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = block.getKey().defaultBlockState().setValue(VampirismHorizontalBlock.FACING, facing);
                assertShapes(helper, state, at, rotate(block.getValue(), facing));
            }
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState legacy = ModBlocks.TOMBSTONE3.defaultBlockState().setValue(Tombstone3Block.FACING, facing);
            assertShapes(helper, legacy, at, rotate(VampirismVoxelShapes.TOMBSTONE3, facing));
            BlockState main = legacy.setValue(Tombstone3Block.PAIRED, true);
            BlockState sub = main.setValue(Tombstone3Block.PART, Tombstone3Block.Part.SUB);
            assertShapes(helper, main, at, rotate(VampirismVoxelShapes.TOMBSTONE3_MAIN, facing));
            assertShapes(helper, sub, at.above(), rotate(VampirismVoxelShapes.TOMBSTONE3_SUB, facing));
            helper.assertTrue(main.getRenderShape() == RenderShape.MODEL && sub.getRenderShape() == RenderShape.INVISIBLE,
                    "only one large model must render");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void oldNbtRemainsUnpairedAndNeverOverwritesOrRemovesNeighbor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        CompoundTag nbt = new CompoundTag();
        nbt.putString("Name", "vampirism:tombstone3");
        CompoundTag properties = new CompoundTag();
        properties.putString("part", "main");
        properties.putString("facing", "west");
        nbt.put("Properties", properties); // historical state lacks paired
        BlockState legacy = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), nbt);
        helper.assertTrue(legacy.is(ModBlocks.TOMBSTONE3) && !legacy.getValue(Tombstone3Block.PAIRED)
                && legacy.getValue(Tombstone3Block.FACING) == Direction.WEST,
                "legacy NBT must load as an unpaired main");
        level.setBlock(pos, legacy, Block.UPDATE_ALL);
        level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        // Even if a neighbor changed during a fresh item placement, never overwrite it.
        ModBlocks.TOMBSTONE3.setPlacedBy(level, pos, legacy, null, new ItemStack(ModBlocks.TOMBSTONE3));
        helper.assertTrue(level.getBlockState(pos) == legacy && level.getBlockState(pos.above()).is(Blocks.STONE),
                "legacy/blocked placement must preserve both states");
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(level.getBlockState(pos) == legacy && level.getBlockState(pos.above()).isAir(),
                "ordinary neighbor updates must neither remove legacy main nor add a new top");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void largeTombstonePlacementRefusesOccupiedTopAndBuildHeight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        BlockPlaceContext context = placeContext(player, pos);
        helper.assertTrue(ModBlocks.TOMBSTONE3.getStateForPlacement(context) == null,
                "a solid upper neighbor prevents placement");
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(ModBlocks.TOMBSTONE3.getStateForPlacement(context) != null,
                "an empty upper neighbor allows placement");
        BlockPos worldTop = new BlockPos(pos.getX(), level.getMaxBuildHeight() - 1, pos.getZ());
        BlockPlaceContext topContext = BlockPlaceContext.at(context, worldTop, Direction.UP);
        helper.assertTrue(ModBlocks.TOMBSTONE3.getStateForPlacement(topContext) == null,
                "placement at world ceiling must not create an orphan");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void survivalBreakingEitherHalfDropsExactlyOneTombstone(GameTestHelper helper) {
        breakWithPlayer(helper, false, false);
        breakWithPlayer(helper, true, false);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void creativeBreakingEitherHalfDropsNothing(GameTestHelper helper) {
        breakWithPlayer(helper, false, true);
        breakWithPlayer(helper, true, true);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void blastOfBothPartsNeverDuplicatesTheItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        placePair(helper, pos, player, false);
        Explosion explosion = new Explosion(level, null, pos.getX() + 0.5, pos.getY() + 0.5,
                pos.getZ() + 0.5, 2.0F, false, Explosion.BlockInteraction.DESTROY_WITH_DECAY,
                List.of(pos, pos.above()));
        explosion.finalizeExplosion(false);
        helper.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir(),
                "blast of both linked states must remove the entire tombstone");
        helper.assertTrue(drops(level, pos) <= 1, "explosion cannot duplicate main-only loot");
        helper.succeed();
    }

    private static void breakWithPlayer(GameTestHelper helper, boolean upper, boolean creative) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) {
            if (entity.getItem().is(ModBlocks.TOMBSTONE3.asItem())) {
                entity.discard();
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        placePair(helper, pos, player, creative);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        player.gameMode.destroyBlock(upper ? pos.above() : pos);
        helper.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir(),
                "breaking either linked half must remove its matched partner");
        helper.assertTrue(drops(level, pos) == (creative ? 0 : 1),
                "large tombstone must drop exactly one item in survival, none in creative");
    }

    private static int drops(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream()
                .filter(entity -> entity.getItem().is(ModBlocks.TOMBSTONE3.asItem()))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static void placePair(GameTestHelper helper, BlockPos pos, ServerPlayer player, boolean creative) {
        ServerLevel level = helper.getLevel();
        player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
        player.moveTo(pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        BlockPlaceContext context = placeContext(player, pos);
        ((BlockItem) context.getItemInHand().getItem()).useOn(context);
        BlockState main = level.getBlockState(pos);
        BlockState sub = level.getBlockState(pos.above());
        helper.assertTrue(main.is(ModBlocks.TOMBSTONE3) && main.getValue(Tombstone3Block.PAIRED)
                        && main.getValue(Tombstone3Block.PART) == Tombstone3Block.Part.MAIN
                        && sub.is(ModBlocks.TOMBSTONE3) && sub.getValue(Tombstone3Block.PAIRED)
                        && sub.getValue(Tombstone3Block.PART) == Tombstone3Block.Part.SUB
                        && sub.getValue(Tombstone3Block.FACING) == main.getValue(Tombstone3Block.FACING),
                "normal BlockItem placement must create the matched pair, not two overlapping models");
    }

    private static BlockPlaceContext placeContext(ServerPlayer player, BlockPos pos) {
        ItemStack stack = new ItemStack(ModBlocks.TOMBSTONE3);
        player.getInventory().setItem(0, stack);
        return new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(pos.below()), Direction.UP, pos.below(), false));
    }

    private static void assertShapes(GameTestHelper helper, BlockState state, BlockPos pos, VoxelShape expected) {
        var level = helper.getLevel();
        VoxelShape outline = state.getShape(level, pos, CollisionContext.empty());
        VoxelShape collider = state.getCollisionShape(level, pos, CollisionContext.empty());
        VoxelShape support = state.getBlockSupportShape(level, pos);
        helper.assertTrue(!Shapes.joinIsNotEmpty(expected, outline, BooleanOp.NOT_SAME)
                && !Shapes.joinIsNotEmpty(expected, collider, BooleanOp.NOT_SAME)
                && !Shapes.joinIsNotEmpty(expected, support, BooleanOp.NOT_SAME), "shape parity: " + state);
    }

    private static VoxelShape rotate(VoxelShape north, Direction facing) {
        return switch (facing) {
            case NORTH -> north;
            case EAST -> UtilLib.rotateShape(north, UtilLib.RotationAmount.NINETY);
            case SOUTH -> UtilLib.rotateShape(north, UtilLib.RotationAmount.HUNDRED_EIGHTY);
            case WEST -> UtilLib.rotateShape(north, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
            default -> throw new AssertionError(facing);
        };
    }
}
