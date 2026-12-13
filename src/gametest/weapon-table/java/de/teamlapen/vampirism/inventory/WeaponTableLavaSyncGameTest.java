package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.blocks.WeaponTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.recipes.ShapedWeaponTableRecipe;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Checks actual AbstractContainerMenu data transport for the Weapon Table lava state. */
public final class WeaponTableLavaSyncGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void initialLavaAmountIsTransmittedForAllBlockStatesAndOnReopen(GameTestHelper helper) {
        ServerPlayer player = makeHunterPlayer(helper);
        int menuId = 50;
        for (int units : List.of(0, 1, 2, WeaponTableBlock.MAX_LAVA)) {
            helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState()
                    .setValue(WeaponTableBlock.LAVA, units));
            MenuPair pair = openAndSynchronize(helper, player, menuId++, units);
            helper.assertTrue(pair.serverMenu().hasLava() == (units > 0)
                            && pair.clientMenu().hasLava() == (units > 0)
                    && clientLavaUnits(pair.clientMenu()) == units,
                    "initial open must sync server lava units and binary presence; units=" + units
                            + " server=" + serverLavaUnits(pair.serverMenu())
                            + " client=" + clientLavaUnits(pair.clientMenu())
                            + " clientHasLava=" + pair.clientMenu().hasLava());
            evidence("initial_open units=" + units + " server=" + serverLavaUnits(pair.serverMenu())
                    + " client=" + clientLavaUnits(pair.clientMenu()));
        }

        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState()
                .setValue(WeaponTableBlock.LAVA, 2));
        MenuPair reopened = openAndSynchronize(helper, player, menuId, 2);
        helper.assertTrue(clientLavaUnits(reopened.clientMenu()) == 2
                        && reopened.clientMenu().hasLava(),
                "reopening a partially filled Weapon Table must transfer the current block-state amount; client="
                        + clientLavaUnits(reopened.clientMenu()));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 160)
    public void lavaChangesAndCraftingWarningSynchronizeWhileMenuIsOpen(GameTestHelper helper) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState()
                .setValue(WeaponTableBlock.LAVA, 0));
        ServerPlayer player = makeHunterPlayer(helper);
        MenuPair pair = openAndSynchronize(helper, player, 70, 0);
        player.containerMenu = pair.serverMenu();
        helper.assertTrue(!pair.clientMenu().hasLava() && clientLavaUnits(pair.clientMenu()) == 0,
                "empty table must reach the client as zero at initial open");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        InteractionResult fillResult = ModBlocks.WEAPON_TABLE.use(
                helper.getLevel().getBlockState(tablePos), helper.getLevel(), tablePos, player,
                InteractionHand.MAIN_HAND,
                BlockHitResult.miss(Vec3.atCenterOf(tablePos), net.minecraft.core.Direction.UP, tablePos));
        pair.serverMenu().broadcastChanges();
        applyDataUpdates(pair);
        boolean productionFill = fillResult.consumesAction()
                && helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA) == WeaponTableBlock.MAX_LAVA
                && player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BUCKET);
        helper.assertTrue(productionFill && pair.clientMenu().hasLava()
                        && clientLavaUnits(pair.clientMenu()) == WeaponTableBlock.MAX_LAVA,
                "normal lava-bucket interaction should fill to five units and synchronize the overlay state;"
                        + " fill=" + productionFill + " client=" + clientLavaUnits(pair.clientMenu()));
        evidence("bucket_fill world=" + helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA)
                + " client=" + clientLavaUnits(pair.clientMenu()) + " returned="
                + player.getItemInHand(InteractionHand.MAIN_HAND).getItem());

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Recipe<?> rawRecipe = helper.getLevel().getRecipeManager()
                .byKey(new net.minecraft.resources.ResourceLocation("vampirism", "weapontable/crossbow_arrow_vampire_killer"))
                .orElse(null);
        helper.assertTrue(rawRecipe instanceof ShapedWeaponTableRecipe,
                "registered Vampire Killer recipe must be available for the missing-lava state test");
        if (!(rawRecipe instanceof IWeaponTableRecipe recipe)) {
            helper.fail("Vampire Killer recipe does not implement IWeaponTableRecipe");
            return;
        }
        player.awardRecipes(List.of((Recipe<?>) rawRecipe));
        installIngredients(player.getInventory(), rawRecipe);
        pair.serverMenu().handlePlacement(false, rawRecipe, player);

        int afterOneCraft = WeaponTableBlock.MAX_LAVA - recipe.getRequiredLavaUnits();
        helper.assertTrue(pair.serverMenu().getSlot(0).hasItem() && !pair.serverMenu().isMissingLava(),
                "filled table must present the matched recipe before crafting");
        pair.serverMenu().clicked(0, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
        pair.serverMenu().broadcastChanges();
        applyDataUpdates(pair);
        helper.assertTrue(helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA) == afterOneCraft
                        && clientLavaUnits(pair.clientMenu()) == afterOneCraft
                        && pair.clientMenu().hasLava(),
                "real QUICK_MOVE result pickup must debit one lava unit and transmit the remaining quantity;"
                        + " expected=" + afterOneCraft + " world="
                        + helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA)
                        + " client=" + clientLavaUnits(pair.clientMenu()));
        evidence("quick_move_craft required=" + recipe.getRequiredLavaUnits() + " world="
                + helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA)
                + " client=" + clientLavaUnits(pair.clientMenu()));

        Recipe<?> recipeAgain = rawRecipe;
        installIngredients(player.getInventory(), recipeAgain);
        pair.serverMenu().handlePlacement(false, recipeAgain, player);
        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState().setValue(WeaponTableBlock.LAVA, 0));
        pair.serverMenu().broadcastChanges();
        applyDataUpdates(pair);
        boolean missingAtZero = pair.serverMenu().isMissingLava() && !pair.serverMenu().getSlot(0).hasItem()
                && !pair.clientMenu().hasLava() && pair.clientMenu().isMissingLava()
                && clientLavaUnits(pair.clientMenu()) == 0;

        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState().setValue(WeaponTableBlock.LAVA, 1));
        pair.serverMenu().broadcastChanges();
        applyDataUpdates(pair);
        boolean enoughAtOne = !pair.serverMenu().isMissingLava() && pair.serverMenu().getSlot(0).hasItem()
                && pair.clientMenu().hasLava() && !pair.clientMenu().isMissingLava()
                && clientLavaUnits(pair.clientMenu()) == 1;

        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState().setValue(WeaponTableBlock.LAVA, 0));
        pair.serverMenu().broadcastChanges();
        applyDataUpdates(pair);
        boolean warningReturns = pair.serverMenu().isMissingLava() && !pair.serverMenu().getSlot(0).hasItem()
                && !pair.clientMenu().hasLava() && pair.clientMenu().isMissingLava()
                && clientLavaUnits(pair.clientMenu()) == 0;
        helper.assertTrue(missingAtZero && enoughAtOne && warningReturns,
                "external fuel changes must recalculate result/missing-lava independently and send client state;"
                        + " zero=" + missingAtZero + " one=" + enoughAtOne + " backToZero=" + warningReturns);
        evidence("external_lava_changes zeroMissing=" + missingAtZero + " oneSufficient=" + enoughAtOne
                + " backToZeroMissing=" + warningReturns + " client=" + clientLavaUnits(pair.clientMenu()));
        helper.succeed();
    }

    private static MenuPair openAndSynchronize(GameTestHelper helper, ServerPlayer player, int menuId, int units) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        WeaponTableMenu serverMenu = new WeaponTableMenu(menuId, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), tablePos));
        WeaponTableMenu clientMenu = new WeaponTableMenu(menuId, player.getInventory());
        CapturingSynchronizer synchronizer = new CapturingSynchronizer();
        serverMenu.setSynchronizer(synchronizer);
        helper.assertTrue(synchronizer.initialData != null && synchronizer.initialData.length == 2,
                "Weapon Table server menu must send both missing-lava and amount data slots; received="
                        + Arrays.toString(synchronizer.initialData));
        for (int i = 0; i < synchronizer.initialData.length; i++) {
            clientMenu.setData(i, synchronizer.initialData[i]);
        }
        helper.assertTrue(synchronizer.initialData[1] == units,
                "initial ContainerSynchronizer data should contain exact server block-state units; expected="
                        + units + " actual=" + Arrays.toString(synchronizer.initialData));
        return new MenuPair(serverMenu, clientMenu, synchronizer);
    }

    private static void applyDataUpdates(MenuPair pair) {
        List<ClientboundContainerSetDataPacket> packets = pair.synchronizer().dataUpdates;
        while (pair.appliedPacketCount() < packets.size()) {
            ClientboundContainerSetDataPacket packet = packets.get(pair.advancePacketCount());
            pair.clientMenu().setData(packet.getId(), packet.getValue());
        }
    }

    @SuppressWarnings("unchecked")
    private static int clientLavaUnits(WeaponTableMenu menu) {
        try {
            java.lang.reflect.Field field = AbstractContainerMenu.class.getDeclaredField("dataSlots");
            field.setAccessible(true);
            List<DataSlot> slots = (List<DataSlot>) field.get(menu);
            return slots.size() < 2 ? -1 : slots.get(1).get();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not inspect the client menu's synchronized DataSlots", exception);
        }
    }

    private static int serverLavaUnits(WeaponTableMenu menu) {
        try {
            java.lang.reflect.Field field = AbstractContainerMenu.class.getDeclaredField("dataSlots");
            field.setAccessible(true);
            @SuppressWarnings("unchecked") List<DataSlot> slots = (List<DataSlot>) field.get(menu);
            return slots.size() < 2 ? -1 : slots.get(1).get();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not inspect the server menu's synchronized DataSlots", exception);
        }
    }

    private static ServerPlayer makeHunterPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        player.setPos(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        var connection = player.connection;
        player.connection = null;
        boolean hunter = VampirismComponentKeys.FACTION_HANDLER.get(player)
                .setFactionAndLevel(VReference.HUNTER_FACTION, 1);
        player.connection = connection;
        helper.assertTrue(hunter, "Weapon Table fixture player must be Hunter level 1");
        player.getAbilities().instabuild = false;
        return player;
    }

    private static void evidence(String line) {
        System.out.println("[F44S_EVIDENCE] weapon_table_lava " + line);
    }

    private static void installIngredients(net.minecraft.world.entity.player.Inventory inventory, Recipe<?> recipe) {
        List<ItemStack> ingredients = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) continue;
            ItemStack[] choices = ingredient.getItems();
            if (choices.length == 0) continue;
            Item item = choices[0].getItem();
            ItemStack existing = ingredients.stream().filter(stack -> stack.is(item)).findFirst().orElse(null);
            if (existing == null) ingredients.add(new ItemStack(item)); else existing.grow(1);
        }
        int slot = 0;
        for (ItemStack ingredient : ingredients) inventory.setItem(slot++, ingredient);
        inventory.setChanged();
    }

    private record MenuPair(WeaponTableMenu serverMenu, WeaponTableMenu clientMenu,
                            CapturingSynchronizer synchronizer, int[] applied) {
        private MenuPair(WeaponTableMenu serverMenu, WeaponTableMenu clientMenu, CapturingSynchronizer synchronizer) {
            this(serverMenu, clientMenu, synchronizer, new int[]{0});
        }

        int appliedPacketCount() {
            return applied[0];
        }

        int advancePacketCount() {
            return applied[0]++;
        }
    }

    private static final class CapturingSynchronizer implements ContainerSynchronizer {
        private int[] initialData;
        private final List<ClientboundContainerSetDataPacket> dataUpdates = new ArrayList<>();

        @Override
        public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> slots, ItemStack carried, int[] data) {
            initialData = data.clone();
        }

        @Override
        public void sendSlotChange(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot,
                                   ItemStack stack) {
        }

        @Override
        public void sendCarriedChange(net.minecraft.world.inventory.AbstractContainerMenu menu, ItemStack stack) {
        }

        @Override
        public void sendDataChange(net.minecraft.world.inventory.AbstractContainerMenu menu, int id, int value) {
            dataUpdates.add(new ClientboundContainerSetDataPacket(menu.containerId, id, value));
        }
    }
}
