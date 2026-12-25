package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Exercises the actual simple-input packet, potion item, effect ticks and point accounting. */
public final class SkillResetGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void countGuiResetIsProgressiveAndReturnsAllThirtyPoints(GameTestHelper helper) {
        ServerPlayer player = vampire(helper, 14, 3);
        ISkillHandler<IVampirePlayer> skills = skills(player);
        helper.assertTrue(skills.getMaxSkillPoints() == 34 && skills.getLeftSkillPoints() == 30,
                "Level 14 Count owns 34 points including lord awards; two roots spend four");
        unlock(helper, skills, VampireSkills.NIGHT_VISION, VampireSkills.VAMPIRE_REGENERATION,
                VampireSkills.MINION_STATS_INCREASE);
        int before = skills.getLeftSkillPoints();
        player.getInventory().setItem(0, new ItemStack(ModItems.OBLIVION_POTION));
        player.getInventory().setItem(1, new ItemStack(ModItems.OBLIVION_POTION));
        requestReset(player);
        assertStart(helper, player, 34, before, 1);
        helper.assertTrue(learnedCount(skills) == 3, "GUI request does not immediately remove skills");

        // A retransmitted packet must not consume the spare or restart the effect.
        MobEffectInstance effect = player.getEffect(ModEffects.OBLIVION.get());
        helper.assertTrue(effect != null, "reset effect exists");
        for (int i = 0; i < 20; i++) {
            effect.tick(player, () -> {});
        }
        int duration = effect.getDuration();
        helper.assertTrue(learnedCount(skills) == 3,
                "No learned nodes disappear before the first normal effect interval");
        requestReset(player);
        helper.assertTrue(player.getEffect(ModEffects.OBLIVION.get()).getDuration() == duration
                        && potions(player) == 1,
                "Repeated GUI input does not refresh the effect or consume another potion");

        finishProgressively(helper, player, 34, true);
        helper.assertTrue(skills.getLeftSkillPoints() == 30,
                "All six lord points survive the reset: expected 30, not the RC.5 regression of 24");
        requestReset(player);
        helper.assertTrue(potions(player) == 1 && !player.hasEffect(ModEffects.OBLIVION.get()),
                "A second request with only automatic roots remains a no-op");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void bothPathsPreserveConfiguredAndExtraAwards(GameTestHelper helper) {
        double oldPerLevel = VampirismConfig.BALANCE.skillPointsPerLevel.get();
        double oldPerLord = VampirismConfig.BALANCE.skillPointsPerLordLevel.get();
        try {
            VampirismConfig.BALANCE.skillPointsPerLevel.set(3.5D);
            VampirismConfig.BALANCE.skillPointsPerLordLevel.set(4.25D);

            for (boolean gui : new boolean[]{true, false}) {
                ServerPlayer player = vampire(helper, 14, 3);
                ISkillHandler<IVampirePlayer> skills = skills(player);
                skills.addSkillPoints(7); // Additional legitimate award beyond the progression minimum.
                int earned = skills.getMaxSkillPoints();
                helper.assertTrue(earned == 68, "Fixture has 49 + 12 + 7 configured/extra points");
                unlock(helper, skills, VampireSkills.NIGHT_VISION, VampireSkills.VAMPIRE_REGENERATION,
                        VampireSkills.MINION_STATS_INCREASE);
                int before = skills.getLeftSkillPoints();
                ItemStack first = new ItemStack(ModItems.OBLIVION_POTION);
                player.getInventory().setItem(0, first);
                player.getInventory().setItem(1, new ItemStack(ModItems.OBLIVION_POTION));
                if (gui) {
                    requestReset(player);
                } else {
                    player.setItemInHand(InteractionHand.MAIN_HAND, first);
                    ModItems.OBLIVION_POTION.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(player.isUsingItem(), "Ordinary potion drinking starts");
                    requestReset(player);
                    helper.assertTrue(potions(player) == 2 && !player.hasEffect(ModEffects.OBLIVION.get()),
                            "A GUI packet cannot consume a second potion while one is being drunk");
                    ModItems.OBLIVION_POTION.finishUsingItem(first, helper.getLevel(), player);
                    player.stopUsingItem();
                }
                assertStart(helper, player, earned, before, 1);

                // A stale drink completion that overlaps the active reset is also a no-op.
                ItemStack spare = player.getInventory().getItem(1);
                player.getInventory().selected = 1;
                helper.assertTrue(ModItems.OBLIVION_POTION.use(helper.getLevel(), player, InteractionHand.MAIN_HAND)
                                .getResult() == InteractionResult.FAIL,
                        "An active reset refuses another potion drink");
                ModItems.OBLIVION_POTION.finishUsingItem(spare, helper.getLevel(), player);
                helper.assertTrue(potions(player) == 1,
                        "Active reset does not consume even a stale finishUsingItem call");
                finishProgressively(helper, player, earned, true);
                helper.assertTrue(skills.getLeftSkillPoints() == earned - 4,
                        "Neither route may replace configured or bonus awards with a formula");
            }
        } finally {
            VampirismConfig.BALANCE.skillPointsPerLevel.set(oldPerLevel);
            VampirismConfig.BALANCE.skillPointsPerLordLevel.set(oldPerLord);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void invalidGuiRequestsCannotConsumeOrStartReset(GameTestHelper helper) {
        ServerPlayer noPotion = vampire(helper, 14, 0);
        ISkillHandler<IVampirePlayer> learned = skills(noPotion);
        unlock(helper, learned, VampireSkills.NIGHT_VISION);
        int max = learned.getMaxSkillPoints();
        int remaining = learned.getLeftSkillPoints();
        requestReset(noPotion);
        helper.assertTrue(!noPotion.hasEffect(ModEffects.OBLIVION.get())
                        && learned.getMaxSkillPoints() == max && learned.getLeftSkillPoints() == remaining
                        && learned.isSkillEnabled(VampireSkills.NIGHT_VISION),
                "A forged GUI input without a potion cannot change points or skills");

        ServerPlayer rootsOnly = vampire(helper, 14, 3);
        rootsOnly.getInventory().setItem(0, new ItemStack(ModItems.OBLIVION_POTION));
        requestReset(rootsOnly);
        helper.assertTrue(potions(rootsOnly) == 1 && !rootsOnly.hasEffect(ModEffects.OBLIVION.get()),
                "No learned nodes means no reset and no potion consumption");

        ServerPlayer human = helper.makeMockServerPlayerInLevel();
        human.getInventory().setItem(0, new ItemStack(ModItems.OBLIVION_POTION));
        requestReset(human);
        helper.assertTrue(potions(human) == 1 && !human.hasEffect(ModEffects.OBLIVION.get()),
                "A player without a faction cannot consume an inventory potion through the GUI");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void loginRepairsPreviouslyTruncatedLordPoolWithoutSecondPotion(GameTestHelper helper) {
        ServerPlayer player = vampire(helper, 14, 3);
        ISkillHandler<IVampirePlayer> skills = skills(player);
        unlock(helper, skills, VampireSkills.NIGHT_VISION, VampireSkills.VAMPIRE_REGENERATION,
                VampireSkills.MINION_STATS_INCREASE);
        helper.assertTrue(skills.getMaxSkillPoints() == 34, "Fixture has the legitimate Count pool");

        // Exactly reproduce the persisted RC.5 GUI damage. Drinking must never guess
        // an award or reconstruct the pool from the currently configured point rates.
        skills.addSkillPoints(-6);
        ItemStack potion = new ItemStack(ModItems.OBLIVION_POTION);
        ModItems.OBLIVION_POTION.finishUsingItem(potion, helper.getLevel(), player);
        finishProgressively(helper, player, 28, true);
        helper.assertTrue(potion.getCount() == 0 && skills.getLeftSkillPoints() == 24,
                "A normal drink cannot invent the six points already lost in RC.5");

        // The existing server-side alive-login repair knows the progression baseline.
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElseThrow();
        faction.onPlayerLoggedIn();
        helper.assertTrue(skills.getMaxSkillPoints() == 34 && skills.getLeftSkillPoints() == 30,
                "A normal login repairs the known level/lord baseline without another potion");
        skills.addSkillPoints(7);
        faction.onPlayerLoggedIn();
        helper.assertTrue(skills.getMaxSkillPoints() == 41 && skills.getLeftSkillPoints() == 37,
                "Login repair is a minimum, not a destructive overwrite or repeated credit");
        helper.succeed();
    }

    private static ServerPlayer vampire(GameTestHelper helper, int level, int lord) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        FactionPlayerHandler faction = FactionPlayerHandler.getOpt(player).orElseThrow();
        helper.assertTrue(faction.setFactionAndLevel(VReference.VAMPIRE_FACTION, level),
                "Fixture must enter actual faction and level");
        if (lord > 0) {
            helper.assertTrue(faction.setLordLevel(lord), "Fixture must reach the requested real lord level");
        }
        return player;
    }

    private static ISkillHandler<IVampirePlayer> skills(ServerPlayer player) {
        return VampirismComponentKeys.VAMPIRE_PLAYER.get(player).getSkillHandler();
    }

    @SafeVarargs
    private static void unlock(GameTestHelper helper, ISkillHandler<IVampirePlayer> handler,
                               ISkill<IVampirePlayer>... requested) {
        for (ISkill<IVampirePlayer> skill : requested) {
            helper.assertTrue(handler.canSkillBeEnabled(skill) == ISkillHandler.Result.OK,
                    "Fixture must acquire an actual registered, eligible skill");
            handler.enableSkill(skill);
            helper.assertTrue(handler.isSkillEnabled(skill), "Real handler must record the skill");
        }
    }

    private static void requestReset(ServerPlayer player) {
        ServerboundSimpleInputPacket.handle(new ServerboundSimpleInputPacket(
                ServerboundSimpleInputPacket.Type.RESET_SKILLS), player);
    }

    private static int potions(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.OBLIVION_POTION);
    }

    private static int learnedCount(ISkillHandler<IVampirePlayer> handler) {
        return (int) List.of(VampireSkills.NIGHT_VISION, VampireSkills.VAMPIRE_REGENERATION,
                VampireSkills.MINION_STATS_INCREASE).stream().filter(handler::isSkillEnabled).count();
    }

    private static void assertStart(GameTestHelper helper, ServerPlayer player, int earned, int available,
                                    int expectedPotions) {
        MobEffectInstance effect = player.getEffect(ModEffects.OBLIVION.get());
        helper.assertTrue(effect != null && effect.getAmplifier() == 4 && effect.getDuration() == Integer.MAX_VALUE,
                "Both entry points use the original progressive Oblivion effect");
        helper.assertTrue(potions(player) == expectedPotions && skills(player).getMaxSkillPoints() == earned
                        && skills(player).getLeftSkillPoints() == available,
                "Exactly one potion consumed without immediate point changes");
    }

    private static void finishProgressively(GameTestHelper helper, ServerPlayer player, int earned, boolean lord) {
        ISkillHandler<IVampirePlayer> skills = skills(player);
        int removed = 0;
        int previous = learnedCount(skills);
        for (int tick = 0; tick < 1000 && player.hasEffect(ModEffects.OBLIVION.get()); tick++) {
            MobEffectInstance effect = player.getEffect(ModEffects.OBLIVION.get());
            effect.tick(player, () -> {});
            int now = learnedCount(skills);
            helper.assertTrue(now == previous || now == previous - 1,
                    "Each native effect tick removes at most one enabled leaf node");
            removed += previous - now;
            previous = now;
            helper.assertTrue(skills.getMaxSkillPoints() == earned
                            && skills.isSkillEnabled(VampireSkills.VAMPIRE_LEVEL_SKILL)
                            && (!lord || skills.isSkillEnabled(VampireSkills.VAMPIRE_LORD_SKILL)),
                    "Earned points and automatically granted roots must survive each tick");
        }
        helper.assertTrue(!player.hasEffect(ModEffects.OBLIVION.get()) && previous == 0 && removed == 3,
                "The real effect completes after removing all three learned nodes progressively");
    }
}
