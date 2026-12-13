package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.ThrowableItemEntity;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.items.BlessableItem;
import de.teamlapen.vampirism.items.HolyWaterBottleItem;
import de.teamlapen.vampirism.items.HolyWaterSplashBottleItem;
import de.teamlapen.vampirism.inventory.PotionTableMenu;
import de.teamlapen.vampirism.util.DamageHandler;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.SimpleContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Isolated production-path checks for Holy Water brewing and splash behavior. */
public final class HolyWaterGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void holyWaterBottleTiersUseBrewingStandMenuClickAndQuickMove(GameTestHelper helper) {
        StringBuilder evidence = new StringBuilder();
        boolean allAccepted = true;
        for (int tier = 0; tier < 3; tier++) {
            BlockPos pos = helper.absolutePos(new BlockPos(tier * 3, 1, 0));
            BrewingStandBlockEntity stand = makeStand(helper, pos);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
            BrewingStandMenu menu = new BrewingStandMenu(100 + tier, player.getInventory(), stand,
                    new SimpleContainerData(2));
            player.containerMenu = menu;
            ItemStack bottle = new ItemStack(holyWater(tier));
            player.getInventory().setItem(0, bottle.copy());
            for (int bottleSlot = 0; bottleSlot < 3; bottleSlot++) {
                boolean slotAllows = menu.getSlot(bottleSlot).mayPlace(bottle);
                boolean oneBottleLimit = menu.getSlot(bottleSlot).getMaxStackSize() == 1;
                menu.clicked(32, 0, ClickType.PICKUP, player);
                boolean pickedUp = menu.getCarried().is(holyWater(tier));
                menu.clicked(bottleSlot, 0, ClickType.PICKUP, player);
                boolean normalClickInserted = stand.getItem(bottleSlot).is(holyWater(tier))
                        && stand.getItem(bottleSlot).getCount() == 1 && menu.getCarried().isEmpty();

                if (!stand.getItem(bottleSlot).isEmpty()) {
                    menu.clicked(bottleSlot, 0, ClickType.PICKUP, player);
                }
                menu.clicked(32, 0, ClickType.PICKUP, player);
                boolean clickConserved = countHolyWater(stand, player, tier) == 1
                        && menu.getCarried().isEmpty() && findHolyWaterSlot(stand, tier) == -1;
                allAccepted &= slotAllows && oneBottleLimit && pickedUp && normalClickInserted && clickConserved;
                evidence.append(" tier=").append(tierName(tier)).append(" slot=").append(bottleSlot)
                        .append(" slotAllows=").append(slotAllows)
                        .append(" oneBottleLimit=").append(oneBottleLimit)
                        .append(" pickup=").append(pickedUp)
                        .append(" clickInserted=").append(normalClickInserted)
                        .append(" clickConserved=").append(clickConserved).append(';');
            }

            menu.clicked(32, 0, ClickType.QUICK_MOVE, player);
            boolean quickMoveInserted = findHolyWaterSlot(stand, tier) >= 0;
            boolean quickMoveConserved = countHolyWater(stand, player, tier) == 1
                    && menu.getCarried().isEmpty();
            allAccepted &= quickMoveInserted && quickMoveConserved;
            evidence.append(" tier=").append(tierName(tier))
                    .append(" quickMoveInserted=").append(quickMoveInserted)
                    .append(" quickMoveConserved=").append(quickMoveConserved).append(';');
        }

        helper.assertTrue(allAccepted,
                "server BrewingStandMenu callbacks must admit all three registered Holy Water tiers by PICKUP and QUICK_MOVE without loss or duplication;"
                        + evidence);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void fullBrewingSlotsKeepShiftClickedHolyWaterAndVanillaControls(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
        BrewingStandBlockEntity stand = makeStand(helper, pos);
        ItemStack waterPotion = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        for (int slot = 0; slot < 3; slot++) {
            stand.setItem(slot, waterPotion.copy());
        }

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        BrewingStandMenu menu = new BrewingStandMenu(200, player.getInventory(), stand,
                new SimpleContainerData(2));
        player.containerMenu = menu;
        ItemStack holyWater = new ItemStack(holyWater(2));
        player.getInventory().setItem(0, holyWater.copy());
        boolean vanillaWaterAccepted = menu.getSlot(0).mayPlace(waterPotion);
        boolean vanillaSplashAccepted = menu.getSlot(0).mayPlace(new ItemStack(Items.SPLASH_POTION));
        boolean arbitraryItemRejected = !menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND));

        menu.clicked(32, 0, ClickType.QUICK_MOVE, player);
        boolean fullSlotsPreserved = stand.getItem(0).is(Items.POTION)
                && stand.getItem(1).is(Items.POTION) && stand.getItem(2).is(Items.POTION)
                && findHolyWaterSlot(stand, 2) == -1
                && countHolyWater(stand, player, 2) == 1;

        PotionTableMenu potionTable = new PotionTableMenu(201, player.getInventory(), ContainerLevelAccess.NULL,
                new SimpleContainer(6), false, new SimpleContainerData(2));
        boolean potionTableRejectsHolyWater = true;
        for (int tier = 0; tier < 3; tier++) {
            potionTableRejectsHolyWater &= !potionTable.getSlot(3).mayPlace(new ItemStack(holyWater(tier)));
        }

        helper.assertTrue(vanillaWaterAccepted && vanillaSplashAccepted && arbitraryItemRejected
                        && fullSlotsPreserved && potionTableRejectsHolyWater,
                "vanilla potion workflows remain accepted, arbitrary items rejected, full bottle slots conserve the Holy Water input, and Potion Table refusal matches Forge's existing isValidInput contract");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 450)
    public void occupiedStandQuickMoveStackOfTwoBrewsEveryBottleWithoutLoss(GameTestHelper helper) {
        verifyOccupiedStandQuickMoveStack(helper, 2);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 450)
    public void occupiedStandQuickMoveSingleBottleBrewsBothWithoutLoss(GameTestHelper helper) {
        verifyOccupiedStandQuickMoveStack(helper, 1);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 450)
    public void occupiedStandQuickMoveStackOfFiveBrewsEveryBottleWithoutLoss(GameTestHelper helper) {
        verifyOccupiedStandQuickMoveStack(helper, 5);
    }

    private static void verifyOccupiedStandQuickMoveStack(GameTestHelper helper, int shiftedCount) {
        BrewingStandBlockEntity[] stands = new BrewingStandBlockEntity[3];
        ServerPlayer[] players = new ServerPlayer[3];
        BrewingStandMenu[] menus = new BrewingStandMenu[3];
        StringBuilder beforeBrew = new StringBuilder();
        boolean setupConserved = true;
        int expectedOccupiedSlots = Math.min(3, shiftedCount + 1);
        int expectedInventoryRemainder = Math.max(0, shiftedCount - (expectedOccupiedSlots - 1));

        for (int tier = 0; tier < 3; tier++) {
            BlockPos pos = helper.absolutePos(new BlockPos(tier * 3, 1, 0));
            stands[tier] = makeStand(helper, pos);
            players[tier] = helper.makeMockServerPlayerInLevel();
            players[tier].setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
            menus[tier] = new BrewingStandMenu(400 + tier, players[tier].getInventory(), stands[tier],
                    new SimpleContainerData(2));
            players[tier].containerMenu = menus[tier];

            // Reproduce the reported order through the real menu: place one bottle normally,
            // then shift-click another bottle or stack of the exact same registered tier.
            players[tier].getInventory().setItem(0, new ItemStack(holyWater(tier)));
            boolean initialState = countPlayerItem(players[tier], holyWater(tier)) == 1
                    && stands[tier].getItem(0).isEmpty();
            menus[tier].clicked(32, 0, ClickType.PICKUP, players[tier]);
            boolean pickedUpOne = menus[tier].getCarried().is(holyWater(tier))
                    && menus[tier].getCarried().getCount() == 1
                    && countPlayerItem(players[tier], holyWater(tier)) == 0
                    && stands[tier].getItem(0).isEmpty();
            menus[tier].clicked(0, 0, ClickType.PICKUP, players[tier]);
            boolean placedOne = stands[tier].getItem(0).is(holyWater(tier))
                    && stands[tier].getItem(0).getCount() == 1
                    && !stands[tier].getItem(0).hasTag()
                    && menus[tier].getCarried().isEmpty()
                    && droppedItemCount(helper, pos, holyWater(tier)) == 0;
            players[tier].getInventory().setItem(1, new ItemStack(holyWater(tier), shiftedCount));
            setupConserved &= new ItemStack(holyWater(tier), shiftedCount).getMaxStackSize() >= shiftedCount
                    && menus[tier].getSlot(0).getMaxStackSize() == 1
                    && initialState && pickedUpOne && placedOne;
            menus[tier].clicked(33, 0, ClickType.QUICK_MOVE, players[tier]);

            int occupied = 0;
            boolean slotsAreSingle = true;
            for (int slot = 0; slot < 3; slot++) {
                ItemStack input = stands[tier].getItem(slot);
                if (input.is(holyWater(tier))) {
                    occupied++;
                    slotsAreSingle &= input.getCount() == 1 && !input.hasTag();
                } else {
                    slotsAreSingle &= input.isEmpty();
                }
            }
            int playerRemainder = countPlayerItem(players[tier], holyWater(tier));
            int totalAfterClick = countHolyWater(stands[tier], players[tier], tier);
            boolean noCursor = menus[tier].getCarried().isEmpty();
            boolean noDrops = droppedItemCount(helper, pos, holyWater(tier)) == 0;
            setupConserved &= occupied == expectedOccupiedSlots && slotsAreSingle
                    && playerRemainder == expectedInventoryRemainder
                    && totalAfterClick == shiftedCount + 1 && noCursor && noDrops;

            // Feed and reagent also use the production QUICK_MOVE path.
            players[tier].getInventory().setItem(3, new ItemStack(Items.GUNPOWDER));
            players[tier].getInventory().setItem(4, new ItemStack(Items.BLAZE_POWDER));
            menus[tier].clicked(35, 0, ClickType.QUICK_MOVE, players[tier]);
            boolean ingredientMoved = stands[tier].getItem(3).is(Items.GUNPOWDER)
                    && stands[tier].getItem(3).getCount() == 1
                    && countPlayerItem(players[tier], Items.GUNPOWDER) == 0;
            menus[tier].clicked(36, 0, ClickType.QUICK_MOVE, players[tier]);
            boolean fuelMoved = stands[tier].getItem(4).is(Items.BLAZE_POWDER)
                    && stands[tier].getItem(4).getCount() == 1
                    && countPlayerItem(players[tier], Items.BLAZE_POWDER) == 0;
            setupConserved &= ingredientMoved && fuelMoved;

            beforeBrew.append(" tier=").append(tierName(tier))
                    .append(" initial=").append(initialState)
                    .append(" pickup=").append(pickedUpOne)
                    .append(" manualPlace=").append(placedOne)
                    .append(" inputs=").append(inputSlotSummary(stands[tier]))
                    .append(" rawInventory=").append(playerRemainder)
                    .append(" totalRaw=").append(totalAfterClick)
                    .append(" ingredient=").append(stands[tier].getItem(3))
                    .append(" fuel=").append(stands[tier].getItem(4))
                    .append(" cursor=").append(menus[tier].getCarried())
                    .append(" drops=").append(droppedItemCount(helper, pos, holyWater(tier)))
                    .append(';');
        }

        final boolean setupConservedSnapshot = setupConserved;
        helper.runAfterDelay(420, () -> {
            boolean brewedAndConserved = true;
            StringBuilder afterBrew = new StringBuilder();
            for (int tier = 0; tier < 3; tier++) {
                BrewingStandBlockEntity stand = stands[tier];
                ServerPlayer player = players[tier];
                int splashCount = countContainerItem(stand, splashHolyWater(tier));
                int rawRemainder = countPlayerItem(player, holyWater(tier));
                BlockPos pos = helper.absolutePos(new BlockPos(tier * 3, 1, 0));
                int rawDrops = droppedItemCount(helper, pos, holyWater(tier));
                int splashDrops = droppedItemCount(helper, pos, splashHolyWater(tier));
                int conserved = splashCount + rawRemainder + rawDrops + splashDrops;
                boolean matchingOutputs = true;
                for (int slot = 0; slot < 3; slot++) {
                    ItemStack output = stand.getItem(slot);
                    if (slot < expectedOccupiedSlots) {
                        matchingOutputs &= output.is(splashHolyWater(tier))
                                && output.getCount() == 1 && !output.hasTag();
                    } else {
                        matchingOutputs &= output.isEmpty();
                    }
                }
                boolean exactCounts = splashCount == expectedOccupiedSlots
                        && rawRemainder == expectedInventoryRemainder
                        && conserved == shiftedCount + 1
                        && stand.getItem(3).isEmpty()
                        && stand.getItem(4).isEmpty()
                        && countPlayerItem(player, Items.GUNPOWDER) == 0
                        && countPlayerItem(player, Items.BLAZE_POWDER) == 0
                        && menus[tier].getCarried().isEmpty()
                        && rawDrops == 0 && splashDrops == 0;
                brewedAndConserved &= matchingOutputs && exactCounts;
                afterBrew.append(" tier=").append(tierName(tier))
                        .append(" outputs=").append(inputSlotSummary(stand))
                        .append(" rawInventory=").append(rawRemainder)
                        .append(" totalConvertedAndRaw=").append(conserved)
                        .append(" ingredientRemaining=").append(stand.getItem(3).getCount())
                        .append(';');
            }
            helper.assertTrue(setupConservedSnapshot && brewedAndConserved,
                    "Forge QUICK_MOVE must distribute a stack into free one-bottle slots and preserve excess; "
                            + "shiftedCount=" + shiftedCount + " before=" + beforeBrew + " after=" + afterBrew);
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 450)
    public void menuShiftClickBrewsAllHolyWaterTiersAfterVanillaFourHundredTicks(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(0, 1, 0));
        BrewingStandBlockEntity stand = makeStand(helper, pos);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
        BrewingStandMenu menu = new BrewingStandMenu(300, player.getInventory(), stand,
                new SimpleContainerData(2));
        player.containerMenu = menu;
        for (int tier = 0; tier < 3; tier++) {
            player.getInventory().setItem(tier, new ItemStack(holyWater(tier)));
        }
        player.getInventory().setItem(3, new ItemStack(Items.GUNPOWDER));
        player.getInventory().setItem(4, new ItemStack(Items.BLAZE_POWDER));

        for (int tier = 0; tier < 3; tier++) {
            menu.clicked(32 + tier, 0, ClickType.QUICK_MOVE, player);
        }
        menu.clicked(35, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(36, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(stand.getItem(0).is(holyWater(0)) && stand.getItem(1).is(holyWater(1))
                        && stand.getItem(2).is(holyWater(2))
                        && stand.getItem(3).is(Items.GUNPOWDER) && stand.getItem(3).getCount() == 1
                        && countPlayerItem(player, holyWater(0)) == 0
                        && countPlayerItem(player, holyWater(1)) == 0
                        && countPlayerItem(player, holyWater(2)) == 0
                        && countPlayerItem(player, Items.GUNPOWDER) == 0
                        && countPlayerItem(player, Items.BLAZE_POWDER) == 0,
                "server QUICK_MOVE must place all three tiers, one gunpowder and fuel into one mixed-tier batch");

        helper.runAfterDelay(399, () -> {
            for (int tier = 0; tier < 3; tier++) {
                helper.assertTrue(stand.getItem(tier).is(holyWater(tier))
                                && stand.getItem(3).is(Items.GUNPOWDER),
                        "vanilla Brewing Stand's 400-tick cycle must still be active just before completion for tier="
                                + tierName(tier));
            }
            helper.runAfterDelay(3, () -> {
                for (int tier = 0; tier < 3; tier++) {
                    helper.assertTrue(stand.getItem(tier).is(splashHolyWater(tier))
                                    && stand.getItem(tier).getCount() == 1
                                    && countPlayerItem(player, splashHolyWater(tier)) == 0,
                            "400 server ticks must consume one gunpowder and produce exactly one matching mixed-batch tier="
                                    + tierName(tier));
                }
                helper.assertTrue(stand.getItem(3).isEmpty(),
                        "one gunpowder must be consumed once for the full mixed-tier batch");
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 500)
    public void allHolyWaterTiersBrewIntoMatchingSplashBottleInVanillaStand(GameTestHelper helper) {
        BrewingStandBlockEntity[] stands = new BrewingStandBlockEntity[3];
        for (int index = 0; index < stands.length; index++) {
            helper.assertTrue(holyWater(index) instanceof HolyWaterBottleItem
                            && splashHolyWater(index) instanceof HolyWaterSplashBottleItem,
                    "each registered tier must resolve to its real bottle and throwable classes");
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(holyWater(index)).getPath()
                            .equals("holy_water_bottle_" + tierName(index))
                            && BuiltInRegistries.ITEM.getKey(splashHolyWater(index)).getPath()
                            .equals("holy_water_splash_bottle_" + tierName(index)),
                    "each holy-water tier must preserve its Forge-compatible registry ID");
            helper.assertTrue(new ItemStack(holyWater(index)).getMaxStackSize() == 64
                            && new ItemStack(splashHolyWater(index)).getMaxStackSize() == 64,
                    "holy-water items must preserve their default stack-size property");
            BlockPos pos = helper.absolutePos(new BlockPos(index * 3, 1, 0));
            stands[index] = makeStand(helper, pos);
            ItemStack input = new ItemStack(holyWater(index));
            ItemStack gunpowder = new ItemStack(Items.GUNPOWDER);
            helper.assertTrue(stands[index].canPlaceItem(0, input),
                    "vanilla stand must accept holy-water tier " + index + " in a bottle slot");
            helper.assertTrue(stands[index].canPlaceItem(3, gunpowder),
                    "gunpowder must be accepted as the brewing ingredient");
            stands[index].setItem(0, input);
            stands[index].setItem(3, gunpowder);
            stands[index].setItem(4, new ItemStack(Items.BLAZE_POWDER));
        }

        helper.runAfterDelay(420, () -> {
            for (int index = 0; index < stands.length; index++) {
                ItemStack output = stands[index].getItem(0);
                helper.assertTrue(output.is(splashHolyWater(index)) && output.getCount() == 1,
                        "real brewing-stand ticks must preserve the tier and produce exactly one splash bottle; tier="
                                + index + " output=" + output);
                helper.assertTrue(stands[index].getItem(3).isEmpty(),
                        "one gunpowder must be consumed exactly once for tier " + index);
            }
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 500)
    public void pureSaltWaterBrewsAndInvalidOrUnfueledHolyWaterMixesDoNotComplete(GameTestHelper helper) {
        BrewingStandBlockEntity saltStand = makeStand(helper, helper.absolutePos(new BlockPos(0, 1, 0)));
        BrewingStandBlockEntity invalidStand = makeStand(helper, helper.absolutePos(new BlockPos(3, 1, 0)));
        BrewingStandBlockEntity unfueledStand = makeStand(helper, helper.absolutePos(new BlockPos(6, 1, 0)));

        ItemStack waterPotion = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        helper.assertTrue(saltStand.canPlaceItem(0, waterPotion)
                        && saltStand.canPlaceItem(3, new ItemStack(ModItems.PURE_SALT)),
                "water potion and pure salt must be valid inputs to the original salt-water mix");
        saltStand.setItem(0, waterPotion);
        saltStand.setItem(3, new ItemStack(ModItems.PURE_SALT));
        saltStand.setItem(4, new ItemStack(Items.BLAZE_POWDER));

        invalidStand.setItem(0, new ItemStack(holyWater(0)));
        invalidStand.setItem(3, new ItemStack(Items.DIAMOND));
        invalidStand.setItem(4, new ItemStack(Items.BLAZE_POWDER));

        unfueledStand.setItem(0, new ItemStack(holyWater(1)));
        unfueledStand.setItem(3, new ItemStack(Items.GUNPOWDER));

        helper.runAfterDelay(420, () -> {
            helper.assertTrue(saltStand.getItem(0).is(ModItems.PURE_SALT_WATER)
                            && saltStand.getItem(3).isEmpty(),
                    "water plus one pure salt must complete the actual stand recipe into pure_salt_water");
            helper.assertTrue(invalidStand.getItem(0).is(holyWater(0))
                            && invalidStand.getItem(3).is(Items.DIAMOND),
                    "an invalid reagent must not consume the input or create splash holy water");
            helper.assertTrue(unfueledStand.getItem(0).is(holyWater(1))
                            && unfueledStand.getItem(3).is(Items.GUNPOWDER),
                    "a valid recipe without blaze fuel must not complete or consume either ingredient");

            ItemStack pureSaltWater = saltStand.removeItem(0, 1);
            ServerPlayer hunter = helper.makeMockServerPlayerInLevel();
            hunter.setPos(helper.absolutePos(BlockPos.ZERO).getX() + 0.5D,
                    helper.absolutePos(BlockPos.ZERO).getY() + 1.0D,
                    helper.absolutePos(BlockPos.ZERO).getZ() + 0.5D);
            BlockPos altarPos = helper.absolutePos(new BlockPos(0, 1, 2));
            helper.getLevel().setBlock(altarPos, ModBlocks.ALTAR_CLEANSING.defaultBlockState(), 3);
            BlessableItem blessable = (BlessableItem) ModItems.PURE_SALT_WATER;

            ServerPlayer neutral = helper.makeMockServerPlayerInLevel();
            ItemStack deniedSaltWater = pureSaltWater.copy();
            neutral.setItemInHand(InteractionHand.MAIN_HAND, deniedSaltWater);
            InteractionResult denied = blessable.useOn(new UseOnContext(
                    neutral,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false)));
            helper.assertTrue(denied == InteractionResult.PASS && !neutral.isUsingItem()
                            && neutral.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.PURE_SALT_WATER),
                    "a non-Hunter cannot start altar blessing or lose the Pure Salt Water input");

            helper.assertTrue(VampirismComponentKeys.FACTION_HANDLER.get(hunter)
                            .setFactionAndLevel(VReference.HUNTER_FACTION, 1),
                    "only a Hunter may bless pure salt water at the cleansing altar");
            hunter.setItemInHand(InteractionHand.MAIN_HAND, pureSaltWater);
            InteractionResult use = ((BlessableItem) ModItems.PURE_SALT_WATER).useOn(new UseOnContext(
                    hunter,
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false)));
            helper.assertTrue(use.consumesAction() && hunter.isUsingItem(),
                    "holding right-click on the altar must start the production blessing action");
            helper.assertTrue(blessable.getUseDuration(pureSaltWater) == 316,
                    "altar blessing must retain the Forge 316-tick hold duration");
            ItemStack normalHolyWater = blessable.finishUsingItem(pureSaltWater.copy(), helper.getLevel(), hunter);
            helper.assertTrue(normalHolyWater.is(ModItems.HOLY_WATER_BOTTLE_NORMAL)
                            && normalHolyWater.getCount() == 1,
                    "a completed unrefined Hunter blessing must produce one normal Holy Water bottle");
            VampirismComponentKeys.HUNTER_PLAYER.get(hunter).getSkillHandler().enableSkill(HunterSkills.ENHANCED_BLESSING);
            ItemStack enhancedHolyWater = blessable.finishUsingItem(pureSaltWater.copy(), helper.getLevel(), hunter);
            helper.assertTrue(enhancedHolyWater.is(ModItems.HOLY_WATER_BOTTLE_ENHANCED)
                            && enhancedHolyWater.getCount() == 1,
                    "the Enhanced Blessing skill must yield the matching enhanced Holy Water tier");
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void splashUseSpawnsOneRealProjectileAndConsumesOneOnlyOutsideCreative(GameTestHelper helper) {
        HolyWaterSplashBottleItem item = (HolyWaterSplashBottleItem) ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE;
        var hunter = helper.makeMockServerPlayerInLevel();
        hunter.getAbilities().instabuild = false;
        ItemStack held = new ItemStack(item, 2);
        hunter.setItemInHand(InteractionHand.MAIN_HAND, held);

        item.use(helper.getLevel(), hunter, InteractionHand.MAIN_HAND);
        var projectiles = helper.getLevel().getEntitiesOfClass(ThrowableItemEntity.class,
                new AABB(hunter.blockPosition()).inflate(16.0D), entity -> entity.getOwner() == hunter);
        helper.assertTrue(held.getCount() == 1 && projectiles.size() == 1
                        && projectiles.get(0).getItem().is(ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE),
                "one server-side use must consume one bottle and create exactly one matching throwable entity");

        var creative = helper.makeMockServerPlayerInLevel();
        creative.setPos(hunter.getX() + 2.0D, hunter.getY(), hunter.getZ());
        creative.getAbilities().instabuild = true;
        ItemStack creativeHeld = new ItemStack(item, 2);
        creative.setItemInHand(InteractionHand.MAIN_HAND, creativeHeld);
        item.use(helper.getLevel(), creative, InteractionHand.MAIN_HAND);
        helper.assertTrue(creativeHeld.getCount() == 2,
                "creative use must spawn normally without consuming the item stack");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void ultimateSplashProjectileImpactAffectsVampiresAndUndeadButNotNeutralOrDistantTargets(GameTestHelper helper) {
        HolyWaterSplashBottleItem item = (HolyWaterSplashBottleItem) ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE;
        var thrower = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);

        VampireMinionEntity vampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(vampire != null, "registered Vampire target must be available");
        vampire.setEntityLevel(0);
        vampire.setNoAi(true);
        vampire.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(vampire), "Vampire target must join the test level");
        float vampireHealth = vampire.getHealth();

        Zombie undead = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(undead != null, "vanilla undead control must be available");
        undead.setNoAi(true);
        undead.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 2.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(undead), "undead control must join the test level");
        float undeadHealth = undead.getHealth();

        Cow neutral = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(neutral != null, "neutral control must be available");
        neutral.setNoAi(true);
        neutral.setPos(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() - 2.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(neutral), "neutral control must join the test level");
        float neutralHealth = neutral.getHealth();

        VampireMinionEntity distantVampire = ModEntities.VAMPIRE_MINION.create(helper.getLevel());
        helper.assertTrue(distantVampire != null, "distant Vampire control must be available");
        distantVampire.setEntityLevel(0);
        distantVampire.setNoAi(true);
        distantVampire.setPos(origin.getX() + 8.0D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        helper.assertTrue(helper.getLevel().addFreshEntity(distantVampire), "distant Vampire control must join the test level");
        float distantHealth = distantVampire.getHealth();

        ThrowableItemEntity projectile = new ThrowableItemEntity(helper.getLevel(), thrower);
        projectile.setItem(new ItemStack(item));
        projectile.setNoGravity(true);
        projectile.setPos(vampire.getX() - 1.5D, vampire.getY() + 0.8D, vampire.getZ());
        projectile.setDeltaMovement(2.5D, 0.0D, 0.0D);
        helper.assertTrue(helper.getLevel().addFreshEntity(projectile), "test projectile must join the level");
        projectile.tick();

        helper.assertTrue(projectile.isRemoved(), "real projectile tick must resolve entity collision and discard the bottle");
        helper.assertTrue(vampire.getHealth() < vampireHealth
                        && vampire.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                        && vampire.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION),
                "ultimate splash contact must damage a Vampire and apply its configured blind/nausea effects");
        helper.assertTrue(vampire.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS).getDuration()
                                == VampirismConfig.BALANCE.holyWaterBlindnessDuration.get()
                        && vampire.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration()
                                == VampirismConfig.BALANCE.holyWaterNauseaDuration.get(),
                "ultimate splash must use the configured exact blindness and nausea durations");
        helper.assertTrue(undead.getHealth() < undeadHealth,
                "holy water must damage non-Vampire undead at reduced splash strength");
        helper.assertTrue(neutral.getHealth() == neutralHealth && !neutral.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),
                "neutral living entities must not receive holy-water damage or Vampire effects");
        helper.assertTrue(distantVampire.getHealth() == distantHealth
                        && !distantVampire.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),
                "targets outside the impact box must remain unaffected");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
    public void holyWaterSplashScalesDamageToVampireBaronsByTheirLevel(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int[] levels = {0, VampireBaronEntity.MAX_LEVEL};
        for (int index = 0; index < levels.length; index++) {
            VampireBaronEntity baron = ModEntities.VAMPIRE_BARON.create(helper.getLevel());
            helper.assertTrue(baron != null, "registered Vampire Baron must be available");
            baron.setEntityLevel(levels[index]);
            baron.setNoAi(true);
            baron.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
            baron.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0.0D);
            baron.setPos(origin.getX() + index * 4.0D + 1.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
            helper.assertTrue(helper.getLevel().addFreshEntity(baron), "Vampire Baron must join the test level");
            helper.assertTrue(VampirismAPI.factionRegistry().getFaction(baron) == VReference.VAMPIRE_FACTION,
                    "Vampire Baron must satisfy Forge's faction-based holy-water target predicate");

            float healthBefore = baron.getMaxHealth();
            baron.setHealth(healthBefore);
            double rawUltimateDamage = VampirismConfig.BALANCE.holyWaterSplashDamage.get()
                    * VampirismConfig.BALANCE.holyWaterTierDamageInc.get()
                    * VampirismConfig.BALANCE.holyWaterTierDamageInc.get() + 0.5D;
            double expectedDamage = levels[index] == VampireBaronEntity.MAX_LEVEL
                    ? rawUltimateDamage * 2.0D
                    : rawUltimateDamage * 0.8D;

            DamageHandler.affectEntityHolyWaterSplash(baron, EnumStrength.STRONG, 0.0D, true);
            helper.assertTrue(Math.abs((healthBefore - baron.getHealth()) - expectedDamage) < 0.1D,
                    "ultimate Holy Water must apply Forge Baron level scaling; level=" + levels[index]
                            + " expected=" + expectedDamage + " actual=" + (healthBefore - baron.getHealth()));
        }
        helper.succeed();
    }

    private static BrewingStandBlockEntity makeStand(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        helper.getLevel().setBlock(pos, Blocks.BREWING_STAND.defaultBlockState(), 3);
        BrewingStandBlockEntity stand = (BrewingStandBlockEntity) helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(stand != null, "placed brewing stand must create its registered block entity at " + pos);
        return stand;
    }

    private static int findHolyWaterSlot(BrewingStandBlockEntity stand, int tier) {
        for (int slot = 0; slot < 3; slot++) {
            if (stand.getItem(slot).is(holyWater(tier))) {
                return slot;
            }
        }
        return -1;
    }

    private static int countHolyWater(BrewingStandBlockEntity stand, ServerPlayer player, int tier) {
        int count = 0;
        for (int slot = 0; slot < stand.getContainerSize(); slot++) {
            ItemStack stack = stand.getItem(slot);
            if (stack.is(holyWater(tier))) {
                count += stack.getCount();
            }
        }
        count += countPlayerItem(player, holyWater(tier));
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.is(holyWater(tier))) {
            count += carried.getCount();
        }
        return count;
    }

    private static int countPlayerItem(ServerPlayer player, Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int countContainerItem(BrewingStandBlockEntity stand, Item item) {
        int count = 0;
        for (int slot = 0; slot < stand.getContainerSize(); slot++) {
            ItemStack stack = stand.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int droppedItemCount(GameTestHelper helper, BlockPos pos, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(pos).inflate(2.0D), entity -> entity.getItem().is(item))
                .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static String inputSlotSummary(BrewingStandBlockEntity stand) {
        StringBuilder summary = new StringBuilder("[");
        for (int slot = 0; slot < 3; slot++) {
            if (slot > 0) summary.append(',');
            ItemStack stack = stand.getItem(slot);
            summary.append(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    .append('x').append(stack.getCount())
                    .append(" tag=").append(stack.getTag());
        }
        return summary.append(']').toString();
    }

    private static Item holyWater(int tier) {
        return switch (tier) {
            case 0 -> ModItems.HOLY_WATER_BOTTLE_NORMAL;
            case 1 -> ModItems.HOLY_WATER_BOTTLE_ENHANCED;
            case 2 -> ModItems.HOLY_WATER_BOTTLE_ULTIMATE;
            default -> throw new IllegalArgumentException("Unknown Holy Water tier " + tier);
        };
    }

    private static Item splashHolyWater(int tier) {
        return switch (tier) {
            case 0 -> ModItems.HOLY_WATER_SPLASH_BOTTLE_NORMAL;
            case 1 -> ModItems.HOLY_WATER_SPLASH_BOTTLE_ENHANCED;
            case 2 -> ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE;
            default -> throw new IllegalArgumentException("Unknown splash Holy Water tier " + tier);
        };
    }

    private static String tierName(int tier) {
        return switch (tier) {
            case 0 -> "normal";
            case 1 -> "enhanced";
            case 2 -> "ultimate";
            default -> throw new IllegalArgumentException("Unknown Holy Water tier " + tier);
        };
    }
}
