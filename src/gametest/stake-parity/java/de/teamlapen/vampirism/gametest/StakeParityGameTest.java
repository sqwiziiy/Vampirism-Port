package de.teamlapen.vampirism.gametest;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.hunter.AdvancedHunterEntity;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.items.StakeItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/** Production-predicate and item-callback coverage for pinned Forge stake semantics. */
public final class StakeParityGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeBalanceDefaultsMatchPinnedForge(GameTestHelper helper) {
        double lowHealth = VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get();
        boolean lowHealthBehind = VampirismConfig.BALANCE.hsInstantKill1FromBehind.get();
        int maxTargetHealth = VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get();
        boolean onlyNpc = VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get();
        System.out.println("[D02-S01] effective defaults STAKE1=" + lowHealth + " behind=" + lowHealthBehind
                + " STAKE2max=" + maxTargetHealth + " onlyNPC=" + onlyNpc);
        helper.assertTrue(Double.compare(lowHealth, 0.35D) == 0 && !lowHealthBehind
                        && maxTargetHealth == 200 && onlyNpc,
                "stake defaults must match pinned Forge: .35, no rear requirement, maxHP < 200, NPC-only player gate; got "
                        + lowHealth + "," + lowHealthBehind + "," + maxTargetHealth + "," + onlyNpc);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeOneUsesForgeThresholdOnVisibleTargetsAndInclusiveBoundary(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, true, false);
        BasicVampireEntity vampire = makeVampire(helper, 100.0F, 35.0F, 5, true);
        boolean targetSeesHunter = UtilLib.canReallySee(vampire, hunter, true);
        boolean atBoundary = StakeItem.canKillInstant(vampire, hunter);
        vampire.setHealth(35.01F);
        boolean aboveBoundary = StakeItem.canKillInstant(vampire, hunter);
        vampire.setHealth(31.0F);
        boolean oldThresholdBand = StakeItem.canKillInstant(vampire, hunter);
        vampire.setYRot(0.0F);
        vampire.setYHeadRot(0.0F);
        boolean rearTargetSeesHunter = UtilLib.canReallySee(vampire, hunter, true);
        boolean rearAt31 = StakeItem.canKillInstant(vampire, hunter);
        System.out.println("[D02-S02/S04] hp35 visible=" + atBoundary + " hp35.01=" + aboveBoundary
                + " hp31Visible=" + oldThresholdBand + " hp31Rear=" + rearAt31
                + " visibility=" + targetSeesHunter + "/" + rearTargetSeesHunter);
        helper.assertTrue(targetSeesHunter && !rearTargetSeesHunter,
                "fixture must prove Forge canReallySee front/rear results rather than infer them from yaw");
        helper.assertTrue(atBoundary && !aboveBoundary && oldThresholdBand && rearAt31,
                "STAKE1 must accept <=35% in front by default, reject just above, and accept 31–35% from either side");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeOneBehindOverrideUsesProductionVisibilityPredicate(GameTestHelper helper) {
        boolean previousBehind = VampirismConfig.BALANCE.hsInstantKill1FromBehind.get();
        double previousThreshold = VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get();
        try {
            VampirismConfig.BALANCE.hsInstantKill1FromBehind.set(true);
            VampirismConfig.BALANCE.hsInstantKill1MaxHealth.set(0.5D);
            ServerPlayer hunter = makeHunter(helper, true, false);
            BasicVampireEntity vampire = makeVampire(helper, 100.0F, 35.0F, 5, true);
            boolean front = UtilLib.canReallySee(vampire, hunter, true);
            boolean frontAllowed = StakeItem.canKillInstant(vampire, hunter);
            vampire.setYRot(0.0F);
            vampire.setYHeadRot(0.0F);
            boolean rear = UtilLib.canReallySee(vampire, hunter, true);
            boolean rearAllowed = StakeItem.canKillInstant(vampire, hunter);
            System.out.println("[D02-S03] custom behind=true front=" + frontAllowed + " rear=" + rearAllowed
                    + " canReallySee=" + front + "/" + rear);
            helper.assertTrue(front && !rear && !frontAllowed && rearAllowed,
                    "custom STAKE1 behind=true must require the actual Forge visibility predicate to be false");
        } finally {
            VampirismConfig.BALANCE.hsInstantKill1FromBehind.set(previousBehind);
            VampirismConfig.BALANCE.hsInstantKill1MaxHealth.set(previousThreshold);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeTwoUsesStrictForgeMaxHealthBoundaryAndRequiresRear(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, false, true);
        BasicVampireEntity below = makeVampire(helper, 199.0F, 199.0F, 5, false);
        boolean belowCanSee = UtilLib.canReallySee(below, hunter, true);
        boolean at199 = StakeItem.canKillInstant(below, hunter);
        BasicVampireEntity exact = makeVampire(helper, 200.0F, 200.0F, 8, false);
        boolean at200 = StakeItem.canKillInstant(exact, hunter);
        BasicVampireEntity above = makeVampire(helper, 201.0F, 201.0F, 11, false);
        boolean at201 = StakeItem.canKillInstant(above, hunter);
        below.setYRot(180.0F);
        below.setYHeadRot(180.0F);
        boolean frontCanSee = UtilLib.canReallySee(below, hunter, true);
        boolean frontAt199 = StakeItem.canKillInstant(below, hunter);
        System.out.println("[D02-S05/S06] maxHP 199/200/201=" + at199 + "/" + at200 + "/" + at201
                + " front199=" + frontAt199 + " visibility=" + belowCanSee + "/" + frontCanSee);
        helper.assertTrue(!belowCanSee && frontCanSee,
                "fixture must establish the actual target-facing and raytrace results");
        helper.assertTrue(at199 && !at200 && !at201 && !frontAt199,
                "STAKE2 must allow full-health NPC maxHP < 200 strictly, reject 200/201, and require rear position");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeTwoGateTakesPrecedenceWithoutStakeOneFallback(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, true, true);
        BasicVampireEntity rear = makeVampire(helper, 200.0F, 1.0F, 5, false);
        boolean rearVisible = UtilLib.canReallySee(rear, hunter, true);
        boolean rearAllowed = StakeItem.canKillInstant(rear, hunter);
        BasicVampireEntity front = makeVampire(helper, 200.0F, 1.0F, 8, true);
        boolean frontVisible = UtilLib.canReallySee(front, hunter, true);
        boolean frontAllowed = StakeItem.canKillInstant(front, hunter);
        System.out.println("[D02-S07] both skills rearHP=1/max200=" + rearAllowed + " front=" + frontAllowed
                + " visibility=" + rearVisible + "/" + frontVisible);
        helper.assertTrue(!rearVisible && frontVisible && !rearAllowed && frontAllowed,
                "an activated rear STAKE2 branch that rejects maxHP 200 must return false without STAKE1 fallback; front uses STAKE1");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeTwoHonorsNpcOnlyPolicyForVampirePlayerTargets(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, false, true);
        ServerPlayer vampirePlayer = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 1.5D);
        vampirePlayer.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 5.5D);
        vampirePlayer.setYRot(0.0F);
        vampirePlayer.setYHeadRot(0.0F);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(vampirePlayer)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the player target must use the registered Vampire faction component");
        setMaxHealth(vampirePlayer, 100.0F);
        vampirePlayer.setHealth(100.0F);
        boolean canSee = UtilLib.canReallySee(vampirePlayer, hunter, true);
        boolean previousOnlyNpc = VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get();
        try {
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(true);
            boolean npcOnlyDenied = StakeItem.canKillInstant(vampirePlayer, hunter);
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(false);
            boolean allTargetsAllowed = StakeItem.canKillInstant(vampirePlayer, hunter);
            System.out.println("[D02-S08] vampire-player rear visibility=" + canSee + " NPC-only=" + npcOnlyDenied
                    + " player-enabled=" + allTargetsAllowed);
            helper.assertTrue(!canSee && !npcOnlyDenied && allTargetsAllowed,
                    "STAKE2 NPC-only must reject a vampire Player target; explicit onlyNPC=false permits it in predicate");
        } finally {
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(previousOnlyNpc);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stakeAttackerEligibilityMatchesHunterAndAdvancedNpcRules(GameTestHelper helper) {
        BasicVampireEntity target = makeVampire(helper, 100.0F, 30.0F, 5, true);
        ServerPlayer noSkill = makeHunter(helper, false, false);
        boolean noSkillAllowed = StakeItem.canKillInstant(target, noSkill);

        ServerPlayer wrongFaction = makeHunter(helper, true, false);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(wrongFaction)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "attacker must be switched through the production faction handler for the wrong-faction control");
        boolean wrongFactionAllowed = StakeItem.canKillInstant(target, wrongFaction);

        ServerPlayer deadHunter = makeHunter(helper, true, false);
        deadHunter.setHealth(0.0F);
        boolean deadHunterAlive = deadHunter.isAlive();
        boolean deadHunterAllowed = StakeItem.canKillInstant(target, deadHunter);

        AdvancedHunterEntity advanced = ModEntities.ADVANCED_HUNTER.create(helper.getLevel());
        helper.assertTrue(advanced != null, "registered Advanced Hunter must be constructible");
        advanced.setNoAi(true);
        advanced.setPos(target.getX() + 2.0D, target.getY(), target.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(advanced), "registered Advanced Hunter must be added to test level");
        setMaxHealth(advanced, 100.0F);
        advanced.setHealth(35.0F);
        target.setHealth(35.0F);
        boolean advancedAtBoundary = StakeItem.canKillInstant(target, advanced);
        target.setHealth(35.1F);
        boolean advancedAboveBoundary = StakeItem.canKillInstant(target, advanced);

        BasicHunterEntity ordinary = ModEntities.HUNTER.create(helper.getLevel());
        helper.assertTrue(ordinary != null, "registered ordinary Hunter control must be constructible");
        ordinary.setNoAi(true);
        ordinary.setPos(target.getX() + 4.0D, target.getY(), target.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(ordinary), "ordinary Hunter control must be added to test level");
        setMaxHealth(ordinary, 100.0F);
        ordinary.setHealth(1.0F);
        target.setHealth(1.0F);
        boolean ordinaryHunterAllowed = StakeItem.canKillInstant(target, ordinary);

        System.out.println("[D02-S09] noSkill=" + noSkillAllowed + " wrongFaction=" + wrongFactionAllowed
                + " dead=" + deadHunterAlive + "/" + deadHunterAllowed + " advanced35=" + advancedAtBoundary
                + " advanced35.1=" + advancedAboveBoundary + " ordinaryHunter=" + ordinaryHunterAllowed);
        helper.assertTrue(!noSkillAllowed && !wrongFactionAllowed && !deadHunterAlive && !deadHunterAllowed
                        && advancedAtBoundary && !advancedAboveBoundary && !ordinaryHunterAllowed,
                "only a live Hunter player with the relevant skill or an Advanced Hunter low-health callback may use STAKE1");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredStakeHitUsesInstantKillOnlyForEligibleVampire(GameTestHelper helper) {
        ServerPlayer hunter = makeHunter(helper, false, true);
        BasicVampireEntity rearVampire = makeVampire(helper, 100.0F, 100.0F, 5, false);
        boolean rearVisible = UtilLib.canReallySee(rearVampire, hunter, true);
        helper.assertTrue(!rearVisible && StakeItem.canKillInstant(rearVampire, hunter),
                "the positive target must satisfy the production predicate before item callback");
        float rearHpBefore = rearVampire.getHealth();
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), rearVampire, hunter);
        boolean rearDead = !rearVampire.isAlive() || rearVampire.isRemoved() || rearVampire.getHealth() <= 0.0F;

        BasicVampireEntity frontVampire = makeVampire(helper, 100.0F, 100.0F, 8, true);
        boolean frontVisible = UtilLib.canReallySee(frontVampire, hunter, true);
        helper.assertTrue(frontVisible && !StakeItem.canKillInstant(frontVampire, hunter),
                "the negative Vampire target must be visible to itself and fail the production predicate");
        float frontHpBefore = frontVampire.getHealth();
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), frontVampire, hunter);
        boolean frontStillAlive = frontVampire.isAlive() && !frontVampire.isRemoved()
                && frontVampire.getHealth() > 0.0F;

        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "vanilla non-vampire target must be constructible");
        cow.setNoAi(true);
        cow.setPos(frontVampire.getX() + 2.0D, frontVampire.getY(), frontVampire.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "vanilla negative control must be added to test level");
        setMaxHealth(cow, 100.0F);
        cow.setHealth(20.0F);
        float cowBefore = cow.getHealth();
        ModItems.STAKE.hurtEnemy(new ItemStack(ModItems.STAKE), cow, hunter);
        boolean cowAlive = cow.isAlive() && !cow.isRemoved() && cow.getHealth() > 0.0F;

        System.out.println("[D02-S10] rear vampire hp=" + rearHpBefore + "->" + rearVampire.getHealth()
                + " removed=" + rearVampire.isRemoved() + " front=" + frontHpBefore + "->" + frontVampire.getHealth()
                + " alive=" + frontStillAlive + " cow=" + cowBefore + "->" + cow.getHealth() + " alive=" + cowAlive);
        helper.assertTrue(rearDead && frontStillAlive && cowAlive,
                "registered stake hurtEnemy must take the stake-specific lethal branch only for eligible Vampire targets");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void runtimeStakeConfigOverridesDriveProductionPredicateAndAreRestored(GameTestHelper helper) {
        double oldThreshold = VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get();
        boolean oldBehind = VampirismConfig.BALANCE.hsInstantKill1FromBehind.get();
        int oldMax = VampirismConfig.BALANCE.hsInstantKill2MaxHealth.get();
        boolean oldOnlyNpc = VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.get();
        try {
            VampirismConfig.BALANCE.hsInstantKill1MaxHealth.set(0.5D);
            VampirismConfig.BALANCE.hsInstantKill1FromBehind.set(false);
            VampirismConfig.BALANCE.hsInstantKill2MaxHealth.set(300);
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(false);
            ServerPlayer hunter = makeHunter(helper, true, true);
            BasicVampireEntity vampire = makeVampire(helper, 250.0F, 125.0F, 5, true);
            boolean frontVisibility = UtilLib.canReallySee(vampire, hunter, true);
            boolean customThreshold = StakeItem.canKillInstant(vampire, hunter);
            VampirismConfig.BALANCE.hsInstantKill1FromBehind.set(true);
            boolean frontBehindRequired = StakeItem.canKillInstant(vampire, hunter);
            vampire.setYRot(0.0F);
            vampire.setYHeadRot(0.0F);
            boolean rearVisibility = UtilLib.canReallySee(vampire, hunter, true);
            boolean customStakeTwoMax = StakeItem.canKillInstant(vampire, hunter);

            ServerPlayer vampirePlayer = helper.makeMockServerPlayerInLevel();
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            vampirePlayer.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 7.5D);
            vampirePlayer.setYRot(0.0F);
            vampirePlayer.setYHeadRot(0.0F);
            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(vampirePlayer)
                            .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                    "custom onlyNPC target must be a production Vampire player component");
            setMaxHealth(vampirePlayer, 250.0F);
            vampirePlayer.setHealth(250.0F);
            boolean playerVisibility = UtilLib.canReallySee(vampirePlayer, hunter, true);
            boolean playerAllowed = StakeItem.canKillInstant(vampirePlayer, hunter);
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(true);
            boolean playerDenied = StakeItem.canKillInstant(vampirePlayer, hunter);

            System.out.println("[D02-S11] custom threshold/behind/max/onlyNPC=" + customThreshold + "/"
                    + frontBehindRequired + "/" + customStakeTwoMax + "/" + playerAllowed + "/" + playerDenied
                    + " visibility=" + frontVisibility + "/" + rearVisibility + "/" + playerVisibility);
            helper.assertTrue(frontVisibility && !rearVisibility && !playerVisibility
                            && customThreshold && !frontBehindRequired && customStakeTwoMax
                            && playerAllowed && !playerDenied,
                    "runtime overrides must flow through production STAKE1/STAKE2 predicates with Forge ordering and player policy");
        } finally {
            VampirismConfig.BALANCE.hsInstantKill1MaxHealth.set(oldThreshold);
            VampirismConfig.BALANCE.hsInstantKill1FromBehind.set(oldBehind);
            VampirismConfig.BALANCE.hsInstantKill2MaxHealth.set(oldMax);
            VampirismConfig.BALANCE.hsInstantKill2OnlyNPC.set(oldOnlyNpc);
        }
        helper.succeed();
    }

    private static ServerPlayer makeHunter(GameTestHelper helper, boolean stake1, boolean stake2) {
        ServerPlayer hunter = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + 1.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(hunter)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "attacker fixture must join Hunter faction through production FactionPlayerHandler");
        if (stake1) {
            VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler().enableSkill(HunterSkills.STAKE1);
        }
        if (stake2) {
            VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler().enableSkill(HunterSkills.STAKE2);
        }
        return hunter;
    }

    private static BasicVampireEntity makeVampire(GameTestHelper helper, float maxHealth, float health,
                                                   int zOffset, boolean facesAttacker) {
        BasicVampireEntity vampire = ModEntities.VAMPIRE.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered Basic Vampire type must be constructible");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        vampire.setNoAi(true);
        vampire.setEntityLevel(0);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 2.0D, origin.getZ() + zOffset + 0.5D);
        float yaw = facesAttacker ? 180.0F : 0.0F;
        vampire.setYRot(yaw);
        vampire.setYHeadRot(yaw);
        vampire.setYBodyRot(yaw);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "registered Vampire must enter the live GameTest level");
        setMaxHealth(vampire, maxHealth);
        vampire.setHealth(health);
        helper.assertTrue(Math.abs(vampire.getMaxHealth() - maxHealth) < 0.001F
                        && Math.abs(vampire.getHealth() - health) < 0.001F,
                "registered Vampire must retain fixture max/current health after insertion; expected="
                        + maxHealth + "/" + health + " actual=" + vampire.getMaxHealth() + "/" + vampire.getHealth());
        return vampire;
    }

    private static void setMaxHealth(LivingEntity entity, float maxHealth) {
        var maxHealthAttribute = entity.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttribute == null) {
            throw new IllegalStateException("Entity lacks max-health attribute: " + entity.getType());
        }
        new ArrayList<>(maxHealthAttribute.getModifiers()).forEach(maxHealthAttribute::removeModifier);
        maxHealthAttribute.setBaseValue(maxHealth);
    }
}
