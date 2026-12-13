package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;

/** Production kill-event regression coverage for Forge's Rage Fury refinement. */
public final class VampireRageRefinementGameTest {

    private static final ResourceLocation RAGE_ID = new ResourceLocation("vampirism", "vampire_rage");
    private static final ResourceLocation RAGE_FURY_SET_ID = new ResourceLocation("vampirism", "rage_fury");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void rageFuryExtendsActiveRageAfterMobKill(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, true, true);
        int before = activeRageTicks(helper, owner);
        Zombie victim = createOneHealthZombie(helper, owner);

        helper.assertTrue(victim.hurt(owner.damageSources().playerAttack(owner), 4.0F)
                        && victim.isDeadOrDying(),
                "the registered zombie must die through the real player attack/death event path");
        int after = activeRageTicks(helper, owner);
        VampirismModFabric.LOGGER.info("[F50 Rage] mob kill timer before={} after={} delta={}", before, after, after - before);
        helper.assertTrue(after == before + VampirismConfig.BALANCE.vrRageFuryDurationBonus.get() * 20,
                "Rage Fury must add its configured seconds in ticks to active Rage; before=" + before + " after=" + after);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void rageFuryDoublesBonusForPlayerVictimCallback(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, true, true);
        ServerPlayer victim = helper.makeMockServerPlayerInLevel();
        int before = activeRageTicks(helper, owner);

        // GameTest mock players reject player-vs-player damage. Invoke the production callback
        // directly with a real Player subtype to cover Forge's doubled-player branch.
        ((VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner))
                .onEntityKilled(victim, owner.damageSources().playerAttack(owner));
        int after = activeRageTicks(helper, owner);
        VampirismModFabric.LOGGER.info("[F50 Rage] Player callback timer before={} after={} delta={}", before, after, after - before);
        helper.assertTrue(after == before + VampirismConfig.BALANCE.vrRageFuryDurationBonus.get() * 40,
                "the production callback must double its configured bonus for a Player victim; before=" + before + " after=" + after);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void activeRageDoesNotExtendWithoutRageFury(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, true, false);
        int before = activeRageTicks(helper, owner);
        Zombie victim = createOneHealthZombie(helper, owner);

        helper.assertTrue(victim.hurt(owner.damageSources().playerAttack(owner), 4.0F)
                        && victim.isDeadOrDying(),
                "the negative-control zombie must die through the production death event");
        int after = activeRageTicks(helper, owner);
        VampirismModFabric.LOGGER.info("[F50 Rage] no refinement timer before={} after={} delta={}", before, after, after - before);
        helper.assertTrue(after == before,
                "a kill without Rage Fury must not extend the active timer");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void rageFuryDoesNotStartInactiveRage(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper, false, true);
        helper.assertTrue(!isRageActive(owner), "Rage must be inactive before the negative-control kill");
        VampirismModFabric.LOGGER.info("[F50 Rage] inactive-before-kill timer=0; remains inactive after death event");
        Zombie victim = createOneHealthZombie(helper, owner);

        helper.assertTrue(victim.hurt(owner.damageSources().playerAttack(owner), 4.0F)
                        && victim.isDeadOrDying(),
                "the negative-control zombie must die through the production death event");
        helper.assertTrue(!isRageActive(owner), "Rage Fury must not start Rage when it was inactive");
        helper.succeed();
    }

    private static ServerPlayer createVampireOwner(GameTestHelper helper, boolean activateRage, boolean equipRageFury) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture owner must join the Vampire faction");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);

        var vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        // The GameTest fixture unlocks the registered action skill so the real toggle packet
        // and production action handler can establish the active state under test.
        vampire.getSkillHandler().enableSkill(VampireSkills.VAMPIRE_RAGE);
        helper.assertTrue(vampire.getActionHandler().isActionUnlocked(VampireActions.VAMPIRE_RAGE),
                "the fixture must unlock the registered Vampire Rage action");

        if (equipRageFury) {
            IRefinementItem amuletItem = (IRefinementItem) ModItems.AMULET;
            ItemStack amulet = new ItemStack(ModItems.AMULET);
            var set = RegUtil.getRefinementSet(RAGE_FURY_SET_ID);
            helper.assertTrue(set != null && amuletItem.applyRefinementSet(amulet, set),
                    "the registered Rage Fury refinement set must be applied to an amulet fixture");
            helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(amulet)
                            && vampire.getSkillHandler().isRefinementEquipped(ModRefinements.RAGE_FURY.get()),
                    "the production refinement equipment path must equip Rage Fury");
        }

        if (activateRage) {
            ServerboundToggleActionPacket.handle(new ServerboundToggleActionPacket(RAGE_ID), owner);
            helper.assertTrue(isRageActive(owner), "the production action packet must activate Rage before the kill");
        }
        return owner;
    }

    private static Zombie createOneHealthZombie(GameTestHelper helper, ServerPlayer owner) {
        Zombie victim = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(victim != null, "registered Zombie entity must be available");
        victim.setNoAi(true);
        victim.setHealth(1.0F);
        victim.setPos(owner.getX() + 2.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(victim), "the registered Zombie must enter the test level");
        return victim;
    }

    private static boolean isRageActive(ServerPlayer owner) {
        return owner != null && ((ActionHandler<?>) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner).getActionHandler())
                .isActionActive(RAGE_ID);
    }

    private static int activeRageTicks(GameTestHelper helper, ServerPlayer owner) {
        ActionHandler<?> actionHandler = (ActionHandler<?>) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner).getActionHandler();
        net.minecraft.nbt.CompoundTag nbt = new net.minecraft.nbt.CompoundTag();
        actionHandler.saveToNbt(nbt);
        helper.assertTrue(nbt.getCompound("actions_active").contains(RAGE_ID.toString()),
                "active timer readback must contain the Rage action id");
        return nbt.getCompound("actions_active").getInt(RAGE_ID.toString());
    }
}
