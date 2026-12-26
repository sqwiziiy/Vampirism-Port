package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class CrossbowArrowTrackingGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void hunterBoltPublishesImpactLateTrackingAndRelease(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos support = helper.absolutePos(new BlockPos(1, 3, 1));
        level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
        BasicHunterEntity shooter = ModEntities.HUNTER.create(level);
        helper.assertTrue(shooter != null, "hunter must exist");
        shooter.setNoAi(true);
        shooter.setPos(support.getX() + 2.5, support.getY() + 1, support.getZ() + 0.5);
        level.addFreshEntity(shooter);
        CrossbowArrowEntity bolt = (CrossbowArrowEntity) ModItems.CROSSBOW_ARROW_NORMAL.createArrow(
                level, ModItems.CROSSBOW_ARROW_NORMAL.getDefaultInstance(), shooter);
        bolt.setPos(support.getX() + 0.99, support.getY() + 2, support.getZ() + 0.5);
        bolt.shoot(0, -1, 0, 1.6f, 0);
        helper.assertTrue(level.addFreshEntity(bolt), "bolt must enter the level");
        helper.assertTrue(ModEntities.CROSSBOW_ARROW.clientTrackingRange() == 4,
                "tracking distance is four chunks, not four blocks");
        helper.assertTrue(((ClientboundAddEntityPacket) bolt.getAddEntityPacket()).getData() == shooter.getId(),
                "spawn packet must identify the shooting hunter");
        helper.assertFalse(bolt.getEntityData().get(CrossbowArrowEntity.EMBEDDED), "airborne at spawn");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(bolt.getEntityData().get(CrossbowArrowEntity.EMBEDDED), "server publishes block impact");
            Vec3 resting = bolt.position();
            var initial = bolt.getEntityData().getNonDefaultValues();
            helper.assertTrue(initial != null && initial.stream().anyMatch(v ->
                    v.id() == CrossbowArrowEntity.EMBEDDED.getId() && Boolean.TRUE.equals(v.value())),
                    "a new tracker receives in-ground state without a second impact");
            CompoundTag saved = bolt.saveWithoutId(new CompoundTag());
            CrossbowArrowEntity reloaded = ModEntities.CROSSBOW_ARROW.create(level);
            helper.assertTrue(reloaded != null, "registered bolt can reload");
            reloaded.load(saved);
            helper.assertTrue(reloaded.getEntityData().get(CrossbowArrowEntity.EMBEDDED),
                    "saved embedded bolt reports its state even before its first tick");
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(bolt.position().distanceToSqr(resting) < 1e-8 && bolt.shakeTime == 0,
                        "bolt settles without another impact");
                level.removeBlock(support, false);
                helper.runAfterDelay(3, () -> {
                    helper.assertFalse(bolt.getEntityData().get(CrossbowArrowEntity.EMBEDDED),
                            "release is published when the supporting block is gone");
                    helper.assertTrue(bolt.getY() < resting.y, "released bolt falls again");
                    helper.succeed();
                });
            });
        });
    }
}
