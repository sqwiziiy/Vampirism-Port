package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.blocks.TentBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.items.TentItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Focused server-side tests for the registered Hunter tent spawn-block resolver. */
public final class TentRespawnGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void tentRespawnUsesStoredSpawnAndForgeOrientedExit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        level.setDayTime(18_000L);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.dimension() == net.minecraft.world.level.Level.OVERWORLD && !level.isDay(),
                    "tent respawn fixture must use a natural Overworld night");
            int facingIndex = 0;
            BlockPos main = helper.absolutePos(new BlockPos(5, 1, 5));
            placeTentSupport(level, main);
            for (Direction placementFacing : Direction.Plane.HORIZONTAL) {
                if (facingIndex > 0) {
                    for (BlockPos oldPart : tentParts(level, main)) {
                        if (oldPart != null) {
                            level.setBlock(oldPart, Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
                helper.assertTrue(TentItem.placeAt(level, main, placementFacing, true, false),
                        "respawn fixture must use the production tent layout for " + placementFacing);
                BlockPos[] parts = tentParts(level, main);
                helper.assertTrue(Arrays.stream(parts).allMatch(Objects::nonNull),
                        "respawn fixture must contain all four registered tent parts for " + placementFacing);

                BlockPos expectedExit = main.relative(placementFacing.getOpposite());
                helper.assertTrue(!(level.getBlockState(expectedExit).getBlock() instanceof TentBlock),
                        "intentional exit expectation must lie outside the tent footprint for " + placementFacing);
                helper.assertTrue(level.getEntitiesOfClass(Monster.class, new AABB(main).inflate(8.0D)).isEmpty(),
                        "tent respawn fixture must have no nearby hostiles");

                for (int part = 0; part < parts.length; part++) {
                    ServerPlayer hunter = mockSurvivalPlayer(helper, main.getX() + 1.5D, main.getY(), main.getZ() + 0.5D);
                    helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(hunter)
                                    .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                            "each tent-part respawn case must use a fresh registered Survival Hunter");
                    helper.assertTrue(!hunter.isCreative() && !hunter.isSpectator() && !hunter.getAbilities().instabuild,
                            "each tent-part respawn case must use a real survival-mode player");
                    useTentPart(level, hunter, parts[part]);
                    helper.assertTrue(hunter.isSleeping()
                                    && hunter.getRespawnPosition().equals(main)
                                    && hunter.getRespawnDimension().equals(level.dimension())
                                    && !hunter.isRespawnForced(),
                            "sleeping from part " + part + " facing " + placementFacing
                                    + " must save the canonical non-forced main-block spawn; sleeping=" + hunter.isSleeping()
                                    + " expected=" + main + " saved=" + hunter.getRespawnPosition() + " dimension=" + hunter.getRespawnDimension()
                                    + " forced=" + hunter.isRespawnForced());
                    BlockPos savedPos = hunter.getRespawnPosition();
                    hunter.stopSleeping();

                    Optional<Vec3> resolved = Player.findRespawnPositionAndUseSpawnBlock(
                            level, savedPos, hunter.getRespawnAngle(), false, false);
                    Vec3 expected = new Vec3(expectedExit.getX() + 0.5D, expectedExit.getY(), expectedExit.getZ() + 0.5D);
                    helper.assertTrue(resolved.isPresent() && resolved.get().distanceToSqr(expected) < 1.0E-8D,
                            "the actual vanilla respawn resolver must return the documented outside-tent exit for "
                                    + placementFacing + " part=" + part + "; expected=" + expected + " observed=" + resolved);
                }
                facingIndex++;
            }
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void tentRespawnRejectsIncompleteTentsAndBlockedExits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos blockedMain = helper.absolutePos(new BlockPos(4, 1, 4));
        placeTentSupport(level, blockedMain);
        helper.assertTrue(TentItem.placeAt(level, blockedMain, Direction.NORTH, true, false),
                "blocked-exit fixture must use the registered tent placement path");
        BlockPos blockedExit = blockedMain.relative(level.getBlockState(blockedMain).getValue(TentBlock.FACING));
        level.setBlock(blockedExit, Blocks.STONE.defaultBlockState(), 3);
        Optional<Vec3> blockedResult = Player.findRespawnPositionAndUseSpawnBlock(level, blockedMain, 0.0F, false, false);
        helper.assertTrue(blockedResult.isEmpty(),
                "an obstructed custom exit must fall through to vanilla respawn fallback instead of returning an unsafe position; observed="
                        + blockedResult);

        BlockPos incompleteMain = helper.absolutePos(new BlockPos(11, 1, 4));
        placeTentSupport(level, incompleteMain);
        helper.assertTrue(TentItem.placeAt(level, incompleteMain, Direction.EAST, true, false),
                "incomplete-tent fixture must use the registered tent placement path");
        BlockPos missingPart = incompleteMain.relative(Direction.EAST.getCounterClockWise());
        level.setBlock(missingPart, Blocks.AIR.defaultBlockState(), 3);
        Optional<Vec3> incompleteResult = Player.findRespawnPositionAndUseSpawnBlock(level, incompleteMain, 0.0F, false, false);
        helper.assertTrue(incompleteResult.isEmpty(),
                "a missing tent part must not remain a custom spawn anchor; observed=" + incompleteResult);

        Optional<Vec3> forcedResult = Player.findRespawnPositionAndUseSpawnBlock(level, blockedMain, 0.0F, true, false);
        helper.assertTrue(forcedResult.isEmpty(),
                "forced spawns must retain vanilla resolution and must not use the tent custom resolver; observed="
                        + forcedResult);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void registeredBedAndCoffinRespawnControlsRemainResolvable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        level.setDayTime(18_000L);
        helper.runAfterDelay(2, () -> {
            BlockPos bedFoot = helper.absolutePos(new BlockPos(4, 1, 4));
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlock(bedFoot.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                }
            }
            level.setBlock(bedFoot, Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
            level.setBlock(bedFoot.north(), Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
            ServerPlayer bedHunter = mockSurvivalPlayer(helper, bedFoot.getX() + 1.5D, bedFoot.getY(), bedFoot.getZ() + 0.5D);
            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(bedHunter)
                            .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                    "ordinary-bed control must use a registered Survival Hunter");
            BlockHitResult bedHit = new BlockHitResult(Vec3.atCenterOf(bedFoot), Direction.UP, bedFoot, false);
            Blocks.RED_BED.use(level.getBlockState(bedFoot), level, bedFoot, bedHunter,
                    InteractionHand.MAIN_HAND, bedHit);
            helper.assertTrue(bedHunter.isSleeping() && !bedHunter.isRespawnForced(),
                    "ordinary bed must store a non-forced saved point through its production interaction");
            BlockPos bedSavedPos = bedHunter.getRespawnPosition();
            bedHunter.stopSleeping();
            Optional<Vec3> bedResult = Player.findRespawnPositionAndUseSpawnBlock(
                    level, bedSavedPos, bedHunter.getRespawnAngle(), false, false);
            helper.assertTrue(bedResult.isPresent(),
                    "the actual vanilla respawn resolver must retain the ordinary-bed positive control; observed=" + bedResult);

            CoffinBlock coffin = ModBlocks.COFFIN_BLACK;
            BlockPos horizontalFoot = helper.absolutePos(new BlockPos(11, 1, 4));
            BlockState horizontalFootState = coffin.defaultBlockState()
                    .setValue(CoffinBlock.VERTICAL, false)
                    .setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.FOOT)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
            level.setBlock(horizontalFoot, horizontalFootState, 3);
            level.setBlock(horizontalFoot.east(), horizontalFootState.setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.HEAD), 3);
            Optional<Vec3> horizontalResult = Player.findRespawnPositionAndUseSpawnBlock(
                    level, horizontalFoot, 0.0F, false, false);
            Vec3 horizontalExpected = Vec3.atCenterOf(horizontalFoot);
            helper.assertTrue(horizontalResult.isPresent() && horizontalResult.get().distanceToSqr(horizontalExpected) < 1.0E-8D,
                    "the existing coffin resolver must keep horizontal center semantics; expected="
                            + horizontalExpected + " observed=" + horizontalResult);

            BlockPos verticalFoot = helper.absolutePos(new BlockPos(4, 1, 11));
            BlockState verticalFootState = coffin.defaultBlockState()
                    .setValue(CoffinBlock.VERTICAL, true)
                    .setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.FOOT)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
            level.setBlock(verticalFoot, verticalFootState, 3);
            level.setBlock(verticalFoot.above(), verticalFootState.setValue(CoffinBlock.PART, CoffinBlock.CoffinPart.HEAD), 3);
            Vec3 verticalExpected = new Vec3(verticalFoot.getX() + 0.5D, verticalFoot.getY() + 0.5D,
                    verticalFoot.getZ() + 1.5D);
            Optional<Vec3> verticalFootResult = Player.findRespawnPositionAndUseSpawnBlock(
                    level, verticalFoot, 0.0F, false, false);
            helper.assertTrue(verticalFootResult.isPresent()
                            && verticalFootResult.get().distanceToSqr(verticalExpected) < 1.0E-8D,
                    "the existing vertical coffin foot exit must remain unchanged; expected="
                            + verticalExpected + " observed=" + verticalFootResult);
            Optional<Vec3> verticalHeadResult = Player.findRespawnPositionAndUseSpawnBlock(
                    level, verticalFoot.above(), 0.0F, false, false);
            helper.assertTrue(verticalHeadResult.isPresent()
                            && verticalHeadResult.get().distanceToSqr(verticalExpected) < 1.0E-8D,
                    "the existing vertical coffin head normalization must match the foot point; expected="
                            + verticalExpected + " observed=" + verticalHeadResult);
            helper.succeed();
        });
    }

    private static void placeTentSupport(ServerLevel level, BlockPos main) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(main.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    private static BlockPos[] tentParts(ServerLevel level, BlockPos main) {
        BlockPos[] parts = new BlockPos[4];
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos candidate = main.offset(dx, 0, dz);
                BlockState state = level.getBlockState(candidate);
                if (state.getBlock() instanceof TentBlock) {
                    parts[state.getValue(TentBlock.POSITION)] = candidate;
                }
            }
        }
        return parts;
    }

    private static void useTentPart(ServerLevel level, ServerPlayer player, BlockPos clickedPart) {
        BlockState state = level.getBlockState(clickedPart);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clickedPart), Direction.UP, clickedPart, false);
        ((TentBlock) state.getBlock()).use(state, level, clickedPart, player, InteractionHand.MAIN_HAND, hit);
    }

    private static ServerPlayer mockSurvivalPlayer(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "tent-respawn-survival"));
        level.getServer().getPlayerList().placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(x, y, z);
        player.xo = x;
        player.yo = y;
        player.zo = z;
        helper.assertTrue(!player.isCreative() && !player.isSpectator()
                        && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                        && !player.getAbilities().instabuild,
                "fixture must use an actual survival-mode ServerPlayer");
        return player;
    }
}
