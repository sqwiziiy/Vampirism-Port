package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModVillage;
import de.teamlapen.vampirism.entity.ai.goals.GolemTargetNonVillageFactionGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.fluids.VampirismFluidStorage;
import de.teamlapen.vampirism.items.BloodBottleItem;
import de.teamlapen.vampirism.world.FactionVillageData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.AABB;

/** Focused production-path regressions for the RC1 local gameplay hotfix. */
public final class Rc1GameplayHotfixGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_golem_targets", timeoutTicks = 130)
    public void ironGolemFactionGoalAcquiresEnemyAndRejectsAllyAndNeutralPlayers(GameTestHelper helper) {
        BlockPos village = helper.absolutePos(new BlockPos(2, 1, 2));
        ownVillage(helper, village, VReference.VAMPIRE_FACTION);
        IronGolem golem = spawnGolem(helper, village);
        ServerPlayer alliedVampire = mockPlayer(helper, VReference.VAMPIRE_FACTION,
                village.getX() + 2.5, village.getY() + 1.0, village.getZ() + 0.5);
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(golem.getTarget() == null,
                    "the attached faction goal and vanilla Mob goal must not select a village-allied Vampire player");
            alliedVampire.discard();
            ServerPlayer neutral = mockPlayer(helper, null,
                    village.getX() + 2.5, village.getY() + 1.0, village.getZ() + 0.5);
            helper.runAfterDelay(28, () -> {
                helper.assertTrue(golem.getTarget() == null,
                        "Forge's golem faction goal excludes neutral players; an unangered golem must not acquire one");
                neutral.discard();
                ServerPlayer enemyHunter = mockPlayer(helper, VReference.HUNTER_FACTION,
                        village.getX() + 2.5, village.getY() + 1.0, village.getZ() + 0.5);
                helper.runAfterDelay(28, () -> {
                    helper.assertTrue(golem.getTarget() == enemyHunter,
                            "the registered production target selector must acquire an enemy Hunter after its initial delay; target="
                                    + (golem.getTarget() == null ? "null" : golem.getTarget().getType() + "/" + golem.getTarget().getUUID())
                                    + " owner=" + FactionVillageData.get(helper.getLevel()).findVillageContaining(golem.position())
                                    .map(FactionVillageData.VillageEntry::getOwner).orElse(null)
                                    + " hunterFaction=" + FactionPlayerHandler.getOpt(enemyHunter).orElseThrow().getCurrentFaction()
                                    + " hunterSurvival=" + enemyHunter.gameMode.getGameModeForPlayer()
                                    + " hunterInvulnerable=" + enemyHunter.isInvulnerable()
                                    + " expectedPredicate=" + VampirismAPI.factionRegistry().getPredicate(
                                    VReference.VAMPIRE_FACTION, true, true, false, false, null).test(enemyHunter)
                                    + " nearby=" + helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                                    golem.getBoundingBox().inflate(16.0D)).stream()
                                    .map(entity -> entity.getType() + "/" + entity.getUUID()).toList()
                                    + " goals=" + golem.targetSelector.getAvailableGoals().stream()
                                    .map(wrapped -> wrapped.getPriority() + ":" + wrapped.getGoal().getClass().getSimpleName()
                                            + ":running=" + wrapped.isRunning()).toList());
                    long factionGoals = golem.targetSelector.getAvailableGoals().stream()
                            .filter(wrapped -> wrapped.getGoal() instanceof GolemTargetNonVillageFactionGoal)
                            .count();
                    helper.assertTrue(factionGoals == 1,
                            "entity load must attach exactly one faction target goal");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_golem_vanilla", timeoutTicks = 80)
    public void ironGolemStillTargetsVanillaZombieHostiles(GameTestHelper helper) {
        BlockPos village = helper.absolutePos(new BlockPos(2, 1, 2));
        ownVillage(helper, village, VReference.VAMPIRE_FACTION);
        IronGolem golem = spawnGolem(helper, village);
        // The empty template has no floor here; without a platform the Zombie falls
        // below the world before the real target selectors get their acquisition tick.
        for (int x = village.getX(); x <= village.getX() + 4; x++) {
            helper.getLevel().setBlock(new BlockPos(x, village.getY(), village.getZ()),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "vanilla Zombie control must be available");
        zombie.setPos(village.getX() + 3.5, village.getY() + 1.0, village.getZ() + 0.5);
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "vanilla Zombie must enter the fixture");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(golem.getTarget() == zombie,
                    "neutral vanilla hostiles remain eligible for the Forge-preserved priority-3 Mob target goal; target="
                            + (golem.getTarget() == null ? "null" : golem.getTarget().getType() + "/" + golem.getTarget().getUUID())
                            + " zombieAlive=" + zombie.isAlive() + " zombieRemoved=" + zombie.isRemoved()
                            + " removalReason=" + zombie.getRemovalReason() + " zombiePos=" + zombie.position()
                            + " distance=" + golem.distanceTo(zombie) + " lineOfSight=" + golem.hasLineOfSight(zombie)
                            + " golemTick=" + golem.tickCount + " zombieTick=" + zombie.tickCount
                            + " goals=" + golem.targetSelector.getAvailableGoals().stream()
                            .map(wrapped -> wrapped.getPriority() + ":" + wrapped.getGoal().getClass().getSimpleName()
                                    + ":running=" + wrapped.isRunning()).toList());
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_golem_config", timeoutTicks = 80)
    public void ironGolemFactionConfigFallsBackToHunterWhenVillageLookupIsDisabled(GameTestHelper helper) {
        BlockPos village = helper.absolutePos(new BlockPos(2, 1, 2));
        ownVillage(helper, village, VReference.VAMPIRE_FACTION);
        boolean previous = VampirismConfig.SERVER.golemAttackNonVillageFaction.get();
        VampirismConfig.SERVER.golemAttackNonVillageFaction.set(false);
        IronGolem golem = spawnGolem(helper, village);
        ServerPlayer vampire = mockPlayer(helper, VReference.VAMPIRE_FACTION,
                village.getX() + 2.5, village.getY() + 1.0, village.getZ() + 0.5);
        helper.runAfterDelay(30, () -> {
            boolean selectedVampire = golem.getTarget() == vampire;
            VampirismConfig.SERVER.golemAttackNonVillageFaction.set(previous);
            helper.assertTrue(selectedVampire,
                    "with faction-village lookup disabled Forge falls back to Hunter ownership, so Vampire players are enemies");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void vampireExpertPickupDeliversElevenSingleBloodBottlesForOneTrade(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        MerchantFixture fixture = createBloodBottleTrade(helper, player, pos, 11, 6101);
        helper.assertTrue(fixture.offer().getResult().getCount() == 11
                        && fixture.offer().getResult().getMaxStackSize() == 1,
                "the registered Vampire Expert listing must reproduce the real eleven-bottle overstack while each item remains unstackable");
        putCostIntoMerchantMenu(fixture.menu(), player);
        helper.assertTrue(fixture.menu().getSlot(2).getItem().getCount() == 11,
                "the real merchant result slot must contain the advertised batch before pickup");

        fixture.menu().clicked(2, 0, ClickType.PICKUP, player);
        ItemStack cursor = fixture.menu().getCarried();
        int inventoryCount = countBloodBottles(player);
        int inventoryBloodUnits = countBloodBottleUnits(player);
        helper.assertTrue(cursor.is(ModItems.BLOOD_BOTTLE) && cursor.getCount() == 1
                        && cursor.getDamageValue() == 9
                        && inventoryCount == 10 && inventoryBloodUnits == 90,
                "one real result pickup must yield one full bottle on cursor plus ten count-one inventory bottles; cursor="
                        + cursor + " invCount=" + inventoryCount + " invUnits=" + inventoryBloodUnits);
        helper.assertTrue(fixture.offer().getUses() == 1 && fixture.villager().getVillagerXp() == 2
                        && fixture.menu().getSlot(0).getItem().isEmpty()
                        && countItem(player, ModItems.HUMAN_HEART) == 0,
                "one batch must consume exactly the registered heart price and commit one use/XP award");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void vampireExpertQuickMoveRejectsPartialBatchThenMovesCountOneBottles(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        fillInventory(player);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        MerchantFixture fixture = createBloodBottleTrade(helper, player, pos, 11, 6102);
        putCostIntoMerchantMenu(fixture.menu(), player);
        fixture.menu().clicked(2, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(fixture.offer().getUses() == 0
                        && fixture.menu().getSlot(0).getItem().getCount() == fixture.offer().getCostA().getCount()
                        && countBloodBottles(player) == 0,
                "a quick move with fewer free slots than the full nonstackable batch must leave price and offer untouched");

        for (int slot = 1; slot <= 10; slot++) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        fixture.menu().clicked(2, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(fixture.offer().getUses() == 1 && countBloodBottles(player) == 11
                        && everyBloodBottleIsSingle(player)
                        && fixture.menu().getSlot(0).getItem().isEmpty(),
                "after eleven slots become available the production QUICK_MOVE path must place eleven singles and pay once; uses="
                        + fixture.offer().getUses() + " bottles=" + countBloodBottles(player)
                        + " slot0=" + player.getInventory().getItem(0) + " slot1=" + player.getInventory().getItem(1)
                        + " result=" + fixture.menu().getSlot(2).getItem()
                        + " cost=" + fixture.menu().getSlot(0).getItem()
                        + " cursor=" + fixture.menu().getCarried());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void vampireExpertPickupAndUnsafeClicksRejectWhenBatchCannotBeRepresented(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        fillInventory(player);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        MerchantFixture fixture = createBloodBottleTrade(helper, player, pos, 11, 6103);
        putCostIntoMerchantMenu(fixture.menu(), player);
        fixture.menu().clicked(2, 0, ClickType.THROW, player);
        helper.assertTrue(fixture.offer().getUses() == 0 && fixture.menu().getCarried().isEmpty(),
                "THROW cannot consume an overstacked result or commit its price");
        fixture.menu().clicked(2, 0, ClickType.PICKUP, player);
        helper.assertTrue(fixture.offer().getUses() == 0 && fixture.menu().getCarried().isEmpty()
                        && fixture.menu().getSlot(0).getItem().getCount() == fixture.offer().getCostA().getCount()
                        && countBloodBottles(player) == 0,
                "PICKUP must reject atomically when the cursor plus free slots cannot represent all paid bottles");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void vampireExpertRightClickConservesBatchAndOccupiedCursorRejects(GameTestHelper helper) {
        ServerPlayer rightClickPlayer = helper.makeMockServerPlayerInLevel();
        BlockPos rightClickPos = helper.absolutePos(new BlockPos(3, 1, 3));
        MerchantFixture rightClick = createBloodBottleTrade(helper, rightClickPlayer, rightClickPos, 11, 6104);
        putCostIntoMerchantMenu(rightClick.menu(), rightClickPlayer);

        rightClick.menu().clicked(2, 1, ClickType.PICKUP, rightClickPlayer);
        ItemStack carriedBottle = rightClick.menu().getCarried();
        int carriedBloodUnits = BloodBottleItem.getBloodUnits(carriedBottle) * carriedBottle.getCount();
        helper.assertTrue(rightClick.offer().getUses() == 1
                        && rightClick.villager().getVillagerXp() == 2
                        && rightClick.menu().getSlot(0).getItem().isEmpty()
                        && rightClick.menu().getSlot(2).getItem().isEmpty()
                        && carriedBottle.getCount() == 1 && carriedBottle.getDamageValue() == 9
                        && countBloodBottles(rightClickPlayer) == 10
                        && everyBloodBottleIsSingle(rightClickPlayer)
                        && countBloodBottleUnits(rightClickPlayer) + carriedBloodUnits == 99,
                "right-click pickup must conserve all eleven full bottles as singles and commit exactly one trade; uses="
                        + rightClick.offer().getUses() + " xp=" + rightClick.villager().getVillagerXp()
                        + " price=" + rightClick.menu().getSlot(0).getItem()
                        + " result=" + rightClick.menu().getSlot(2).getItem()
                        + " cursor=" + carriedBottle
                        + " inventoryCount=" + countBloodBottles(rightClickPlayer)
                        + " inventoryUnits=" + countBloodBottleUnits(rightClickPlayer));

        ServerPlayer occupiedCursorPlayer = helper.makeMockServerPlayerInLevel();
        BlockPos occupiedCursorPos = helper.absolutePos(new BlockPos(10, 1, 3));
        MerchantFixture occupiedCursor = createBloodBottleTrade(helper, occupiedCursorPlayer,
                occupiedCursorPos, 11, 6105);
        putCostIntoMerchantMenu(occupiedCursor.menu(), occupiedCursorPlayer);
        occupiedCursor.menu().setCarried(new ItemStack(Items.STICK));
        occupiedCursor.menu().clicked(2, 0, ClickType.PICKUP, occupiedCursorPlayer);
        helper.assertTrue(occupiedCursor.offer().getUses() == 0
                        && occupiedCursor.villager().getVillagerXp() == 0
                        && occupiedCursor.menu().getSlot(0).getItem().getCount()
                        == occupiedCursor.offer().getCostA().getCount()
                        && occupiedCursor.menu().getSlot(2).getItem().getCount() == 11
                        && occupiedCursor.menu().getCarried().is(Items.STICK)
                        && countBloodBottles(occupiedCursorPlayer) == 0,
                "an occupied cursor cannot take an overstacked trade result or consume its payment");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void stackedBloodBottleCannotDrainSharedContentsAndSingleBottleStillWorks(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the drinking control must use an active Vampire player");
        VampirePlayer vampire = (VampirePlayer) de.teamlapen.vampirism.core.VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        helper.assertTrue(vampire.useBlood(vampire.getBloodLevel(), true) && vampire.getBloodLevel() == 0,
                "the test Vampire must have capacity for bottle blood");

        ItemStack illegalStack = BloodBottleItem.getStackWithDamage(8);
        illegalStack.setCount(11);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, illegalStack);
        var illegalFluidStorage = ContainerItemContext.ofPlayerHand(player, net.minecraft.world.InteractionHand.MAIN_HAND)
                .find(FluidStorage.ITEM);
        long fluidQuantum = VampirismFluidStorage.dropletsFromMb(VReference.FOOD_TO_FLUID_BLOOD);
        long illegalFluidInserted = 0;
        long illegalFluidExtracted = 0;
        if (illegalFluidStorage != null) {
            try (Transaction transaction = Transaction.openOuter()) {
                illegalFluidInserted = illegalFluidStorage.insert(FluidVariant.of(ModFluids.BLOOD), fluidQuantum, transaction);
                transaction.commit();
            }
            try (Transaction transaction = Transaction.openOuter()) {
                illegalFluidExtracted = illegalFluidStorage.extract(FluidVariant.of(ModFluids.BLOOD), fluidQuantum, transaction);
                transaction.commit();
            }
        }
        var rejected = ModItems.BLOOD_BOTTLE.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        ModItems.BLOOD_BOTTLE.finishUsingItem(illegalStack, helper.getLevel(), player);
        int drained = BloodBottleItem.drain(illegalStack, BloodBottleItem.CAPACITY, false);
        int filled = BloodBottleItem.fill(illegalStack, BloodBottleItem.CAPACITY);
        helper.assertTrue(illegalFluidStorage == null && illegalFluidInserted == 0 && illegalFluidExtracted == 0
                        && rejected.getResult() == net.minecraft.world.InteractionResult.PASS
                        && illegalStack.getCount() == 11 && illegalStack.getDamageValue() == 8
                        && vampire.getBloodLevel() == 0 && drained == 0 && filled == 0,
                "a malformed multistack must not drink, transfer fluid, drain, fill, shrink or grant blood to all copies; storage="
                        + illegalFluidStorage + " insert=" + illegalFluidInserted + " extract=" + illegalFluidExtracted
                        + " stack=" + illegalStack);

        ItemStack single = BloodBottleItem.getStackWithDamage(9);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, single);
        var accepted = ModItems.BLOOD_BOTTLE.use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        ModItems.BLOOD_BOTTLE.finishUsingItem(single, helper.getLevel(), player);
        helper.assertTrue(accepted.getResult() == net.minecraft.world.InteractionResult.SUCCESS
                        && vampire.getBloodLevel() == 1 && single.getCount() == 1 && single.getDamageValue() == 8,
                "a legal single full bottle must still grant exactly one blood unit and retain its remaining contents");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void appearancePacketMutatesOnlyTheActiveVampireOwnersAppearance(GameTestHelper helper) {
        ServerPlayer subject = helper.makeMockServerPlayerInLevel();
        ServerPlayer otherVampire = helper.makeMockServerPlayerInLevel();
        ServerPlayer hunter = helper.makeMockServerPlayerInLevel();
        FactionPlayerHandler.getOpt(otherVampire).orElseThrow()
                .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1);
        FactionPlayerHandler.getOpt(hunter).orElseThrow()
                .setFactionAndLevel(VReference.HUNTER_FACTION, 1);
        VampirePlayer subjectAppearance = VampirePlayer.getOpt(subject).orElseThrow();
        VampirePlayer otherAppearance = VampirePlayer.getOpt(otherVampire).orElseThrow();
        int[] requested = {3, 5, 1, 1};

        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(subject.getId(), "", requested), subject);
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(subject.getId(), "", requested), hunter);
        helper.assertTrue(subjectAppearance.getFangType() == 0 && subjectAppearance.getEyeType() == 0,
                "neutral and Hunter packet senders cannot alter Vampire appearance state");

        FactionPlayerHandler.getOpt(subject).orElseThrow()
                .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1);
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(subject.getId(), "", requested), subject);
        helper.assertTrue(subjectAppearance.getFangType() == 3 && subjectAppearance.getEyeType() == 5
                        && subjectAppearance.getGlowingEyes(),
                "an active Vampire can still update their own valid appearance data");
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(subject.getId(), "", new int[]{99, 0}), subject);
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(otherVampire.getId(), "", requested), subject);
        FactionPlayerHandler.getOpt(subject).orElseThrow()
                .setFactionAndLevel(VReference.HUNTER_FACTION, 1);
        ServerboundAppearancePacket.handle(new ServerboundAppearancePacket(subject.getId(), "", new int[]{1, 1}), subject);
        helper.assertTrue(subjectAppearance.getFangType() == 3 && subjectAppearance.getEyeType() == 5
                        && subjectAppearance.getGlowingEyes()
                        && otherAppearance.getFangType() == 0 && otherAppearance.getEyeType() == 0,
                "invalid data, cross-player targeting and a faction switch cannot mutate either saved appearance");
        helper.succeed();
    }

    private static void ownVillage(GameTestHelper helper, BlockPos center,
                                   de.teamlapen.vampirism.api.entity.factions.IFaction<?> owner) {
        FactionVillageData data = FactionVillageData.get(helper.getLevel());
        data.updateOwner(center, owner.getID());
        data.updateArea(center, new AABB(center).inflate(16.0D, 8.0D, 16.0D));
    }

    private static IronGolem spawnGolem(GameTestHelper helper, BlockPos pos) {
        IronGolem golem = EntityType.IRON_GOLEM.create(helper.getLevel());
        helper.assertTrue(golem != null, "vanilla IronGolem must be available");
        golem.setInvulnerable(true);
        golem.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(golem), "production IronGolem must enter the server level");
        return golem;
    }

    private static ServerPlayer mockPlayer(GameTestHelper helper,
                                           de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction,
                                           double x, double y, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setInvulnerable(false);
        if (faction != null) {
            helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().setFactionAndLevel(faction, 1),
                    "fixture player must join the requested faction");
        }
        player.setPos(x, y, z);
        return player;
    }

    private static MerchantFixture createBloodBottleTrade(GameTestHelper helper, ServerPlayer player,
                                                           BlockPos pos, int outputCount, int containerId) {
        Villager villager = EntityType.VILLAGER.create(helper.getLevel());
        helper.assertTrue(villager != null, "registered Vampire Expert seller must be available");
        villager.setVillagerData(new VillagerData(VillagerType.PLAINS, ModVillage.VAMPIRE_EXPERT, 1));
        VillagerTrades.ItemListing listing = VillagerTrades.TRADES.get(ModVillage.VAMPIRE_EXPERT).get(1)[1];
        MerchantOffer offer = null;
        for (long seed = 0; seed < 10000; seed++) {
            MerchantOffer candidate = listing.getOffer(villager, RandomSource.create(seed));
            if (candidate != null && candidate.getResult().is(ModItems.BLOOD_BOTTLE)
                    && candidate.getResult().getCount() == outputCount) {
                offer = candidate;
                break;
            }
        }
        helper.assertTrue(offer != null,
                "registered Vampire Expert listing must produce the deterministic requested bottle count " + outputCount);
        MerchantOffers offers = new MerchantOffers();
        offers.add(offer);
        villager.setOffers(offers);
        villager.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(villager), "registered Vampire Expert must join the fixture");
        player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 1.5D);
        player.getInventory().setItem(0, offer.getCostA().copy());
        MerchantMenu menu = new MerchantMenu(containerId, player.getInventory(), villager);
        player.containerMenu = menu;
        return new MerchantFixture(villager, offer, menu);
    }

    private static void putCostIntoMerchantMenu(MerchantMenu menu, ServerPlayer player) {
        menu.clicked(30, 0, ClickType.PICKUP, player);
        menu.clicked(0, 0, ClickType.PICKUP, player);
    }

    private static int countBloodBottles(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.BLOOD_BOTTLE)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int countBloodBottleUnits(ServerPlayer player) {
        int units = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.BLOOD_BOTTLE)) {
                units += BloodBottleItem.getBloodUnits(stack) * stack.getCount();
            }
        }
        return units;
    }

    private static int countItem(ServerPlayer player, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                count += player.getInventory().getItem(slot).getCount();
            }
        }
        return count;
    }

    private static boolean everyBloodBottleIsSingle(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.BLOOD_BOTTLE) && (stack.getCount() != 1 || stack.getDamageValue() != 9)) {
                return false;
            }
        }
        return true;
    }

    private static void fillInventory(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    private record MerchantFixture(Villager villager, MerchantOffer offer, MerchantMenu menu) {
    }
}
