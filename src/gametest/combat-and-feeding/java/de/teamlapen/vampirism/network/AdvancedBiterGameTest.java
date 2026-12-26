package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;

public final class AdvancedBiterGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void skillTogglePersistenceResetAndFactionExitDriveTheActualAccessor(GameTestHelper helper) {
        ServerPlayer owner = owner(helper);
        VampirePlayer vampire = vampire(owner);
        var skills = vampire.getSkillHandler();
        helper.assertTrue(!vampire.isAdvancedBiter(), "an untrained vampire must not have Advanced Biter");
        skills.enableSkill(VampireSkills.ADVANCED_BITER);
        helper.assertTrue(skills.isSkillEnabled(VampireSkills.ADVANCED_BITER) && vampire.isAdvancedBiter(),
                "the registered skill's enable callback must be visible to actual feeding");

        CompoundTag saved = new CompoundTag();
        vampire.writeToNbt(saved);
        skills.disableSkill(VampireSkills.ADVANCED_BITER);
        helper.assertTrue(!vampire.isAdvancedBiter(), "disabling the skill must immediately clear Advanced Biter");
        vampire.readFromNbt(saved);
        helper.assertTrue(skills.isSkillEnabled(VampireSkills.ADVANCED_BITER) && vampire.isAdvancedBiter(),
                "an already learned skill must regain the ability when the existing player NBT is read");

        skills.resetSkills();
        helper.assertTrue(!skills.isSkillEnabled(VampireSkills.ADVANCED_BITER) && !vampire.isAdvancedBiter(),
                "ordinary skill reset must clear the trained flag");
        skills.enableSkill(VampireSkills.ADVANCED_BITER);
        helper.assertTrue(vampire.isAdvancedBiter(), "the skill can be learned again");
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow().setFactionAndLevel(null, 0)
                        && !vampire.isAdvancedBiter(), "leaving the vampire faction must clear the trained flag");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void continuousFeedingStopsAtOneButAnExplicitNewBiteCanDrainTheLastUnit(GameTestHelper helper) {
        ServerPlayer owner = owner(helper);
        VampirePlayer vampire = vampire(owner);
        vampire.getSkillHandler().enableSkill(VampireSkills.ADVANCED_BITER);
        Horse horse = horse(helper, owner);
        ExtendedCreature victim = creature(horse);
        int normalDrain = drain(victim);
        helper.assertTrue(normalDrain >= 2, "fixture must exercise the would-exhaust bite, not merely a one-unit bite");
        // First tick drains an ordinary increment; the next would exhaust the
        // target, and must leave exactly one blood instead.
        helper.assertTrue(victim.getMaxBlood() >= normalDrain * 2, "fixture must hold at least two bites");
        victim.setBlood(normalDrain * 2);
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(horse.getId()), owner);
        helper.assertTrue(vampire.getFeedingTargetId() == horse.getId(), "real packet must start feeding");
        feedInterval(vampire);
        helper.assertTrue(victim.getBlood() == normalDrain && vampire.getFeedingTargetId() == horse.getId(),
                "feeding must continue above the last-bite boundary");
        feedInterval(vampire);
        helper.assertTrue(victim.getBlood() == 1 && horse.isAlive() && vampire.getFeedingTargetId() == -1,
                "Advanced Biter must stop automatically with one blood remaining and the victim alive");
        feedInterval(vampire);
        helper.assertTrue(victim.getBlood() == 1 && horse.isAlive() && vampire.getFeedingTargetId() == -1,
                "continuing to hold the original feeding session cannot drain the final blood");

        // Forge intentionally allows a fresh user-initiated bite at one blood.
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(horse.getId()), owner);
        helper.assertTrue(vampire.getFeedingTargetId() == horse.getId(), "a separate intentional bite can start");
        feedInterval(vampire);
        helper.assertTrue(victim.getBlood() == 0 && !horse.isAlive() && vampire.getFeedingTargetId() == -1,
                "a separate explicit bite at one blood keeps Forge's lethal behavior");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void untrainedAndDisabledSkillKeepTheNormalLethalDrain(GameTestHelper helper) {
        ServerPlayer owner = owner(helper);
        VampirePlayer vampire = vampire(owner);
        Horse untrained = horse(helper, owner);
        ExtendedCreature first = creature(untrained);
        first.setBlood(drain(first));
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(untrained.getId()), owner);
        feedInterval(vampire);
        helper.assertTrue(first.getBlood() == 0 && !untrained.isAlive() && vampire.getFeedingTargetId() == -1,
                "ordinary untrained feeding still exhausts and kills a target");

        vampire.getSkillHandler().enableSkill(VampireSkills.ADVANCED_BITER);
        vampire.getSkillHandler().disableSkill(VampireSkills.ADVANCED_BITER);
        Horse disabled = horse(helper, owner);
        ExtendedCreature second = creature(disabled);
        second.setBlood(drain(second));
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(disabled.getId()), owner);
        feedInterval(vampire);
        helper.assertTrue(second.getBlood() == 0 && !disabled.isAlive() && vampire.getFeedingTargetId() == -1,
                "disabling a previously enabled skill must restore ordinary feeding");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void advancedBiterBonusDoublesYieldNotDrainAndRoundsBabyYieldFirst(GameTestHelper helper) {
        ServerPlayer owner = owner(helper);
        VampirePlayer vampire = vampire(owner);
        vampire.getSkillHandler().enableSkill(VampireSkills.ADVANCED_BITER);
        Horse horse = horse(helper, owner);
        ExtendedCreature victim = creature(horse);
        int max = victim.getMaxBlood();
        int rawDrain = drain(victim);
        helper.assertTrue(rawDrain >= 2 && max > rawDrain + 1, "fixture must have full adult blood capacity");
        for (boolean bonus : new boolean[]{true, false}) {
            victim.setBlood(max);
            horse.getRandom().setSeed(seedForBonus(bonus));
            int yield = victim.onBite(vampire);
            helper.assertTrue(yield == rawDrain * (bonus ? 2 : 1) && victim.getBlood() == max - rawDrain,
                    "seeded 25% proc must double gained blood only, not drain; bonus=" + bonus);
        }

        horse.setAge(-24000);
        for (boolean bonus : new boolean[]{true, false}) {
            victim.setBlood(max);
            horse.getRandom().setSeed(seedForBonus(bonus));
            int yield = victim.onBite(vampire);
            helper.assertTrue(yield == Math.round(rawDrain / 3.0F) * (bonus ? 2 : 1)
                            && victim.getBlood() == max - rawDrain,
                    "the baby's one-third rounded yield is calculated before the Advanced Biter proc");
        }
        horse.setAge(0);
        vampire.getSkillHandler().disableSkill(VampireSkills.ADVANCED_BITER);
        victim.setBlood(max);
        horse.getRandom().setSeed(seedForBonus(true));
        helper.assertTrue(victim.onBite(vampire) == rawDrain && victim.getBlood() == max - rawDrain,
                "the same RNG control must not proc with the skill disabled");
        helper.succeed();
    }

    private static ServerPlayer owner(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        owner.tickCount = 1;
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow().setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture must be a vampire");
        return owner;
    }

    private static VampirePlayer vampire(ServerPlayer owner) {
        return (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
    }

    private static Horse horse(GameTestHelper helper, ServerPlayer owner) {
        Horse horse = EntityType.HORSE.create(helper.getLevel());
        helper.assertTrue(horse != null, "registered horse must be available");
        horse.setNoAi(true);
        horse.setAge(0);
        horse.setPos(owner.getX() + 1.5D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(horse), "horse must be registered in the test level");
        return horse;
    }

    private static ExtendedCreature creature(Horse horse) {
        return (ExtendedCreature) VampirismComponentKeys.EXTENDED_CREATURE.get(horse);
    }

    private static int drain(ExtendedCreature victim) {
        return Math.max(1, victim.getMaxBlood() / 6);
    }

    private static void feedInterval(VampirePlayer vampire) {
        // Production feeding timer uses post-increment with a threshold of 20.
        // Advance the actual server component callback without wall-time or mob regeneration.
        for (int tick = 0; tick < 21; tick++) {
            vampire.onServerTick();
        }
    }

    private static long seedForBonus(boolean bonus) {
        for (long seed = 0; seed < 100_000; seed++) {
            if ((RandomSource.create(seed).nextInt(4) == 0) == bonus) {
                return seed;
            }
        }
        throw new AssertionError("Could not find deterministic RNG control");
    }
}
