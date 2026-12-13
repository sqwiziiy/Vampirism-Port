package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.converted.ConvertedVillagerEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;

/** Production-Brain sensor tests for the Forge converted-villager hostile filter. */
public final class ConvertedVillagerHostilesGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_zombie", timeoutTicks = 180)
    public void convertedVillagerDoesNotRememberZombie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);

        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob zombie = createStationaryHostile(helper, level, EntityType.ZOMBIE, floor.offset(4, 1, 3));

        helper.runAfterDelay(40, () -> {
            LivingEntity hostile = converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
            helper.assertTrue(hostile != zombie,
                    "Forge's converted-villager sensor excludes the fixture zombie, but NEAREST_HOSTILE selected it: "
                            + (hostile == null ? "empty" : hostile.getType()) + " at " + converted.blockPosition());
            helper.assertTrue(zombie.isAlive() && converted.isAlive(),
                    "sensor fixture must remain alive while the registered Brain ticks");
            zombie.discard();
            converted.discard();
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_zombie_villager", timeoutTicks = 180)
    public void convertedVillagerDoesNotRememberZombieVillager(GameTestHelper helper) {
        assertExcludedHostile(helper, EntityType.ZOMBIE_VILLAGER);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_drowned", timeoutTicks = 180)
    public void convertedVillagerDoesNotRememberDrowned(GameTestHelper helper) {
        assertExcludedHostile(helper, EntityType.DROWNED);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_husk", timeoutTicks = 180)
    public void convertedVillagerDoesNotRememberHusk(GameTestHelper helper) {
        assertExcludedHostile(helper, EntityType.HUSK);
    }

    private static void assertExcludedHostile(GameTestHelper helper, EntityType<? extends Mob> type) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);
        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob hostile = createStationaryHostile(helper, level, type, floor.offset(4, 1, 3));
        helper.runAfterDelay(40, () -> {
            LivingEntity observed = converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
            helper.assertTrue(observed != hostile,
                    "Forge excludes " + type + " from converted-villager NEAREST_HOSTILE; observed "
                            + (observed == null ? "empty" : observed.getType()));
            hostile.discard();
            converted.discard();
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_vanilla_control", timeoutTicks = 180)
    public void ordinaryVillagerStillRemembersZombie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);

        Villager ordinary = EntityType.VILLAGER.create(level);
        helper.assertTrue(ordinary != null, "vanilla Villager control must be constructible");
        ordinary.setPos(floor.getX() + 2.5D, floor.getY() + 1.0D, floor.getZ() + 3.5D);
        helper.assertTrue(level.addFreshEntity(ordinary), "ordinary Villager control must join the server level");
        Mob zombie = createStationaryHostile(helper, level, EntityType.ZOMBIE, floor.offset(4, 1, 3));

        helper.runAfterDelay(40, () -> {
            LivingEntity hostile = ordinary.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
            helper.assertTrue(hostile != null && hostile.getType() == EntityType.ZOMBIE,
                    "ordinary Villager must retain vanilla zombie hostile sensing; observed "
                            + (hostile == null ? "empty" : hostile.getType()));
            zombie.discard();
            ordinary.discard();
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_pillager", timeoutTicks = 180)
    public void convertedVillagerStillRemembersPillager(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);

        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob pillager = createStationaryHostile(helper, level, EntityType.PILLAGER, floor.offset(4, 1, 3));

        helper.runAfterDelay(40, () -> {
            LivingEntity hostile = converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
            helper.assertTrue(hostile == pillager,
                    "converted-villager filter must preserve Forge's pillager threat; observed "
                            + (hostile == null ? "empty" : hostile.getType()));
            pillager.discard();
            converted.discard();
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_hostile_range", timeoutTicks = 180)
    public void convertedVillagerDoesNotRememberPillagerOutsideForgeRange(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);

        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob pillager = createStationaryHostile(helper, level, EntityType.PILLAGER, floor.offset(19, 1, 3));

        helper.runAfterDelay(40, () -> {
            LivingEntity hostile = converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null);
            helper.assertTrue(hostile != pillager,
                    "pillager beyond Forge's 15-block range must not populate NEAREST_HOSTILE; observed "
                            + (hostile == null ? "empty" : hostile.getType()));
            pillager.discard();
            converted.discard();
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_zombie_target_control", timeoutTicks = 220)
    public void zombieIgnoreConfigKeepsConvertedVillagerUnpanickedButTargetsOrdinary(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);
        helper.assertTrue(level.getDifficulty() == net.minecraft.world.Difficulty.NORMAL,
                "zombie target control requires the isolated test server's Normal difficulty");
        helper.assertTrue(VampirismConfig.SERVER.zombieIgnoreVampire.get(),
                "the fresh test configuration must retain Forge's default zombieIgnoreVampire=true");

        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob firstZombie = createAiZombie(helper, level, floor.offset(4, 1, 3));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(firstZombie.getTarget() != converted,
                    "Forge's default zombieIgnoreVampire policy must keep zombie target selection off converted villagers");
            helper.assertTrue(converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) != firstZombie,
                    "a zombie ignored as a target must also be excluded from converted-villager hostile memory");
            helper.assertTrue(converted.getBrain().getActiveNonCoreActivity().orElse(null) != Activity.PANIC,
                    "zombie-only proximity must not trigger converted-villager panic without hurt or hostile memory");
            firstZombie.discard();
            converted.discard();

            Villager ordinary = EntityType.VILLAGER.create(level);
            helper.assertTrue(ordinary != null, "vanilla target-selection control must be constructible");
            ordinary.setPos(floor.getX() + 2.5D, floor.getY() + 1.0D, floor.getZ() + 3.5D);
            helper.assertTrue(level.addFreshEntity(ordinary), "ordinary Villager target control must join the server level");
            Mob controlZombie = createAiZombie(helper, level, floor.offset(4, 1, 3));
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(controlZombie.getTarget() == ordinary,
                        "the vanilla zombie goal must still target an ordinary Villager under the same config");
                controlZombie.discard();
                ordinary.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_allowed_threat_panic", timeoutTicks = 180)
    public void allowedPillagerDamageKeepsHurtMemoryAndPanic(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);
        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(2, 1, 3));
        Mob pillager = createStationaryHostile(helper, level, EntityType.PILLAGER, floor.offset(4, 1, 3));

        helper.assertTrue(converted.hurt(level.damageSources().mobAttack(pillager), 1.0F),
                "fixture must deliver real production damage from an allowed hostile");
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(converted.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == pillager,
                    "allowed pillager remains the production nearest-hostile memory");
            helper.assertTrue(converted.getBrain().getMemory(MemoryModuleType.HURT_BY_ENTITY).orElse(null) == pillager,
                    "real incoming damage must retain vanilla HURT_BY_ENTITY sensing");
            helper.assertTrue(converted.getBrain().getActiveNonCoreActivity().orElse(null) == Activity.PANIC,
                    "the zombie-only filter must not suppress panic from an allowed hostile and actual damage");
            pillager.discard();
            converted.discard();
            helper.succeed();
        });
    }

    private static ConvertedVillagerEntity createConverted(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ConvertedVillagerEntity converted = ModEntities.VILLAGER_CONVERTED.create(level);
        helper.assertTrue(converted != null, "registered vampirism:villager_converted must create a real entity");
        converted.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(level.addFreshEntity(converted), "converted-villager fixture must enter the ticking level");
        return converted;
    }

    private static Mob createStationaryHostile(GameTestHelper helper, ServerLevel level,
                                               EntityType<? extends Mob> type, BlockPos pos) {
        Mob hostile = type.create(level);
        helper.assertTrue(hostile != null, "registered vanilla hostile " + type + " must be constructible");
        // This is a sensor-only fixture: the converted villager Brain remains fully active and scans normally.
        // Keeping the observed entity in place isolates the hostile-map/range contract from combat behavior.
        hostile.setNoAi(true);
        hostile.setPersistenceRequired();
        hostile.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(level.addFreshEntity(hostile), "hostile sensor fixture must join the ticking level");
        return hostile;
    }

    private static Mob createAiZombie(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        Mob zombie = EntityType.ZOMBIE.create(level);
        helper.assertTrue(zombie != null, "registered Zombie must be constructible with its normal target goals");
        zombie.setPersistenceRequired();
        zombie.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(level.addFreshEntity(zombie), "normal-AI zombie must join the server level");
        return zombie;
    }

    private static BlockPos prepareFloor(GameTestHelper helper, ServerLevel level) {
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 22; x++) {
            for (int z = 0; z <= 7; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(floor.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        return floor;
    }
}
