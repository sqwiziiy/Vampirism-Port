package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;

import java.util.UUID;

/** Isolated production tick coverage for the Forge minion-in-Peaceful contract. */
public final class MinionPeacefulGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void ownedHunterAndVampireMinionsSurvivePeaceful(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Difficulty originalDifficulty = helper.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);

        HunterMinionEntity hunter = ModEntities.HUNTER_MINION.create(helper.getLevel());
        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        var unrelatedHunter = ModEntities.HUNTER.create(helper.getLevel());
        helper.assertTrue(hunter != null && vampire != null && unrelatedHunter != null,
                "the registered Hunter, Vampire and ordinary Hunter control must be constructible");

        UUID owner = UUID.randomUUID();
        hunter.setOwnerUUID(owner);
        vampire.setOwnerUUID(owner);
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        hunter.moveTo(at.getX() + 0.5D, at.getY() + 1.0D, at.getZ() + 0.5D, 0.0F, 0.0F);
        vampire.moveTo(at.getX() + 2.5D, at.getY() + 1.0D, at.getZ() + 0.5D, 0.0F, 0.0F);
        unrelatedHunter.moveTo(at.getX() + 4.5D, at.getY() + 1.0D, at.getZ() + 0.5D, 0.0F, 0.0F);

        helper.assertTrue(helper.getLevel().addFreshEntity(hunter)
                        && helper.getLevel().addFreshEntity(vampire)
                        && helper.getLevel().addFreshEntity(unrelatedHunter),
                "all registered entities must enter the isolated server level");

        helper.runAfterDelay(2, () -> {
            boolean normalControl = helper.getLevel().getDifficulty() == Difficulty.NORMAL
                    && hunter.isAlive() && !hunter.isRemoved()
                    && vampire.isAlive() && !vampire.isRemoved()
                    && unrelatedHunter.isAlive() && !unrelatedHunter.isRemoved();
            server.setDifficulty(Difficulty.HARD, true);
            helper.runAfterDelay(2, () -> {
                boolean hardControl = helper.getLevel().getDifficulty() == Difficulty.HARD
                        && hunter.isAlive() && !hunter.isRemoved()
                        && vampire.isAlive() && !vampire.isRemoved();
                server.setDifficulty(Difficulty.PEACEFUL, true);
                helper.assertTrue(helper.getLevel().getDifficulty() == Difficulty.PEACEFUL,
                        "the test must read back the authoritative Peaceful difficulty");
                helper.runAfterDelay(4, () -> {
                    boolean minionsSurvive = hunter.isAlive() && !hunter.isRemoved()
                            && vampire.isAlive() && !vampire.isRemoved();
                    boolean ordinaryHunterRemoved = unrelatedHunter.isRemoved();
                    server.setDifficulty(originalDifficulty, true);
                    helper.assertTrue(normalControl,
                            "both minion factions and the ordinary Hunter control must survive at Normal");
                    helper.assertTrue(hardControl,
                            "both minion factions must survive at Hard before the Peaceful transition");
                    helper.assertTrue(minionsSurvive,
                            "Forge marks minions Peaceful-safe; after four production ticks Hunter="
                                    + hunter.isAlive() + "/" + hunter.isRemoved()
                                    + " Vampire=" + vampire.isAlive() + "/" + vampire.isRemoved());
                    helper.assertTrue(ordinaryHunterRemoved,
                            "the Peaceful exception must remain scoped to minions; ordinary Hunter control should be removed");
                    helper.succeed();
                });
            });
        });
    }
}
