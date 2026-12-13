package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.WeaponTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import de.teamlapen.vampirism.items.OilBottleItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Server-side regression tests that run the real weapon-table menu click path. */
public final class WeaponTableShiftClickGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void shiftClickConsumesTheSingleOilRecipeOnce(GameTestHelper helper) {
        helper.runAfterDelay(100, () -> {
            Fixture fixture = createFixture(helper);

            fixture.menu.clicked(0, 0, ClickType.QUICK_MOVE, fixture.player);

            int teleportBolts = count(fixture.player.getInventory(), ModItems.CROSSBOW_ARROW_TELEPORT);
            helper.assertTrue(teleportBolts == 1,
                    "one teleport bolt should be collected for one teleport oil; observed=" + teleportBolts);
            helper.assertTrue(fixture.menu.getSlot(1).getItem().getCount() == 19,
                    "exactly one normal bolt should be consumed");
            helper.assertTrue(fixture.menu.getSlot(2).getItem().isEmpty(),
                    "the single teleport oil should be consumed");
            helper.assertTrue(fixture.menu.getSlot(0).getItem().isEmpty(),
                    "the result should be empty when no matching oil remains");
            helper.assertTrue(helper.getLevel().getBlockState(fixture.tablePos).getValue(WeaponTableBlock.LAVA) == 4,
                    "exactly one lava unit should be consumed");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void normalClickStillConsumesTheSingleOilRecipeOnce(GameTestHelper helper) {
        helper.runAfterDelay(100, () -> {
            Fixture fixture = createFixture(helper);

            fixture.menu.clicked(0, 0, ClickType.PICKUP, fixture.player);

            helper.assertTrue(fixture.menu.getCarried().is(ModItems.CROSSBOW_ARROW_TELEPORT),
                    "normal click should carry one teleport bolt");
            helper.assertTrue(fixture.menu.getCarried().getCount() == 1,
                    "normal click should award exactly the recipe output count");
            helper.assertTrue(fixture.menu.getSlot(1).getItem().getCount() == 19,
                    "normal click should consume exactly one normal bolt");
            helper.assertTrue(fixture.menu.getSlot(2).getItem().isEmpty(),
                    "normal click should consume the single teleport oil");
            helper.assertTrue(fixture.menu.getSlot(0).getItem().isEmpty(),
                    "normal click should leave no result without matching oil");
            helper.assertTrue(helper.getLevel().getBlockState(fixture.tablePos).getValue(WeaponTableBlock.LAVA) == 4,
                    "normal click should consume exactly one lava unit");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void shiftClickRepeatsOnlyForAvailableOilAndLava(GameTestHelper helper) {
        helper.runAfterDelay(100, () -> {
            Fixture fixture = createFixture(helper);
            ItemStack teleportOil = ((OilBottleItem) ModItems.OIL_BOTTLE).withOil(ModOils.TELEPORT.get());
            teleportOil.setCount(2);
            fixture.menu.getSlot(2).set(teleportOil);

            fixture.menu.clicked(0, 0, ClickType.QUICK_MOVE, fixture.player);

            int teleportBolts = count(fixture.player.getInventory(), ModItems.CROSSBOW_ARROW_TELEPORT);
            helper.assertTrue(teleportBolts == 2,
                    "two teleport oils should allow exactly two outputs; observed=" + teleportBolts);
            helper.assertTrue(fixture.menu.getSlot(1).getItem().getCount() == 18,
                    "exactly two normal bolts should be consumed");
            helper.assertTrue(fixture.menu.getSlot(2).getItem().isEmpty(),
                    "both teleport oils should be consumed");
            helper.assertTrue(fixture.menu.getSlot(0).getItem().isEmpty(),
                    "the result should clear when the limiting ingredient is exhausted");
            helper.assertTrue(helper.getLevel().getBlockState(fixture.tablePos).getValue(WeaponTableBlock.LAVA) == 3,
                    "exactly two lava units should be consumed");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void fullInventoryDoesNotConsumeInputsOrLava(GameTestHelper helper) {
        helper.runAfterDelay(100, () -> {
            Fixture fixture = createFixture(helper);
            Inventory inventory = fixture.player.getInventory();
            inventory.clearContent();
            for (int i = 0; i < inventory.items.size(); i++) {
                inventory.items.set(i, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 64));
            }

            fixture.menu.clicked(0, 0, ClickType.QUICK_MOVE, fixture.player);

            helper.assertTrue(fixture.menu.getSlot(0).hasItem(), "result must remain available when inventory is full");
            helper.assertTrue(fixture.menu.getSlot(1).getItem().getCount() == 20,
                    "normal bolts must remain when no output fits");
            helper.assertTrue(fixture.menu.getSlot(2).getItem().getCount() == 1,
                    "teleport oil must remain when no output fits");
            helper.assertTrue(helper.getLevel().getBlockState(fixture.tablePos).getValue(WeaponTableBlock.LAVA) == 5,
                    "lava must remain when crafting did not complete");
            helper.succeed();
        });
    }

    private static Fixture createFixture(GameTestHelper helper) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState().setValue(WeaponTableBlock.LAVA, 5));

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        boolean factionSet = VampirismComponentKeys.FACTION_HANDLER.get(player)
                .setFactionAndLevel(VReference.HUNTER_FACTION, 1);
        helper.assertTrue(factionSet, "test fixture must assign Hunter level 1");

        WeaponTableMenu menu = new WeaponTableMenu(42, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), tablePos));
        player.containerMenu = menu;
        menu.getSlot(1).set(new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL, 20));
        menu.getSlot(2).set(((OilBottleItem) ModItems.OIL_BOTTLE).withOil(ModOils.TELEPORT.get()));
        String diagnostic = "result=" + menu.getSlot(0).getItem()
                + ", weaponRecipes=" + helper.getLevel().getRecipeManager()
                .getAllRecipesFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE).size()
                + ", hunterLevel=" + VampirismComponentKeys.HUNTER_PLAYER.get(player).getLevel()
                + ", limitedCrafting=" + helper.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_LIMITED_CRAFTING)
                + ", lava=" + helper.getLevel().getBlockState(tablePos).getValue(WeaponTableBlock.LAVA);
        helper.assertTrue(menu.getSlot(0).hasItem(), "teleport recipe should be available in the fixture: " + diagnostic);
        return new Fixture(player, menu, tablePos);
    }

    private static int count(Inventory inventory, Item item) {
        return inventory.items.stream()
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private record Fixture(ServerPlayer player, WeaponTableMenu menu, BlockPos tablePos) {
    }
}
