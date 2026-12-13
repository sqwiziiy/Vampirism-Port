package de.teamlapen.vampirism.gametest;

import com.mojang.authlib.GameProfile;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.blocks.AlchemyTableBlock;
import de.teamlapen.vampirism.blocks.CrossBlock;
import de.teamlapen.vampirism.blocks.ThroneBlock;
import de.teamlapen.vampirism.blocks.TentBlock;
import de.teamlapen.vampirism.blocks.VampirismBlock;
import de.teamlapen.vampirism.blocks.VampirismHorizontalBlock;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.items.TentItem;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.AreaParticleCloudEntity;
import de.teamlapen.vampirism.entity.hunter.DummyHunterTrainerEntity;
import de.teamlapen.vampirism.entity.hunter.HunterTrainerEntity;
import de.teamlapen.vampirism.entity.player.vampire.actions.TeleportVampireAction;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.sit.SitEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/** Production callback fixtures for the remaining entity mechanics. */
public final class EntityMechanicsGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void f58EntityRegistrationsMatchForgeIdsCategoriesAndTracking(GameTestHelper helper) {
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.HUNTER_TRAINER_DUMMY)
                        .equals(new net.minecraft.resources.ResourceLocation("vampirism", "hunter_trainer_dummy"))
                        && ModEntities.HUNTER_TRAINER_DUMMY.getCategory() == MobCategory.MISC
                        && ModEntities.HUNTER_TRAINER_DUMMY.clientTrackingRange() == 80
                        && ModEntities.HUNTER_TRAINER_DUMMY.updateInterval() == 1,
                "the registered dummy trainer must keep Forge id/category/tracking; observed id="
                        + BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.HUNTER_TRAINER_DUMMY)
                        + " category=" + ModEntities.HUNTER_TRAINER_DUMMY.getCategory()
                        + " range=" + ModEntities.HUNTER_TRAINER_DUMMY.clientTrackingRange()
                        + " interval=" + ModEntities.HUNTER_TRAINER_DUMMY.updateInterval());
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.SIT)
                        .equals(new net.minecraft.resources.ResourceLocation("vampirism", "dummy_sit_entity"))
                        && ModEntities.SIT.getCategory() == MobCategory.MISC
                        && ModEntities.SIT.clientTrackingRange() == 80
                        && ModEntities.SIT.updateInterval() == 1
                        && !ModEntities.SIT.canSummon(),
                "the seat entity must keep the Forge id, MISC category, effective 80/1 tracking, and non-summonable flag");
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.PARTICLE_CLOUD)
                        .equals(new net.minecraft.resources.ResourceLocation("vampirism", "particle_cloud"))
                        && ModEntities.PARTICLE_CLOUD.getCategory() == MobCategory.MISC
                        && ModEntities.PARTICLE_CLOUD.clientTrackingRange() == 80
                        && ModEntities.PARTICLE_CLOUD.updateInterval() == 1
                        && !ModEntities.PARTICLE_CLOUD.canSummon()
                        && ModEntities.PARTICLE_CLOUD.fireImmune(),
                "the particle cloud must keep its Forge id/category/tracking and non-summonable fire-immune flags");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void thronePlacementCreatesForgeStyleUpperPartAndOnlyMainPartRenders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos throne = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(throne.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(throne, ModBlocks.THRONE.defaultBlockState().setValue(ThroneBlock.FACING, Direction.WEST), 3);
        ModBlocks.THRONE.setPlacedBy(level, throne, level.getBlockState(throne), null, ItemStack.EMPTY);

        BlockState main = level.getBlockState(throne);
        BlockState sub = level.getBlockState(throne.above());
        helper.assertTrue(main.getValue(ThroneBlock.PART) == ThroneBlock.Part.MAIN
                        && sub.getBlock() == ModBlocks.THRONE
                        && sub.getValue(ThroneBlock.PART) == ThroneBlock.Part.SUB
                        && sub.getValue(ThroneBlock.FACING) == Direction.WEST,
                "placing the throne must create its vertical sub-part with the same facing");
        helper.assertTrue(ModBlocks.THRONE.getRenderShape(main) == net.minecraft.world.level.block.RenderShape.MODEL
                        && ModBlocks.THRONE.getRenderShape(sub) == net.minecraft.world.level.block.RenderShape.INVISIBLE,
                "Forge renders only the main throne block; the upper state must not duplicate the model");
        helper.assertTrue(main.rotate(Rotation.CLOCKWISE_90).getValue(ThroneBlock.FACING) == Direction.NORTH
                        && main.rotate(Rotation.CLOCKWISE_90).getValue(ThroneBlock.PART) == ThroneBlock.Part.MAIN
                        && sub.rotate(Rotation.CLOCKWISE_90).getValue(ThroneBlock.FACING) == Direction.NORTH
                        && sub.rotate(Rotation.CLOCKWISE_90).getValue(ThroneBlock.PART) == ThroneBlock.Part.SUB,
                "rotating either throne half must preserve its part and update the shared facing like Forge");
        helper.assertTrue(main.getMapColor(level, throne) == net.minecraft.world.level.material.MapColor.WOOD
                        && main.getPistonPushReaction() == net.minecraft.world.level.material.PushReaction.DESTROY,
                "throne material and piston behavior must retain the Forge block properties");
        helper.assertTrue(ModBlocks.THRONE.getShape(main, level, throne, net.minecraft.world.phys.shapes.CollisionContext.empty())
                        != net.minecraft.world.phys.shapes.Shapes.block(),
                "throne collision must use the source's rotated chair geometry instead of a full cube");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void vampireRackAndAlchemyTableUseForgeShapesAcrossFacings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState rack = ModBlocks.VAMPIRE_RACK.defaultBlockState().setValue(VampirismHorizontalBlock.FACING, facing);
            helper.assertTrue(ModBlocks.VAMPIRE_RACK.getShape(rack, level, pos,
                            net.minecraft.world.phys.shapes.CollisionContext.empty())
                            != net.minecraft.world.phys.shapes.Shapes.block(),
                    "vampire rack selection/collision must use Forge's thin oriented shape for " + facing);
            BlockState table = ModBlocks.ALCHEMY_TABLE.defaultBlockState().setValue(AlchemyTableBlock.FACING, facing);
            var firstTableShape = ModBlocks.ALCHEMY_TABLE.getShape(table, level, pos,
                    net.minecraft.world.phys.shapes.CollisionContext.empty());
            var repeatedTableShape = ModBlocks.ALCHEMY_TABLE.getShape(table, level, pos,
                    net.minecraft.world.phys.shapes.CollisionContext.empty());
            helper.assertTrue(firstTableShape == repeatedTableShape,
                    "alchemy table shape must be cached by facing instead of rotated for each query: " + facing);
            helper.assertTrue(firstTableShape
                            != net.minecraft.world.phys.shapes.Shapes.block(),
                    "alchemy table selection/collision must use Forge's compound shape for " + facing);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void hunterTentUseMatchesBedSleepAcrossAllFourParts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        BlockPos eligibilityTent = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertTrue(TentItem.placeAt(level, eligibilityTent, Direction.NORTH, true, false),
                "the faction/time control tent must use the production placement path");
        ServerPlayer ineligible = mockSurvivalPlayer(helper, eligibilityTent.getX() + 1.5D,
                eligibilityTent.getY(), eligibilityTent.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(ineligible)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the negative faction control must be a registered Vampire");
        level.setDayTime(18_000L);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!level.isDay(), "the faction control must run at night");
            BlockPos part = eligibilityTent.west();
            BlockState state = level.getBlockState(part);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(part), Direction.UP, part, false);
            ((TentBlock) state.getBlock()).use(state, level, part, ineligible,
                    InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(!ineligible.isSleeping(), "a non-Hunter must not enter tent sleep at night");

            level.setDayTime(6_000L);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(level.isDay(), "the daytime control must run after sky brightness updates");
                ServerPlayer daytimeHunter = mockSurvivalPlayer(helper, eligibilityTent.getX() + 1.5D,
                        eligibilityTent.getY(), eligibilityTent.getZ() + 0.5D);
                helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(daytimeHunter)
                                .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                        "the daytime negative control must be a registered Hunter");
                useTentPart(level, daytimeHunter, eligibilityTent);
                helper.assertTrue(!daytimeHunter.isSleeping(), "a Hunter must not sleep in a tent during daytime");

                level.setDayTime(18_000L);
                helper.runAfterDelay(2, () -> runTentSleepScenario(helper, level));
            });
        });
    }

    private static void runTentSleepScenario(GameTestHelper helper, ServerLevel level) {
        helper.assertTrue(!level.isDay(), "sleep scenario must execute after night sky brightness is applied");
        BlockPos bed = helper.absolutePos(new BlockPos(8, 1, 4));
        for (Monster monster : level.getEntitiesOfClass(Monster.class, new AABB(bed).inflate(16.0D))) {
            monster.discard();
        }
        level.setBlock(bed, Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        level.setBlock(bed.north(), Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
        ServerPlayer control = mockSurvivalPlayer(helper, bed.getX() + 1.5D, bed.getY(), bed.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(control)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "vanilla bed positive control must use the same Hunter fixture");
        BlockHitResult bedHit = new BlockHitResult(Vec3.atCenterOf(bed), Direction.UP, bed, false);
        Blocks.RED_BED.use(level.getBlockState(bed), level, bed, control, InteractionHand.MAIN_HAND, bedHit);
        helper.assertTrue(control.isSleeping(), "vanilla bed positive control must enter sleep at night; time="
                + level.getDayTime() + " isDay=" + level.isDay() + " mode="
                + control.gameMode.getGameModeForPlayer());
        helper.assertTrue(level.getEntitiesOfClass(Monster.class, new AABB(bed).inflate(16.0D)).isEmpty(),
                "the bounded sleep fixture must have no nearby hostiles");
        control.stopSleeping();

        BlockPos safetyBed = helper.absolutePos(new BlockPos(12, 1, 16));
        level.setBlock(safetyBed, Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        level.setBlock(safetyBed.north(), Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        Monster bedHostile = EntityType.ZOMBIE.create(level);
        helper.assertTrue(bedHostile != null, "the matched hostile-safety control must create a vanilla zombie");
        BlockPos safetyBedSleepPos = safetyBed.north();
        bedHostile.moveTo(safetyBedSleepPos.getX() + 2.0D, safetyBedSleepPos.getY(), safetyBedSleepPos.getZ() + 1.0D,
                0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(bedHostile), "the matched hostile-safety zombie must enter the test world");
        ServerPlayer safetyBedHunter = mockSurvivalPlayer(helper, safetyBedSleepPos.getX() + 1.5D,
                safetyBedSleepPos.getY(), safetyBedSleepPos.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(safetyBedHunter)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "the vanilla-bed hostile control must be a registered Hunter");
        bedHostile.setTarget(safetyBedHunter);
        AABB safetyBedQuery = vanillaRestQuery(safetyBedSleepPos);
        helper.assertTrue(!safetyBedHunter.isCreative() && !safetyBedHunter.isSpectator()
                        && safetyBedHunter.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                        && !safetyBedHunter.getAbilities().instabuild,
                "the hostile control must use an actual survival-mode ServerPlayer");
        helper.assertTrue(bedHostile.isAlive() && bedHostile.getTarget() == safetyBedHunter
                        && bedHostile.distanceToSqr(safetyBedHunter) <= 64.0D
                        && bedHostile.isPreventingPlayerRest(safetyBedHunter)
                        && level.getEntitiesOfClass(Monster.class, safetyBedQuery,
                                monster -> monster.isPreventingPlayerRest(safetyBedHunter)).contains(bedHostile),
                "vanilla's exact hostile predicate/query must match before the bed use; query="
                        + safetyBedQuery + " zombie=" + bedHostile.position() + " hunter=" + safetyBedHunter.position());
        BlockHitResult safetyBedHit = new BlockHitResult(Vec3.atCenterOf(safetyBed), Direction.UP,
                safetyBed, false);
        Blocks.RED_BED.use(level.getBlockState(safetyBed), level, safetyBed, safetyBedHunter,
                InteractionHand.MAIN_HAND, safetyBedHit);
        helper.assertTrue(!safetyBedHunter.isSleeping()
                        && !level.getBlockState(safetyBed).getValue(BlockStateProperties.OCCUPIED),
                "a survival Hunter must be denied by an actual rest-preventing hostile at an ordinary bed");

        ServerPlayer creativeControl = mockPlayer(helper, safetyBedSleepPos.getX() + 1.5D,
                safetyBedSleepPos.getY(), safetyBedSleepPos.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(creativeControl)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1)
                        && creativeControl.isCreative(),
                "the hostile creative control must use the GameTest helper's creative mock player");
        bedHostile.setTarget(creativeControl);
        helper.assertTrue(bedHostile.isPreventingPlayerRest(creativeControl)
                        && level.getEntitiesOfClass(Monster.class, safetyBedQuery,
                                monster -> monster.isPreventingPlayerRest(creativeControl)).contains(bedHostile),
                "the creative control must retain the same actual rest-preventing zombie");
        Blocks.RED_BED.use(level.getBlockState(safetyBed), level, safetyBed, creativeControl,
                InteractionHand.MAIN_HAND, safetyBedHit);
        helper.assertTrue(creativeControl.isSleeping(),
                "vanilla's creative-mode hostile-scan exemption must match the pinned sleep contract");
        creativeControl.stopSleeping();
        bedHostile.discard();

        BlockPos safetyTent = helper.absolutePos(new BlockPos(12, 1, 4));
        helper.assertTrue(TentItem.placeAt(level, safetyTent, Direction.NORTH, true, false),
                "the matched hostile-safety control tent must use production placement");
        Monster tentHostile = EntityType.ZOMBIE.create(level);
        Monster hostile = tentHostile;
        helper.assertTrue(hostile != null, "the tent hostile-safety control must create a vanilla zombie");
        hostile.moveTo(safetyTent.getX() + 2.0D, safetyTent.getY(), safetyTent.getZ() + 1.0D,
                0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(hostile), "the tent hostile-safety zombie must enter the test world");
        ServerPlayer safetyHunter = mockSurvivalPlayer(helper, safetyTent.getX() + 1.5D,
                safetyTent.getY(), safetyTent.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(safetyHunter)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "the tent hostile-safety control must use a registered Hunter");
        hostile.setTarget(safetyHunter);
        AABB safetyTentQuery = vanillaRestQuery(safetyTent);
        helper.assertTrue(!safetyHunter.isCreative() && !safetyHunter.isSpectator()
                        && safetyHunter.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                        && !safetyHunter.getAbilities().instabuild,
                "the tent hostile control must use an actual survival-mode ServerPlayer");
        helper.assertTrue(hostile.isAlive() && hostile.getTarget() == safetyHunter
                        && hostile.distanceToSqr(safetyHunter) <= 64.0D
                        && hostile.isPreventingPlayerRest(safetyHunter)
                        && level.getEntitiesOfClass(Monster.class, safetyTentQuery,
                                monster -> monster.isPreventingPlayerRest(safetyHunter)).contains(hostile),
                "the exact vanilla hostile predicate/query must match before tent use; query="
                        + safetyTentQuery + " zombie=" + hostile.position() + " hunter=" + safetyHunter.position());
        useTentPart(level, safetyHunter, safetyTent);
        helper.assertTrue(!safetyHunter.isSleeping()
                        && java.util.Arrays.stream(new BlockPos[]{safetyTent, safetyTent.north(),
                                safetyTent.west(), safetyTent.north().west()})
                        .filter(pos -> level.getBlockState(pos).getBlock() instanceof TentBlock)
                        .noneMatch(pos -> level.getBlockState(pos).getValue(BlockStateProperties.OCCUPIED)),
                "a survival Hunter must be denied by the same rest-preventing hostile at a tent");
        hostile.discard();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);

        BlockPos obstructionTent = helper.absolutePos(new BlockPos(16, 1, 4));
        helper.assertTrue(TentItem.placeAt(level, obstructionTent, Direction.NORTH, true, false),
                "the obstruction control tent must use production placement");
        level.setBlock(obstructionTent.above(), Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer obstructedHunter = mockSurvivalPlayer(helper, obstructionTent.getX() + 1.5D,
                obstructionTent.getY(), obstructionTent.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(obstructedHunter)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "the obstruction control must use a registered Hunter");
        useTentPart(level, obstructedHunter, obstructionTent);
        helper.assertTrue(!obstructedHunter.isSleeping(), "an obstructed tent must retain vanilla bed rejection");
        level.setBlock(obstructionTent.above(), Blocks.AIR.defaultBlockState(), 3);

        int facingIndex = 0;
        for (Direction placementFacing : Direction.Plane.HORIZONTAL) {
            BlockPos main = helper.absolutePos(new BlockPos(24 + facingIndex * 7, 1, 4));
            helper.assertTrue(TentItem.placeAt(level, main, placementFacing, true, false),
                    "the four-part test tent must use the production layout for " + placementFacing);
            BlockPos[] parts = new BlockPos[4];
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos candidate = main.offset(dx, 0, dz);
                    BlockState candidateState = level.getBlockState(candidate);
                    if (candidateState.getBlock() instanceof TentBlock) {
                        parts[candidateState.getValue(TentBlock.POSITION)] = candidate;
                    }
                }
            }
            helper.assertTrue(java.util.Arrays.stream(parts).allMatch(java.util.Objects::nonNull),
                    "production placement must expose all four indexed tent parts for " + placementFacing);
            helper.assertTrue(level.getBlockState(main).getValue(TentBlock.FACING) == placementFacing.getOpposite(),
                    "the canonical part must retain Forge placement facing semantics for " + placementFacing);

            for (int part = 0; part < parts.length; part++) {
                BlockPos clickedPart = parts[part];
                ServerPlayer hunter = mockSurvivalPlayer(helper, main.getX() + 1.5D, main.getY(), main.getZ() + 0.5D);
                helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(hunter)
                                .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                        "sleep fixture must be a registered Hunter");
                useTentPart(level, hunter, clickedPart);
                helper.assertTrue(hunter.isSleeping() && hunter.getSleepingPos().filter(main::equals).isPresent(),
                        "using part " + part + " facing " + placementFacing
                                + " must sleep at the canonical main position; sleeping=" + hunter.isSleeping()
                                + " sleepingPos=" + hunter.getSleepingPos());
                helper.assertTrue(hunter.getRespawnPosition().equals(main)
                                && hunter.getRespawnDimension().equals(level.dimension()),
                        "successful tent sleep must save the canonical respawn point and dimension");
                helper.assertTrue(java.util.Arrays.stream(parts).allMatch(tentPart ->
                                level.getBlockState(tentPart).getValue(
                                        net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED)),
                        "successful sleep must mark all four parts occupied");

                ServerPlayer secondHunter = mockSurvivalPlayer(helper, main.getX() + 1.5D, main.getY(), main.getZ() + 0.5D);
                helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(secondHunter)
                                .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                        "occupancy control must be a registered Hunter");
                useTentPart(level, secondHunter, parts[(part + 1) % parts.length]);
                helper.assertTrue(!secondHunter.isSleeping(), "an occupied tent must reject a second sleeper");

                hunter.stopSleeping();
                helper.assertTrue(java.util.Arrays.stream(parts).allMatch(tentPart ->
                                !level.getBlockState(tentPart).getValue(
                                        net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED)),
                        "waking must clear occupied state across all four parts");
            }
            facingIndex++;
        }
        helper.succeed();
    }

    private static void useTentPart(ServerLevel level, ServerPlayer player, BlockPos clickedPart) {
        BlockState state = level.getBlockState(clickedPart);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clickedPart), Direction.UP, clickedPart, false);
        ((TentBlock) state.getBlock()).use(state, level, clickedPart, player, InteractionHand.MAIN_HAND, hit);
    }

    private static AABB vanillaRestQuery(BlockPos sleepingPos) {
        Vec3 center = Vec3.atBottomCenterOf(sleepingPos);
        return new AABB(center.x - 8.0D, center.y - 5.0D, center.z - 8.0D,
                center.x + 8.0D, center.y + 5.0D, center.z + 8.0D);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void crossPlacesTwoForgeShapedBlocksAndRemovesItsPartner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockState main = ModBlocks.CROSS.defaultBlockState().setValue(CrossBlock.FACING, Direction.EAST);
        level.setBlock(pos, main, 3);
        ModBlocks.CROSS.setPlacedBy(level, pos, main, null, ItemStack.EMPTY);
        BlockState sub = level.getBlockState(pos.above());
        helper.assertTrue(sub.getBlock() == ModBlocks.CROSS
                        && sub.getValue(CrossBlock.PART) == CrossBlock.Part.SUB
                        && sub.getValue(CrossBlock.FACING) == Direction.EAST
                        && ModBlocks.CROSS.getRenderShape(sub) == net.minecraft.world.level.block.RenderShape.INVISIBLE,
                "the cross must create an invisible upper part with the shared facing");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (CrossBlock.Part part : CrossBlock.Part.values()) {
                BlockState state = main.setValue(CrossBlock.FACING, facing).setValue(CrossBlock.PART, part);
                helper.assertTrue(ModBlocks.CROSS.getShape(state, level, pos,
                                net.minecraft.world.phys.shapes.CollisionContext.empty())
                                != net.minecraft.world.phys.shapes.Shapes.block(),
                        "each cross half/facing must use the corresponding Forge shape: " + part + "/" + facing);
            }
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(pos.above()).isAir(),
                "removing the main cross part must remove its upper partner without phantom collision");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void motherWinAdvancementRequiresTheRegisteredProductionTrigger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Advancement advancement = level.getServer().getAdvancements().getAdvancement(
                new net.minecraft.resources.ResourceLocation("vampirism", "hunter/kill_mother"));
        helper.assertTrue(advancement != null, "Forge hunter/kill_mother advancement must be loaded");
        ServerPlayer winner = helper.makeMockServerPlayerInLevel();
        ServerPlayer control = helper.makeMockServerPlayerInLevel();
        winner.getAdvancements().award(advancement, "main");
        control.getAdvancements().award(advancement, "main");
        helper.assertTrue(!winner.getAdvancements().getOrStartProgress(advancement).isDone(),
                "the faction/level criterion alone must not award the Mother victory advancement");
        ModAdvancements.TRIGGER_MOTHER_WIN.trigger(winner);
        helper.assertTrue(winner.getAdvancements().getOrStartProgress(advancement).isDone()
                        && !control.getAdvancements().getOrStartProgress(advancement).isDone(),
                "only a player receiving the registered Mother win trigger must complete this advancement");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void forgeDecorativeBlocksExposeTheLocalizedDecorativeTooltipComponent(GameTestHelper helper) {
        List<Block> decorative = List.of(ModBlocks.CROSS, ModBlocks.TOMBSTONE1, ModBlocks.TOMBSTONE2,
                ModBlocks.TOMBSTONE3, ModBlocks.GRAVE_CAGE, ModBlocks.VAMPIRE_RACK, ModBlocks.THRONE);
        for (Block block : decorative) {
            helper.assertTrue(block instanceof VampirismBlock, "decorative block must use shared tooltip provider: " + block);
            List<Component> tooltip = new java.util.ArrayList<>();
            block.appendHoverText(new ItemStack(block), null, tooltip, TooltipFlag.NORMAL);
            helper.assertTrue(tooltip.stream().anyMatch(component -> component.getContents() instanceof TranslatableContents contents
                            && contents.getKey().equals("text.vampirism.decorative_only")
                            && component.getStyle().getColor() != null),
                    "Forge-marked block must supply the gray localized decorative label: " + block);
        }
        List<Component> control = new java.util.ArrayList<>();
        ModBlocks.DARK_SPRUCE_PLANKS.appendHoverText(new ItemStack(ModBlocks.DARK_SPRUCE_PLANKS), null, control, TooltipFlag.NORMAL);
        helper.assertTrue(control.stream().noneMatch(component -> component.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals("text.vampirism.decorative_only")),
                "unmarked blocks must not receive the decorative-only label");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void throneUseMatchesFaceHandSneakAndMainHandRules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos throne = placeThrone(helper, new BlockPos(3, 1, 3));
        ServerPlayer player = mockPlayer(helper, throne.getX() + 2.5D, throne.getY() + 1.0D, throne.getZ() + 0.5D);

        useThrone(level, player, throne, Direction.NORTH, InteractionHand.MAIN_HAND);
        helper.assertTrue(SitEntity.at(level, throne).isEmpty(),
                "a side other than UP or the facing-opposite side must not seat the player");

        InteractionResult offhand = useThrone(level, player, throne, Direction.SOUTH, InteractionHand.OFF_HAND);
        helper.assertTrue(offhand == InteractionResult.SUCCESS && player.getVehicle() instanceof SitEntity,
                "Forge accepts a valid throne face from either hand when the main hand is empty");
        player.stopRiding();

        player.setShiftKeyDown(true);
        useThrone(level, player, throne, Direction.UP, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        helper.assertTrue(player.getVehicle() == null && SitEntity.at(level, throne).isEmpty(),
                "sneaking must refuse seating and leave no seat entity");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        useThrone(level, player, throne, Direction.UP, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getVehicle() == null && SitEntity.at(level, throne).isEmpty(),
                "an occupied main hand must refuse seating even when the offhand is used");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        useThrone(level, player, throne.above(), Direction.SOUTH, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getVehicle() instanceof SitEntity && SitEntity.at(level, throne).size() == 1,
                "the upper part's Forge-facing interaction must seat at the main block position");
        player.stopRiding();
        helper.assertTrue(SitEntity.at(level, throne).isEmpty(),
                "leaving a seat created from the upper half must clean up at the main position");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void throneSeatHasOnePassengerAndCleansUpOnDismountAndRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos throne = placeThrone(helper, new BlockPos(3, 1, 3));
        ServerPlayer first = mockPlayer(helper, throne.getX() + 2.5D, throne.getY() + 1.0D, throne.getZ() + 0.5D);
        ServerPlayer second = mockPlayer(helper, throne.getX() + 2.5D, throne.getY() + 1.0D, throne.getZ() + 0.5D);
        BlockPos savedLanding = BlockPos.containing(first.getX(), first.getY() - 1.0D, first.getZ());
        level.setBlock(savedLanding, Blocks.STONE.defaultBlockState(), 3);

        useThrone(level, first, throne, Direction.UP, InteractionHand.MAIN_HAND);
        helper.assertTrue(first.getVehicle() instanceof SitEntity && SitEntity.at(level, throne).size() == 1,
                "valid use must create one registered seat and establish the real vehicle relation");
        SitEntity seat = (SitEntity) first.getVehicle();
        Vec3 savedDismount = seat.getPlayerPosition();
        CompoundSnapshot snapshot = CompoundSnapshot.capture(seat);

        useThrone(level, first, throne, Direction.UP, InteractionHand.MAIN_HAND);
        useThrone(level, second, throne, Direction.UP, InteractionHand.MAIN_HAND);
        helper.assertTrue(SitEntity.at(level, throne).size() == 1 && first.getVehicle() == seat
                        && second.getVehicle() == null && seat.getPassengers().size() == 1,
                "repeat use and a second player must not create or steal the single occupied seat");
        helper.assertTrue(snapshot.hasSavedPosition() && savedDismount != null,
                "the seat must persist the rider's original return position in its normal entity save data");

        first.stopRiding();
        helper.assertTrue(first.getVehicle() == null && SitEntity.at(level, throne).isEmpty()
                        && first.position().distanceTo(savedDismount) < 0.01D,
                "normal dismount must return to the saved location and remove the temporary seat");

        useThrone(level, second, throne, Direction.UP, InteractionHand.MAIN_HAND);
        helper.assertTrue(second.getVehicle() instanceof SitEntity && SitEntity.at(level, throne).size() == 1,
                "another player may use the throne after the prior seat is released");
        level.setBlock(throne.above(), Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(second.getVehicle() == null && SitEntity.at(level, throne).isEmpty()
                        && level.getBlockState(throne).isAir(),
                "breaking the upper half must remove its main half and eject/clean up the seat");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 240)
    public void successfulVillageOwnershipTransitionsSwapOnlyInAreaTrainers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos totemPos = prepareValidTotemVillage(helper);
        TotemBlockEntity initialTotem = (TotemBlockEntity) level.getBlockEntity(totemPos);
        helper.assertTrue(initialTotem != null, "valid totem fixture must have its production block entity");

        HunterTrainerEntity inside = ModEntities.HUNTER_TRAINER.create(level);
        helper.assertTrue(inside != null, "registered regular Hunter trainer must exist");
        inside.setNoAi(true);
        inside.setPos(totemPos.getX() + 2.5D, totemPos.getY() - 1.0D, totemPos.getZ() + 2.5D);
        inside.setCustomName(Component.literal("F58 capture trainer"));
        inside.setCustomNameVisible(true);
        inside.setHealth(173.0F);
        inside.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        inside.setHome(new AABB(totemPos).inflate(6.0D));
        helper.assertTrue(level.addFreshEntity(inside), "regular trainer fixture must be added to the server level");

        helper.runAfterDelay(25, () -> {
            TotemBlockEntity totem = (TotemBlockEntity) level.getBlockEntity(totemPos);
            boolean villageReady = totem != null && totem.isComplete() && totem.isInsideVillage()
                    && !totem.isDisabled() && totem.hasVillagePoiSnapshot();
            List<net.minecraft.world.entity.ai.village.poi.PoiRecord> nearbyPois = level.getPoiManager()
                    .getInRange(type -> true, totemPos, 50, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                    .toList();
            java.util.Map<Integer, Integer> villageStats = de.teamlapen.vampirism.util.TotemHelper
                    .getVillageStats(new java.util.HashSet<>(nearbyPois), level);
            helper.assertTrue(villageReady,
                    "capture fixture must meet actual TotemBlockEntity POI and village preconditions; totem=" + totem
                            + (totem == null ? "" : " complete=" + totem.isComplete() + " inside="
                            + totem.isInsideVillage() + " disabled=" + totem.isDisabled() + " poiSnapshot="
                            + totem.hasVillagePoiSnapshot() + " cachedPoiCount=" + totem.getCachedVillagePoiCount()
                            + " nearbyPoiCount=" + nearbyPois.size() + " villageStats=" + villageStats));
            if (!villageReady) {
                helper.fail("production forced-ownership fixture could not schedule the Vampire capture transition");
                return;
            }
            // updateVillageArea replaces the constructor's broad fallback AABB with
            // the authoritative POI/structure bounds. Place the negative control
            // only after that production geometry has settled.
            AABB productionVillageArea = totem.getVillageArea();
            HunterTrainerEntity outside = ModEntities.HUNTER_TRAINER.create(level);
            helper.assertTrue(outside != null, "outside control trainer must be registered");
            outside.setNoAi(true);
            double outsideX = productionVillageArea.maxX + 2.5D;
            double outsideZ = totemPos.getZ() + 0.5D;
            int outsideChunkX = net.minecraft.core.BlockPos.containing(outsideX, totemPos.getY(), outsideZ).getX() >> 4;
            int outsideChunkZ = net.minecraft.core.BlockPos.containing(outsideX, totemPos.getY(), outsideZ).getZ() >> 4;
            level.setChunkForced(outsideChunkX, outsideChunkZ, true);
            level.getChunk(outsideChunkX, outsideChunkZ);
            int outsideBlockX = net.minecraft.core.BlockPos.containing(outsideX, totemPos.getY() - 2, outsideZ).getX();
            level.setBlock(new BlockPos(outsideBlockX, totemPos.getY() - 2, (int) Math.floor(outsideZ)),
                    Blocks.STONE.defaultBlockState(), 3);
            outside.setPos(outsideX, totemPos.getY() - 1.0D, outsideZ);
            helper.assertTrue(!productionVillageArea.intersects(outside.getBoundingBox()),
                    "control trainer must be outside the settled production village AABB; area="
                            + productionVillageArea + " bounds=" + outside.getBoundingBox());
            UUID outsideId = outside.getUUID();
            helper.assertTrue(level.addFreshEntity(outside), "outside control trainer must join the loaded level");

            if (!totem.setForcedFaction(de.teamlapen.vampirism.api.VReference.VAMPIRE_FACTION)) {
                helper.fail("production forced-ownership fixture could not schedule the Vampire capture transition");
                return;
            }
            helper.runAfterDelay(7, () -> {
                List<DummyHunterTrainerEntity> undercover = level.getEntitiesOfClass(DummyHunterTrainerEntity.class,
                        new AABB(totemPos).inflate(34.0D, 10.0D, 34.0D));
                helper.assertTrue(inside.isRemoved() && undercover.size() == 1,
                        "successful non-Hunter capture must replace the in-village trainer with exactly one dummy");
                DummyHunterTrainerEntity dummy = undercover.isEmpty() ? null : undercover.get(0);
                helper.assertTrue(dummy != null && Component.literal("F58 capture trainer").equals(dummy.getCustomName())
                                && Math.abs(dummy.getHealth() - 173.0F) < 0.01F
                                && dummy.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD)
                                && dummy.getHome() != null && dummy.isInvulnerable(),
                        "replacement must preserve name, health, equipment and home while applying Forge invulnerability");
                helper.assertTrue(level.getEntity(outsideId) == outside && !outside.isRemoved()
                                && outside.getType() == ModEntities.HUNTER_TRAINER,
                        "strictly outside trainer identity/type must remain unchanged; area=" + productionVillageArea
                                + " bounds=" + outside.getBoundingBox());

                TotemBlockEntity captured = (TotemBlockEntity) level.getBlockEntity(totemPos);
                helper.assertTrue(captured != null && captured.setForcedFaction(de.teamlapen.vampirism.api.VReference.HUNTER_FACTION),
                        "the same valid totem must accept its actual reverse Hunter ownership transition");
                helper.runAfterDelay(7, () -> {
                    List<HunterTrainerEntity> regular = level.getEntitiesOfClass(HunterTrainerEntity.class,
                            new AABB(totemPos).inflate(34.0D, 10.0D, 34.0D));
                    helper.assertTrue(dummy.isRemoved() && regular.size() == 1
                                    && regular.get(0).getCustomName() != null
                                    && regular.get(0).getCustomName().getString().equals("F58 capture trainer")
                                    && regular.get(0).isInvulnerable(),
                            "successful Hunter capture must restore one regular trainer without duplicate NPCs");
                    helper.assertTrue(level.getEntity(outsideId) == outside && !outside.isRemoved()
                                    && outside.getType() == ModEntities.HUNTER_TRAINER,
                            "reverse capture must still leave the strictly outside trainer untouched");
                    TotemBlockEntity current = (TotemBlockEntity) level.getBlockEntity(totemPos);
                    helper.assertTrue(current != null
                                    && !current.initiateCaptureOrIncreaseBadOmenLevel(
                                    de.teamlapen.vampirism.api.VReference.HUNTER_FACTION, 1)
                                    && level.getEntitiesOfClass(HunterTrainerEntity.class,
                                    new AABB(totemPos).inflate(34.0D, 10.0D, 34.0D)).size() == 1,
                            "same-owner capture retry must be a no-op and must not duplicate the trainer");
                    regular.get(0).discard();
                    helper.assertTrue(current.setForcedFaction(de.teamlapen.vampirism.api.VReference.VAMPIRE_FACTION),
                            "valid reverse capture must still complete when no in-area trainer exists");
                    helper.runAfterDelay(7, () -> {
                        List<HunterTrainerEntity> remainingRegular = level.getEntitiesOfClass(HunterTrainerEntity.class,
                                new AABB(totemPos).inflate(34.0D, 10.0D, 34.0D));
                        List<DummyHunterTrainerEntity> remainingDummies = level.getEntitiesOfClass(
                                DummyHunterTrainerEntity.class, new AABB(totemPos).inflate(34.0D, 10.0D, 34.0D));
                        helper.assertTrue(remainingRegular.isEmpty() && remainingDummies.isEmpty()
                                        && level.getEntity(outsideId) == outside,
                                "capture must not create a trainer when none existed, or affect the outside control");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void registeredTeleportActionCreatesOnlyTheForgeSourceCloudOnSuccess(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(source.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(source.offset(0, 1, 5), Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer player = mockPlayer(helper, source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.yRotO = 0.0F;
        player.xRotO = 0.0F;
        player.xo = player.getX();
        player.yo = player.getY();
        player.zo = player.getZ();
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        helper.assertTrue(VampireActions.TELEPORT instanceof TeleportVampireAction,
                "the production registered Vampire teleport action must be present");
        TeleportVampireAction action = (TeleportVampireAction) VampireActions.TELEPORT;

        boolean activated = action.activate(vampire, new de.teamlapen.vampirism.entity.player.actions.ActionHandler.ActivationContext());
        AABB sourceArea = new AABB(source).inflate(2.0D);
        List<AreaParticleCloudEntity> sourceClouds = level.getEntitiesOfClass(AreaParticleCloudEntity.class, sourceArea);
        BlockPos expectedTarget = source.offset(0, 2, 5);
        List<AreaParticleCloudEntity> destinationClouds = level.getEntitiesOfClass(AreaParticleCloudEntity.class,
                new AABB(expectedTarget).inflate(2.0D));

        helper.assertTrue(activated && Math.abs(player.getX() - (expectedTarget.getX() + 0.5D)) < 0.01D
                        && Math.abs(player.getY() - (expectedTarget.getY() + 0.1D)) < 0.01D
                        && Math.abs(player.getZ() - (expectedTarget.getZ() + 0.5D)) < 0.01D,
                "valid production teleport must preserve its resolved destination");
        helper.assertTrue(sourceClouds.size() == 1 && destinationClouds.isEmpty(),
                "Forge creates one cloud at the source and none at the destination");
        AreaParticleCloudEntity cloud = sourceClouds.isEmpty() ? null : sourceClouds.get(0);
        helper.assertTrue(cloud != null && Math.abs(cloud.getRadius() - 0.7F) < 0.001F
                        && Math.abs(cloud.getBbHeight() - player.getBbHeight()) < 0.01F
                        && cloud.getDuration() == 5 && Math.abs(cloud.getSpawnRate() - 15.0F) < 0.001F
                        && cloud.noPhysics,
                "cloud parameters must match Forge radius, player height, five-tick lifetime and spawn rate");
        helper.assertTrue(BuiltInRegistries.SOUND_EVENT.getKey(ModSounds.TELEPORT_AWAY).toString()
                        .equals("vampirism:fx.teleport_away")
                        && BuiltInRegistries.SOUND_EVENT.getKey(ModSounds.TELEPORT_HERE).toString()
                        .equals("vampirism:fx.teleport_here"),
                "the registered action sound events must use Forge's teleport-away and teleport-here IDs");

        helper.runAfterDelay(6, () -> {
            helper.assertTrue(level.getEntity(cloud.getUUID()) == null,
                    "temporary source cloud must discard itself after the configured five-tick duration");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void failedTeleportDoesNotCreateCloudOrMoveThePlayer(GameTestHelper helper) {
        BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
        ServerPlayer player = mockPlayer(helper, source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(-90.0F);
        player.yRotO = 0.0F;
        player.xRotO = -90.0F;
        player.xo = player.getX();
        player.yo = player.getY();
        player.zo = player.getZ();
        Vec3 before = player.position();
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        TeleportVampireAction action = (TeleportVampireAction) VampireActions.TELEPORT;

        HitResult lookingAt = UtilLib.getPlayerLookingSpot(player, VampirismConfig.BALANCE.vaTeleportMaxDistance.get());
        helper.assertTrue(lookingAt.getType() == HitResult.Type.MISS,
                "negative teleport fixture must point into open sky, observed hit=" + lookingAt);

        boolean activated = action.activate(vampire, new de.teamlapen.vampirism.entity.player.actions.ActionHandler.ActivationContext());
        helper.assertTrue(!activated && player.position().distanceTo(before) < 0.01D
                        && helper.getLevel().getEntitiesOfClass(AreaParticleCloudEntity.class,
                        new AABB(source).inflate(2.0D)).isEmpty(),
                "a ray miss must remain a failed action with no teleport cloud; activated=" + activated
                        + " moved=" + player.position().distanceTo(before));
        helper.succeed();
    }

    private static BlockPos placeThrone(GameTestHelper helper, BlockPos relativePos) {
        BlockPos pos = helper.absolutePos(relativePos);
        ServerLevel level = helper.getLevel();
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.THRONE.defaultBlockState().setValue(ThroneBlock.FACING, Direction.NORTH), 3);
        ModBlocks.THRONE.setPlacedBy(level, pos, level.getBlockState(pos), null, ItemStack.EMPTY);
        return pos;
    }

    private static ServerPlayer mockPlayer(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(x, y, z);
        player.xo = x;
        player.yo = y;
        player.zo = z;
        return player;
    }

    private static ServerPlayer mockSurvivalPlayer(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "tent-sleep-survival"));
        level.getServer().getPlayerList().placeNewPlayer(new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(x, y, z);
        player.xo = x;
        player.yo = y;
        player.zo = z;
        helper.assertTrue(!player.isCreative() && !player.isSpectator()
                        && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                        && !player.getAbilities().instabuild,
                "the survival fixture must expose survival game mode and non-instabuild abilities");
        return player;
    }

    private static InteractionResult useThrone(ServerLevel level, ServerPlayer player, BlockPos pos,
                                               Direction face, InteractionHand hand) {
        BlockState state = level.getBlockState(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        return ModBlocks.THRONE.use(state, level, pos, player, hand, hit);
    }

    private static BlockPos prepareValidTotemVillage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos top = helper.absolutePos(new BlockPos(5, 2, 5));
        for (int x = -4; x <= 10; x++) {
            for (int z = -4; z <= 10; z++) {
                level.setBlock(top.offset(x, -2, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        level.setBlock(top.below(), ModBlocks.TOTEM_BASE.defaultBlockState(), 3);
        level.setBlock(top, ModBlocks.TOTEM_TOP.defaultBlockState(), 3);
        BlockPos[] homes = {
                top.offset(-3, -1, -3), top.offset(-3, -1, 3), top.offset(3, -1, -3), top.offset(3, -1, 3)
        };
        for (BlockPos home : homes) {
            BlockState foot = Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.NORTH)
                    .setValue(BedBlock.PART, BedPart.FOOT);
            level.setBlock(home, foot, 3);
            level.setBlock(home.north(), foot.setValue(BedBlock.PART, BedPart.HEAD), 3);
        }
        level.setBlock(top.offset(-2, -1, -5), Blocks.COMPOSTER.defaultBlockState(), 3);
        level.setBlock(top.offset(2, -1, -5), Blocks.BLAST_FURNACE.defaultBlockState(), 3);
        BlockPos[] residents = {
                top.offset(-5, -1, 0), top.offset(5, -1, 0), top.offset(0, -1, -5), top.offset(0, -1, 5)
        };
        for (BlockPos residentPos : residents) {
            Villager villager = EntityType.VILLAGER.create(level);
            if (villager != null) {
                villager.setNoAi(true);
                villager.setPos(residentPos.getX() + 0.5D, residentPos.getY(), residentPos.getZ() + 0.5D);
                level.addFreshEntity(villager);
            }
        }
        return top;
    }

    private record CompoundSnapshot(boolean hasSavedPosition) {
        private static @NotNull CompoundSnapshot capture(@NotNull SitEntity seat) {
            net.minecraft.nbt.CompoundTag tag = seat.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            return new CompoundSnapshot(tag.contains("playerPosX", net.minecraft.nbt.CompoundTag.TAG_DOUBLE)
                    && tag.contains("playerPosY", net.minecraft.nbt.CompoundTag.TAG_DOUBLE)
                    && tag.contains("playerPosZ", net.minecraft.nbt.CompoundTag.TAG_DOUBLE));
        }
    }
}
