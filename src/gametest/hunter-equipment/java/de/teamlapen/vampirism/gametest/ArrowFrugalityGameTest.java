package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IArrowContainer;
import de.teamlapen.vampirism.core.ModEnchantments;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.TechCrossbowItem;
import de.teamlapen.vampirism.util.OilUtils;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Production-path Arrow Frugality and projectile conservation tests. */
public final class ArrowFrugalityGameTest {
    private static final String CHARGED_PROJECTILES = "ChargedProjectiles";

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void retainedSingleFrugalityRoundCannotBeRecoveredButPaidRoundCan(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 20);

        ShotObservation retained = fireBasic(helper, ModItems.BASIC_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 1, 0, 0.0D);
        ShotObservation consumed = fireBasic(helper, ModItems.ENHANCED_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 1, 2, 4.0D);

        helper.runAfterDelay(35, () -> {
            helper.assertTrue(isInGround(retained.arrow()) && isInGround(consumed.arrow()),
                    "both production projectiles must collide with the prepared wall before pickup checks");
            helper.assertTrue(retained.retained() && CrossbowItem.isCharged(retained.weapon())
                            && chargedCount(retained.weapon()) == 1
                            && retained.arrow().pickup == AbstractArrow.Pickup.DISALLOWED,
                    "a retained free shot must remain loaded while its world projectile cannot be picked up");

            CompoundTag saved = retained.arrow().saveWithoutId(new CompoundTag());
            CrossbowArrowEntity reconstructed = ModEntities.CROSSBOW_ARROW.create(helper.getLevel());
            helper.assertTrue(reconstructed != null, "registered crossbow arrow type must reconstruct from its saved entity data");
            reconstructed.load(saved);
            helper.assertTrue(reconstructed.pickup == AbstractArrow.Pickup.DISALLOWED,
                    "vanilla entity serialization must retain the non-pickupable state");

            ServerPlayer secondSurvivor = makeHunterPlayer(helper, origin, 0.0D);
            ServerPlayer creative = makeHunterPlayer(helper, origin, 0.0D);
            creative.getAbilities().instabuild = true;
            int freeBefore = secondSurvivor.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
            retained.arrow().playerTouch(retained.shooter());
            retained.arrow().playerTouch(secondSurvivor);
            retained.arrow().playerTouch(creative);
            reconstructed.playerTouch(secondSurvivor);
            helper.assertTrue(secondSurvivor.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL) == freeBefore
                            && retained.arrow().isAlive() && reconstructed.isAlive(),
                    "neither the shooter, another survival player nor a creative player may recover a retained round");

            int freeAfterAttempts = secondSurvivor.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
            helper.assertTrue(freeAfterAttempts == freeBefore,
                    "all player pickup attempts leave the retained projectile unavailable");
            int paidBefore = secondSurvivor.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
            consumed.arrow().playerTouch(secondSurvivor);
            int paidAfter = secondSurvivor.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
            helper.assertTrue(!consumed.retained() && !CrossbowItem.isCharged(consumed.weapon())
                            && consumed.arrow().pickup == AbstractArrow.Pickup.ALLOWED
                            && paidAfter == paidBefore + 1 && !consumed.arrow().isAlive(),
                    "a consumed normal arrow remains recoverable through the real arrow pickup callback");
            System.out.println("[RC1-WEAPON-W01-SINGLE] retainedSeed=" + retained.seed()
                    + " retainedPickup=" + retained.arrow().pickup + " reconstructedPickup=" + reconstructed.pickup
                    + " freeInventoryDelta=" + (freeAfterAttempts - freeBefore)
                    + " paidSeed=" + consumed.seed() + " paidPickup=" + consumed.arrow().pickup
                    + " paidRecoveryDelta=" + (paidAfter - paidBefore));
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void retainedDoubleCrossbowRoundsAndPartialLoadAreNonRecoverable(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 12);
        ShotObservation basic = fireBasic(helper, ModItems.BASIC_DOUBLE_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 3, seedForRoll(2, true), 0.0D, 2, 0);
        ShotObservation enhanced = fireBasic(helper, ModItems.ENHANCED_DOUBLE_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 3, seedForRoll(2, true), 4.0D, 2, 0);
        ShotObservation partial = fireBasic(helper, ModItems.BASIC_DOUBLE_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 3, seedForRoll(2, true), 8.0D, 1, 0);

        helper.runAfterDelay(35, () -> {
            for (ShotObservation shot : List.of(basic, enhanced, partial)) {
                helper.assertTrue(shot.retained() && CrossbowItem.isCharged(shot.weapon())
                                && shot.arrows().stream().allMatch(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED),
                        "both registered double-crossbow tiers must make retained projectiles unavailable to pickup");
                helper.assertTrue(chargedCount(shot.weapon()) == shot.arrows().size(),
                        "all loaded paid rounds, including a partial one-round load, remain represented exactly once");
                ServerPlayer observer = makeHunterPlayer(helper, origin, 0.0D);
                int before = observer.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
                for (CrossbowArrowEntity arrow : shot.arrows()) {
                    arrow.playerTouch(observer);
                    helper.assertTrue(before == observer.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL)
                                    && arrow.isAlive(),
                            "second player cannot recover any retained double-crossbow projectile");
                }
            }
            helper.assertTrue(basic.arrows().size() == 2 && enhanced.arrows().size() == 2
                            && partial.arrows().size() == 1,
                    "double crossbows fire two loaded rounds, while the partial-load control fires one");
            System.out.println("[RC1-WEAPON-W01-DOUBLE] basic=2/2 enhanced=2/2 partial=1/1 pickup=DISALLOWED");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void retainedTechRoundIsNonRecoverableAndPaidMagazineRoundIsRecoverable(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 8);
        TechObservation basic = fireTwoTechRounds(helper, ModItems.BASIC_TECH_CROSSBOW, 0.0D);
        TechObservation enhanced = fireTwoTechRounds(helper, ModItems.ENHANCED_TECH_CROSSBOW, 4.0D);

        helper.runAfterDelay(35, () -> {
            for (TechObservation observation : List.of(basic, enhanced)) {
                helper.assertTrue(observation.retained().pickup == AbstractArrow.Pickup.DISALLOWED
                                && observation.paid().pickup == AbstractArrow.Pickup.ALLOWED
                                && chargedCount(observation.weapon()) == 2,
                        "each tech tier retains the original loaded magazine order after one retained and one paid shot");
                int before = observation.observer().getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
                observation.retained().playerTouch(observation.observer());
                helper.assertTrue(observation.observer().getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL) == before
                                && observation.retained().isAlive(),
                        "retained tech projectile is not recoverable");
                observation.paid().playerTouch(observation.observer());
                helper.assertTrue(observation.observer().getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL) == before + 1
                                && !observation.paid().isAlive(),
                        "consumed tech magazine round remains recoverable exactly once");
            }
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void tenPaidRoundsRemainExactlyRecoverableAcrossFrugalityLoop(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 8);
        ServerPlayer shooter = makeHunterPlayer(helper, origin, 0.0D);
        BasicCrossbowItem item = ModItems.BASIC_CROSSBOW;
        ItemStack weapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, 3), weapon);
        shooter.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        shooter.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 10));
        ConservationState state = new ConservationState(shooter, weapon, item, 10,
                makeHunterPlayer(helper, origin, 0.0D), makeHunterPlayer(helper, origin, 0.0D));
        state.creative.getAbilities().instabuild = true;
        fireNextConservationShot(helper, state);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void frugalityLevelsSpecialArrowIdentityAndLastDurabilityFollowPolicy(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 20);
        for (int level = 1; level <= 3; level++) {
            int chanceDenominator = Math.max(2, 4 - level);
            ShotObservation retained = fireBasic(helper, ModItems.BASIC_CROSSBOW,
                    ModItems.CROSSBOW_ARROW_NORMAL, level, seedForRoll(chanceDenominator, true), level * 2.0D);
            helper.assertTrue(retained.retained() && retained.arrow().pickup == AbstractArrow.Pickup.DISALLOWED,
                    "each enchantment level must preserve the arrow when its original chance roll succeeds; level=" + level);
            ShotObservation paid = fireBasic(helper, ModItems.ENHANCED_CROSSBOW,
                    ModItems.CROSSBOW_ARROW_NORMAL, level, seedForRoll(chanceDenominator, false), level * 2.0D + 1.0D);
            helper.assertTrue(!paid.retained() && paid.arrow().pickup == AbstractArrow.Pickup.ALLOWED,
                    "each enchantment level consumes and permits pickup when its original chance roll fails; level=" + level);
        }

        ShotObservation noEnchantment = fireBasic(helper, ModItems.BASIC_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 0, 0, 9.0D);
        helper.assertTrue(!noEnchantment.retained() && noEnchantment.arrow().pickup == AbstractArrow.Pickup.ALLOWED,
                "unenchantened crossbow control does not roll or retain ammunition");

        CrossbowArrowItem[] arrowItems = {
                ModItems.CROSSBOW_ARROW_NORMAL,
                ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER,
                ModItems.CROSSBOW_ARROW_SPITFIRE,
                ModItems.CROSSBOW_ARROW_TELEPORT
        };
        for (int index = 0; index < arrowItems.length; index++) {
            ShotObservation special = fireBasic(helper, ModItems.BASIC_CROSSBOW, arrowItems[index], 3,
                    seedForRoll(2, true),
                    10.0D + index);
            helper.assertTrue(special.arrow().getArrowType() == arrowItems[index].getType()
                            && special.arrow().pickup == AbstractArrow.Pickup.DISALLOWED,
                    "retained projectile must preserve the selected registered arrow variant and remain unavailable: "
                            + arrowItems[index].getType());
        }

        ShotObservation lastDurability = fireBasic(helper, ModItems.BASIC_CROSSBOW,
                ModItems.CROSSBOW_ARROW_NORMAL, 3, 0, 18.0D,
                1, ModItems.BASIC_CROSSBOW.getMaxDamage() - 1);
        helper.assertTrue(!lastDurability.retained() && !CrossbowItem.isCharged(lastDurability.weapon())
                        && lastDurability.arrow().pickup == AbstractArrow.Pickup.ALLOWED,
                "Frugality must not retain a round when firing it breaks the crossbow");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void infinityCreativeNpcAndMalformedChargeControlsPreservePickupAndAmmoRules(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        buildPickupWall(helper, origin, -1, 20);
        BasicCrossbowItem item = ModItems.BASIC_CROSSBOW;

        ServerPlayer infinityShooter = makeHunterPlayer(helper, origin, 0.0D);
        ItemStack infinityWeapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, 3,
                Enchantments.INFINITY_ARROWS, 1), infinityWeapon);
        infinityShooter.setItemInHand(InteractionHand.MAIN_HAND, infinityWeapon);
        infinityShooter.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL));
        chargeBasic(helper, item, infinityShooter, infinityWeapon);
        helper.assertTrue(infinityShooter.getInventory().getItem(1).getCount() == 1,
                "Infinity-compatible normal ammunition remains in the survival inventory after charge");
        infinityShooter.getRandom().setSeed(seedForRoll(2, true));
        item.use(helper.getLevel(), infinityShooter, InteractionHand.MAIN_HAND);
        CrossbowArrowEntity infinityFree = ownedArrows(helper, infinityShooter).get(0);
        helper.assertTrue(CrossbowItem.isCharged(infinityWeapon)
                        && infinityFree.pickup == AbstractArrow.Pickup.DISALLOWED
                        && infinityShooter.getInventory().getItem(1).getCount() == 1,
                "a retained Infinity shot remains nonrecoverable while the compatible inventory arrow remains untouched");

        ServerPlayer creativeShooter = makeHunterPlayer(helper, origin, 3.0D);
        creativeShooter.getAbilities().instabuild = true;
        ItemStack creativeWeapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, 3), creativeWeapon);
        creativeShooter.setItemInHand(InteractionHand.MAIN_HAND, creativeWeapon);
        helper.assertTrue(item.use(helper.getLevel(), creativeShooter, InteractionHand.MAIN_HAND)
                        .getResult().consumesAction(),
                "creative player may begin charging with production-provided ammunition");
        item.releaseUsing(creativeWeapon, helper.getLevel(), creativeShooter,
                item.getUseDuration(creativeWeapon) - item.getChargeDurationMod(creativeWeapon));
        creativeShooter.getRandom().setSeed(seedForRoll(2, true));
        item.use(helper.getLevel(), creativeShooter, InteractionHand.MAIN_HAND);
        CrossbowArrowEntity creativeFree = ownedArrows(helper, creativeShooter).get(0);
        helper.assertTrue(CrossbowItem.isCharged(creativeWeapon)
                        && creativeFree.pickup == AbstractArrow.Pickup.DISALLOWED,
                "Frugality DISALLOWED overrides creative-only pickup on retained projectiles");

        CrossbowArrowItem specialItem = ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER;
        ServerPlayer specialShooter = makeHunterPlayer(helper, origin, 6.0D);
        ItemStack specialWeapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(Enchantments.INFINITY_ARROWS, 1), specialWeapon);
        item.setAmmunition(specialWeapon, specialItem);
        specialShooter.setItemInHand(InteractionHand.MAIN_HAND, specialWeapon);
        specialShooter.getInventory().setItem(1, new ItemStack(specialItem));
        chargeBasic(helper, item, specialShooter, specialWeapon);
        int specialInventoryAfterCharge = specialShooter.getInventory().getItem(1).getCount();
        int expectedSpecialInventory = specialItem.isCanBeInfinite() ? 1 : 0;
        helper.assertTrue(specialInventoryAfterCharge == expectedSpecialInventory,
                "Infinity preserves special ammo only when the registered arrow says it supports Infinity");
        item.use(helper.getLevel(), specialShooter, InteractionHand.MAIN_HAND);
        CrossbowArrowEntity specialShot = ownedArrows(helper, specialShooter).get(0);
        helper.assertTrue(specialShot.getArrowType() == CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER
                        && specialShot.pickup == AbstractArrow.Pickup.DISALLOWED
                        && !CrossbowItem.isCharged(specialWeapon),
                "paid special arrow keeps its own non-pickup rule when Infinity does not permit its recovery");

        BasicHunterEntity npc = ModEntities.HUNTER.create(helper.getLevel());
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(npc != null && target != null, "registered hunter and vanilla target types must be constructible");
        npc.setNoAi(true);
        npc.setPos(origin.getX() + 9.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        target.setPos(origin.getX() + 9.5D, origin.getY() + 1.0D, origin.getZ() + 5.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(npc) && helper.getLevel().addFreshEntity(target),
                "actual registered NPC and target join the isolated server level");
        ItemStack npcWeapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, 3), npcWeapon);
        npc.setItemSlot(EquipmentSlot.MAINHAND, npcWeapon);
        npc.setTarget(target);
        item.releaseUsing(npcWeapon, helper.getLevel(), npc,
                item.getUseDuration(npcWeapon) - item.getChargeDurationMod(npcWeapon));
        helper.assertTrue(CrossbowItem.isCharged(npcWeapon), "normal Hunter NPC charge callback loads its configured bolt");
        npc.performCrossbowAttack(npc, 1.6F);
        CrossbowArrowEntity npcArrow = ownedArrows(helper, npc).get(0);
        helper.assertTrue(!CrossbowItem.isCharged(npcWeapon)
                        && npcArrow.pickup == AbstractArrow.Pickup.CREATIVE_ONLY,
                "the BasicHunter IVampirismCrossbowUser path retains its existing non-player pickup and no-Frugality contract");

        ServerPlayer malformedShooter = makeHunterPlayer(helper, origin, 12.0D);
        ItemStack malformedWeapon = new ItemStack(item);
        malformedShooter.setItemInHand(InteractionHand.MAIN_HAND, malformedWeapon);
        malformedShooter.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL));
        chargeBasic(helper, item, malformedShooter, malformedWeapon);
        ListTag validProjectiles = malformedWeapon.getTag().getList(CHARGED_PROJECTILES, 10).copy();
        ListTag malformedProjectiles = new ListTag();
        malformedProjectiles.add(new ItemStack(Items.AIR).save(new CompoundTag()));
        malformedProjectiles.add(validProjectiles.getCompound(0).copy());
        malformedWeapon.getOrCreateTag().put(CHARGED_PROJECTILES, malformedProjectiles);
        CrossbowItem.setCharged(malformedWeapon, true);
        item.use(helper.getLevel(), malformedShooter, InteractionHand.MAIN_HAND);
        helper.assertTrue(ownedArrows(helper, malformedShooter).size() == 1
                        && !CrossbowItem.isCharged(malformedWeapon) && chargedCount(malformedWeapon) == 0,
                "malformed empty NBT entries are ignored while the valid loaded projectile fires exactly once");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void hunterMeleeGlintPredicatesMatchRegisteredForgeItemClasses(GameTestHelper helper) {
        Item[] hunterAxes = {
                ModItems.HUNTER_AXE_NORMAL,
                ModItems.HUNTER_AXE_ENHANCED,
                ModItems.HUNTER_AXE_ULTIMATE
        };
        for (Item axe : hunterAxes) {
            ItemStack plain = new ItemStack(axe);
            helper.assertTrue(!plain.hasFoil(), "unenchanted Hunter Axe control has no enchantment glint");
            ItemStack enchanted = plain.copy();
            EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.VAMPIRE_SLAYER, 1), enchanted);
            helper.assertTrue(enchanted.isEnchanted() && !enchanted.hasFoil(),
                    "all Hunter Axe tiers preserve Forge's explicit no-glint predicate despite enchantment NBT");
        }

        ItemStack pitchfork = new ItemStack(ModItems.PITCHFORK);
        ItemStack stake = new ItemStack(ModItems.STAKE);
        helper.assertTrue(!pitchfork.hasFoil() && !stake.hasFoil(),
                "unenchanted Pitchfork and Stake do not show enchantment glint");
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.VAMPIRE_SLAYER, 1), pitchfork);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.VAMPIRE_SLAYER, 1), stake);
        helper.assertTrue(pitchfork.hasFoil() && stake.hasFoil(),
                "Pitchfork and Stake inherit vanilla SwordItem glint for the registered Hunter enchantment");

        ItemStack oilOnly = new ItemStack(ModItems.STAKE);
        OilUtils.setAppliedOil(oilOnly, ModOils.POISON.get());
        helper.assertTrue(OilUtils.hasAppliedOil(oilOnly) && !oilOnly.isEnchanted() && !oilOnly.hasFoil(),
                "applied weapon oil alone is not enchantment glint");

        ItemStack crossbow = new ItemStack(ModItems.BASIC_CROSSBOW);
        EnchantmentHelper.setEnchantments(Map.of(Enchantments.QUICK_CHARGE, 1), crossbow);
        helper.assertTrue(crossbow.hasFoil(), "registered crossbow remains a positive vanilla glint control");
        System.out.println("[RC1-WEAPON-W02] hunterAxes=3/no-foil pitchfork=foil stake=foil oilOnly=no-foil crossbow=foil");
        helper.succeed();
    }

    private static ShotObservation fireBasic(GameTestHelper helper, Item registeredItem,
                                             CrossbowArrowItem arrowItem, int frugalityLevel,
                                             long seed, double xOffset) {
        return fireBasic(helper, registeredItem, arrowItem, frugalityLevel, seed, xOffset, 1, 0);
    }

    private static void chargeBasic(GameTestHelper helper, BasicCrossbowItem item,
                                    ServerPlayer shooter, ItemStack weapon) {
        helper.assertTrue(item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "production Item.use must begin charging the registered crossbow");
        item.releaseUsing(weapon, helper.getLevel(), shooter,
                item.getUseDuration(weapon) - item.getChargeDurationMod(weapon));
        helper.assertTrue(CrossbowItem.isCharged(weapon) && chargedCount(weapon) > 0,
                "production releaseUsing must place at least one valid arrow in charged NBT");
    }

    private static ShotObservation fireBasic(GameTestHelper helper, Item registeredItem,
                                             CrossbowArrowItem arrowItem, int frugalityLevel,
                                             long seed, double xOffset, int arrowCount, int initialDamage) {
        BasicCrossbowItem item = (BasicCrossbowItem) registeredItem;
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer shooter = makeHunterPlayer(helper, origin, xOffset);
        if (item == ModItems.BASIC_DOUBLE_CROSSBOW || item == ModItems.ENHANCED_DOUBLE_CROSSBOW) {
            VampirismComponentKeys.HUNTER_PLAYER.get(shooter).getSkillHandler().enableSkill(HunterSkills.DOUBLE_CROSSBOW);
        }
        ItemStack weapon = new ItemStack(item);
        weapon.setDamageValue(initialDamage);
        if (frugalityLevel > 0) {
            EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, frugalityLevel), weapon);
        }
        if (arrowItem != ModItems.CROSSBOW_ARROW_NORMAL) {
            item.setAmmunition(weapon, arrowItem);
        }
        shooter.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        shooter.getInventory().setItem(1, new ItemStack(arrowItem, arrowCount));
        helper.assertTrue(item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "registered Hunter crossbow must start charging its supported paid arrow");
        item.releaseUsing(weapon, helper.getLevel(), shooter,
                item.getUseDuration(weapon) - item.getChargeDurationMod(weapon));
        helper.assertTrue(CrossbowItem.isCharged(weapon) && chargedCount(weapon) == arrowCount,
                "production charge path must put exactly the available paid round(s) in charged NBT");

        int frugalityRoll = -1;
        if (frugalityLevel > 0) {
            shooter.getRandom().setSeed(seed);
            frugalityRoll = shooter.getRandom().nextInt(Math.max(2, 4 - frugalityLevel));
        }
        shooter.getRandom().setSeed(seed);
        item.use(helper.getLevel(), shooter, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = ownedArrows(helper, shooter);
        int expectedFired = item == ModItems.BASIC_DOUBLE_CROSSBOW || item == ModItems.ENHANCED_DOUBLE_CROSSBOW
                ? Math.min(arrowCount, 2) : 1;
        helper.assertTrue(fired.size() == expectedFired,
                "actual server shooting path must emit the expected projectile count; expected=" + expectedFired
                        + " actual=" + fired.size());
        boolean retained = CrossbowItem.isCharged(weapon);
        boolean durabilityAllowsRetention = (long) initialDamage + expectedFired < weapon.getMaxDamage();
        boolean expectedRetained = durabilityAllowsRetention && frugalityLevel > 0 && frugalityRoll == 0;
        helper.assertTrue(retained == expectedRetained,
                "charged state must follow the original one-roll Frugality formula; level=" + frugalityLevel
                        + " seed=" + seed + " predictedRoll=" + frugalityRoll + " retained=" + retained);
        return new ShotObservation(seed, shooter, weapon, fired, retained);
    }

    private static TechObservation fireTwoTechRounds(GameTestHelper helper, TechCrossbowItem item, double xOffset) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer player = makeHunterPlayer(helper, origin, xOffset);
        VampirismComponentKeys.HUNTER_PLAYER.get(player).getSkillHandler().enableSkill(HunterSkills.TECH_WEAPONS);
        ItemStack weapon = new ItemStack(item);
        EnchantmentHelper.setEnchantments(Map.of(ModEnchantments.CROSSBOW_FRUGALITY, 3), weapon);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        ItemStack magazine = new ItemStack(ModItems.TECH_CROSSBOW_AMMO_PACKAGE);
        IArrowContainer container = (IArrowContainer) magazine.getItem();
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(container.addArrow(magazine, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL)),
                    "registered tech magazine must accept each supported normal arrow");
        }
        player.getInventory().setItem(1, magazine);
        helper.assertTrue(item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "eligible Hunter must charge the registered tech crossbow from its production magazine");
        item.releaseUsing(weapon, helper.getLevel(), player, item.getUseDuration(weapon) - item.getChargeDurationMod(weapon));
        helper.assertTrue(CrossbowItem.isCharged(weapon) && chargedCount(weapon) == 3
                        && container.getArrows(magazine).isEmpty(),
                "tech charge must transfer exactly three rounds from magazine to charged NBT");

        long retainedSeed = seedForRoll(2, true);
        player.getRandom().setSeed(retainedSeed);
        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        CrossbowArrowEntity retained = ownedArrows(helper, player).get(0);
        helper.assertTrue(retained.pickup == AbstractArrow.Pickup.DISALLOWED && chargedCount(weapon) == 3,
                "retained tech shot is non-pickupable while the same magazine round remains loaded");

        long paidSeed = seedForRoll(2, false);
        player.getRandom().setSeed(paidSeed);
        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = ownedArrows(helper, player);
        helper.assertTrue(fired.size() == 2 && fired.get(1).pickup == AbstractArrow.Pickup.ALLOWED
                        && chargedCount(weapon) == 2,
                "next tech use consumes exactly the first magazine round and preserves remaining order/count");
        CrossbowArrowEntity paid = fired.stream().filter(arrow -> arrow != retained
                && arrow.pickup == AbstractArrow.Pickup.ALLOWED).findFirst().orElseThrow();
        return new TechObservation(weapon, retained, paid, makeHunterPlayer(helper, origin, xOffset));
    }

    private static long seedForRoll(int denominator, boolean retain) {
        if (denominator == 2) {
            // LegacyRandomSource's low seeds all yield 1 for the first nextInt(2).
            return retain ? 1_000_000L : 0L;
        }
        for (long seed = 0; seed < 1000; seed++) {
            if ((RandomSource.create(seed).nextInt(denominator) == 0) == retain) {
                return seed;
            }
        }
        throw new IllegalStateException("No deterministic RandomSource seed found for denominator=" + denominator
                + " retain=" + retain);
    }

    private static void fireNextConservationShot(GameTestHelper helper, ConservationState state) {
        if (state.fired >= 80) {
            helper.fail("bounded conservation loop exceeded 80 fired projectiles");
            return;
        }
        if (!CrossbowItem.isCharged(state.weapon)) {
            if (state.shooter.getInventory().getItem(1).isEmpty()) {
                scheduleConservationPickup(helper, state);
                return;
            }
            helper.assertTrue(state.item.use(helper.getLevel(), state.shooter, InteractionHand.MAIN_HAND)
                            .getResult().consumesAction(),
                    "each remaining paid arrow must be loadable for the conservation loop");
            state.item.releaseUsing(state.weapon, helper.getLevel(), state.shooter,
                    state.item.getUseDuration(state.weapon) - state.item.getChargeDurationMod(state.weapon));
            helper.assertTrue(CrossbowItem.isCharged(state.weapon),
                    "production charge path must load the next paid arrow");
        }
        state.shooter.getRandom().setSeed(seedForRoll(2, (state.fired & 1) == 0));
        state.item.use(helper.getLevel(), state.shooter, InteractionHand.MAIN_HAND);
        state.fired++;
        if (!CrossbowItem.isCharged(state.weapon) && state.shooter.getInventory().getItem(1).isEmpty()) {
            helper.runAfterDelay(35, () -> finishConservationPickup(helper, state));
        } else {
            helper.runAfterDelay(5, () -> fireNextConservationShot(helper, state));
        }
    }

    private static void scheduleConservationPickup(GameTestHelper helper, ConservationState state) {
        helper.runAfterDelay(35, () -> finishConservationPickup(helper, state));
    }

    private static void finishConservationPickup(GameTestHelper helper, ConservationState state) {
        List<CrossbowArrowEntity> projectiles = ownedArrows(helper, state.shooter);
        helper.assertTrue(projectiles.size() == state.fired && state.fired >= state.paidRounds,
                "every completed use creates one distinct projectile; shots=" + state.fired
                        + " entities=" + projectiles.size());
        int freeRounds = 0;
        int recovered = 0;
        for (CrossbowArrowEntity arrow : projectiles) {
            helper.assertTrue(isInGround(arrow), "each paid or retained projectile must reach the wall");
            if (arrow.pickup == AbstractArrow.Pickup.DISALLOWED) {
                freeRounds++;
                int before = state.collector.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
                arrow.playerTouch(state.shooter);
                arrow.playerTouch(state.collector);
                arrow.playerTouch(state.creative);
                helper.assertTrue(before == state.collector.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL)
                                && arrow.isAlive(),
                        "a retained free shot resists shooter, survival-player and creative pickup");
            } else {
                helper.assertTrue(arrow.pickup == AbstractArrow.Pickup.ALLOWED,
                        "paid normal bolt retains its standard pickup rule");
                int before = state.collector.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL);
                arrow.playerTouch(state.collector);
                helper.assertTrue(state.collector.getInventory().countItem(ModItems.CROSSBOW_ARROW_NORMAL) == before + 1
                                && !arrow.isAlive(),
                        "each paid round can be collected once");
                recovered++;
            }
        }
        helper.assertTrue(recovered == state.paidRounds && freeRounds == state.fired - state.paidRounds,
                "conservation requires exactly ten recoverable arrows; fired=" + state.fired + " free=" + freeRounds
                        + " recovered=" + recovered);
        System.out.println("[RC1-WEAPON-W01-CONSERVATION] physicalPaid=" + state.paidRounds
                + " fired=" + state.fired + " retainedFree=" + freeRounds + " recovered=" + recovered);
        helper.succeed();
    }

    private static void buildPickupWall(GameTestHelper helper, BlockPos origin, int minX, int maxX) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.getLevel().setBlock(origin.offset(x, y, 6), Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    private static ServerPlayer makeHunterPlayer(GameTestHelper helper, BlockPos origin, double xOffset) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(origin.getX() + 0.5D + xOffset, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                "isolated production player must satisfy the Hunter faction gate");
        player.getAbilities().instabuild = false;
        return player;
    }

    private static List<CrossbowArrowEntity> ownedArrows(GameTestHelper helper, Entity owner) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                new AABB(origin).inflate(32.0D), arrow -> arrow.getOwner() == owner);
    }

    private static int chargedCount(ItemStack weapon) {
        return weapon.hasTag() ? weapon.getTag().getList(CHARGED_PROJECTILES, 10).size() : 0;
    }

    private static boolean isInGround(CrossbowArrowEntity arrow) {
        return arrow.saveWithoutId(new CompoundTag()).getBoolean("inGround");
    }

    private record ShotObservation(long seed, ServerPlayer shooter, ItemStack weapon,
                                   List<CrossbowArrowEntity> arrows, boolean retained) {
        private CrossbowArrowEntity arrow() {
            return arrows.get(0);
        }
    }

    private record TechObservation(ItemStack weapon, CrossbowArrowEntity retained,
                                   CrossbowArrowEntity paid, ServerPlayer observer) {
    }

    private static final class ConservationState {
        private final ServerPlayer shooter;
        private final ItemStack weapon;
        private final BasicCrossbowItem item;
        private final int paidRounds;
        private final ServerPlayer collector;
        private final ServerPlayer creative;
        private int fired;

        private ConservationState(ServerPlayer shooter, ItemStack weapon, BasicCrossbowItem item, int paidRounds,
                                  ServerPlayer collector, ServerPlayer creative) {
            this.shooter = shooter;
            this.weapon = weapon;
            this.item = item;
            this.paidRounds = paidRounds;
            this.collector = collector;
            this.creative = creative;
        }
    }
}
