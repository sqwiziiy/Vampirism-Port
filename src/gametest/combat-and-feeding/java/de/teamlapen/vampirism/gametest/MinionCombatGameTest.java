package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.ITaskInstance;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.MinionCombatHelper;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.entity.player.TaskManager;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.tasks.TaskInstance;
import de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

import java.util.UUID;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Fixture-assisted production callbacks and AI tests for owned minion combat. */
public final class MinionCombatGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 500)
    public void hunterTechCrossbowMinionUsesForgeTwelveBoltPackage(GameTestHelper helper) {
        ServerPlayer owner = makeHunterOwner(helper);
        HunterPlayer hunter = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(owner);

        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        HunterMinionEntity minion = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Hunter minion must be available");
        minion.setOwnerUUID(owner.getUUID());
        minion.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.BASIC_TECH_CROSSBOW));
        helper.assertTrue(!minion.canUseCrossbow(minion.getMainHandItem())
                        && !minion.getEquipmentPredicate(EquipmentSlot.MAINHAND).test(minion.getMainHandItem()),
                "Forge gates equipping and using Tech Crossbows until the owner unlocks the skill");
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner).setLordLevel(1),
                "fixture Hunter owner must meet the Forge Tech Crossbow Lord unlock");
        hunter.getSkillHandler().enableSkill(HunterSkills.MINION_TECH_CROSSBOWS);
        helper.assertTrue(minion.canUseCrossbow(minion.getMainHandItem())
                        && minion.getEquipmentPredicate(EquipmentSlot.MAINHAND).test(minion.getMainHandItem()),
                "the Forge Tech Crossbow skill must enable the equipped weapon");
        minion.getMinionInventory().setItem(6, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 7));

        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "registered hostile target must be available");
        target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        target.setHealth(1000.0F);
        target.setPos(origin.getX() + 7.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "Hunter minion must enter the test level");
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "hostile target must enter the test level");
        minion.setTarget(target);

        java.util.concurrent.atomic.AtomicInteger maximumLoaded = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<List<String>> firstFullClip = new java.util.concurrent.atomic.AtomicReference<>(List.of());
        sampleTechClipUntil(helper, minion, maximumLoaded, firstFullClip, 0);
        helper.runAfterDelay(360, () -> {
            helper.assertTrue(maximumLoaded.get() == 12,
                    "Forge HunterMinionEntity supplies one 12-normal-bolt clip to Tech Crossbow; maxLoaded=" + maximumLoaded.get());
            AABB area = new AABB(origin).inflate(24.0D);
            java.util.List<CrossbowArrowEntity> fired = helper.getLevel().getEntities(
                    EntityTypeTest.forClass(CrossbowArrowEntity.class), area,
                    arrow -> arrow.getOwner() == minion);
            ItemStack currentCrossbow = minion.getMainHandItem();
            ListTag remaining = currentCrossbow.getTag() == null ? new ListTag()
                    : currentCrossbow.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
            helper.assertTrue(target.getHealth() < 1000.0F && currentCrossbow.getDamageValue() >= 2,
                    "registered Hunter AI must complete at least two shots from the loaded clip; observed projectiles=" + fired.size()
                            + " targetHealth=" + target.getHealth() + " crossbowDamage=" + currentCrossbow.getDamageValue());
            helper.assertTrue(firstFullClip.get().size() == 12
                            && firstFullClip.get().stream().allMatch(id -> id.equals("vampirism:crossbow_arrow_normal")),
                    "the complete Forge Tech clip must contain twelve normal bolts; observed=" + firstFullClip.get());
            helper.assertTrue(fired.stream().allMatch(arrow -> arrow.getArrowType() == CrossbowArrowItem.EnumArrowType.NORMAL),
                    "the generated Tech clip must retain normal bolt identity in every fired entity");
            helper.assertTrue(remaining.size() + currentCrossbow.getDamageValue() == 12,
                    "each actual Tech shot consumes one loaded bolt and applies one crossbow durability; remaining="
                            + remaining.size() + " damage=" + currentCrossbow.getDamageValue());
            helper.assertTrue(minion.getMinionInventory().getItem(6).getCount() == 7,
                    "Forge-generated Tech ammo must not consume the minion's loose-bolt inventory");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 420)
    public void hunterBasicCrossbowMinionUsesForgeSyntheticNormalBolt(GameTestHelper helper) {
        ServerPlayer owner = makeHunterOwner(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        HunterMinionEntity minion = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Hunter minion must be available");
        minion.setOwnerUUID(owner.getUUID());
        minion.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.BASIC_CROSSBOW));
        ItemStack weapon = minion.getMainHandItem();
        ItemStack generated = minion.getProjectile(weapon);
        helper.assertTrue(generated.is(ModItems.CROSSBOW_ARROW_NORMAL) && generated.getCount() == 1,
                "Forge ordinary minion crossbows generate one normal bolt instead of consuming storage ammunition");
        minion.getMinionInventory().setItem(6, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 7));
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "registered hostile target must be available");
        target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        target.setHealth(1000.0F);
        target.setPos(origin.getX() + 7.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "Hunter minion must enter the test level");
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "hostile target must enter the test level");
        minion.setTarget(target);
        helper.runAfterDelay(360, () -> {
            boolean firedTwice = minion.getMainHandItem().getDamageValue() >= 2 && target.getHealth() < 1000.0F;
            helper.assertTrue(firedTwice, "production Hunter AI must complete at least two generated normal-bolt shots; crossbowDamage="
                    + minion.getMainHandItem().getDamageValue() + " targetHealth=" + target.getHealth());
            helper.assertTrue(minion.getMinionInventory().getItem(6).getCount() == 7,
                    "Forge's generated normal bolt does not consume loose normal bolts in the minion storage");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 140)
    public void hunterMinionSingleAndDoubleCrossbowFamiliesChargeFireAndPreserveStorageAmmo(GameTestHelper helper) {
        ServerPlayer owner = makeHunterOwner(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        HunterMinionEntity minion = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Hunter minion must exercise crossbow family callbacks");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "crossbow family fixture minion must enter the level");
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "registered ranged target must exist");
        target.setNoAi(true);
        target.setPos(origin.getX() + 7.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "ranged target must enter the level");
        minion.setTarget(target);
        minion.getMinionInventory().setItem(6, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 7));

        BasicCrossbowItem[] families = {
                ModItems.BASIC_CROSSBOW,
                (BasicCrossbowItem) ModItems.BASIC_DOUBLE_CROSSBOW,
                (BasicCrossbowItem) ModItems.ENHANCED_CROSSBOW,
                (BasicCrossbowItem) ModItems.ENHANCED_DOUBLE_CROSSBOW
        };
        int[] expectedShots = {1, 2, 1, 2};
        for (int family = 0; family < families.length; family++) {
            BasicCrossbowItem crossbow = families[family];
            int shots = expectedShots[family];
            minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(crossbow));
            ItemStack equipped = minion.getMainHandItem();
            ItemStack generated = minion.getProjectile(equipped);
            helper.assertTrue(generated.is(ModItems.CROSSBOW_ARROW_NORMAL) && generated.getCount() == 1,
                    "Forge minion source generates one normal bolt per load for every non-Tech Vampirism crossbow");

            crossbow.releaseUsing(equipped, helper.getLevel(), minion,
                    crossbow.getUseDuration(equipped) - crossbow.getChargeDurationMod(equipped));
            helper.assertTrue(CrossbowItem.isCharged(equipped)
                            && chargedItemIds(equipped).equals(java.util.Collections.nCopies(shots, "vampirism:crossbow_arrow_normal")),
                    "registered crossbow family must serialize its expected loaded normal bolts; family=" + family
                            + " charged=" + chargedItemIds(equipped));
            int priorArrowCount = countOwnedArrows(helper, origin, minion);
            int priorDamage = equipped.getDamageValue();
            crossbow.performShootingMod(helper.getLevel(), minion, InteractionHand.MAIN_HAND,
                    equipped, crossbow.getShootingPowerMod(equipped), 1.0F);
            List<CrossbowArrowEntity> fired = helper.getLevel().getEntities(EntityTypeTest.forClass(CrossbowArrowEntity.class),
                    new AABB(origin).inflate(24.0D), arrow -> arrow.getOwner() == minion);
            helper.assertTrue(fired.size() - priorArrowCount == shots
                            && fired.stream().allMatch(arrow -> arrow.getArrowType() == CrossbowArrowItem.EnumArrowType.NORMAL),
                    "production fire callback must emit the expected normal bolt count; family=" + family
                            + " before=" + priorArrowCount + " after=" + fired.size());
            helper.assertTrue(equipped.getDamageValue() - priorDamage == shots && !CrossbowItem.isCharged(equipped)
                            && chargedItemIds(equipped).isEmpty(),
                    "each normal/double shot consumes exactly one charged bolt and one durability point; family=" + family);
            helper.assertTrue(minion.getMinionInventory().getItem(6).getCount() == 7,
                    "Forge-generated minion bolts must not debit stored loose arrows; family=" + family);
        }

        minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        helper.assertTrue(!minion.isHoldingCrossbow(),
                "Forge HunterMinion crossbow AI recognizes Vampirism IVampirismCrossbow items, not vanilla crossbows");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void bothMinionFactionsWearDamageableMeleeWeaponsOnceAndNotOnFailedHit(GameTestHelper helper) {
        HunterMinionEntity hunter = ModEntities.HUNTER_MINION.create(helper.getLevel());
        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(hunter != null && vampire != null, "both registered minion factions must exist");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setNoAi(true);
        vampire.setNoAi(true);
        hunter.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 4.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "Hunter minion must enter the level");
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "Vampire minion must enter the level");

        Zombie hunterTarget = makeDurableTarget(helper, origin.offset(3, 1, 1));
        Zombie vampireTarget = makeDurableTarget(helper, origin.offset(3, 1, 4));
        hunter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        vampire.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

        ItemStack hunterSword = hunter.getMainHandItem();
        ItemStack vampireSword = vampire.getMainHandItem();
        float hunterHealth = hunterTarget.getHealth();
        float vampireHealth = vampireTarget.getHealth();
        helper.assertTrue(hunter.doHurtTarget(hunterTarget), "Hunter minion production melee callback must hit");
        helper.assertTrue(vampire.doHurtTarget(vampireTarget), "Vampire minion production melee callback must hit");
        helper.assertTrue(hunterTarget.getHealth() < hunterHealth && vampireTarget.getHealth() < vampireHealth,
                "successful minion attacks must apply real target damage");
        helper.assertTrue(hunterSword.getDamageValue() == 1 && vampireSword.getDamageValue() == 1,
                "Forge MinionEntity calls Item.hurtEnemy once after each successful melee hit");

        Zombie invulnerable = makeDurableTarget(helper, origin.offset(4, 1, 2));
        invulnerable.setInvulnerable(true);
        hunter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        ItemStack failedHitSword = hunter.getMainHandItem();
        helper.assertTrue(!hunter.doHurtTarget(invulnerable), "invulnerable target must reject the melee hit");
        helper.assertTrue(failedHitSword.getDamageValue() == 0,
                "a failed attack must not wear the real equipped weapon stack");

        ItemStack lastUse = new ItemStack(Items.IRON_SWORD);
        lastUse.setDamageValue(lastUse.getMaxDamage() - 1);
        hunter.setItemSlot(EquipmentSlot.MAINHAND, lastUse);
        Zombie finalTarget = makeDurableTarget(helper, origin.offset(5, 1, 1));
        helper.assertTrue(hunter.doHurtTarget(finalTarget), "last durable weapon hit must succeed");
        helper.assertTrue(hunter.getMainHandItem().isEmpty(), "broken melee equipment must clear from the hand slot");
        ItemStack vampireLastUse = new ItemStack(Items.IRON_SWORD);
        vampireLastUse.setDamageValue(vampireLastUse.getMaxDamage() - 1);
        vampire.setItemSlot(EquipmentSlot.MAINHAND, vampireLastUse);
        Zombie vampireFinalTarget = makeDurableTarget(helper, origin.offset(5, 1, 4));
        helper.assertTrue(vampire.doHurtTarget(vampireFinalTarget), "Vampire minion last durable weapon hit must succeed");
        helper.assertTrue(vampire.getMainHandItem().isEmpty(), "broken Vampire minion melee equipment must clear from hand");

        ServerPlayer shieldUser = makeHunterOwner(helper);
        shieldUser.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        shieldUser.startUsingItem(InteractionHand.OFF_HAND);
        hunter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        hunter.getRandom().setSeed(seedForShieldDisable());
        MinionCombatHelper.maybeDisableShield(hunter, shieldUser, hunter.getMainHandItem(), shieldUser.getUseItem());
        helper.assertTrue(shieldUser.getCooldowns().isOnCooldown(Items.SHIELD),
                "Forge Mob.maybeDisableShield behavior must apply its shield cooldown when the deterministic chance succeeds");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void bothMinionFactionsApplyForgeReducedArmorWearAndFireResistance(GameTestHelper helper) {
        HunterMinionEntity hunter = ModEntities.HUNTER_MINION.create(helper.getLevel());
        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(hunter != null && vampire != null, "both registered minion factions must exist");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        hunter.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 1.5D);
        vampire.setPos(origin.getX() + 1.5D, origin.getY() + 1.0D, origin.getZ() + 4.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "Hunter minion must enter the level");
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "Vampire minion must enter the level");

        Zombie attacker = makeDurableTarget(helper, origin.offset(5, 1, 2));
        ItemStack[] hunterArmor = equipArmor(hunter);
        ItemStack[] vampireArmor = equipArmor(vampire);
        DamageSource physical = helper.getLevel().damageSources().mobAttack(attacker);
        helper.assertTrue(hunter.hurt(physical, 12.0F), "normal damage must reach Hunter minion");
        helper.assertTrue(vampire.hurt(physical, 12.0F), "normal damage must reach Vampire minion");
        for (int i = 0; i < 4; i++) {
            helper.assertTrue(hunterArmor[i].getDamageValue() == 2 && vampireArmor[i].getDamageValue() == 2,
                    "Forge minion armor scales a 12-point hit to 2 durability per armor slot; slot=" + i
                            + " hunter=" + hunterArmor[i].getDamageValue() + " vampire=" + vampireArmor[i].getDamageValue());
        }

        ItemStack hunterNetheriteChest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        ItemStack hunterIronHelmet = new ItemStack(Items.IRON_HELMET);
        ItemStack vampireNetheriteChest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        ItemStack vampireIronHelmet = new ItemStack(Items.IRON_HELMET);
        hunter.setItemSlot(EquipmentSlot.CHEST, hunterNetheriteChest);
        hunter.setItemSlot(EquipmentSlot.HEAD, hunterIronHelmet);
        vampire.setItemSlot(EquipmentSlot.CHEST, vampireNetheriteChest);
        vampire.setItemSlot(EquipmentSlot.HEAD, vampireIronHelmet);
        hunter.hurtArmor(helper.getLevel().damageSources().inFire(), 6.0F);
        vampire.hurtArmor(helper.getLevel().damageSources().inFire(), 6.0F);
        helper.assertTrue(hunter.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 0
                        && hunter.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == 1
                        && vampire.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 0
                        && vampire.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == 1,
                "Forge armor callback skips fire-resistant equipment and applies one point to ordinary armor for both minions");

        ItemStack hunterLastHelmet = new ItemStack(Items.IRON_HELMET);
        ItemStack vampireLastHelmet = new ItemStack(Items.IRON_HELMET);
        hunterLastHelmet.setDamageValue(hunterLastHelmet.getMaxDamage() - 2);
        vampireLastHelmet.setDamageValue(vampireLastHelmet.getMaxDamage() - 2);
        hunter.setItemSlot(EquipmentSlot.HEAD, hunterLastHelmet);
        vampire.setItemSlot(EquipmentSlot.HEAD, vampireLastHelmet);
        hunter.hurtArmor(physical, 12.0F);
        vampire.hurtArmor(physical, 12.0F);
        helper.assertTrue(hunter.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                        && vampire.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
                "both minion factions must clear armor after the Forge-scaled damage reaches maximum durability");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f45_hunter_baron_task_credit", timeoutTicks = 320)
    public void activeHunterBaronTaskCreditsOwnedMeleeButNotMinionProjectileKills(GameTestHelper helper) {
        // EMPTY_STRUCTURE is only 8x8 and can cross a chunk boundary. Keep this long-running
        // combat fixture inside its origin entity-ticking chunk, shaded and above a solid floor.
        helper.getLevel().setDayTime(18000L);
        ServerPlayer owner = makeHunterOwner(helper);
        var faction = VampirismComponentKeys.FACTION_HANDLER.get(owner);
        helper.assertTrue(faction.setLordLevel(1), "fixture Hunter owner must meet the equipment-task Lord gate");
        HunterPlayer hunterPlayer = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(owner);
        owner.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 32));

        TaskManager manager = (TaskManager) hunterPlayer.getTaskManager();
        int previousOfferLimit = VampirismConfig.BALANCE.taskMasterMaxTaskAmount.get();
        int offeredLimit = Math.max(1000, helper.getLevel().registryAccess().registryOrThrow(
                de.teamlapen.vampirism.api.VampirismRegistries.TASK_ID).size() + 5);
        TaskInstance offered = null;
        try {
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(offeredLimit);
            for (int attempt = 0; attempt < 4 && offered == null; attempt++) {
                UUID boardId = UUID.randomUUID();
                manager.getVisibleTaskCount(boardId);
                offered = findTaskOffer(manager, ModTasks.HUNTER_MINION_EQUIPMENT);
            }
        } finally {
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(previousOfferLimit);
        }
        helper.assertTrue(offered != null,
                "production TaskManager must offer the registered hunter_minion_equipment Baron task");
        UUID boardId = offered.getTaskBoard();
        manager.acceptTask(boardId, offered.getId());
        TaskInstance active = findTaskOffer(manager, ModTasks.HUNTER_MINION_EQUIPMENT);
        helper.assertTrue(active != null && active.isAccepted(), "production TaskManager.acceptTask must start the offered registered task");
        helper.assertTrue(!manager.canCompleteTask(active), "five Baron kills remain missing when the task starts");
        ResourceLocation baronRequirement = findBaronRequirement(helper, hunterPlayer);
        helper.assertTrue(baronRequirement != null, "registered accepted Hunter task must expose its Baron entity requirement");
        helper.assertTrue(requirementProgress(manager, active, baronRequirement) == 0,
                "accepted Baron requirement starts at zero progress");

        VampireBaronEntity directBaron = makeBaronAt(helper, 1.0F, 2.5D, 1.5D);
        helper.assertTrue(directBaron.hurt(owner.damageSources().playerAttack(owner), 100.0F)
                        && directBaron.isDeadOrDying(),
                "direct owner kill control must use a real player damage source and registered Baron death");
        helper.assertTrue(owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 1
                        && requirementProgress(manager, active, baronRequirement) == 1,
                "direct owner kill must increment the player Baron stat and active task exactly once");

        HunterMinionEntity minion = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Hunter minion must be available for the owned kill");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 2.5D, helper.absolutePos(BlockPos.ZERO).getY() + 1.0D,
                helper.absolutePos(BlockPos.ZERO).getZ() + 2.5D);
        minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "owned minion must enter the fixture");
        minion.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D); // fixture lethality; the production damage and stat paths remain real
        var minionBaron = makeBaron(helper, 1.0F, 4.5D);
        helper.assertTrue(minion.doHurtTarget(minionBaron), "owned minion must perform the real lethal melee callback");
        int ownerBaronKills = owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON));
        helper.assertTrue(minionBaron.isDeadOrDying() && ownerBaronKills == 2,
                "Forge MinionDamageSource uses the owner as causing entity; Baron death must increment owner kill stat once; owner="
                        + ownerBaronKills + " health=" + minionBaron.getHealth());
        helper.assertTrue(!manager.canCompleteTask(active),
                "the accepted task remains incomplete while its advanced-vampire and remaining Baron requirements are missing");
        helper.assertTrue(requirementProgress(manager, active, baronRequirement) == 2,
                "owned minion melee final blow must advance the accepted player's Baron task counter by one");

        // Exercise production charge, serialization, fire and impact callbacks. The arrow's
        // causing entity remains the minion, unlike Forge's custom melee DamageSource.
        HunterMinionEntity rangedMinion = ModEntities.HUNTER_MINION.create(helper.getLevel());
        helper.assertTrue(rangedMinion != null, "registered Hunter minion must support the ranged attribution control");
        rangedMinion.setOwnerUUID(owner.getUUID());
        rangedMinion.setNoAi(true);
        rangedMinion.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 1.5D,
                helper.absolutePos(BlockPos.ZERO).getY() + 1.0D, helper.absolutePos(BlockPos.ZERO).getZ() + 6.5D);
        rangedMinion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.BASIC_CROSSBOW));
        rangedMinion.getMinionInventory().setItem(6, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 7));
        VampireBaronEntity rangedBaron = makeBaronAt(helper, 1.0F, 3.5D, 6.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(rangedMinion), "ranged Hunter minion must enter the fixture");
        rangedMinion.setTarget(rangedBaron);
        ItemStack rangedCrossbow = rangedMinion.getMainHandItem();
        BasicCrossbowItem crossbow = ModItems.BASIC_CROSSBOW;
        crossbow.releaseUsing(rangedCrossbow, helper.getLevel(), rangedMinion,
                crossbow.getUseDuration(rangedCrossbow) - crossbow.getChargeDurationMod(rangedCrossbow));
        helper.assertTrue(CrossbowItem.isCharged(rangedCrossbow)
                        && chargedItemIds(rangedCrossbow).equals(List.of("vampirism:crossbow_arrow_normal")),
                "production charge callback must serialize one registered normal arrow before firing");
        crossbow.performShootingMod(helper.getLevel(), rangedMinion, InteractionHand.MAIN_HAND,
                rangedCrossbow, crossbow.getShootingPowerMod(rangedCrossbow), 1.0F);
        AABB rangedArea = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(24.0D);
        List<CrossbowArrowEntity> launched = helper.getLevel().getEntities(EntityTypeTest.forClass(CrossbowArrowEntity.class),
                rangedArea, arrow -> arrow.getOwner() == rangedMinion);
        helper.assertTrue(launched.size() == 1 && launched.get(0).getArrowType() == CrossbowArrowItem.EnumArrowType.NORMAL,
                "production fire callback must create one normal registered bolt owned by the minion");
        helper.assertTrue(rangedMinion.getMinionInventory().getItem(6).getCount() == 7,
                "the generated normal arrow must leave unrelated stored bolts untouched");
        // Keep charge/fire production-authentic while moving this fixture projectile onto a
        // controlled collision line, so the following server tick exercises vanilla impact.
        CrossbowArrowEntity fixtureArrow = launched.get(0);
        fixtureArrow.setPos(rangedBaron.getX(), rangedBaron.getY() + rangedBaron.getBbHeight() * 0.5D,
                rangedBaron.getZ() - 2.0D);
        fixtureArrow.setDeltaMovement(0.0D, 0.0D, 3.0D);
        helper.runAfterDelay(2, () -> {
            int rangedOwnerCredit = owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON));
            helper.assertTrue(rangedBaron.isDeadOrDying() && rangedOwnerCredit == 2,
                    "minion-owned projectile must kill the Baron without adding owner credit; ownerStat=" + rangedOwnerCredit
                            + " BaronHealth=" + rangedBaron.getHealth());
            helper.assertTrue(requirementProgress(manager, active, baronRequirement) == 2,
                    "minion-owned ranged final blow must leave the active player's Baron task progress unchanged");

            VampireBaronEntity assistedBaron = makeBaronAt(helper, 100.0F, 5.5D, 3.5D);
            helper.assertTrue(assistedBaron.hurt(owner.damageSources().playerAttack(owner), 1.0F),
                    "real owner assist must damage the Baron without killing it");
            minion.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D);
            helper.assertTrue(minion.doHurtTarget(assistedBaron), "owned minion must perform the assist's final melee hit");
            helper.assertTrue(owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 3
                            && requirementProgress(manager, active, baronRequirement) == 3,
                    "owner assist followed by minion melee final blow is credited through Forge MinionDamageSource");

            VampireBaronEntity ownerFinalBlow = makeBaronAt(helper, 100.0F, 5.5D, 5.5D);
            minion.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3.0D);
            helper.assertTrue(minion.doHurtTarget(ownerFinalBlow), "minion assist must land a real nonlethal attack");
            helper.assertTrue(ownerFinalBlow.hurt(owner.damageSources().playerAttack(owner), 100.0F),
                    "owner must land the actual final blow after a minion assist");
            helper.assertTrue(owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 4
                            && requirementProgress(manager, active, baronRequirement) == 4,
                    "owner final blow after minion damage must increment Baron task progress exactly once");
            helper.assertTrue(!manager.canCompleteTask(active),
                    "the real task remains incomplete while its other 2 Baron and 4 advanced-vampire requirements are missing");
            minion.discard();
            rangedMinion.discard();

            ServerPlayer secondOwner = makeHunterOwner(helper);
            HunterMinionEntity secondOwnerMinion = ModEntities.HUNTER_MINION.create(helper.getLevel());
            helper.assertTrue(secondOwnerMinion != null, "second registered minion is needed to verify owner isolation");
            secondOwnerMinion.setOwnerUUID(secondOwner.getUUID());
            secondOwnerMinion.setNoAi(true);
            secondOwnerMinion.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 5.5D,
                    helper.absolutePos(BlockPos.ZERO).getY() + 1.0D, helper.absolutePos(BlockPos.ZERO).getZ() + 1.5D);
            secondOwnerMinion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            helper.assertTrue(helper.getLevel().addFreshEntity(secondOwnerMinion), "second owner's minion must enter the fixture");
            secondOwnerMinion.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D);
            VampireBaronEntity secondOwnerBaron = makeBaron(helper, 1.0F, 6.5D);
            helper.assertTrue(secondOwnerMinion.doHurtTarget(secondOwnerBaron), "second owner minion must perform a real melee final blow");
            helper.assertTrue(secondOwnerBaron.isDeadOrDying()
                            && secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 1
                            && owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 4,
                    "melee credit follows its owner and never increments a different player's active task");
            secondOwnerMinion.discard();

            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(secondOwner).setFactionAndLevel(null, 0),
                    "fixture owner must be able to leave its faction for the Forge unresolved-lord control");
            HunterMinionEntity withoutActiveFactionOwner = ModEntities.HUNTER_MINION.create(helper.getLevel());
            helper.assertTrue(withoutActiveFactionOwner != null, "registered minion must support an inactive-owner control");
            withoutActiveFactionOwner.setOwnerUUID(secondOwner.getUUID());
            withoutActiveFactionOwner.setNoAi(true);
            withoutActiveFactionOwner.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 2.5D,
                    helper.absolutePos(BlockPos.ZERO).getY() + 1.0D, helper.absolutePos(BlockPos.ZERO).getZ() + 2.5D);
            withoutActiveFactionOwner.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            helper.assertTrue(helper.getLevel().addFreshEntity(withoutActiveFactionOwner),
                    "minion with a no-longer-resolvable faction owner must enter the fixture");
            withoutActiveFactionOwner.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D);
            VampireBaronEntity inactiveOwnerBaron = makeBaronAt(helper, 1.0F, 3.5D, 2.5D);
            int inactiveOwnerKillsBefore = secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON));
            int taskProgressBeforeInactiveOwnerHit = requirementProgress(manager, active, baronRequirement);
            String inactiveOwnerBefore = meleeHitDiagnostic(helper, withoutActiveFactionOwner, inactiveOwnerBaron,
                    inactiveOwnerKillsBefore, taskProgressBeforeInactiveOwnerHit);
            boolean inactiveOwnerHitAccepted = withoutActiveFactionOwner.doHurtTarget(inactiveOwnerBaron);
            String inactiveOwnerAfter = meleeHitDiagnostic(helper, withoutActiveFactionOwner, inactiveOwnerBaron,
                    secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)),
                    requirementProgress(manager, active, baronRequirement));
            helper.assertTrue(inactiveOwnerHitAccepted,
                    "inactive-faction owner minion hit callback must be accepted; before={" + inactiveOwnerBefore
                            + "} after={" + inactiveOwnerAfter + "}");
            helper.assertTrue(inactiveOwnerBaron.isDeadOrDying(),
                    "accepted inactive-owner minion hit must kill the low-health Baron; before={" + inactiveOwnerBefore
                            + "} after={" + inactiveOwnerAfter + "}");
            helper.assertTrue(secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON))
                            == inactiveOwnerKillsBefore
                            && requirementProgress(manager, active, baronRequirement) == taskProgressBeforeInactiveOwnerHit,
                    "inactive-owner minion hit must not award an owner stat or active task progress; before={"
                            + inactiveOwnerBefore + "} after={" + inactiveOwnerAfter + "}");
            withoutActiveFactionOwner.discard();

            HunterMinionEntity unowned = ModEntities.HUNTER_MINION.create(helper.getLevel());
            helper.assertTrue(unowned != null, "registered unowned minion must be available for the no-owner control");
            unowned.setNoAi(true);
            unowned.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 2.5D,
                    helper.absolutePos(BlockPos.ZERO).getY() + 1.0D, helper.absolutePos(BlockPos.ZERO).getZ() + 2.5D);
            unowned.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            helper.assertTrue(helper.getLevel().addFreshEntity(unowned), "unowned minion must enter the fixture");
            unowned.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D);
            VampireBaronEntity unownedBaron = makeBaronAt(helper, 1.0F, 3.5D, 2.5D);
            int ownerKillsBeforeUnownedHit = owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON));
            int secondOwnerKillsBeforeUnownedHit = secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON));
            int taskProgressBeforeUnownedHit = requirementProgress(manager, active, baronRequirement);
            String unownedBefore = meleeHitDiagnostic(helper, unowned, unownedBaron,
                    ownerKillsBeforeUnownedHit, taskProgressBeforeUnownedHit);
            boolean unownedHitAccepted = unowned.doHurtTarget(unownedBaron);
            String unownedAfter = meleeHitDiagnostic(helper, unowned, unownedBaron,
                    owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)),
                    requirementProgress(manager, active, baronRequirement));
            helper.assertTrue(unownedHitAccepted,
                    "unowned minion hit callback must be accepted; before={" + unownedBefore + "} after={" + unownedAfter + "}");
            helper.assertTrue(unownedBaron.isDeadOrDying(),
                    "accepted unowned-minion hit must kill the low-health Baron; before={" + unownedBefore
                            + "} after={" + unownedAfter + "}");
            helper.assertTrue(owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON))
                            == ownerKillsBeforeUnownedHit
                            && secondOwner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON))
                            == secondOwnerKillsBeforeUnownedHit
                            && requirementProgress(manager, active, baronRequirement) == taskProgressBeforeUnownedHit,
                    "unowned-minion death must award no unrelated owner stat or task progress; before={"
                            + unownedBefore + "} after={" + unownedAfter + "}");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void activeVampireBaronTaskCreditsOwnedMinionMeleeKill(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, VReference.VAMPIRE_FACTION.getHighestReachableLevel()),
                "fixture owner must enter the Vampire faction");
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner).setLordLevel(1),
                "fixture Vampire owner must meet the Vampire Lord1 Baron task gate");
        owner.getAbilities().instabuild = false;
        owner.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 32));
        var vampirePlayer = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        TaskManager manager = (TaskManager) vampirePlayer.getTaskManager();

        int previousOfferLimit = VampirismConfig.BALANCE.taskMasterMaxTaskAmount.get();
        int offeredLimit = Math.max(1000, helper.getLevel().registryAccess()
                .registryOrThrow(de.teamlapen.vampirism.api.VampirismRegistries.TASK_ID).size() + 5);
        TaskInstance offered = null;
        try {
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(offeredLimit);
            for (int attempt = 0; attempt < 4 && offered == null; attempt++) {
                manager.getVisibleTaskCount(UUID.randomUUID());
                offered = findTaskOffer(manager, ModTasks.VAMPIRE_MINION_BINDING);
            }
        } finally {
            VampirismConfig.BALANCE.taskMasterMaxTaskAmount.set(previousOfferLimit);
        }
        helper.assertTrue(offered != null,
                "production TaskManager must offer the registered vampire_minion_binding Baron task");
        manager.acceptTask(offered.getTaskBoard(), offered.getId());
        TaskInstance active = findTaskOffer(manager, ModTasks.VAMPIRE_MINION_BINDING);
        helper.assertTrue(active != null && active.isAccepted(),
                "production TaskManager.acceptTask must start the registered Vampire Baron task");
        ResourceLocation baronRequirement = findBaronRequirement(helper, vampirePlayer);
        helper.assertTrue(baronRequirement != null,
                "registered Vampire Lord1 task must expose its Vampire Baron entity requirement");
        helper.assertTrue(requirementProgress(manager, active, baronRequirement) == 0,
                "accepted Vampire Baron requirement starts at zero");

        VampireMinionEntity minion = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(minion != null, "registered Vampire minion must exist for the Baron quest test");
        minion.setOwnerUUID(owner.getUUID());
        minion.setNoAi(true);
        minion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        minion.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100.0D); // fixture lethality; production damage/stat callbacks remain real
        helper.assertTrue(helper.getLevel().addFreshEntity(minion), "owned Vampire minion must enter the fixture");
        VampireBaronEntity baron = makeBaron(helper, 1.0F, 5.5D);
        helper.assertTrue(minion.doHurtTarget(baron) && baron.isDeadOrDying(),
                "owned Vampire minion must execute the real lethal melee callback against a registered Baron");
        helper.assertTrue(owner.getStats().getValue(Stats.ENTITY_KILLED.get(ModEntities.VAMPIRE_BARON)) == 1
                        && requirementProgress(manager, active, baronRequirement) == 1,
                "Forge MinionDamageSource must credit the Vampire owner and its active Baron task exactly once");
        helper.assertTrue(!manager.canCompleteTask(active),
                "the task remains incomplete while four Barons and its advanced-Hunter requirement are missing");
        helper.succeed();
    }

    private static ServerPlayer makeHunterOwner(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(owner)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, VReference.HUNTER_FACTION.getHighestReachableLevel()),
                "fixture owner must enter the Hunter faction");
        owner.getAbilities().instabuild = false;
        return owner;
    }

    private static Zombie makeDurableTarget(GameTestHelper helper, BlockPos pos) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "registered zombie target must be created");
        zombie.setNoAi(true);
        zombie.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "zombie target must enter the test level");
        return zombie;
    }

    private static ItemStack[] equipArmor(net.minecraft.world.entity.LivingEntity minion) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        ItemStack[] stacks = {
                new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS)
        };
        for (int i = 0; i < slots.length; i++) {
            minion.setItemSlot(slots[i], stacks[i]);
            stacks[i] = minion.getItemBySlot(slots[i]);
        }
        return stacks;
    }

    private static VampireBaronEntity makeBaron(GameTestHelper helper, float health, double x) {
        return makeBaronAt(helper, health, x, 1.5D);
    }

    private static VampireBaronEntity makeBaronAt(GameTestHelper helper, float health, double x, double z) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int roofX = 0; roofX < 8; roofX++) {
            for (int roofZ = 0; roofZ < 8; roofZ++) {
                helper.setBlock(new BlockPos(roofX, 4, roofZ), Blocks.STONE.defaultBlockState());
            }
        }
        int localX = (int) Math.floor(x);
        int localZ = (int) Math.floor(z);
        helper.setBlock(new BlockPos(localX, 0, localZ), Blocks.STONE.defaultBlockState());
        VampireBaronEntity baron = ModEntities.VAMPIRE_BARON.create(helper.getLevel());
        helper.assertTrue(baron != null, "registered Vampire Baron target must be created");
        baron.setNoAi(true);
        // This fixture tests task attribution, not the randomized natural-level admission gate.
        // Forge cancels an entity join when suggestEntityLevel returns a negative level; Fabric's
        // equivalent join callback discards it. A known valid level keeps this combat target alive.
        baron.setEntityLevel(0);
        baron.setPos(origin.getX() + x, origin.getY() + 1.0D, origin.getZ() + z);
        helper.assertTrue(helper.getLevel().addFreshEntity(baron), "Vampire Baron target must enter the fixture");
        baron.setHealth(health);
        helper.assertTrue(baron.isAlive() && !baron.isRemoved() && !baron.isInvisible(),
                "Baron fixture must remain present and shaded before combat; hp=" + baron.getHealth()
                        + " pos=" + baron.position() + " removed=" + baron.isRemoved()
                        + " removalReason=" + baron.getRemovalReason() + " deadOrDying=" + baron.isDeadOrDying()
                        + " level=" + baron.getEntityLevel() + " lastDamage=" + baron.getLastDamageSource()
                        + " invisible=" + baron.isInvisible() + " dayTime=" + helper.getLevel().getDayTime()
                        + " sunDamage=" + baron.isGettingSundamage(helper.getLevel(), true)
                        + " chunkLoaded=" + helper.getLevel().hasChunkAt(baron.blockPosition()));
        return baron;
    }

    private static String meleeHitDiagnostic(GameTestHelper helper, HunterMinionEntity minion,
                                             VampireBaronEntity baron, int ownerKills, int taskProgress) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        DamageSource lastDamage = baron.getLastDamageSource();
        String damageAttribution = lastDamage == null ? "none"
                : "direct=" + lastDamage.getDirectEntity() + ",causing=" + lastDamage.getEntity();
        String ownerResolution = minion.getOwner().map(owner -> owner.getUUID()
                        + ",alive=" + owner.isAlive()
                        + ",activeFaction=" + FactionPlayerHandler.getCurrentFactionPlayer(owner).isPresent())
                .orElse("unresolved");
        return "gameTick=" + helper.getLevel().getGameTime()
                + ",dimension=" + baron.level().dimension().location()
                + ",minion=" + minion.getUUID() + "@" + minion.position()
                + ",minionRelative=" + (minion.getX() - origin.getX()) + "," + (minion.getY() - origin.getY())
                + "," + (minion.getZ() - origin.getZ())
                + ",ownerUUID=" + minion.getOwnerUUID().map(UUID::toString).orElse("none")
                + ",ownerResolution=" + ownerResolution
                + ",attack=" + minion.getAttributeValue(Attributes.ATTACK_DAMAGE)
                + ",weapon=" + minion.getMainHandItem()
                + ",baron=" + baron.getUUID() + "@" + baron.position()
                + ",baronRelative=" + (baron.getX() - origin.getX()) + "," + (baron.getY() - origin.getY())
                + "," + (baron.getZ() - origin.getZ())
                + ",hp=" + baron.getHealth() + "/" + baron.getMaxHealth()
                + ",absorption=" + baron.getAbsorptionAmount()
                + ",armor=" + baron.getArmorValue()
                + ",toughness=" + baron.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
                + ",effects=" + baron.getActiveEffects()
                + ",invulnerable=" + baron.isInvulnerable()
                + ",alive=" + baron.isAlive() + ",removed=" + baron.isRemoved() + ",invisible=" + baron.isInvisible()
                + ",equipment=" + baron.getItemBySlot(EquipmentSlot.HEAD) + "/"
                + baron.getItemBySlot(EquipmentSlot.CHEST) + "/" + baron.getItemBySlot(EquipmentSlot.LEGS)
                + "/" + baron.getItemBySlot(EquipmentSlot.FEET)
                + ",lastDamage={" + damageAttribution + "}"
                + ",ownerKills=" + ownerKills + ",taskProgress=" + taskProgress;
    }

    private static ResourceLocation findBaronRequirement(GameTestHelper helper, IFactionPlayer<?> player) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(de.teamlapen.vampirism.api.VampirismRegistries.TASK_ID);
        var task = registry.get(ModTasks.HUNTER_MINION_EQUIPMENT);
        if (task == null) return null;
        for (var requirement : task.getRequirement().getAll()) {
            if (requirement.getStat(player) == ModEntities.VAMPIRE_BARON) {
                return requirement.id();
            }
        }
        return null;
    }

    private static int requirementProgress(TaskManager manager, TaskInstance task, ResourceLocation requirement) {
        return manager.getCompletedRequirements(List.of(task)).getOrDefault(task.getId(), Map.of()).getOrDefault(requirement, -1);
    }

    private static List<String> chargedItemIds(ItemStack weapon) {
        if (weapon.getTag() == null || !weapon.getTag().contains("ChargedProjectiles", Tag.TAG_LIST)) {
            return List.of();
        }
        ListTag charged = weapon.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        java.util.ArrayList<String> ids = new java.util.ArrayList<>();
        for (int i = 0; i < charged.size(); i++) {
            ids.add(net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(ItemStack.of(charged.getCompound(i)).getItem()).toString());
        }
        return ids;
    }

    private static int countOwnedArrows(GameTestHelper helper, BlockPos origin, HunterMinionEntity owner) {
        return helper.getLevel().getEntities(EntityTypeTest.forClass(CrossbowArrowEntity.class),
                new AABB(origin).inflate(24.0D), arrow -> arrow.getOwner() == owner).size();
    }

    private static long seedForShieldDisable() {
        for (long seed = 0; seed < 10000; seed++) {
            if (RandomSource.create(seed).nextFloat() < 0.25F) {
                return seed;
            }
        }
        throw new IllegalStateException("could not find deterministic shield-disable seed");
    }

    private static void sampleTechClipUntil(GameTestHelper helper, HunterMinionEntity minion,
                                            java.util.concurrent.atomic.AtomicInteger maximumLoaded,
                                            java.util.concurrent.atomic.AtomicReference<List<String>> firstFullClip,
                                            int elapsed) {
        ItemStack crossbow = minion.getMainHandItem();
        ListTag charged = crossbow.getTag() == null ? new ListTag()
                : crossbow.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        maximumLoaded.accumulateAndGet(charged.size(), Math::max);
        if (charged.size() == 12 && firstFullClip.get().isEmpty()) {
            firstFullClip.set(chargedItemIds(crossbow));
        }
        if (elapsed < 220) {
            helper.runAfterDelay(1, () -> sampleTechClipUntil(helper, minion, maximumLoaded, firstFullClip, elapsed + 1));
        }
    }

    private static TaskInstance findTaskOffer(TaskManager manager, net.minecraft.resources.ResourceKey<de.teamlapen.vampirism.api.entity.player.task.Task> task) {
        CompoundTag saved = new CompoundTag();
        manager.writeNBT(saved);
        ListTag wrappers = saved.getList("taskWrapper", Tag.TAG_COMPOUND);
        for (int i = 0; i < wrappers.size(); i++) {
            TaskManager.TaskWrapper wrapper = TaskManager.TaskWrapper.CODEC
                    .parse(NbtOps.INSTANCE, wrappers.getCompound(i)).result().orElse(null);
            if (wrapper == null) continue;
            for (ITaskInstance instance : wrapper.getTaskInstances()) {
                if (instance.getTask().equals(task) && instance instanceof TaskInstance concrete) {
                    return concrete;
                }
            }
        }
        return null;
    }
}
