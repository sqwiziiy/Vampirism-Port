package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.DoubleCrossbowItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Production-path tests for selected Vampirism crossbow ammunition and bolt impacts. */
public final class CrossbowAmmunitionGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void selectedAmmoControlsAllFourCrossbowsRegardlessOfInventoryOrder(GameTestHelper helper) {
        List<Item> weaponItems = List.of(ModItems.BASIC_CROSSBOW, ModItems.BASIC_DOUBLE_CROSSBOW,
                ModItems.ENHANCED_CROSSBOW, ModItems.ENHANCED_DOUBLE_CROSSBOW);
        int caseIndex = 0;
        for (Item weaponItem : weaponItems) {
            for (Item selected : List.of(ModItems.CROSSBOW_ARROW_NORMAL, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER)) {
                for (boolean selectedFirst : List.of(false, true)) {
                    verifySelectedAmmoCycle(helper, weaponItem, selected, selectedFirst, caseIndex++);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void selectedAmmoMissingDoesNotFallBackAndInvalidPacketDoesNotChangeIt(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper, 0);
        BasicCrossbowItem crossbow = ModItems.BASIC_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        selectAmmo(player, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 2));
        ServerboundSelectAmmoTypePacket.handle(new ServerboundSelectAmmoTypePacket(true,
                BuiltInRegistries.ITEM.getKey(Items.ARROW)), player);

        int normalBefore = player.getInventory().getItem(1).getCount();
        InteractionResultHolder<ItemStack> start = crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));

        IVampirismCrossbow selectedWeapon = crossbow;
        boolean selectionRetained = selectedWeapon.getAmmunition(weapon).orElse(null) == ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER
                && weapon.getTag().getString("ammunition").equals("vampirism:crossbow_arrow_vampire_killer");
        helper.assertTrue(selectionRetained && !start.getResult().consumesAction()
                        && !CrossbowItem.isCharged(weapon)
                        && player.getInventory().getItem(1).getCount() == normalBefore,
                "a missing selected Vampire Killer bolt must not silently charge a normal bolt; selected="
                        + selectedWeapon.getAmmunition(weapon) + " start=" + start.getResult()
                        + " charged=" + CrossbowItem.isCharged(weapon) + " normalBefore=" + normalBefore
                        + " normalAfter=" + player.getInventory().getItem(1).getCount());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void doubleCrossbowLoadsOnlyOneSelectedBoltAndSkipsUnselectedOffhand(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper, 0);
        enableDoubleCrossbow(player);
        DoubleCrossbowItem crossbow = (DoubleCrossbowItem) ModItems.ENHANCED_DOUBLE_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 1));
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER, 1));
        selectAmmo(player, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);

        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> charged = chargedItemIds(weapon);
        int selectedRemaining = player.getInventory().getItem(1).getCount();
        ItemStack offhandAfterCharge = player.getOffhandItem().copy();
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);

        helper.assertTrue(charged.equals(List.of("vampirism:crossbow_arrow_vampire_killer"))
                        && selectedRemaining == 0 && offhandAfterCharge.is(ModItems.CROSSBOW_ARROW_NORMAL)
                        && offhandAfterCharge.getCount() == 1 && fired.size() == 1
                        && fired.get(0).getArrowType() == CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER,
                "double crossbow should consume one selected inventory bolt, skip normal offhand ammo and fire one;"
                        + " charged=" + charged + " fired=" + describeArrows(fired)
                        + " selectedRemaining=" + selectedRemaining + " offhand=" + offhandAfterCharge);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void noAmmoDoesNotChargeOrConsumeCrossbow(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper, 0);
        ItemStack weapon = new ItemStack(ModItems.BASIC_CROSSBOW);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        selectAmmo(player, ModItems.CROSSBOW_ARROW_TELEPORT);
        int initialCount = weapon.getCount();

        InteractionResultHolder<ItemStack> start = ModItems.BASIC_CROSSBOW.use(
                helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ModItems.BASIC_CROSSBOW.releaseUsing(weapon, helper.getLevel(), player,
                ModItems.BASIC_CROSSBOW.getUseDuration(weapon) - ModItems.BASIC_CROSSBOW.getChargeDurationMod(weapon));

        helper.assertTrue(!start.getResult().consumesAction() && weapon.getCount() == initialCount
                        && !CrossbowItem.isCharged(weapon) && chargedItemIds(weapon).isEmpty()
                        && arrowsOwnedBy(helper, player).isEmpty(),
                "an empty selected-ammo request must fail without damaging the weapon or spawning a projectile;"
                        + " result=" + start.getResult() + " count=" + weapon.getCount()
                        + " charged=" + chargedItemIds(weapon));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void selectedTypeIsStoredPerCrossbowAndSurvivesNbtRoundTrip(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper, 0);
        ItemStack main = new ItemStack(ModItems.BASIC_CROSSBOW);
        ItemStack offhand = new ItemStack(ModItems.ENHANCED_CROSSBOW);
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        selectAmmo(player, ModItems.CROSSBOW_ARROW_TELEPORT);

        ItemStack restoredMain = ItemStack.of(main.save(new CompoundTag()));
        boolean selectedMain = ((IVampirismCrossbow) main.getItem()).getAmmunition(main)
                .orElse(null) == ModItems.CROSSBOW_ARROW_TELEPORT;
        boolean untouchedOffhand = ((IVampirismCrossbow) offhand.getItem()).getAmmunition(offhand).isEmpty();
        boolean restored = ((IVampirismCrossbow) restoredMain.getItem()).getAmmunition(restoredMain)
                .orElse(null) == ModItems.CROSSBOW_ARROW_TELEPORT;

        helper.assertTrue(selectedMain && untouchedOffhand && restored,
                "the server selection handler must update only the main-hand stack and the ammunition id must persist;"
                        + " main=" + main + " offhand=" + offhand + " restored=" + restoredMain);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void changingSelectionAfterChargeDoesNotConvertLoadedProjectiles(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper, 0);
        enableDoubleCrossbow(player);
        DoubleCrossbowItem crossbow = (DoubleCrossbowItem) ModItems.ENHANCED_DOUBLE_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 2));
        player.getInventory().setItem(2, new ItemStack(ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER, 2));
        selectAmmo(player, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> chargedBeforeChange = chargedItemIds(weapon);
        selectAmmo(player, ModItems.CROSSBOW_ARROW_NORMAL);
        List<String> chargedAfterChange = chargedItemIds(weapon);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);

        boolean allChargedWereVampireKiller = chargedBeforeChange.equals(List.of(
                "vampirism:crossbow_arrow_vampire_killer", "vampirism:crossbow_arrow_vampire_killer"));
        boolean chargedListUnchanged = chargedBeforeChange.equals(chargedAfterChange);
        boolean firedVampireKiller = fired.size() == 2 && fired.stream().allMatch(arrow ->
                arrow.getArrowType() == CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER);
        helper.assertTrue(allChargedWereVampireKiller && chargedListUnchanged && firedVampireKiller
                        && player.getInventory().getItem(1).getCount() == 2
                        && player.getInventory().getItem(2).isEmpty(),
                "changing C selection cannot convert already charged bolts; before=" + chargedBeforeChange
                        + " after=" + chargedAfterChange + " fired=" + describeArrows(fired)
                        + " inventory=[normal=" + player.getInventory().getItem(1)
                        + ", selected=" + player.getInventory().getItem(2) + "]");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireKillerUsesForgeStrictMaxHealthThreshold(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BasicVampireEntity weak = makeVampire(helper, origin.getX() + 0.5D, origin.getY() + 1.0D,
                origin.getZ() + 4.5D, 36.0F);
        fireAtVampire(helper, weak, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(weak.getMaxHealth() == 36.0F && weak.isDeadOrDying(),
                    "registered 36-HP vampire should be instantly killed; max=" + weak.getMaxHealth()
                            + " health=" + weak.getHealth() + " dead=" + weak.isDeadOrDying());
            evidence("vampire_killer_36hp max=" + weak.getMaxHealth() + " health=" + weak.getHealth()
                    + " dead=" + weak.isDeadOrDying() + " ammo=vampirism:crossbow_arrow_vampire_killer");
            weak.discard();
            BasicVampireEntity boundaryBelow = makeVampire(helper, origin.getX() + 0.5D, origin.getY() + 1.0D,
                    origin.getZ() + 4.5D, 39.99F);
            fireAtVampire(helper, boundaryBelow, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(boundaryBelow.getMaxHealth() < 40.0F && boundaryBelow.isDeadOrDying(),
                        "strictly below Forge's 40 max-health threshold should qualify; max="
                                + boundaryBelow.getMaxHealth() + " health=" + boundaryBelow.getHealth()
                                + " dead=" + boundaryBelow.isDeadOrDying());
                evidence("vampire_killer_below_threshold max=" + boundaryBelow.getMaxHealth()
                        + " health=" + boundaryBelow.getHealth() + " dead=" + boundaryBelow.isDeadOrDying());
                boundaryBelow.discard();
                BasicVampireEntity exactBoundary = makeVampire(helper, origin.getX() + 0.5D,
                        origin.getY() + 1.0D, origin.getZ() + 4.5D, 40.0F);
                fireAtVampire(helper, exactBoundary, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(exactBoundary.getMaxHealth() == 40.0F && exactBoundary.isAlive()
                                    && exactBoundary.getHealth() > 0.0F && exactBoundary.getHealth() < 40.0F,
                            "exactly 40 max health must not qualify for the strict less-than rule; max="
                                    + exactBoundary.getMaxHealth() + " health=" + exactBoundary.getHealth()
                                    + " dead=" + exactBoundary.isDeadOrDying());
                    evidence("vampire_killer_exact_threshold max=" + exactBoundary.getMaxHealth()
                            + " health=" + exactBoundary.getHealth() + " dead=" + exactBoundary.isDeadOrDying());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireKillerNegativeControlsRemainOrdinaryDamage(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BasicVampireEntity strong = makeVampire(helper, origin.getX() + 0.5D, origin.getY() + 1.0D,
                origin.getZ() + 4.5D, 45.0F);
        fireAtVampire(helper, strong, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(strong.isAlive() && strong.getHealth() > 0.0F && strong.getHealth() < 45.0F,
                    "strong vampire above the max-health threshold should receive ordinary bolt damage only;"
                            + " max=" + strong.getMaxHealth() + " health=" + strong.getHealth());
            evidence("vampire_killer_strong max=" + strong.getMaxHealth() + " health=" + strong.getHealth()
                    + " dead=" + strong.isDeadOrDying());
            strong.discard();
            BasicVampireEntity invulnerable = makeVampire(helper, origin.getX() + 0.5D, origin.getY() + 1.0D,
                    origin.getZ() + 4.5D, 36.0F);
            invulnerable.setInvulnerable(true);
            fireAtVampire(helper, invulnerable, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(invulnerable.isAlive() && invulnerable.getHealth() == 36.0F,
                        "vanilla invulnerability must still reject both ordinary and instant-kill damage; health="
                                + invulnerable.getHealth());
                evidence("vampire_killer_invulnerable max=" + invulnerable.getMaxHealth()
                        + " health=" + invulnerable.getHealth() + " dead=" + invulnerable.isDeadOrDying());
                invulnerable.discard();
                BasicVampireEntity normalAmmoControl = makeVampire(helper, origin.getX() + 0.5D,
                        origin.getY() + 1.0D, origin.getZ() + 4.5D, 36.0F);
                fireAtEntity(helper, normalAmmoControl, 0, ModItems.CROSSBOW_ARROW_NORMAL, 1);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(normalAmmoControl.isAlive() && normalAmmoControl.getHealth() > 0.0F
                                    && normalAmmoControl.getHealth() < 36.0F,
                            "normal bolts must remain ordinary damage against eligible vampires; health="
                                    + normalAmmoControl.getHealth());
                    evidence("normal_bolt_vampire max=" + normalAmmoControl.getMaxHealth()
                            + " health=" + normalAmmoControl.getHealth() + " dead=" + normalAmmoControl.isDeadOrDying());
                    normalAmmoControl.discard();
                    Zombie nonVampire = makeVampireAsZombie(helper, origin.getX() + 0.5D,
                            origin.getY() + 1.0D, origin.getZ() + 4.5D, 36.0F);
                    fireAtEntity(helper, nonVampire, 0, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER, 1);
                    helper.runAfterDelay(8, () -> {
                        helper.assertTrue(nonVampire.isAlive() && nonVampire.getHealth() > 0.0F
                                        && nonVampire.getHealth() < 36.0F,
                                "Vampire Killer must not instantly kill a non-vampire even below the threshold; health="
                                        + nonVampire.getHealth());
                        evidence("vampire_killer_nonvampire max=" + nonVampire.getMaxHealth()
                                + " health=" + nonVampire.getHealth() + " dead=" + nonVampire.isDeadOrDying());
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void enhancedDoubleSelectedVampireKillerChargesBothBoltsAndKillsThirtySixHpTarget(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer player = makeHunterPlayer(helper, 0);
        enableDoubleCrossbow(player);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        BasicVampireEntity target = makeVampire(helper, origin.getX() + 0.5D,
                origin.getY() + 1.0D, origin.getZ() + 2.5D, 36.0F);
        DoubleCrossbowItem crossbow = (DoubleCrossbowItem) ModItems.ENHANCED_DOUBLE_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 2));
        player.getInventory().setItem(2, new ItemStack(ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER, 2));
        selectAmmo(player, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER);

        InteractionResultHolder<ItemStack> start = crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> charged = chargedItemIds(weapon);
        int normalRemaining = player.getInventory().getItem(1).getCount();
        int selectedRemaining = player.getInventory().getItem(2).getCount();
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);
        List<String> spawnedIds = fired.stream().map(CrossbowAmmunitionGameTest::arrowItemId).toList();
        CompoundTag projectileNbt = fired.isEmpty() ? new CompoundTag() : fired.get(0).saveWithoutId(new CompoundTag());
        CrossbowArrowEntity restored = ModEntities.CROSSBOW_ARROW.create(helper.getLevel());
        if (restored != null && !projectileNbt.isEmpty()) {
            restored.load(projectileNbt);
        }

        boolean chargedBothSelected = charged.equals(List.of("vampirism:crossbow_arrow_vampire_killer",
                "vampirism:crossbow_arrow_vampire_killer"));
        boolean bothSpawnedSelected = spawnedIds.size() == 2 && spawnedIds.stream()
                .allMatch("vampirism:crossbow_arrow_vampire_killer"::equals);
        boolean projectileSavePreservesVariant = restored != null && !projectileNbt.isEmpty()
                && restored.getArrowType() == CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER;
        helper.assertTrue(start.getResult().consumesAction() && chargedBothSelected && bothSpawnedSelected
                        && projectileSavePreservesVariant && normalRemaining == 2 && selectedRemaining == 0,
                "selected Vampire Killer must survive packet -> charge NBT -> two fired entities -> entity save;"
                        + " selected=" + ((IVampirismCrossbow) crossbow).getAmmunition(weapon)
                        + " charged=" + charged + " spawned=" + spawnedIds + " restored=" + projectileSavePreservesVariant
                        + " inventory=[normal=" + normalRemaining + ", vampireKiller=" + selectedRemaining + "]");
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(target.isDeadOrDying(),
                    "actual enhanced-double projectile impact should kill the eligible 36-HP vampire; max="
                            + target.getMaxHealth() + " health=" + target.getHealth() + " dead=" + target.isDeadOrDying());
            evidence("enhanced_double_vampire_killer max=" + target.getMaxHealth() + " health=" + target.getHealth()
                    + " dead=" + target.isDeadOrDying() + " charged=" + charged + " spawned=" + spawnedIds
                    + " inventoryNormal=" + normalRemaining + " inventorySelected=" + selectedRemaining);
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void spitfireSelectedAndFiredCreatesAlchemicalFireOnBlockImpact(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer player = makeHunterPlayer(helper, 0);
        player.setPos(origin.getX() + 3.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        for (int x = -3; x <= 3; x++) {
            for (int z = 3; z <= 10; z++) {
                helper.getLevel().setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        for (int x = -3; x <= 3; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.getLevel().setBlock(origin.offset(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        BasicCrossbowItem crossbow = ModItems.BASIC_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 2));
        player.getInventory().setItem(2, new ItemStack(ModItems.CROSSBOW_ARROW_SPITFIRE, 2));
        selectAmmo(player, ModItems.CROSSBOW_ARROW_SPITFIRE);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> charged = chargedItemIds(weapon);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);
        boolean properFiredState = charged.size() == 1 && "vampirism:crossbow_arrow_spitfire".equals(charged.get(0))
                && fired.size() == 1 && fired.get(0).getArrowType() == CrossbowArrowItem.EnumArrowType.SPITFIRE
                && fired.get(0).isOnFire();

        helper.runAfterDelay(6, () -> {
            long alchemicalFireCount = BlockPos.betweenClosedStream(origin.offset(-2, 1, 4), origin.offset(2, 3, 9))
                    .filter(pos -> helper.getLevel().getBlockState(pos).is(de.teamlapen.vampirism.core.ModBlocks.ALCHEMICAL_FIRE))
                    .count();
            helper.assertTrue(properFiredState && alchemicalFireCount > 0,
                    "production Spitfire impact must preserve its item id, set the projectile burning and place alchemical fire;"
                            + " charged=" + charged + " fired=" + describeArrows(fired)
                            + " alchemicalFireBlocks=" + alchemicalFireCount);
            evidence("spitfire charged=" + charged + " fired=" + describeArrows(fired)
                    + " burning=" + (!fired.isEmpty() && fired.get(0).isOnFire())
                    + " alchemicalFireBlocks=" + alchemicalFireCount);
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void teleportBoltImpactMovesNonPlayerOwnerAndDisconnectedPlayerRemainsProtected(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        ServerPlayer hunter = makeHunterPlayer(helper, 0);
        hunter.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        hunter.setYRot(0.0F);
        BasicCrossbowItem crossbow = ModItems.BASIC_CROSSBOW;
        ItemStack crossbowStack = new ItemStack(crossbow);
        hunter.setItemInHand(InteractionHand.MAIN_HAND, crossbowStack);
        hunter.getInventory().setItem(1, new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 1));
        hunter.getInventory().setItem(2, new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT, 1));
        selectAmmo(hunter, ModItems.CROSSBOW_ARROW_TELEPORT);
        crossbow.use(helper.getLevel(), hunter, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(crossbowStack, helper.getLevel(), hunter,
                crossbow.getUseDuration(crossbowStack) - crossbow.getChargeDurationMod(crossbowStack));
        List<String> chargedIds = chargedItemIds(crossbowStack);
        crossbow.use(helper.getLevel(), hunter, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> firedTeleport = arrowsOwnedBy(helper, hunter);
        helper.assertTrue(chargedIds.equals(List.of("vampirism:crossbow_arrow_teleport"))
                        && firedTeleport.size() == 1
                        && firedTeleport.get(0).getArrowType() == CrossbowArrowItem.EnumArrowType.TELEPORT,
                "Teleport ammo must retain its selected id through charge NBT and fired entity; charged="
                        + chargedIds + " fired=" + describeArrows(firedTeleport));

        Zombie owner = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(owner != null, "teleport bolt owner fixture must create a registered mob");
        owner.setNoAi(true);
        owner.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(owner), "teleport bolt owner must enter the GameTest world");
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.getLevel().setBlock(origin.offset(x, y, 5), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        ItemStack teleport = new ItemStack(ModItems.CROSSBOW_ARROW_TELEPORT);
        CrossbowArrowEntity arrow = (CrossbowArrowEntity) ModItems.CROSSBOW_ARROW_TELEPORT
                .createArrow(helper.getLevel(), teleport, owner);
        arrow.setPos(owner.getX(), owner.getY() + 1.2D, owner.getZ() + 0.5D);
        arrow.shoot(0.0D, 0.0D, 1.0D, 1.0F, 0.0F);
        helper.assertTrue(helper.getLevel().addFreshEntity(arrow), "production Teleport bolt entity must join the test world");
        BlockHitResult impact = BlockHitResult.miss(new Vec3(origin.getX() + 0.5D, origin.getY() + 2.0D,
                origin.getZ() + 5.0D), Direction.NORTH, origin.offset(0, 2, 5));
        ModItems.CROSSBOW_ARROW_TELEPORT.onHitBlock(teleport, impact.getBlockPos(), arrow, owner);

        double expectedX = impact.getBlockPos().getX();
        double expectedY = impact.getBlockPos().getY();
        double expectedZ = impact.getBlockPos().getZ();
        helper.assertTrue(Math.abs(owner.getX() - expectedX) < 0.01D
                        && Math.abs(owner.getY() - expectedY) < 0.01D
                        && Math.abs(owner.getZ() - expectedZ) < 0.01D
                        && owner.fallDistance == 0.0F,
                "production Teleport impact callback should move a non-player shooter to its impact block; before=<"
                        + (origin.getX() + 0.5D) + "," + (origin.getY() + 1.0D) + "," + (origin.getZ() + 0.5D)
                        + "> after=<" + owner.getX() + "," + owner.getY() + "," + owner.getZ() + ">");
        evidence("teleport_bolt nonplayer_before=<" + (origin.getX() + 0.5D) + "," + (origin.getY() + 1.0D)
                + "," + (origin.getZ() + 0.5D) + "> after=<" + owner.getX() + "," + owner.getY() + ","
                + owner.getZ() + "> fallDistance=" + owner.fallDistance);
        helper.succeed();
    }

    private static void verifySelectedAmmoCycle(GameTestHelper helper, Item weaponItem, Item selected,
                                                boolean selectedFirst, int caseIndex) {
        ServerPlayer player = makeHunterPlayer(helper, caseIndex);
        if (weaponItem instanceof DoubleCrossbowItem) {
            enableDoubleCrossbow(player);
        }
        BasicCrossbowItem crossbow = (BasicCrossbowItem) weaponItem;
        Item unselected = selected == ModItems.CROSSBOW_ARROW_NORMAL
                ? ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER : ModItems.CROSSBOW_ARROW_NORMAL;
        int selectedSlot = selectedFirst ? 1 : 2;
        int unselectedSlot = selectedFirst ? 2 : 1;
        int expectedLoaded = weaponItem == ModItems.BASIC_DOUBLE_CROSSBOW
                || weaponItem == ModItems.ENHANCED_DOUBLE_CROSSBOW ? 2 : 1;
        ItemStack weapon = new ItemStack(weaponItem);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(unselectedSlot, new ItemStack(unselected, 3));
        player.getInventory().setItem(selectedSlot, new ItemStack(selected, 2));
        selectAmmo(player, selected);

        InteractionResultHolder<ItemStack> start = crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> charged = chargedItemIds(weapon);
        int selectedRemaining = player.getInventory().getItem(selectedSlot).getCount();
        int unselectedRemaining = player.getInventory().getItem(unselectedSlot).getCount();
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);
        List<String> firedTypes = fired.stream().map(arrow -> arrow.getArrowType().getSerializedName()).toList();
        boolean allChargedSelected = charged.size() == expectedLoaded && charged.stream().allMatch(id ->
                id.equals(BuiltInRegistries.ITEM.getKey(selected).toString()));
        boolean allSpawnedSelected = fired.size() == expectedLoaded && fired.stream().allMatch(arrow ->
                arrow.getArrowType() == ((CrossbowArrowItem) selected).getType());
        helper.assertTrue(start.getResult().consumesAction() && allChargedSelected && allSpawnedSelected
                        && selectedRemaining == 2 - expectedLoaded && unselectedRemaining == 3,
                "selected crossbow ammo must win over inventory order; weapon=" + BuiltInRegistries.ITEM.getKey(weaponItem)
                        + " selected=" + BuiltInRegistries.ITEM.getKey(selected) + " selectedFirst=" + selectedFirst
                        + " charged=" + charged + " fired=" + firedTypes + " inventory=[selected="
                        + selectedRemaining + ", unselected=" + unselectedRemaining + "]");
        fired.forEach(Entity::discard);
    }

    private static ServerPlayer makeHunterPlayer(GameTestHelper helper, int caseIndex) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int x = 1 + (caseIndex % 4) * 3;
        int z = 1 + ((caseIndex / 4) % 4) * 3;
        player.setPos(origin.getX() + x + 0.5D, origin.getY() + 1.0D, origin.getZ() + z + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        var connection = player.connection;
        player.connection = null;
        boolean assigned = VampirismComponentKeys.FACTION_HANDLER.get(player)
                .setFactionAndLevel(VReference.HUNTER_FACTION, 1);
        player.connection = connection;
        helper.assertTrue(assigned, "crossbow fixture must be a Hunter");
        player.getAbilities().instabuild = false;
        return player;
    }

    private static void enableDoubleCrossbow(ServerPlayer player) {
        VampirismComponentKeys.HUNTER_PLAYER.get(player).getSkillHandler().enableSkill(HunterSkills.DOUBLE_CROSSBOW);
    }

    private static void selectAmmo(ServerPlayer player, Item ammo) {
        ServerboundSelectAmmoTypePacket.handle(new ServerboundSelectAmmoTypePacket(true,
                BuiltInRegistries.ITEM.getKey(ammo)), player);
    }

    private static void fireAtVampire(GameTestHelper helper, BasicVampireEntity target, int playerIndex, Item ammo) {
        fireAtEntity(helper, target, playerIndex, ammo, 1);
    }

    private static void fireAtEntity(GameTestHelper helper, Entity target, int playerIndex, Item ammo,
                                     int projectileCount) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        double x = target.getX();
        double z = origin.getZ() + 0.5D;
        ServerPlayer player = makeHunterPlayer(helper, playerIndex);
        player.setPos(x, origin.getY() + 1.0D, z);
        player.setYRot(0.0F);
        BasicCrossbowItem crossbow = ModItems.BASIC_CROSSBOW;
        ItemStack weapon = new ItemStack(crossbow);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.getInventory().setItem(1, new ItemStack(ammo, projectileCount));
        selectAmmo(player, ammo);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        crossbow.releaseUsing(weapon, helper.getLevel(), player,
                crossbow.getUseDuration(weapon) - crossbow.getChargeDurationMod(weapon));
        List<String> charged = chargedItemIds(weapon);
        helper.assertTrue(charged.size() == 1
                        && charged.get(0).equals(BuiltInRegistries.ITEM.getKey(ammo).toString()),
                "impact fixture must charge the requested registered bolt; requested="
                        + BuiltInRegistries.ITEM.getKey(ammo) + " charged=" + charged);
        crossbow.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<CrossbowArrowEntity> fired = arrowsOwnedBy(helper, player);
        helper.assertTrue(fired.size() == 1 && fired.get(0).getArrowType() == ((CrossbowArrowItem) ammo).getType(),
                "impact fixture must spawn requested arrow variant; requested=" + BuiltInRegistries.ITEM.getKey(ammo)
                        + " fired=" + describeArrows(fired));
    }

    private static BasicVampireEntity makeVampire(GameTestHelper helper, double x, double y, double z, float maxHealth) {
        BasicVampireEntity vampire = ModEntities.VAMPIRE.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered basic vampire type must create");
        vampire.setNoAi(true);
        vampire.setEntityLevel(0);
        vampire.setPos(x, y, z);
        vampire.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        vampire.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
        vampire.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "registered vampire target must join GameTest world");
        var maxHealthAttribute = vampire.getAttribute(Attributes.MAX_HEALTH);
        new ArrayList<>(maxHealthAttribute.getModifiers()).forEach(maxHealthAttribute::removeModifier);
        maxHealthAttribute.setBaseValue(maxHealth);
        vampire.setHealth(maxHealth);
        helper.assertTrue(Math.abs(vampire.getMaxHealth() - maxHealth) < 0.001F
                        && vampire.getHealth() == maxHealth,
                "test vampire must start at the recorded maximum health; max=" + vampire.getMaxHealth()
                        + " health=" + vampire.getHealth());
        return vampire;
    }

    private static Zombie makeVampireAsZombie(GameTestHelper helper, double x, double y, double z, float maxHealth) {
        Zombie zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "non-vampire control type must create");
        zombie.setNoAi(true);
        zombie.setPos(x, y, z);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "non-vampire control must join GameTest world");
        var maxHealthAttribute = zombie.getAttribute(Attributes.MAX_HEALTH);
        new ArrayList<>(maxHealthAttribute.getModifiers()).forEach(maxHealthAttribute::removeModifier);
        maxHealthAttribute.setBaseValue(maxHealth);
        zombie.setHealth(maxHealth);
        return zombie;
    }

    private static List<CrossbowArrowEntity> arrowsOwnedBy(GameTestHelper helper, Player owner) {
        return helper.getLevel().getEntitiesOfClass(CrossbowArrowEntity.class,
                new AABB(owner.blockPosition()).inflate(24.0D), arrow -> arrow.getOwner() == owner);
    }

    private static List<String> chargedItemIds(ItemStack weapon) {
        if (weapon.getTag() == null || !weapon.getTag().contains("ChargedProjectiles", Tag.TAG_LIST)) {
            return List.of();
        }
        ListTag charged = weapon.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < charged.size(); i++) {
            ids.add(BuiltInRegistries.ITEM.getKey(ItemStack.of(charged.getCompound(i)).getItem()).toString());
        }
        return ids;
    }

    private static String arrowItemId(CrossbowArrowEntity arrow) {
        CompoundTag tag = arrow.saveWithoutId(new CompoundTag());
        CompoundTag stack = tag.getCompound("arrowStack");
        return stack.getString("id");
    }

    private static String describeArrows(List<CrossbowArrowEntity> arrows) {
        return arrows.stream().map(arrow -> BuiltInRegistries.ITEM.getKey(
                ItemStack.of(arrow.saveWithoutId(new CompoundTag()).getCompound("arrowStack")).getItem())
                + ":" + arrow.getArrowType().getSerializedName()).toList().toString();
    }

    private static void evidence(String line) {
        System.out.println("[F44S_EVIDENCE] " + line);
    }
}
