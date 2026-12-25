package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.blockentity.SieveBlockEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.fluids.VampirismFluidStorage;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Focused server-path checks for blood transfer and feeding contracts. */
public final class BloodFeedingFluidGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void overflowConvertsGlassBottlesAnywhereInMainInventory(GameTestHelper helper) {
        boolean previous = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            VampirePlayer vampire = fullVampire(helper, player);
            Inventory inventory = player.getInventory();
            // One unchanged hotbar control and both backpack boundaries, no other vessels.
            for (int slot : new int[]{0, Inventory.getSelectionSize(), Inventory.getSelectionSize() * 4 - 1}) {
                inventory.clearContent();
                inventory.setItem(slot, new ItemStack(Items.GLASS_BOTTLE, 2));
                vampire.drinkBlood(2, 0.3F, true, DrinkBloodContext.none());
                helper.assertTrue(inventory.countItem(Items.GLASS_BOTTLE) == 1
                                && inventory.countItem(ModItems.BLOOD_BOTTLE) == 1
                                && storedBottleUnits(inventory) == 2,
                        "Overflow must consume exactly one empty bottle and store two blood units at source slot " + slot);
                helper.assertTrue(vampire.getBloodLevel() == vampire.getBloodStats().getMaxBlood(),
                        "The full blood bar must remain full");
            }
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void overflowPreservesExistingBottleAndHotbarPriority(GameTestHelper helper) {
        boolean previous = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            VampirePlayer vampire = fullVampire(helper, player);
            Inventory inventory = player.getInventory();
            inventory.setItem(0, new ItemStack(Items.GLASS_BOTTLE));
            inventory.setItem(9, new ItemStack(Items.GLASS_BOTTLE));
            inventory.setItem(35, BloodBottleItem.getStackWithDamage(BloodBottleItem.AMOUNT - 1));
            vampire.drinkBlood(3, 0.3F, true, DrinkBloodContext.none());
            helper.assertTrue(BloodBottleItem.getBloodUnits(inventory.getItem(35)) == BloodBottleItem.AMOUNT
                            && inventory.getItem(9).is(Items.GLASS_BOTTLE)
                            && inventory.countItem(Items.GLASS_BOTTLE) == 1
                            && inventory.countItem(ModItems.BLOOD_BOTTLE) == 2
                            && storedBottleUnits(inventory) == BloodBottleItem.AMOUNT + 2,
                    "Existing blood bottle must fill first; the hotbar glass bottle is converted before the backpack glass bottle");
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void overflowConversionRespectsConfigAndBloodBarPriority(GameTestHelper helper) {
        boolean previous = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            VampirePlayer vampire = fullVampire(helper, player);
            Inventory inventory = player.getInventory();
            inventory.setItem(9, new ItemStack(Items.GLASS_BOTTLE));
            VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
            vampire.drinkBlood(2, 0.3F, true, DrinkBloodContext.none());
            helper.assertTrue(inventory.getItem(9).is(Items.GLASS_BOTTLE) && inventory.countItem(ModItems.BLOOD_BOTTLE) == 0,
                    "Disabled auto-conversion must leave the empty bottle unchanged");
            VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
            helper.assertTrue(vampire.useBlood(3, true), "Fixture must have 3 blood units of space");
            vampire.drinkBlood(2, 0.3F, true, DrinkBloodContext.none());
            helper.assertTrue(inventory.getItem(9).is(Items.GLASS_BOTTLE) && inventory.countItem(ModItems.BLOOD_BOTTLE) == 0
                            && vampire.getBloodLevel() == vampire.getBloodStats().getMaxBlood() - 1,
                    "Blood bar must fill before a glass bottle converts");
            vampire.drinkBlood(3, 0.3F, true, DrinkBloodContext.none());
            helper.assertTrue(vampire.getBloodLevel() == vampire.getBloodStats().getMaxBlood()
                            && inventory.countItem(Items.GLASS_BOTTLE) == 0 && storedBottleUnits(inventory) == 2,
                    "Only the two overflow units may enter the converted bottle");
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previous);
        }
        helper.succeed();
    }

    private static VampirePlayer fullVampire(GameTestHelper helper, ServerPlayer player) {
        player.getAbilities().instabuild = false;
        player.getInventory().clearContent();
        helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "Fixture must be a vampire");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(player);
        vampire.drinkBlood(vampire.getBloodStats().getMaxBlood(), 0.3F, false, DrinkBloodContext.none());
        helper.assertTrue(vampire.getBloodLevel() == vampire.getBloodStats().getMaxBlood(), "Fixture blood bar must be full");
        return vampire;
    }

    private static int storedBottleUnits(Inventory inventory) {
        int result = 0;
        for (int slot = 0; slot < Inventory.getSelectionSize() * 4; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.BLOOD_BOTTLE)) {
                result += BloodBottleItem.getBloodUnits(stack) * stack.getCount();
            }
        }
        return result;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void impureBloodCannotBeDrunkFromContainer(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the fixture player must be a level-1 vampire");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        helper.assertTrue(vampire.useBlood(vampire.getBloodLevel(), true) && vampire.getBloodLevel() == 0,
                "the fixture vampire must have room for blood");

        BlockPos localPos = new BlockPos(2, 1, 2);
        helper.setBlock(localPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        BlockPos pos = helper.absolutePos(localPos);
        owner.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(pos);
        container.setStoredFluid(FluidVariant.of(ModFluids.IMPURE_BLOOD), 500);

        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(pos), owner);
        helper.assertTrue(vampire.getBloodLevel() == 0
                        && container.getBloodAmount() == 500
                        && container.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.IMPURE_BLOOD)),
                "the Forge block-bite request accepts clean blood only; expected player=0 and impure tank=500 mB, actual player="
                        + vampire.getBloodLevel() + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void glassBottleCannotTurnImpureContainerBloodIntoCleanBloodBottle(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos localPos = new BlockPos(2, 1, 2);
        helper.setBlock(localPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        BlockPos pos = helper.absolutePos(localPos);
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(pos);
        container.setStoredFluid(FluidVariant.of(ModFluids.IMPURE_BLOOD), BloodBottleItem.CAPACITY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));

        boolean previousAutoConvert = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
            ModBlocks.BLOOD_CONTAINER.use(helper.getLevel().getBlockState(pos), helper.getLevel(), pos, player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previousAutoConvert);
        }

        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE)
                        && container.getBloodAmount() == BloodBottleItem.CAPACITY
                        && container.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.IMPURE_BLOOD)),
                "the Forge bottle interaction must not launder impure blood; expected glass bottle and unchanged impure tank, actual item="
                        + player.getMainHandItem() + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());

        container.setStoredFluid(FluidVariant.of(ModFluids.BLOOD), BloodBottleItem.CAPACITY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        ModBlocks.BLOOD_CONTAINER.use(helper.getLevel().getBlockState(pos), helper.getLevel(), pos, player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(player.getMainHandItem().is(ModItems.BLOOD_BOTTLE)
                        && BloodBottleItem.getBlood(player.getMainHandItem()) == BloodBottleItem.CAPACITY
                        && container.getBloodAmount() == 0,
                "the same interaction must still fill a clean bottle from clean blood; item=" + player.getMainHandItem()
                        + " bottleBlood=" + BloodBottleItem.getBlood(player.getMainHandItem())
                        + " tank=" + container.getBloodAmount());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void pureBloodBottleIsNotConsumedByImpureContainer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos localPos = new BlockPos(2, 1, 2);
        helper.setBlock(localPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        BlockPos pos = helper.absolutePos(localPos);
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(pos);
        container.setStoredFluid(FluidVariant.of(ModFluids.IMPURE_BLOOD), 500);
        player.setItemInHand(InteractionHand.MAIN_HAND, BloodBottleItem.getStackWithDamage(9));

        boolean previousAutoConvert = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
            ModBlocks.BLOOD_CONTAINER.use(helper.getLevel().getBlockState(pos), helper.getLevel(), pos, player,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previousAutoConvert);
        }

        helper.assertTrue(BloodBottleItem.getBlood(player.getMainHandItem()) == BloodBottleItem.CAPACITY
                        && container.getBloodAmount() == 500
                        && container.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.IMPURE_BLOOD)),
                "a pure bottle must remain intact when the single-variant tank contains impure blood; bottle="
                        + BloodBottleItem.getBlood(player.getMainHandItem()) + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());

        container.setStoredFluid(FluidVariant.blank(), 0);
        ModBlocks.BLOOD_CONTAINER.use(helper.getLevel().getBlockState(pos), helper.getLevel(), pos, player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(BloodBottleItem.getBlood(player.getMainHandItem()) == 0
                        && container.getBloodAmount() == BloodBottleItem.CAPACITY
                        && container.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD)),
                "the same pure bottle must still transfer into an empty tank without loss; bottle="
                        + BloodBottleItem.getBlood(player.getMainHandItem()) + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 180)
    public void bloodContainerTransferStorageKeepsImpureFluidTypedAndConserved(GameTestHelper helper) {
        BlockPos localPos = new BlockPos(2, 1, 2);
        helper.setBlock(localPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        BlockPos pos = helper.absolutePos(localPos);
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(pos);
        FluidVariant blood = FluidVariant.of(ModFluids.BLOOD);
        FluidVariant impure = FluidVariant.of(ModFluids.IMPURE_BLOOD);
        long droplets200 = VampirismFluidStorage.dropletsFromMb(200);
        long inserted;
        try (Transaction transaction = Transaction.openOuter()) {
            inserted = container.fluidStorage.insert(impure, droplets200, transaction);
            transaction.commit();
        }
        helper.assertTrue(inserted == droplets200 && container.getBloodAmount() == 200
                        && container.getStoredFluidVariant().equals(impure),
                "the registered container storage must retain 200 mB of the exact impure variant; inserted="
                        + VampirismFluidStorage.mbFromDroplets(inserted) + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());

        long wrongInsert;
        long wrongExtract;
        try (Transaction transaction = Transaction.openOuter()) {
            wrongInsert = container.fluidStorage.insert(blood, VampirismFluidStorage.dropletsFromMb(100), transaction);
            wrongExtract = container.fluidStorage.extract(blood, VampirismFluidStorage.dropletsFromMb(100), transaction);
        }
        helper.assertTrue(wrongInsert == 0 && wrongExtract == 0
                        && container.getBloodAmount() == 200
                        && container.getStoredFluidVariant().equals(impure),
                "pure-blood operations must not mix with or extract an impure tank; insert=" + wrongInsert
                        + " extract=" + wrongExtract + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());

        long extracted;
        try (Transaction transaction = Transaction.openOuter()) {
            extracted = container.fluidStorage.extract(impure, VampirismFluidStorage.dropletsFromMb(100), transaction);
            transaction.commit();
        }
        helper.assertTrue(extracted == VampirismFluidStorage.dropletsFromMb(100)
                        && container.getBloodAmount() == 100
                        && container.getStoredFluidVariant().equals(impure),
                "variant-aware Transfer API extraction remains available and exact; extracted="
                        + VampirismFluidStorage.mbFromDroplets(extracted) + " tank=" + container.getBloodAmount()
                        + " variant=" + container.getStoredFluidVariant());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 240)
    public void sieveConvertsImpureBloodAtThreeQuartersAcrossServerTicks(GameTestHelper helper) {
        BlockPos sourceLocal = new BlockPos(2, 3, 2);
        BlockPos sieveLocal = new BlockPos(2, 2, 2);
        BlockPos outputLocal = new BlockPos(2, 1, 2);
        helper.setBlock(sourceLocal, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        helper.setBlock(sieveLocal, ModBlocks.BLOOD_SIEVE.defaultBlockState());
        helper.setBlock(outputLocal, ModBlocks.BLOOD_CONTAINER.defaultBlockState());

        BlockPos sourcePos = helper.absolutePos(sourceLocal);
        BlockPos sievePos = helper.absolutePos(sieveLocal);
        BlockPos outputPos = helper.absolutePos(outputLocal);
        BloodContainerBlockEntity source = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(sourcePos);
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getLevel().getBlockEntity(sievePos);
        BloodContainerBlockEntity output = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(outputPos);
        helper.assertTrue(source != null && sieve != null && output != null,
                "registered source container, sieve, and output container must be present");
        source.setStoredFluid(FluidVariant.of(ModFluids.IMPURE_BLOOD), 400);

        helper.runAtTickTime(140, () -> {
            helper.assertTrue(source.getBloodAmount() == 0
                            && sieve.fluidStorage.getAmountMb() == 0
                            && output.getBloodAmount() == 300
                            && output.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD)),
                    "two real 200 mB sieve pulls must conserve 400 mB input as 300 mB clean blood; source="
                            + source.getBloodAmount() + " sieve=" + sieve.fluidStorage.getAmountMb()
                            + " output=" + output.getBloodAmount() + " outputVariant=" + output.getStoredFluidVariant());
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void blockBiteKeepsSubUnitResidualAndTransfersOnlyWholeBloodUnits(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the fixture player must be a level-1 vampire");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        helper.assertTrue(vampire.useBlood(vampire.getBloodLevel(), true) && vampire.getBloodLevel() == 0,
                "the fixture vampire must have room for blood");

        BlockPos localPos = new BlockPos(2, 1, 2);
        helper.setBlock(localPos, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        BlockPos pos = helper.absolutePos(localPos);
        owner.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) instanceof BloodContainerBlockEntity,
                "the registered blood container block entity must be present");
        BloodContainerBlockEntity container = (BloodContainerBlockEntity) helper.getLevel().getBlockEntity(pos);

        container.setBloodAmount(50);
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(pos), owner);
        helper.assertTrue(vampire.getBloodLevel() == 0 && container.getBloodAmount() == 50,
                "a 50 mB residual cannot be consumed as zero blood; player=0 mB gain, container remains 50 mB; actual player="
                        + vampire.getBloodLevel() + " container=" + container.getBloodAmount());

        container.setBloodAmount(150);
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(pos), owner);
        helper.assertTrue(vampire.getBloodLevel() == 1 && container.getBloodAmount() == 50,
                "Forge drains one full 100 mB blood unit and preserves the 50 mB remainder; actual player="
                        + vampire.getBloodLevel() + " container=" + container.getBloodAmount());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void bloodBottleTransferApiPreservesForgeUnitsFluidIdentityAndRollback(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, BloodBottleItem.getStackWithDamage(2));
        Storage<FluidVariant> storage = ContainerItemContext.ofPlayerHand(player, InteractionHand.MAIN_HAND)
                .find(FluidStorage.ITEM);
        helper.assertTrue(storage != null, "the registered blood bottle must expose FluidStorage.ITEM");

        FluidVariant blood = FluidVariant.of(ModFluids.BLOOD);
        FluidVariant impure = FluidVariant.of(ModFluids.IMPURE_BLOOD);
        long droplets200 = VampirismFluidStorage.dropletsFromMb(200);
        long inserted;
        try (Transaction transaction = Transaction.openOuter()) {
            inserted = storage.insert(blood, VampirismFluidStorage.dropletsFromMb(250), transaction);
            transaction.commit();
        }
        helper.assertTrue(inserted == droplets200 && BloodBottleItem.getBlood(player.getMainHandItem()) == 400,
                "the 100 mB item quantum floors a 250 mB request to 200 mB; inserted=" + inserted
                        + " bottle=" + BloodBottleItem.getBlood(player.getMainHandItem()));

        long aborted;
        try (Transaction transaction = Transaction.openOuter()) {
            aborted = storage.extract(blood, VampirismFluidStorage.dropletsFromMb(100), transaction);
        }
        helper.assertTrue(aborted == VampirismFluidStorage.dropletsFromMb(100)
                        && BloodBottleItem.getBlood(player.getMainHandItem()) == 400,
                "an aborted extraction must not change bottle contents; extracted=" + aborted
                        + " bottle=" + BloodBottleItem.getBlood(player.getMainHandItem()));

        long wrongFluid;
        try (Transaction transaction = Transaction.openOuter()) {
            wrongFluid = storage.insert(impure, VampirismFluidStorage.dropletsFromMb(100), transaction);
        }
        helper.assertTrue(wrongFluid == 0 && BloodBottleItem.getBlood(player.getMainHandItem()) == 400,
                "the Forge bottle accepts pure blood only; wrong-fluid insertion=" + wrongFluid);

        boolean previousAutoConvert = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        try {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
            long extracted;
            try (Transaction transaction = Transaction.openOuter()) {
                extracted = storage.extract(blood, VampirismFluidStorage.dropletsFromMb(400), transaction);
                transaction.commit();
            }
            helper.assertTrue(extracted == VampirismFluidStorage.dropletsFromMb(400)
                            && player.getMainHandItem().is(ModItems.BLOOD_BOTTLE)
                            && BloodBottleItem.getBlood(player.getMainHandItem()) == 0,
                    "with auto-convert disabled, emptying preserves the empty blood bottle");

            VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
            try (Transaction transaction = Transaction.openOuter()) {
                helper.assertTrue(storage.insert(blood, VampirismFluidStorage.dropletsFromMb(100), transaction)
                                == VampirismFluidStorage.dropletsFromMb(100),
                        "a glass-convertible blood bottle can be refilled using the same API");
                transaction.commit();
            }
            try (Transaction transaction = Transaction.openOuter()) {
                extracted = storage.extract(blood, VampirismFluidStorage.dropletsFromMb(100), transaction);
                transaction.commit();
            }
            helper.assertTrue(extracted == VampirismFluidStorage.dropletsFromMb(100)
                            && player.getMainHandItem().is(Items.GLASS_BOTTLE),
                    "when configured, extracting the final 100 mB exchanges the empty bottle for glass");
        } finally {
            VampirismConfig.COMMON.autoConvertGlassBottles.set(previousAutoConvert);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void sanguinareCancellationSettingMatchesMilkAndGarlicBread(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        boolean previous = VampirismConfig.BALANCE.canCancelSanguinare.get();
        try {
            VampirismConfig.BALANCE.canCancelSanguinare.set(false);
            SanguinareEffect.addRandom(player, true);
            helper.assertTrue(player.hasEffect(ModEffects.SANGUINARE.get()), "Sanguinare fixture effect must apply");
            Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET), helper.getLevel(), player);
            helper.assertTrue(player.hasEffect(ModEffects.SANGUINARE.get()),
                    "milk must not remove Sanguinare when canCancelSanguinare is false");
            ModItems.GARLIC_BREAD.finishUsingItem(new ItemStack(ModItems.GARLIC_BREAD), helper.getLevel(), player);
            helper.assertTrue(player.hasEffect(ModEffects.SANGUINARE.get()),
                    "garlic bread's Forge curative path must respect an empty curative list when cancellation is disabled");

            VampirismConfig.BALANCE.canCancelSanguinare.set(true);
            Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET), helper.getLevel(), player);
            helper.assertTrue(!player.hasEffect(ModEffects.SANGUINARE.get()),
                    "milk must remove Sanguinare when cancellation is enabled");
            SanguinareEffect.addRandom(player, true);
            helper.assertTrue(player.hasEffect(ModEffects.SANGUINARE.get()), "Sanguinare must be re-applied for bread control");
            ModItems.GARLIC_BREAD.finishUsingItem(new ItemStack(ModItems.GARLIC_BREAD), helper.getLevel(), player);
            helper.assertTrue(!player.hasEffect(ModEffects.SANGUINARE.get()),
                    "garlic bread must remove Sanguinare when cancellation is enabled");
        } finally {
            VampirismConfig.BALANCE.canCancelSanguinare.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void feedingPacketAcceptsEligibleMobAndRejectsOutOfRangeBeforeCounting(GameTestHelper helper) {
        ServerPlayer vampireOwner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(vampireOwner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the fixture player must be a vampire");
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(vampireOwner);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        vampireOwner.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "registered Cow must be available");
        cow.setNoAi(true);
        cow.setPos(vampireOwner.getX() + 1.0D, vampireOwner.getY(), vampireOwner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(cow), "Cow must be registered in the test level");

        var amountBitten = Stats.CUSTOM.get(ModStats.amount_bitten);
        int before = vampireOwner.getStats().getValue(amountBitten);
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(cow.getId()), vampireOwner);
        int afterValid = vampireOwner.getStats().getValue(amountBitten);
        helper.assertTrue(vampire.getFeedingTargetId() == cow.getId() && afterValid == before + 1,
                "the real packet path must accept an in-range target and count the bite request; target="
                        + vampire.getFeedingTargetId() + " stat=" + before + "->" + afterValid);

        vampire.endFeeding(false);
        cow.setPos(vampireOwner.getX() + 9.0D, vampireOwner.getY(), vampireOwner.getZ());
        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(cow.getId()), vampireOwner);
        int afterRejected = vampireOwner.getStats().getValue(amountBitten);
        helper.assertTrue(vampire.getFeedingTargetId() == -1 && afterRejected == afterValid,
                "out-of-range requests must be rejected before starting/counting another bite; target="
                        + vampire.getFeedingTargetId() + " stat=" + afterValid + "->" + afterRejected);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void poisonousBloodBiteAppliesForgePoisonWithoutConfusion(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the fixture player must be a vampire");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        Cow target = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(target != null, "registered Cow must be available");
        target.setNoAi(true);
        target.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(target), "Cow must be registered in the test level");
        VampirismComponentKeys.EXTENDED_CREATURE.get(target).setPoisonousBlood(true);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        helper.assertTrue(vampire.determineBiteType(target) == VampirePlayer.BITE_TYPE.HUNTER_CREATURE,
                "the configured blood-bearing Cow fixture must reach the poisonous-blood production branch");

        ServerboundStartFeedingPacket.handle(new ServerboundStartFeedingPacket(target.getId()), owner);
        helper.assertTrue(owner.hasEffect(ModEffects.POISON.get()) && !owner.hasEffect(MobEffects.CONFUSION)
                        && ((VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner)).getFeedingTargetId() == -1,
                "a poisonous-blood bite must apply Vampirism Poison, no vanilla Confusion, and start no feeding; poison="
                        + owner.hasEffect(ModEffects.POISON.get()) + " confusion=" + owner.hasEffect(MobEffects.CONFUSION));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void bitingAnAwakeVillagerAppliesTheForgeReputationEvent(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "the fixture player must be a vampire");
        Villager villager = EntityType.VILLAGER.create(helper.getLevel());
        helper.assertTrue(villager != null, "registered Villager must be available");
        villager.setNoAi(true);
        villager.stopSleeping();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        owner.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.5D);
        villager.setPos(owner.getX() + 1.0D, owner.getY(), owner.getZ());
        helper.assertTrue(helper.getLevel().addFreshEntity(villager), "Villager must be registered in the test level");
        ExtendedCreature creature = (ExtendedCreature) VampirismComponentKeys.EXTENDED_CREATURE.get(villager);
        creature.setBlood(10);
        int reputationBefore = villager.getPlayerReputation(owner);
        int yielded = creature.onBite(VampirismComponentKeys.VAMPIRE_PLAYER.get(owner));
        int reputationAfter = villager.getPlayerReputation(owner);
        helper.assertTrue(yielded > 0 && villager.getLastHurtByMob() == owner && reputationAfter < reputationBefore,
                "Forge's awake-villager bite path sets the biter and applies VILLAGER_HURT reputation; blood=" + yielded
                        + " reputation=" + reputationBefore + "->" + reputationAfter
                        + " lastHurtBy=" + villager.getLastHurtByMob());
        helper.succeed();
    }
}
