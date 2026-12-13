package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IArrowContainer;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.items.CrucifixItem;
import de.teamlapen.vampirism.items.crossbow.ArrowContainer;
import de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.DoubleCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.TechCrossbowItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fixture-assisted tests for production hunter item callbacks. */
public final class HunterEquipmentGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enhancedSingleCrossbowLoadsAndFiresOneBolt(GameTestHelper helper) {
        BasicCrossbowItem item = (BasicCrossbowItem) ModItems.ENHANCED_CROSSBOW;
        ServerPlayer player = makeHunterPlayer(helper);
        ItemStack weapon = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL));

        helper.assertTrue(item.getChargeDurationMod(weapon) == 15,
                "enhanced single crossbow must use Forge's 15-tick charge duration");
        helper.assertTrue(Math.abs(item.getShootingPowerMod(weapon) - 4.725F) < 0.001F,
                "enhanced single crossbow must use Forge's 1.5 arrow velocity");
        helper.assertTrue(item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "Hunter may start charging the enhanced single crossbow without a double-crossbow skill");
        item.releaseUsing(weapon, helper.getLevel(), player, item.getUseDuration(weapon) - 15);
        helper.assertTrue(CrossbowItem.isCharged(weapon), "one legal arrow must become a charged projectile");
        helper.assertTrue(weapon.getTag().getList("ChargedProjectiles", 10).size() == 1,
                "enhanced single crossbow must store exactly one projectile");
        helper.assertTrue(player.getInventory().getItem(1).isEmpty(), "the single loaded arrow must be consumed once");

        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        var arrows = helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                new AABB(player.blockPosition()).inflate(16.0D), arrow -> arrow.getOwner() == player);
        helper.assertTrue(arrows.size() == 1, "the production shot path must create one real crossbow arrow");
        helper.assertTrue(!CrossbowItem.isCharged(weapon), "single shot must clear its charged state");
        helper.assertTrue(weapon.getDamageValue() == 1, "each fired bolt costs one durability point");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void crossbowDamageBoundaryAndAboveLimitDoNotDuplicateShots(GameTestHelper helper) {
        verifySingleShotAtDamage(helper, ModItems.BASIC_CROSSBOW.getMaxDamage() - 1);
        verifySingleShotAtDamage(helper, ModItems.BASIC_CROSSBOW.getMaxDamage() + 120);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void allRegisteredCrossbowsMatchForgeDurabilityAndAmmoSelection(GameTestHelper helper) {
        Item[] crossbows = {
                ModItems.BASIC_CROSSBOW,
                ModItems.BASIC_DOUBLE_CROSSBOW,
                ModItems.BASIC_TECH_CROSSBOW,
                ModItems.ENHANCED_CROSSBOW,
                ModItems.ENHANCED_DOUBLE_CROSSBOW,
                ModItems.ENHANCED_TECH_CROSSBOW
        };
        int[] expectedDurability = {465, 465, 930, 930, 930, 1860};
        for (int index = 0; index < crossbows.length; index++) {
            helper.assertTrue(crossbows[index].getMaxDamage() == expectedDurability[index],
                    "Forge durability mismatch for " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(crossbows[index])
                            + ": expected=" + expectedDurability[index] + " actual=" + crossbows[index].getMaxDamage());
        }

        BasicCrossbowItem single = (BasicCrossbowItem) ModItems.ENHANCED_CROSSBOW;
        ItemStack stack = new ItemStack(single);
        single.setAmmunition(stack, ModItems.CROSSBOW_ARROW_TELEPORT);
        helper.assertTrue(single.getAmmunition(stack).orElseThrow() == ModItems.CROSSBOW_ARROW_TELEPORT,
                "selected ammo registry id must survive the actual ItemStack NBT round trip");
        helper.assertTrue(single.getSupportedProjectiles(stack).test(new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT)),
                "selected Vampirism arrow must remain loadable");
        helper.assertTrue(!single.getSupportedProjectiles(stack).test(new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL)),
                "selected ammo filter must reject a different Vampirism arrow");
        single.setAmmunition(stack, (Item) null);
        helper.assertTrue(single.getAmmunition(stack).isEmpty()
                        && single.getSupportedProjectiles(stack).test(new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL)),
                "clearing selection must restore the Forge all-arrow filter");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void basicTechCrossbowConsumesOneMagazineRoundPerShot(GameTestHelper helper) {
        verifyTechCrossbowCycle(helper, (TechCrossbowItem) ModItems.BASIC_TECH_CROSSBOW, 40, 1.6F);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void enhancedTechCrossbowConsumesOneMagazineRoundPerShot(GameTestHelper helper) {
        verifyTechCrossbowCycle(helper, (TechCrossbowItem) ModItems.ENHANCED_TECH_CROSSBOW, 30, 1.7F);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void basicDoubleCrossbowLoadsAndFiresTwoBolts(GameTestHelper helper) {
        verifyDoubleCrossbowCycle(helper, ModItems.BASIC_DOUBLE_CROSSBOW, 2, 20, 1.0F);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enhancedDoubleCrossbowLoadsAndFiresTwoBolts(GameTestHelper helper) {
        verifyDoubleCrossbowCycle(helper, ModItems.ENHANCED_DOUBLE_CROSSBOW, 2, 15, 1.5F);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void doubleCrossbowLoadsOneBoltWhenOnlyOneIsAvailable(GameTestHelper helper) {
        verifyDoubleCrossbowCycle(helper, ModItems.BASIC_DOUBLE_CROSSBOW, 1, 20, 1.0F);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void doubleCrossbowRejectsMissingSkillAndBoltMagazine(GameTestHelper helper) {
        DoubleCrossbowItem item = (DoubleCrossbowItem) ModItems.BASIC_DOUBLE_CROSSBOW;
        ServerPlayer player = makeHunterPlayer(helper);
        ItemStack weapon = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        ItemStack magazine = new ItemStack(ModItems.TECH_CROSSBOW_AMMO_PACKAGE);
        IArrowContainer container = (IArrowContainer) magazine.getItem();
        helper.assertTrue(container.addArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL)),
                "control magazine must contain one ordinary Vampirism bolt");
        player.getInventory().setItem(1, magazine);

        InteractionResultHolder<ItemStack> withoutSkill = item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!withoutSkill.getResult().consumesAction(),
                "Forge double-crossbow skill gate must reject use without double_crossbow");

        enableDoubleCrossbowSkill(player);
        InteractionResultHolder<ItemStack> withMagazine = item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!withMagazine.getResult().consumesAction(),
                "Forge DoubleCrossbowItem accepts individual Vampirism arrows, not IArrowContainer magazines");
        helper.assertTrue(container.getArrows(magazine).size() == 1,
                "unsupported magazine must retain its exact contents");
        helper.assertTrue(!CrossbowItem.isCharged(weapon), "failed use must leave crossbow uncharged");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void techMagazineKeepsForgeNormalBoltWhitelist(GameTestHelper helper) {
        IArrowContainer container = (IArrowContainer) ModItems.TECH_CROSSBOW_AMMO_PACKAGE;
        ItemStack magazine = new ItemStack(ModItems.TECH_CROSSBOW_AMMO_PACKAGE);
        helper.assertTrue(container.canContainArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL)),
                "normal bolt remains insertable");
        helper.assertTrue(!container.canContainArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT)),
                "teleport bolt remains excluded by the Forge clip predicate");
        helper.assertTrue(!container.canContainArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_SPITFIRE)),
                "spitfire bolt remains excluded by the Forge clip predicate");
        helper.assertTrue(!container.canContainArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER)),
                "vampire-killer bolt remains excluded by the Forge clip predicate");

        ServerPlayer player = makeHunterPlayer(helper);
        ItemStack rejectedTeleportBolt = new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT, 2);
        boolean clickHandled = ((ArrowContainer) magazine.getItem()).overrideOtherStackedOnMe(
                magazine, rejectedTeleportBolt, new Slot(player.getInventory(), 0, 0, 0),
                ClickAction.SECONDARY, player, SlotAccess.NULL);
        helper.assertTrue(clickHandled && rejectedTeleportBolt.getCount() == 2 && container.getArrows(magazine).isEmpty(),
                "real secondary-click insertion callback must reject unsupported bolts without consuming them");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void hunterAxeAttackRequiresHunterFactionAndMinimumLevel(GameTestHelper helper) {
        VampireMinionEntity vampireTarget = makeVampireTarget(helper, 2.5D, 1.0D, 0.5D);
        float targetHealth = vampireTarget.getHealth();

        ServerPlayer underLevelHunter = makeHunterPlayer(helper, 5);
        underLevelHunter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HUNTER_AXE_ENHANCED));
        underLevelHunter.attack(vampireTarget);
        helper.assertTrue(vampireTarget.getHealth() == targetHealth,
                "enhanced Hunter axe must reject a Hunter below level 6 at the authoritative attack path");

        ServerPlayer wrongFaction = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(wrongFaction)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 14),
                "control attacker must be a high-level Vampire");
        wrongFaction.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HUNTER_AXE_ENHANCED));
        wrongFaction.attack(vampireTarget);
        helper.assertTrue(vampireTarget.getHealth() == targetHealth,
                "high level does not bypass a Hunter-only weapon faction restriction");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enhancedHunterAxeAddsForgeVampireDamageMultiplierOnlyToVampireTargets(GameTestHelper helper) {
        ServerPlayer hunter = makeHunterPlayer(helper, 6);
        ItemStack axe = new ItemStack(ModItems.HUNTER_AXE_ENHANCED);
        hunter.setItemInHand(InteractionHand.MAIN_HAND, axe);
        hunter.setOnGround(true);
        hunter.setSprinting(false);
        hunter.fallDistance = 0.0F;

        VampireMinionEntity vampireTarget = makeVampireTarget(helper, 2.5D, 1.0D, 0.5D);
        helper.assertTrue(!vampireTarget.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                "multiplier fixture must isolate weapon damage from the random level-2 Resistance II effect");
        float vampireHealth = vampireTarget.getHealth();
        float attackStrength = hunter.getAttackStrengthScale(0.5F);
        float weaponDamage = (float) hunter.getAttributeValue(Attributes.ATTACK_DAMAGE)
                * (0.2F + attackStrength * attackStrength * 0.8F);
        hunter.attack(vampireTarget);
        float vampireDamage = vampireHealth - vampireTarget.getHealth();
        helper.assertTrue(Math.abs(vampireDamage - weaponDamage * 1.3F) < 0.05F,
                "enhanced axe's Forge 1.3 multiplier must apply to its weapon damage against Vampires; expected="
                        + (weaponDamage * 1.3F) + " actual=" + vampireDamage);

        Cow neutralTarget = makeCow(helper, helper.absolutePos(BlockPos.ZERO).getX() + 2.5D,
                helper.absolutePos(BlockPos.ZERO).getY() + 1.0D,
                helper.absolutePos(BlockPos.ZERO).getZ() + 2.5D);
        neutralTarget.setHealth(10.0F);
        neutralTarget.setAbsorptionAmount(0.0F);
        float neutralStrength = hunter.getAttackStrengthScale(0.5F);
        float neutralWeaponDamage = (float) hunter.getAttributeValue(Attributes.ATTACK_DAMAGE)
                * (0.2F + neutralStrength * neutralStrength * 0.8F);
        hunter.attack(neutralTarget);
        float neutralDamage = 10.0F - neutralTarget.getHealth();
        helper.assertTrue(Math.abs(neutralDamage - neutralWeaponDamage) < 0.05F,
                "the Hunter axe must not apply its Vampire damage multiplier to a neutral target");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void disconnectedMockPlayerDoesNotTeleportAndTeleportBoltCannotBePickedUp(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer player = makeHunterPlayer(helper);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.getLevel().setBlock(origin.offset(x, y, 6), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        BasicCrossbowItem crossbow = (BasicCrossbowItem) ModItems.BASIC_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT));
        double startZ = player.getZ();
        InteractionResultHolder<ItemStack> start = crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(start.getResult().consumesAction(), "hunter must start charging the production crossbow");
        crossbow.releaseUsing(weapon, helper.getLevel(), player, weapon.getUseDuration() - crossbow.getChargeDurationMod(weapon));
        helper.assertTrue(CrossbowItem.isCharged(weapon), "teleport bolt must be stored in the charged projectile NBT");
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        helper.runAfterDelay(30, () -> {
            var arrows = helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                    new AABB(origin).inflate(16.0D), arrow -> arrow.getOwner() == player && arrow.getArrowType()
                            == de.teamlapen.vampirism.items.CrossbowArrowItem.EnumArrowType.TELEPORT);
            helper.assertTrue(arrows.size() == 1, "one production shot must leave one teleport bolt entity");
            CrossbowArrowEntity arrow = arrows.get(0);
            helper.assertTrue(arrow.pickup == net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED,
                    "Forge CrossbowArrowItem marks special bolts as non-pickupable");
            helper.assertTrue(arrow.saveWithoutId(new CompoundTag()).getBoolean("inGround"),
                    "teleport bolt must have completed its first block collision before the connection guard is checked");
            helper.assertTrue(!player.connection.isAcceptingMessages(),
                    "GameTest mock player must be recognized as disconnected for the Forge connection guard");
            helper.assertTrue(Math.abs(player.getZ() - startZ) < 1.0D,
                    "teleport bolt must not move a disconnected mock player");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void normalCrucifixSlowsUndeadOnlyWhileItApproaches(GameTestHelper helper) {
        ServerPlayer owner = makeHunterPlayer(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 4.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        Zombie approaching = makeZombie(helper, origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        approaching.setDeltaMovement(0.2D, 0.0D, 0.0D);

        CrucifixItem crucifix = (CrucifixItem) ModItems.CRUCIFIX_NORMAL;
        crucifix.onUseTick(helper.getLevel(), owner, new ItemStack(crucifix), 1);
        helper.assertTrue(Math.abs(approaching.getDeltaMovement().x - 0.1D) < 0.001D,
                "normal crucifix halves an eligible undead's horizontal velocity toward its holder");

        Zombie retreating = makeZombie(helper, origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        retreating.setDeltaMovement(-0.2D, 0.0D, 0.0D);
        crucifix.onUseTick(helper.getLevel(), owner, new ItemStack(crucifix), 1);
        helper.assertTrue(Math.abs(retreating.getDeltaMovement().x + 0.2D) < 0.001D,
                "crucifix does not slow eligible undead moving away from its holder");

        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "control cow type must be registered");
        cow.setNoAi(true);
        cow.setPos(origin.getX() + 2.0D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        cow.setDeltaMovement(0.2D, 0.0D, 0.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "control cow must be added to the test level");
        crucifix.onUseTick(helper.getLevel(), owner, new ItemStack(crucifix), 1);
        helper.assertTrue(Math.abs(cow.getDeltaMovement().x - 0.2D) < 0.001D,
                "crucifix does not affect a nearby non-undead animal");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void crucifixAppliesForgeGroundCollisionCorrection(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        helper.getLevel().setBlock(origin.offset(1, 0, 0), Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer owner = makeHunterPlayer(helper);
        owner.setPos(origin.getX() + 3.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        Zombie target = makeZombie(helper, origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        target.setOnGround(true);
        target.setDeltaMovement(0.2D, -0.1D, 0.0D);

        CrucifixItem crucifix = (CrucifixItem) ModItems.CRUCIFIX_NORMAL;
        crucifix.onUseTick(helper.getLevel(), owner, new ItemStack(crucifix), 1);
        Vec3 movement = target.getDeltaMovement();
        helper.assertTrue(Math.abs(movement.y) < 0.001D,
                "downward movement clipped by the floor must be cleared per Forge collision handling");
        helper.assertTrue(movement.x > 0.0D && movement.x < 0.2D,
                "the same tick must still slow the undead's horizontal approach");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void striderComponentCreationUsesRegisteredDefaultAttributes(GameTestHelper helper) {
        var strider = EntityType.STRIDER.create(helper.getLevel());
        helper.assertTrue(strider != null, "strider type must be created without a component-construction failure");
        strider.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 1.5D,
                helper.absolutePos(BlockPos.ZERO).getY() + 1.0D,
                helper.absolutePos(BlockPos.ZERO).getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(strider), "strider must join the disposable test level");
        int maxBlood = VampirismComponentKeys.EXTENDED_CREATURE.get(strider).getMaxBlood();
        helper.assertTrue(maxBlood > 0,
                "the animal component must keep a valid positive registry blood value after early CCA construction");
        helper.succeed();
    }

    private static void verifyDoubleCrossbowCycle(GameTestHelper helper, Item registeredItem, int ammoCount,
                                                  int chargeTime, float velocity) {
        DoubleCrossbowItem item = (DoubleCrossbowItem) registeredItem;
        ServerPlayer player = makeHunterPlayer(helper);
        enableDoubleCrossbowSkill(player);
        ItemStack weapon = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, ammoCount));

        helper.assertTrue(item.getChargeDurationMod(weapon) == chargeTime,
                "registered double crossbow must use its Forge charge duration");
        helper.assertTrue(Math.abs(item.getShootingPowerMod(weapon) - 3.15F * velocity) < 0.001F,
                "registered double crossbow must use its Forge projectile speed");
        InteractionResultHolder<ItemStack> start = item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(start.getResult().consumesAction() && player.isUsingItem(),
                "eligible hunter must enter normal crossbow charge through Item.use");

        item.releaseUsing(weapon, helper.getLevel(), player, item.getUseDuration(weapon) - chargeTime);
        helper.assertTrue(CrossbowItem.isCharged(weapon), "release must charge with available valid bolts");
        int chargedCount = weapon.getTag().getList("ChargedProjectiles", 10).size();
        helper.assertTrue(chargedCount == ammoCount,
                "loaded projectile NBT must contain exactly the available one or two bolts; count=" + chargedCount);
        helper.assertTrue(player.getInventory().getItem(1).isEmpty(),
                "exactly the loaded direct bolts must be consumed; remaining=" + player.getInventory().getItem(1));

        InteractionResultHolder<ItemStack> shot = item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(shot.getResult().consumesAction(), "charged weapon use must execute the production shot path");
        int fired = helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                        new AABB(player.blockPosition()).inflate(16.0D), arrow -> arrow.getOwner() == player)
                .size();
        helper.assertTrue(fired == ammoCount,
                "actual server level must contain the expected number of owned crossbow arrows; fired=" + fired);
        helper.assertTrue(!CrossbowItem.isCharged(weapon), "shot must clear the charged state");
        helper.assertTrue(weapon.getDamageValue() == ammoCount,
                "each fired bolt must consume exactly one durability point; damage=" + weapon.getDamageValue());
        helper.succeed();
    }

    private static void verifyTechCrossbowCycle(GameTestHelper helper, TechCrossbowItem item,
                                                 int chargeTime, float velocity) {
        ServerPlayer player = makeHunterPlayer(helper);
        VampirismComponentKeys.HUNTER_PLAYER.get(player).getSkillHandler().enableSkill(HunterSkills.TECH_WEAPONS);
        ItemStack weapon = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        ItemStack magazine = new ItemStack(ModItems.TECH_CROSSBOW_AMMO_PACKAGE);
        ItemStack looseBolts = new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 2);
        boolean inserted = ((ArrowContainer) magazine.getItem()).overrideOtherStackedOnMe(
                magazine, looseBolts, new Slot(player.getInventory(), 1, 0, 0),
                ClickAction.SECONDARY, player, SlotAccess.NULL);
        IArrowContainer container = (IArrowContainer) magazine.getItem();
        helper.assertTrue(inserted && looseBolts.isEmpty() && container.getArrows(magazine).size() == 2,
                "the production secondary-click callback must fill a magazine from loose bolts");
        player.getInventory().setItem(1, magazine);

        helper.assertTrue(item.getChargeDurationMod(weapon) == chargeTime,
                "tech crossbow must use its Forge charge duration");
        helper.assertTrue(Math.abs(item.getShootingPowerMod(weapon) - 3.15F * velocity) < 0.001F,
                "tech crossbow must use its Forge projectile speed");
        helper.assertTrue(item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "Hunter with tech_weapons must begin charging with the magazine");
        item.releaseUsing(weapon, helper.getLevel(), player, item.getUseDuration(weapon) - chargeTime);
        helper.assertTrue(CrossbowItem.isCharged(weapon), "non-empty magazine must load the tech crossbow");
        helper.assertTrue(container.getArrows(magazine).isEmpty(),
                "loaded rounds must be removed from the source magazine exactly once");
        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        int fired = helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                        new AABB(player.blockPosition()).inflate(16.0D), arrow -> arrow.getOwner() == player)
                .size();
        helper.assertTrue(fired == 1, "one tech-crossbow use must create one real arrow");
        helper.assertTrue(CrossbowItem.isCharged(weapon)
                        && weapon.getTag().getList("ChargedProjectiles", 10).size() == 1,
                "one unused magazine round must remain loaded after the first semi-auto shot");
        helper.assertTrue(weapon.getDamageValue() == 1,
                "the semi-auto tech crossbow consumes one durability per fired round");
        helper.succeed();
    }

    private static void verifySingleShotAtDamage(GameTestHelper helper, int initialDamage) {
        BasicCrossbowItem item = (BasicCrossbowItem) ModItems.BASIC_CROSSBOW;
        ServerPlayer player = makeHunterPlayer(helper);
        ItemStack weapon = new ItemStack(item);
        weapon.setDamageValue(initialDamage);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL));

        helper.assertTrue(item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "a damaged vanilla item stack must still enter the ordinary use path");
        item.releaseUsing(weapon, helper.getLevel(), player, item.getUseDuration(weapon) - item.getChargeDurationMod(weapon));
        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        int fired = helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                        new AABB(player.blockPosition()).inflate(16.0D), arrow -> arrow.getOwner() == player)
                .size();
        helper.assertTrue(fired == 1,
                "crossing or exceeding the new durability limit must not duplicate or suppress the single shot; damage="
                        + initialDamage + " fired=" + fired);
    }

    private static ServerPlayer makeHunterPlayer(GameTestHelper helper) {
        return makeHunterPlayer(helper, 1);
    }

    private static ServerPlayer makeHunterPlayer(GameTestHelper helper, int level) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, level),
                "fixture player must be assigned to Hunter faction");
        player.getAbilities().instabuild = false;
        return player;
    }

    private static void enableDoubleCrossbowSkill(ServerPlayer player) {
        VampirismComponentKeys.HUNTER_PLAYER.get(player).getSkillHandler().enableSkill(HunterSkills.DOUBLE_CROSSBOW);
    }

    private static Zombie makeZombie(GameTestHelper helper, double x, double y, double z) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie type must be registered");
        zombie.setNoAi(true);
        zombie.setPos(x, y, z);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "zombie must be added to the test level");
        return zombie;
    }

    private static Cow makeCow(GameTestHelper helper, double x, double y, double z) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "neutral control cow type must be created");
        cow.setNoAi(true);
        cow.setPos(x, y, z);
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "neutral cow must be added to the test level");
        return cow;
    }

    private static VampireMinionEntity makeVampireTarget(GameTestHelper helper, double x, double y, double z) {
        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered Vampire minion must be available as a damageable faction target");
        vampire.setNoAi(true);
        vampire.setPos(x, y, z);
        // ENTITY_LOAD assigns a random world-difficulty level to unset minions.
        // Level 2 grants Resistance II and reduces the target damage by exactly 40%.
        // Pin level 0 before joining so the weapon multiplier test measures only axe damage.
        vampire.setEntityLevel(0);
        vampire.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
        vampire.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0.0D);
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            vampire.setItemSlot(slot, ItemStack.EMPTY);
        }
        helper.assertTrue(vampire.getArmorValue() == 0,
                "Vampire target fixture must have no armor so actual hurt damage equals the attack modifier");
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "Vampire target must be added to the GameTest level");
        return vampire;
    }
}
