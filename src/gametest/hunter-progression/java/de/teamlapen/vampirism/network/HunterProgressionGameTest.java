package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.HunterTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.inventory.HunterTableMenu;
import de.teamlapen.vampirism.inventory.HunterTrainerMenu;
import de.teamlapen.vampirism.items.PureBloodItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Fixture-assisted server tests for the real Hunter Table and Trainer menu paths. */
public final class HunterProgressionGameTest {
    private static final int TABLE_RESULT_SLOT = 4;
    private static final int PLAYER_SLOT_START = 5;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
    public void levelNineIntelIsAvailableAtAdvisoryTierOneAndNormalClickConsumesInputs(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 9, 1);
        fillTable(fixture.menu(), requirementFor(10));

        helper.assertTrue(fixture.menu().getRequirement().orElseThrow().requiredTableTier() == 2,
                "target 10 must declare tier 2 as the advisory structure tier");
        helper.assertTrue(actualTier(helper, fixture.tablePos()) == 1,
                "fixture must be the valid tier-1 arrangement implicated by the old gate");
        helper.assertTrue(fixture.menu().getTableRequirement().isEmpty(),
                "the tier-1 arrangement must keep the Forge-equivalent advisory warning visible");
        assertIntelResult(helper, fixture.menu(), ModItems.HUNTER_INTEL_5,
                "tier 1 must not block Forge-valid level-10 materials");

        fixture.menu().clicked(TABLE_RESULT_SLOT, 0, ClickType.PICKUP, fixture.player());
        helper.assertTrue(fixture.menu().getCarried().is(ModItems.HUNTER_INTEL_5)
                        && fixture.menu().getCarried().getCount() == 1,
                "normal result click must produce exactly one hunter_intel_5");
        helper.assertTrue(inputCount(fixture.menu(), 0) == 0
                        && inputCount(fixture.menu(), 1) == 0
                        && inputCount(fixture.menu(), 2) == 0
                        && inputCount(fixture.menu(), 3) == 0,
                "normal result click must consume exactly the required book, 20 fangs, blood, and vampire book");
        putCarriedIntoInventory(fixture);
        helper.assertTrue(count(fixture.player(), ModItems.HUNTER_INTEL_5) == 1,
                "the clicked production output must be present in player inventory");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void levelNineIntelUsesForgeMaterialEligibilityAtTierTwoAndStandalone(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 9, 2);
        fillTable(fixture.menu(), requirementFor(10));
        helper.assertTrue(actualTier(helper, fixture.tablePos()) == 2,
                "fixture must contain the actual tier-2 neighboring workstations");
        helper.assertTrue(fixture.menu().getTableRequirement().isPresent(),
                "complete tier-2 workstation must satisfy the advisory tier");
        assertIntelResult(helper, fixture.menu(), ModItems.HUNTER_INTEL_5,
                "full Forge-required workstation must produce level-10 Intel");

        setTableTier(helper, fixture.tablePos(), 0);
        HunterTableMenu standalone = newTableMenu(fixture.player(), helper, fixture.tablePos(), 1002);
        fillTable(standalone, requirementFor(10));
        helper.assertTrue(actualTier(helper, fixture.tablePos()) == 0,
                "standalone control must have no neighboring research stations");
        helper.assertTrue(standalone.getTableRequirement().isEmpty(),
                "standalone control must expose the advisory warning");
        assertIntelResult(helper, standalone, ModItems.HUNTER_INTEL_5,
                "standalone structure is not a Forge material-eligibility gate");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 240)
    public void levelNineQuickMoveConsumesOnlyAvailableCraftsAndFullInventoryKeepsInputs(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 9, 1);
        HunterLeveling.HunterTableRequirement requirement = requirementFor(10);
        fillTable(fixture.menu(), requirement, 2);
        assertIntelResult(helper, fixture.menu(), ModItems.HUNTER_INTEL_5,
                "two valid sets must produce the first shift-click result");

        fixture.menu().clicked(TABLE_RESULT_SLOT, 0, ClickType.QUICK_MOVE, fixture.player());
        helper.assertTrue(count(fixture.player(), ModItems.HUNTER_INTEL_5) == 2,
                "one QUICK_MOVE must collect exactly the two crafts enabled by inputs");
        helper.assertTrue(inputCount(fixture.menu(), 0) == 0
                        && inputCount(fixture.menu(), 1) == 0
                        && inputCount(fixture.menu(), 2) == 0
                        && inputCount(fixture.menu(), 3) == 0
                        && !fixture.menu().getSlot(TABLE_RESULT_SLOT).hasItem(),
                "two shift-click crafts must consume only two input sets and leave no stale output");

        Fixture full = makeFixture(helper, 9, 1);
        fillTable(full.menu(), requirement, 1);
        full.player().getInventory().clearContent();
        for (int slot = 0; slot < full.player().getInventory().items.size(); slot++) {
            full.player().getInventory().items.set(slot, new ItemStack(Items.DIAMOND, 64));
        }
        full.menu().clicked(TABLE_RESULT_SLOT, 0, ClickType.QUICK_MOVE, full.player());
        helper.assertTrue(full.menu().getSlot(TABLE_RESULT_SLOT).hasItem()
                        && inputCount(full.menu(), 0) == 1
                        && inputCount(full.menu(), 1) == 20
                        && inputCount(full.menu(), 2) == 1
                        && inputCount(full.menu(), 3) == 1,
                "a full inventory must leave the result and all ingredients untouched");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void levelNineIntelRejectsMissingMaterialsAndRefreshesStalePreview(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 9, 1);
        HunterLeveling.HunterTableRequirement requirement = requirementFor(10);
        fillTable(fixture.menu(), requirement);
        assertIntelResult(helper, fixture.menu(), ModItems.HUNTER_INTEL_5, "complete materials should show Intel");

        fixture.menu().getSlot(1).set(new ItemStack(ModItems.VAMPIRE_FANG, 19));
        helper.assertTrue(!fixture.menu().getSlot(TABLE_RESULT_SLOT).hasItem(),
                "one missing fang must clear the result preview");
        fixture.menu().getSlot(1).set(new ItemStack(ModItems.VAMPIRE_FANG, 20));
        fixture.menu().getSlot(2).set(new ItemStack(ModItems.PURE_BLOOD_1));
        helper.assertTrue(!fixture.menu().getSlot(2).mayPlace(new ItemStack(ModItems.PURE_BLOOD_1))
                        && !fixture.menu().getSlot(TABLE_RESULT_SLOT).hasItem(),
                "blood below the required tier must be rejected and must not satisfy the recipe");
        fixture.menu().getSlot(2).set(new ItemStack(ModItems.PURE_BLOOD_3));
        fixture.menu().getSlot(0).set(ItemStack.EMPTY);
        helper.assertTrue(!fixture.menu().getSlot(TABLE_RESULT_SLOT).hasItem(),
                "a missing ordinary book must clear the result preview");
        fixture.menu().getSlot(0).set(new ItemStack(Items.BOOK));
        fixture.menu().getSlot(3).set(ItemStack.EMPTY);
        helper.assertTrue(!fixture.menu().getSlot(TABLE_RESULT_SLOT).hasItem(),
                "a missing vampire book must clear the result preview");

        fixture.menu().clicked(TABLE_RESULT_SLOT, 0, ClickType.PICKUP, fixture.player());
        helper.assertTrue(fixture.menu().getCarried().isEmpty()
                        && count(fixture.player(), ModItems.HUNTER_INTEL_5) == 0,
                "clicking after an invalidated preview must not award a stale Intel");
        helper.assertTrue(fixture.menu().getRequirement().orElseThrow().pureBloodLevel() == 2,
                "level 10 requires a minimum tier-2 pure blood");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 220)
    public void researchTableKeepsItsHunterFactionInteractionGate(GameTestHelper helper) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        setTableTier(helper, tablePos, 0);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player)
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture control must be a Vampire rather than a Hunter");
        player.containerMenu = player.inventoryMenu;

        ((HunterTableBlock) ModBlocks.HUNTER_TABLE).use(helper.getLevel().getBlockState(tablePos), helper.getLevel(),
                tablePos, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(tablePos), Direction.UP, tablePos, false));

        helper.assertTrue(!(player.containerMenu instanceof HunterTableMenu),
                "the actual research-table interaction must not open its menu for a non-Hunter");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 600)
    public void productionTableAndTrainerPathsAdvanceContinuouslyFromFourThroughFourteen(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 4, 0);
        int menuId = 2000;
        for (int targetLevel = 5; targetLevel <= 14; targetLevel++) {
            HunterLeveling.HunterTrainerRequirement trainerRequirement =
                    HunterLeveling.getTrainerRequirement(targetLevel).orElseThrow();
            int tier = trainerRequirement.tableRequirement().requiredTableTier();
            setTableTier(helper, fixture.tablePos(), tier);
            HunterTableMenu table = newTableMenu(fixture.player(), helper, fixture.tablePos(), menuId++);
            fixture.player().containerMenu = table;
            fillTable(table, trainerRequirement.tableRequirement());
            Item expectedIntel = trainerRequirement.tableRequirement().resultIntelItem().get();
            assertIntelResult(helper, table, expectedIntel,
                    "production Hunter Table must create target " + targetLevel + " Intel from level " + (targetLevel - 1));

            table.clicked(TABLE_RESULT_SLOT, 0, ClickType.PICKUP, fixture.player());
            helper.assertTrue(table.getCarried().is(expectedIntel) && table.getCarried().getCount() == 1,
                    "target " + targetLevel + " must yield exactly one registered Intel item");
            putCarriedIntoInventory(new Fixture(fixture.player(), table, fixture.tablePos()));

            int pointsBefore = VampirismComponentKeys.HUNTER_PLAYER.get(fixture.player())
                    .getSkillHandler().getMaxSkillPoints();
            HunterTrainerMenu trainer = new HunterTrainerMenu(menuId++, fixture.player().getInventory());
            fixture.player().containerMenu = trainer;
            if (trainerRequirement.ironQuantity() > 0) {
                fixture.player().getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, trainerRequirement.ironQuantity()));
                moveInventoryStackToMenuSlot(fixture.player(), trainer, 1, 0, 3);
            }
            if (trainerRequirement.goldQuantity() > 0) {
                fixture.player().getInventory().setItem(2, new ItemStack(Items.GOLD_INGOT, trainerRequirement.goldQuantity()));
                moveInventoryStackToMenuSlot(fixture.player(), trainer, 2, 1, 3);
            }
            int intelInventorySlot = findInventorySlot(fixture.player(), expectedIntel);
            helper.assertTrue(intelInventorySlot >= 0,
                    "production table output must be in the player inventory before Trainer input for target " + targetLevel);
            moveInventoryStackToMenuSlot(fixture.player(), trainer, intelInventorySlot, 2, 3);
            helper.assertTrue(trainer.getRequirement().orElseThrow().targetLevel() == targetLevel
                            && trainer.canLevelup(),
                    "Trainer must accept the exact next-level Intel and payment for target " + targetLevel);

            ServerboundSimpleInputPacket.handle(
                    new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP),
                    fixture.player());
            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                            .getCurrentLevel(VReference.HUNTER_FACTION) == targetLevel,
                    "production packet handler must advance Hunter to level " + targetLevel);
            helper.assertTrue(trainer.getSlot(0).getItem().isEmpty()
                            && trainer.getSlot(1).getItem().isEmpty()
                            && trainer.getSlot(2).getItem().isEmpty(),
                    "Trainer must consume exact fee and one Intel for target " + targetLevel);
            int pointsAfter = VampirismComponentKeys.HUNTER_PLAYER.get(fixture.player())
                    .getSkillHandler().getMaxSkillPoints();
            helper.assertTrue(pointsAfter - pointsBefore == Math.round(
                            de.teamlapen.vampirism.config.VampirismConfig.BALANCE.skillPointsPerLevel.get().floatValue()),
                    "target " + targetLevel + " must add the configured Hunter skill points exactly once");
            ServerboundSimpleInputPacket.handle(
                    new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP),
                    fixture.player());
            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                            .getCurrentLevel(VReference.HUNTER_FACTION) == targetLevel,
                    "duplicate packet after menu closure must not advance beyond " + targetLevel);
        }
        helper.assertTrue(HunterLeveling.getTrainerRequirement(15).isEmpty(),
                "level 14 is the Hunter cap and has no trainer requirement for 15");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 260)
    public void trainerRejectsWrongIntelAndLevelCapWithoutPayment(GameTestHelper helper) {
        Fixture fixture = makeFixture(helper, 9, 1);
        HunterTrainerMenu trainer = new HunterTrainerMenu(3000, fixture.player().getInventory());
        fixture.player().containerMenu = trainer;
        trainer.getSlot(0).set(new ItemStack(Items.IRON_INGOT, 20));
        trainer.getSlot(1).set(new ItemStack(Items.GOLD_INGOT, 20));
        trainer.getSlot(2).set(new ItemStack(ModItems.HUNTER_INTEL_4));
        helper.assertTrue(!trainer.canLevelup(), "level 9 Trainer must reject Intel for level 9 rather than level 10");
        ServerboundSimpleInputPacket.handle(
                new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP), fixture.player());
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                        .getCurrentLevel(VReference.HUNTER_FACTION) == 9
                        && trainer.getSlot(0).getItem().getCount() == 20
                        && trainer.getSlot(1).getItem().getCount() == 20
                        && trainer.getSlot(2).getItem().getCount() == 1,
                "wrong Intel must leave level and all payments unchanged");

        trainer.getSlot(0).set(new ItemStack(Items.IRON_INGOT, 19));
        trainer.getSlot(2).set(new ItemStack(ModItems.HUNTER_INTEL_5));
        helper.assertTrue(!trainer.canLevelup(), "one missing iron ingot must reject the level-10 payment");
        ServerboundSimpleInputPacket.handle(
                new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP), fixture.player());
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                        .getCurrentLevel(VReference.HUNTER_FACTION) == 9
                        && trainer.getSlot(0).getItem().getCount() == 19
                        && trainer.getSlot(1).getItem().getCount() == 20
                        && trainer.getSlot(2).getItem().is(ModItems.HUNTER_INTEL_5),
                "insufficient Trainer payment must leave level and every remaining item unchanged");

        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                        .setFactionLevel(VReference.HUNTER_FACTION, 14),
                "fixture may move to level 14 to verify the production cap");
        HunterTrainerMenu capped = new HunterTrainerMenu(3001, fixture.player().getInventory());
        fixture.player().containerMenu = capped;
        helper.assertTrue(capped.getRequirement().isEmpty() && !capped.canLevelup()
                        && !capped.getSlot(2).isActive(),
                "level 14 Trainer must have no next-level Intel slot or valid payment");
        capped.getSlot(0).set(new ItemStack(Items.IRON_INGOT, 64));
        capped.getSlot(1).set(new ItemStack(Items.GOLD_INGOT, 64));
        ServerboundSimpleInputPacket.handle(
                new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP), fixture.player());
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(fixture.player())
                        .getCurrentLevel(VReference.HUNTER_FACTION) == 14
                        && capped.getSlot(0).getItem().getCount() == 64
                        && capped.getSlot(1).getItem().getCount() == 64,
                "the cap must reject further advancement without consuming payment");
        helper.succeed();
    }

    private static Fixture makeFixture(GameTestHelper helper, int hunterLevel, int tier) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        setTableTier(helper, tablePos, tier);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        player.getAbilities().instabuild = false;
        helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(player)
                        .setFactionAndLevel(VReference.HUNTER_FACTION, hunterLevel),
                "fixture owner must start as Hunter level " + hunterLevel);
        HunterTableMenu menu = newTableMenu(player, helper, tablePos, 1000);
        player.containerMenu = menu;
        return new Fixture(player, menu, tablePos);
    }

    private static HunterTableMenu newTableMenu(ServerPlayer player, GameTestHelper helper, BlockPos tablePos, int id) {
        return new HunterTableMenu(id, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), tablePos));
    }

    private static void setTableTier(GameTestHelper helper, BlockPos tablePos, int tier) {
        BlockPos weaponPos = tablePos.relative(Direction.NORTH);
        BlockPos potionPos = tablePos.relative(Direction.EAST);
        BlockPos cauldronPos = tablePos.relative(Direction.WEST);
        helper.getLevel().setBlock(tablePos, ModBlocks.HUNTER_TABLE.defaultBlockState()
                .setValue(HunterTableBlock.FACING, Direction.NORTH), 3);
        helper.getLevel().setBlock(weaponPos, tier >= 1 ? ModBlocks.WEAPON_TABLE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(potionPos, tier >= 2 ? ModBlocks.POTION_TABLE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(cauldronPos, tier >= 3 ? ModBlocks.ALCHEMICAL_CAULDRON.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
    }

    private static int actualTier(GameTestHelper helper, BlockPos tablePos) {
        return helper.getLevel().getBlockState(tablePos).getValue(HunterTableBlock.VARIANT).tier;
    }

    private static HunterLeveling.HunterTableRequirement requirementFor(int targetLevel) {
        return HunterLeveling.getTrainerRequirement(targetLevel).orElseThrow().tableRequirement();
    }

    private static void fillTable(HunterTableMenu menu, HunterLeveling.HunterTableRequirement requirement) {
        fillTable(menu, requirement, 1);
    }

    private static void fillTable(HunterTableMenu menu, HunterLeveling.HunterTableRequirement requirement, int crafts) {
        menu.getSlot(0).set(new ItemStack(Items.BOOK, requirement.bookQuantity() * crafts));
        menu.getSlot(1).set(new ItemStack(ModItems.VAMPIRE_FANG, requirement.vampireFangQuantity() * crafts));
        if (requirement.pureBloodQuantity() > 0) {
            Item blood = PureBloodItem.getBloodItemForLevel(requirement.pureBloodLevel());
            menu.getSlot(2).set(new ItemStack(blood, requirement.pureBloodQuantity() * crafts));
        }
        menu.getSlot(3).set(new ItemStack(ModItems.VAMPIRE_BOOK, requirement.vampireBookQuantity() * crafts));
    }

    private static void assertIntelResult(GameTestHelper helper, HunterTableMenu menu, Item expected, String message) {
        helper.assertTrue(menu.getSlot(TABLE_RESULT_SLOT).getItem().is(expected)
                        && menu.getSlot(TABLE_RESULT_SLOT).getItem().getCount() == 1,
                message + ": expected=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(expected)
                        + " actual=" + menu.getSlot(TABLE_RESULT_SLOT).getItem());
    }

    private static int inputCount(HunterTableMenu menu, int slot) {
        return menu.getSlot(slot).getItem().getCount();
    }

    private static void putCarriedIntoInventory(Fixture fixture) {
        int empty = fixture.player().getInventory().getFreeSlot();
        if (empty < 0) {
            return;
        }
        int menuSlot = empty >= 9 ? PLAYER_SLOT_START + empty - 9 : PLAYER_SLOT_START + 27 + empty;
        fixture.menu().clicked(menuSlot, 0, ClickType.PICKUP, fixture.player());
    }

    private static void moveInventoryStackToMenuSlot(ServerPlayer player, HunterTrainerMenu menu,
                                                     int inventorySlot, int menuSlot, int menuInventorySize) {
        int playerMenuSlot = inventorySlot >= 9
                ? menuInventorySize + inventorySlot - 9
                : menuInventorySize + 27 + inventorySlot;
        menu.clicked(playerMenuSlot, 0, ClickType.PICKUP, player);
        menu.clicked(menuSlot, 0, ClickType.PICKUP, player);
    }

    private static int findInventorySlot(ServerPlayer player, Item item) {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                return slot;
            }
        }
        return -1;
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private record Fixture(ServerPlayer player, HunterTableMenu menu, BlockPos tablePos) {
    }
}
