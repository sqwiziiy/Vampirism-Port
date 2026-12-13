package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModVillage;
import de.teamlapen.vampirism.entity.converted.ConvertedVillagerEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

/** Schedule and refresh tests through the registered converted-villager Brain lifecycle. */
public final class ConvertedVillagerScheduleGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_schedule_lifecycle", timeoutTicks = 320)
    public void convertedVillagerProfessionRefreshSleepWakeAndScheduleMatchForge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);
        BlockPos bedFoot = floor.offset(4, 1, 4);
        BlockPos bedHead = bedFoot.relative(Direction.EAST);
        BlockPos jobSite = floor.offset(10, 1, 4);
        BlockState footState = Blocks.RED_BED.defaultBlockState()
                .setValue(BedBlock.FACING, Direction.EAST)
                .setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlock(bedFoot, footState, 3);
        level.setBlock(bedHead, footState.setValue(BedBlock.PART, BedPart.HEAD), 3);
        level.setBlock(jobSite, Blocks.COMPOSTER.defaultBlockState(), 3);
        level.setDayTime(6000L);

        ConvertedVillagerEntity converted = createConverted(helper, level, floor.offset(7, 1, 4));
        converted.setVillagerData(converted.getVillagerData().setProfession(VillagerProfession.FARMER));
        // Fixture-assist the valid HOME/JOB_SITE memories; the Brain selects REST/WORK, walks to the actual
        // bed, and invokes normal sleep/wake behavior on server ticks. This is not natural POI acquisition.
        converted.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bedHead));
        converted.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), jobSite));
        // Production lifecycle path used after profession/job-site changes; old Fabric left VILLAGER_DEFAULT here.
        converted.refreshBrain(level);
        Schedule schedule = converted.getBrain().getSchedule();
        helper.assertTrue(schedule.getActivityAt(0) == Activity.IDLE
                        && schedule.getActivityAt(10) == Activity.REST
                        && schedule.getActivityAt(11999) == Activity.REST
                        && schedule.getActivityAt(12000) == Activity.IDLE
                        && schedule.getActivityAt(13999) == Activity.IDLE
                        && schedule.getActivityAt(14000) == Activity.WORK
                        && schedule.getActivityAt(20999) == Activity.WORK
                        && schedule.getActivityAt(21000) == Activity.MEET
                        && schedule.getActivityAt(22999) == Activity.MEET
                        && schedule.getActivityAt(23000) == Activity.IDLE,
                "profession refresh must retain Forge's 10/12000/14000/21000/23000 schedule boundaries");

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(converted.getBrain().getActiveNonCoreActivity().orElse(null) == Activity.REST,
                    "adult converted villager must be in REST during daytime schedule");
            BlockState currentFoot = level.getBlockState(bedFoot);
            BlockState currentHead = level.getBlockState(bedHead);
            String sleepState = "dayTime=" + (level.getDayTime() % 24000L)
                    + " activity=" + converted.getBrain().getActiveNonCoreActivity().orElse(null)
                    + " sleeping=" + converted.isSleeping()
                    + " pos=" + converted.blockPosition()
                    + " bedFootPos=" + bedFoot + " bedHeadPos=" + bedHead
                    + " distanceToBed=" + converted.distanceToSqr(bedHead.getX() + 0.5D, bedHead.getY(), bedHead.getZ() + 0.5D)
                    + " navigationDone=" + converted.getNavigation().isDone()
                    + " navigationPath=" + converted.getNavigation().getPath()
                    + " profession=" + converted.getVillagerData().getProfession()
                    + " baby=" + converted.isBaby()
                    + " home=" + converted.getBrain().getMemory(MemoryModuleType.HOME).orElse(null)
                    + " walkTarget=" + converted.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null)
                    + " sleepingMemory=" + converted.getBrain().getMemory(MemoryModuleType.LAST_SLEPT).orElse(null)
                    + " bedFoot=" + currentFoot + " bedHead=" + currentHead
                    + " footOccupied=" + currentFoot.getValue(BedBlock.OCCUPIED)
                    + " headOccupied=" + currentHead.getValue(BedBlock.OCCUPIED);
            helper.assertTrue(converted.isSleeping(),
                    "with a valid bed and HOME fixture the registered rest behavior must enter sleep: " + sleepState);

            level.setDayTime(18000L);
            helper.runAfterDelay(100, () -> {
                long nightTime = level.getDayTime() % 24000L;
                helper.assertTrue(converted.getBrain().getActiveNonCoreActivity().orElse(null) == Activity.WORK,
                        "at night the converted Brain must leave REST and use the Forge WORK schedule; dayTime="
                                + nightTime + " scheduleActivity="
                                + converted.getBrain().getSchedule().getActivityAt((int) nightTime)
                                + " active=" + converted.getBrain().getActiveNonCoreActivity().orElse(null));
                helper.assertTrue(!converted.isSleeping(),
                        "converted villager must wake when the daytime REST window ends");
                converted.refreshBrain(level);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(converted.getBrain().getSchedule().getActivityAt(18000) == Activity.WORK
                                    && converted.getBrain().getActiveNonCoreActivity().orElse(null) == Activity.WORK,
                            "a second production Brain refresh at night must retain the converted WORK schedule");
                    converted.discard();
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_villager_brain_nbt_reload", timeoutTicks = 180)
    public void entityNbtReloadRestoresConvertedScheduleAndHostileSensor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = prepareFloor(helper, level);
        BlockPos jobSite = floor.offset(10, 1, 4);
        level.setBlock(jobSite, ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE.defaultBlockState(), 3);

        ConvertedVillagerEntity original = createConverted(helper, level, floor.offset(3, 1, 3));
        original.setVillagerData(original.getVillagerData().setProfession(ModVillage.VAMPIRE_EXPERT));
        original.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), jobSite));
        original.refreshBrain(level);
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(original.save(saved), "registered converted villager must serialize through Entity.save");
        original.discard();

        Entity reloadedEntity = EntityType.loadEntityRecursive(saved, level, entity -> entity);
        helper.assertTrue(reloadedEntity instanceof ConvertedVillagerEntity,
                "normal entity NBT load must reconstruct the registered converted-villager type");
        ConvertedVillagerEntity reloaded = (ConvertedVillagerEntity) reloadedEntity;
        helper.assertTrue(level.addFreshEntity(reloaded), "NBT-reloaded converted villager must rejoin the test level");
        Mob zombie = createStationaryZombie(helper, level, floor.offset(4, 1, 3));

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(reloaded.getBrain().getSchedule().getActivityAt(18000) == Activity.WORK,
                    "normal NBT reconstruction must reapply the converted schedule after Brain refresh");
            helper.assertTrue(reloaded.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) != zombie,
                    "reloaded Brain must retain the converted hostile filter for the fixture zombie");
            zombie.discard();
            reloaded.discard();
            helper.succeed();
        });
    }

    private static ConvertedVillagerEntity createConverted(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ConvertedVillagerEntity converted = ModEntities.VILLAGER_CONVERTED.create(level);
        helper.assertTrue(converted != null, "registered vampirism:villager_converted must create a real entity");
        converted.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(level.addFreshEntity(converted), "converted-villager Brain must tick in the server level");
        return converted;
    }

    private static BlockPos prepareFloor(GameTestHelper helper, ServerLevel level) {
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 8; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(floor.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        return floor;
    }

    private static Mob createStationaryZombie(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        Mob zombie = EntityType.ZOMBIE.create(level);
        helper.assertTrue(zombie != null, "registered Zombie must be constructible for the NBT sensor control");
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        zombie.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(level.addFreshEntity(zombie), "NBT sensor control must join the server level");
        return zombie;
    }
}
