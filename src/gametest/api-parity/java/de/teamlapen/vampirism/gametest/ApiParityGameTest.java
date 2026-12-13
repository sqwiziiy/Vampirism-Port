package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.blocks.GrinderBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.inventory.BloodGrinderMenu;
import de.teamlapen.vampirism.items.StakeItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Production API/stat regressions against the pinned Forge contracts. */
public final class ApiParityGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredFactionsUseForgeClassInstancePredicate(GameTestHelper helper) {
        helper.assertTrue(VReference.VAMPIRE_FACTION.getFactionEntityInterface() == IVampirePlayer.class,
                "the registered playable Vampire faction keeps its Forge player-interface contract");
        helper.assertTrue(VReference.HUNTER_FACTION.getFactionEntityInterface() == IHunterPlayer.class,
                "the registered playable Hunter faction keeps its Forge player-interface contract");

        List<EntityType<?>> registeredMobs = List.of(
                ModEntities.VAMPIRE,
                ModEntities.ADVANCED_VAMPIRE,
                ModEntities.ADVANCED_VAMPIRE_IMOB,
                ModEntities.VAMPIRE_BARON,
                ModEntities.VAMPIRE_MINION,
                ModEntities.CONVERTED_COW,
                ModEntities.CONVERTED_SHEEP,
                ModEntities.HUNTER,
                ModEntities.ADVANCED_HUNTER,
                ModEntities.ADVANCED_HUNTER_IMOB,
                ModEntities.HUNTER_MINION,
                ModEntities.VILLAGER_ANGRY,
                EntityType.ZOMBIE
        );
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int i = 0; i < registeredMobs.size(); i++) {
            Entity created = registeredMobs.get(i).create(helper.getLevel());
            helper.assertTrue(created instanceof PathfinderMob,
                    "registered faction and vanilla controls must create PathfinderMob instances: " + registeredMobs.get(i));
            PathfinderMob mob = (PathfinderMob) created;
            mob.setNoAi(true);
            mob.setPos(origin.getX() + 1.5D + (i % 6) * 1.5D,
                    origin.getY() + 2.0D,
                    origin.getZ() + 1.5D + (i / 6) * 1.5D);
            helper.assertTrue(helper.getLevel().addFreshEntity(mob),
                    "registered mob must enter the disposable test level: " + registeredMobs.get(i));

            boolean forgeVampireResult = IVampirePlayer.class.isInstance(mob);
            boolean forgeHunterResult = IHunterPlayer.class.isInstance(mob);
            helper.assertTrue(VReference.VAMPIRE_FACTION.isEntityOfFaction(mob) == forgeVampireResult,
                    "Vampire isEntityOfFaction must use Forge Class.isInstance semantics for " + registeredMobs.get(i));
            helper.assertTrue(VReference.HUNTER_FACTION.isEntityOfFaction(mob) == forgeHunterResult,
                    "Hunter isEntityOfFaction must use Forge Class.isInstance semantics for " + registeredMobs.get(i));
        }
        helper.assertTrue(!VReference.VAMPIRE_FACTION.isEntityOfFaction(null)
                        && !VReference.HUNTER_FACTION.isEntityOfFaction(null),
                "Forge Class.isInstance returns false for a null PathfinderMob");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void grinderInteractionAwardsStatAndOpensMenu(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.getLevel().setBlock(pos, ModBlocks.BLOOD_GRINDER.defaultBlockState(), 3);
        BlockState state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) != null,
                "the registered Blood Grinder must create its production block entity");

        int before = statValue(player, ModStats.interact_with_blood_grinder);
        InteractionResult first = ((GrinderBlock) ModBlocks.BLOOD_GRINDER).use(state, helper.getLevel(), pos,
                player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(first == InteractionResult.SUCCESS,
                "server-side grinder use must keep the existing successful interaction result");
        helper.assertTrue(statValue(player, ModStats.interact_with_blood_grinder) == before + 1,
                "one valid server interaction must award exactly one interaction stat");
        helper.assertTrue(player.containerMenu instanceof BloodGrinderMenu,
                "the same interaction must still open the production Blood Grinder menu");

        int afterFirst = statValue(player, ModStats.interact_with_blood_grinder);
        InteractionResult second = ((GrinderBlock) ModBlocks.BLOOD_GRINDER).use(state, helper.getLevel(), pos,
                player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(second == InteractionResult.SUCCESS
                        && statValue(player, ModStats.interact_with_blood_grinder) == afterFirst + 1,
                "a second real server interaction must add one more stat without changing menu behavior");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeInstantKillAwardsStatOnceAndOrdinaryHitsDoNot(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, true, 1.5D, 1.5D);
        var vampire = ModEntities.VAMPIRE.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered Vampire must be constructible");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        vampire.setNoAi(true);
        vampire.setEntityLevel(0);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 5.5D);
        vampire.setYRot(0.0F);
        vampire.setYHeadRot(0.0F);
        vampire.setYBodyRot(0.0F);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "registered Vampire must enter the GameTest level");
        helper.assertTrue(StakeItem.canKillInstant(vampire, hunter),
                "the Hunter with STAKE2 and the rear-position target must satisfy the production predicate");

        int before = statValue(hunter, ModStats.killed_with_stake);
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), vampire, hunter);
        helper.assertTrue(!vampire.isAlive() || vampire.isRemoved() || vampire.getHealth() <= 0.0F,
                "the eligible registered Vampire must retain the successful instant-kill result");
        helper.assertTrue(statValue(hunter, ModStats.killed_with_stake) == before + 1,
                "one successful server-side stake kill must award exactly one killed_with_stake stat");

        ServerPlayer unskilledHunter = makeHunter(helper, false, 9.0D, 1.5D);
        var healthyVampire = ModEntities.VAMPIRE.create(helper.getLevel());
        helper.assertTrue(healthyVampire != null, "second registered Vampire must be constructible");
        healthyVampire.setNoAi(true);
        healthyVampire.setEntityLevel(0);
        healthyVampire.setPos(origin.getX() + 9.0D, origin.getY() + 2.0D, origin.getZ() + 5.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(healthyVampire), "control Vampire must enter the test level");
        int unskilledBefore = statValue(unskilledHunter, ModStats.killed_with_stake);
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), healthyVampire, unskilledHunter);
        helper.assertTrue(statValue(unskilledHunter, ModStats.killed_with_stake) == unskilledBefore,
                "an ineligible ordinary Vampire hit must not award the instant-kill statistic");

        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "vanilla negative control must be constructible");
        cow.setNoAi(true);
        cow.setPos(origin.getX() + 4.5D, origin.getY() + 2.0D, origin.getZ() + 5.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "vanilla negative control must enter the test level");
        int cowHitBefore = statValue(hunter, ModStats.killed_with_stake);
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), cow, hunter);
        helper.assertTrue(statValue(hunter, ModStats.killed_with_stake) == cowHitBefore,
                "a non-vampire hit must not award the stake instant-kill statistic");
        helper.succeed();
    }

    private static ServerPlayer makeHunter(GameTestHelper helper, boolean enableStake2, double xOffset, double zOffset) {
        ServerPlayer hunter = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + xOffset, origin.getY() + 2.0D, origin.getZ() + zOffset);
        helper.assertTrue(FactionPlayerHandler.getOpt(hunter).orElseThrow()
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "test attacker must be a registered Hunter");
        if (enableStake2) {
            VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler().enableSkill(HunterSkills.STAKE2);
        }
        return hunter;
    }

    private static int statValue(ServerPlayer player, ResourceLocation statId) {
        return player.getStats().getValue(Stats.CUSTOM.get(statId));
    }
}
