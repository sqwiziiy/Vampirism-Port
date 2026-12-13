package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.hunter.HunterBaseEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Callback-level regression tests for the normal Forge hunter-capture resident transition. */
public final class HunterCapturePopulationGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f52_hunter_capture_population", timeoutTicks = 120)
    public void hunterCaptureReplacesHalfOfFourHunters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 8; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        AABB area = new AABB(floor.getX(), floor.getY() + 1, floor.getZ(),
                floor.getX() + 12, floor.getY() + 8, floor.getZ() + 8);
        for (int i = 0; i < 4; i++) {
            HunterBaseEntity hunter = ModEntities.HUNTER.create(level);
            helper.assertTrue(hunter != null, "registered Hunter entity must be available");
            hunter.setNoAi(true);
            hunter.setPos(floor.getX() + 2.5D + i * 2.0D, floor.getY() + 1.0D, floor.getZ() + 3.5D);
            helper.assertTrue(level.addFreshEntity(hunter), "Hunter fixture must join the server level");
        }

        TotemBlockEntity.applyHunterCapturePopulation(level, area, area);

        helper.assertTrue(level.getEntitiesOfClass(HunterBaseEntity.class, area).size() == 2,
                "Forge replaces exactly half of four non-ignored Hunters");
        helper.assertTrue(level.getEntitiesOfClass(Villager.class, area).size() == 2,
                "each replaced Hunter becomes one resident Villager");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f52_hunter_capture_population", timeoutTicks = 120)
    public void hunterCaptureCreatesMinimumTwoResidentsWithoutHunters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 8; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        AABB area = new AABB(floor.getX(), floor.getY() + 1, floor.getZ(),
                floor.getX() + 12, floor.getY() + 8, floor.getZ() + 8);

        TotemBlockEntity.applyHunterCapturePopulation(level, area, area);

        helper.assertTrue(level.getEntitiesOfClass(Villager.class, area).size() == 2,
                "Forge restores the minimum of two residents even with no Hunters");
        helper.succeed();
    }
}
