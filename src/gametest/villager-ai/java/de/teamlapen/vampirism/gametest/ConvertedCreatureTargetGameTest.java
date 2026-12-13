package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.converted.ConvertedCowEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedSheepEntity;
import de.teamlapen.vampirism.entity.hunter.HunterBaseEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

/** Real target-selector checks for the Forge converted-creature mob exclusion. */
public final class ConvertedCreatureTargetGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f52_converted_cow_target", timeoutTicks = 120)
    public void convertedCowDoesNotAcquireFactionMobTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ConvertedCowEntity convertedCow = ModEntities.CONVERTED_COW.create(level);
        HunterBaseEntity hunter = ModEntities.HUNTER.create(level);
        assertNoHunterTarget(helper, level, convertedCow, hunter, "converted cow");
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f52_converted_sheep_target", timeoutTicks = 120)
    public void convertedSheepDoesNotAcquireFactionMobTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ConvertedSheepEntity convertedSheep = ModEntities.CONVERTED_SHEEP.create(level);
        HunterBaseEntity hunter = ModEntities.HUNTER.create(level);
        assertNoHunterTarget(helper, level, convertedSheep, hunter, "converted sheep");
    }

    private static void assertNoHunterTarget(GameTestHelper helper, ServerLevel level,
                                             Mob converted, HunterBaseEntity hunter, String label) {
        helper.assertTrue(converted != null && hunter != null,
                "the registered " + label + " and Hunter types must create real entities");
        helper.assertTrue(converted instanceof IFactionEntity factionEntity
                        && factionEntity.getFaction() == VReference.VAMPIRE_FACTION
                        && hunter.getFaction() == VReference.HUNTER_FACTION,
                "fixture must use the registered opposing Vampire/Hunter factions");

        BlockPos floor = helper.absolutePos(new BlockPos(0, 0, 0));
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 5; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        converted.setPos(floor.getX() + 3.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        hunter.setPos(floor.getX() + 7.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        hunter.setNoAi(true);
        boolean convertedAdded = level.addFreshEntity(converted);
        boolean hunterAdded = level.addFreshEntity(hunter);
        helper.assertTrue(convertedAdded && hunterAdded,
                "the converted entity and no-AI Hunter control must be loaded into the test level");

        helper.runAfterDelay(20, () -> {
            LivingEntity target = converted.getTarget();
            helper.assertTrue(target != hunter,
                    "Forge excludes mobs from converted-creature target selection; " + label
                            + " selected " + (target == null ? "no target" : target.getType())
                            + " at " + converted.blockPosition());
            helper.succeed();
        });
    }
}
