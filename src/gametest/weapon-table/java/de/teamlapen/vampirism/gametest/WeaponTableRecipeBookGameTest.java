package de.teamlapen.vampirism.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.blocks.WeaponTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import de.teamlapen.vampirism.inventory.WeaponTableRecipeBookPolicy;
import de.teamlapen.vampirism.inventory.WeaponTableRecipeBookSync;
import de.teamlapen.vampirism.recipes.ShapedWeaponTableRecipe;
import de.teamlapen.vampirism.recipes.ShapelessWeaponTableRecipe;
import de.teamlapen.vampirism.util.RegUtil;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.recipebook.PlaceRecipe;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Server-authoritative regression coverage for recipe discovery and native placement handling. */
public final class WeaponTableRecipeBookGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void restoredHunterSkillsAwardAllWeaponTableRecipesAfterConnection(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table", "enhanced_armor", "double_crossbow",
                "tech_weapons", "enhanced_weapons", "crucifix_wielder", "ultimate_crucifix");
        int total = countWeaponTableRecipes(helper);
        int before = countKnownWeaponTableRecipes(helper, player);
        int replayed = WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);
        int after = countKnownWeaponTableRecipes(helper, player);
        int eligible = countVisibleWhenUnfiltered(helper, player);
        int replayedAgain = WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);
        int afterAgain = countKnownWeaponTableRecipes(helper, player);

        helper.assertTrue(total == 33 && before == 0 && replayed == 7 && after == 33 && eligible == 33
                        && replayedAgain == 7 && afterAgain == 33,
                "saved Hunter skill criteria should recover all 33 server recipe-book entries once; total=" + total
                        + " before=" + before + " replayed=" + replayed + " after=" + after + " eligible=" + eligible
                        + " exclusions=" + describeVisibilityExclusions(helper, player)
                        + " replayedAgain=" + replayedAgain + " afterAgain=" + afterAgain);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void replayOnlyAwardsRecipesForSkillsActuallySaved(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        int replayed = WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);
        int known = countKnownWeaponTableRecipes(helper, player);
        boolean basicKnown = hasRecipe(helper, player, "basic_crossbow");
        boolean enhancedUnknown = !hasRecipe(helper, player, "enhanced_crossbow");
        boolean crucifixUnknown = !hasRecipe(helper, player, "crucifix_enhanced");

        helper.assertTrue(replayed == 1 && known == 17 && basicKnown && enhancedUnknown && crucifixUnknown,
                "only the 17 weapon_table criterion recipes should be known; replayed=" + replayed + " known=" + known);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void normalSkillUnlockAwardsRecipeBookEntriesImmediately(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper);
        VampirismComponentKeys.HUNTER_PLAYER.get(player).getSkillHandler().enableSkill(HunterSkills.WEAPON_TABLE);
        int known = countKnownWeaponTableRecipes(helper, player);
        helper.assertTrue(known == 17 && hasRecipe(helper, player, "basic_crossbow"),
                "normal connected skill unlock must continue to award its recipe advancements immediately; known=" + known);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireCannotReplayHunterRecipeUnlocks(GameTestHelper helper) {
        ServerPlayer player = withSavedVampireFactionAndHunterSkill(helper);
        int replayed = WeaponTableRecipeBookSync.replayUnlockedHunterSkills(player);
        int known = countKnownWeaponTableRecipes(helper, player);
        helper.assertTrue(!WeaponTableRecipeBookPolicy.isHunterFactionPlayer(player) && replayed == 0 && known == 0,
                "Hunter skills on their all-player component must not award Hunter recipes for a Vampire; replayed="
                        + replayed + " known=" + known);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void handlerRejectsPlacementWithoutUnlockedRequiredSkill(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper);
        PlacementResult placement = requestPlacement(helper, player, "basic_crossbow", false);
        helper.assertTrue(!placement.placed(),
                "server placement handler must reject a known recipe when its required Hunter skill is not enabled");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void handlerRejectsPlacementForNonHunterFaction(GameTestHelper helper) {
        ServerPlayer player = withSavedVampireFactionAndHunterSkill(helper);
        Recipe<?> recipe = helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("vampirism", "weapontable/basic_crossbow")).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: vampirism:weapontable/basic_crossbow");
            return;
        }
        player.awardRecipes(java.util.List.of(recipe));
        PlacementResult placement = requestPlacement(helper, player, "basic_crossbow", false);
        helper.assertTrue(!placement.placed(),
                "server placement handler must reject a stale Weapon Table request after leaving the Hunter faction");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void normalPlacementHandlesSmallShapedRecipe(GameTestHelper helper) {
        assertRecipePlacement(helper, "hunter_hat_head_1", false);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void shiftPlacementHandlesFourByThreeRecipe(GameTestHelper helper) {
        assertRecipePlacement(helper, "basic_crossbow", true);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void shiftPlacementHandlesFullFourByFourRecipe(GameTestHelper helper) {
        assertRecipePlacement(helper, "hunter_coat_chest_normal", true);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void placementShowsShapedRecipeWithIntentionalBlankCells(GameTestHelper helper) {
        assertRecipePlacement(helper, "hunter_axe_normal", false);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void normalPlacementHandlesShapelessRecipe(GameTestHelper helper) {
        assertRecipePlacement(helper, "crossbow_arrow_teleport", false);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void shapedRecipeBookLayoutUsesActualThreeByFourPatternWidth(GameTestHelper helper) {
        Recipe<?> recipe = helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("vampirism", "weapontable/crossbow_arrow_vampire_killer"))
                .orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: vampirism:weapontable/crossbow_arrow_vampire_killer");
            return;
        }

        List<Integer> occupiedMenuSlots = new ArrayList<>();
        PlaceRecipe<Ingredient> capture = new PlaceRecipe<>() {
            @Override
            public void addItemToSlot(Iterator<Ingredient> ingredients, int slotIndex, int x, int y, int occupied) {
                if (!ingredients.next().isEmpty()) {
                    occupiedMenuSlots.add(slotIndex);
                }
            }
        };
        capture.placeRecipe(4, 4, WeaponTableRecipeBookPolicy.RESULT_SLOT, recipe,
                recipe.getIngredients().iterator(), 0);

        List<Integer> expectedMenuSlots = List.of(2, 5, 6, 7, 10, 14);
        helper.assertTrue(occupiedMenuSlots.equals(expectedMenuSlots),
                "vanilla/Forge shaped placement must retain the custom recipe's 3x4 stride; expected menu slots "
                        + expectedMenuSlots + " but actual PlaceRecipe mapped " + occupiedMenuSlots);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void allShapedWeaponRecipesMatchJsonPatternSlotsAndForgePlacementGeometry(GameTestHelper helper) {
        List<Recipe<?>> weaponRecipes = helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(WeaponTableRecipeBookPolicy::isWeaponTableRecipe).toList();
        List<String> failures = new ArrayList<>();
        int shapedCount = 0;
        int shapelessCount = 0;

        for (Recipe<?> recipe : weaponRecipes) {
            if (recipe instanceof ShapedWeaponTableRecipe shaped) {
                shapedCount++;
                try {
                    JsonObject json = readRecipeJson(recipe.getId());
                    PatternGeometry expected = expectedGeometryFromJson(json.getAsJsonArray("pattern"));
                    List<Integer> actualSlots = captureOccupiedSlots(recipe);
                    if (expected.width() != shaped.getRecipeWidth() || expected.height() != shaped.getRecipeHeight()
                            || !expected.menuSlots().equals(actualSlots)) {
                        failures.add(recipe.getId() + " expected=" + expected + " actualSlots=" + actualSlots
                                + " recipeSize=" + shaped.getRecipeWidth() + "x" + shaped.getRecipeHeight()
                                + " vanillaSize=" + shaped.getWidth() + "x" + shaped.getHeight());
                    }
                } catch (Exception exception) {
                    failures.add(recipe.getId() + " could not be checked: " + exception.getMessage());
                }
            } else if (recipe instanceof ShapelessWeaponTableRecipe) {
                shapelessCount++;
            } else {
                failures.add(recipe.getId() + " has unsupported recipe class " + recipe.getClass().getName());
            }
        }

        boolean oneByOneCentered = captureOccupiedSlots(syntheticShapedRecipe(1, 1))
                .equals(List.of(6));
        boolean twoByTwoUsesForgeTopLeftThreshold = captureOccupiedSlots(syntheticShapedRecipe(2, 2))
                .equals(List.of(1, 2, 5, 6));

        helper.assertTrue(weaponRecipes.size() == 33 && shapedCount == 31 && shapelessCount == 2
                        && failures.isEmpty() && oneByOneCentered && twoByTwoUsesForgeTopLeftThreshold,
                "all registered Weapon Table patterns should map to Forge's shaped offsets; total=" + weaponRecipes.size()
                        + " shaped=" + shapedCount + " shapeless=" + shapelessCount + " failures=" + failures
                        + " synthetic1x1=" + oneByOneCentered + " synthetic2x2=" + twoByTwoUsesForgeTopLeftThreshold);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void productionPlacementKeepsVampireKillerArrowCellsExact(GameTestHelper helper) {
        assertExactShapedServerPlacement(helper, "crossbow_arrow_vampire_killer", false, 3,
                new int[]{1, 4, 5, 6, 9, 13});
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void shiftPlacementKeepsPitchforkPatternCellsExact(GameTestHelper helper) {
        assertExactShapedServerPlacement(helper, "pitchfork", true, 3,
                new int[]{0, 2, 4, 5, 6, 9, 13});
    }

    private static void assertExactShapedServerPlacement(GameTestHelper helper, String recipeName, boolean shift,
                                                         int patternWidth, int[] expectedGridSlots) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation id = new ResourceLocation("vampirism", "weapontable/" + recipeName);
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + id);
            return;
        }
        player.awardRecipes(List.of(recipe));
        installIngredients(player.getInventory(), recipe);
        PlacementResult placement = requestPlacement(helper, player, recipeName, shift);

        boolean exactCells = true;
        for (int gridIndex = 0; gridIndex < 16; gridIndex++) {
            boolean expectedOccupied = java.util.Arrays.binarySearch(expectedGridSlots, gridIndex) >= 0;
            Slot slot = placement.menu().getSlot(WeaponTableRecipeBookPolicy.FIRST_GRID_SLOT + gridIndex);
            boolean actualOccupied = slot.hasItem();
            if (expectedOccupied != actualOccupied) {
                exactCells = false;
                continue;
            }
            if (expectedOccupied) {
                Ingredient ingredient = recipe.getIngredients().get(
                        (gridIndex / 4) * patternWidth + (gridIndex % 4));
                if (!ingredient.test(slot.getItem())) {
                    exactCells = false;
                }
            }
        }
        boolean validOutput = placement.menu().getSlot(WeaponTableRecipeBookPolicy.RESULT_SLOT).hasItem()
                && placement.menu().getSlot(WeaponTableRecipeBookPolicy.RESULT_SLOT).getItem().getItem()
                .equals(recipe.getResultItem(helper.getLevel().registryAccess()).getItem());
        helper.assertTrue(placement.placed() && exactCells && validOutput,
                "authoritative handlePlacement must honor the expected pattern cells and produce its result for "
                        + recipeName + " shift=" + shift + "; placed="
                        + placement.placed() + " exactCells=" + exactCells + " validOutput=" + validOutput
                        + " actualGrid=" + describeGrid(placement.menu()));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void secondShapelessWeaponRecipeStillPlacesAndCrafts(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation id = new ResourceLocation("vampirism", "weapontable/crossbow_arrow_spitfire");
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + id);
            return;
        }
        player.awardRecipes(List.of(recipe));
        installIngredients(player.getInventory(), recipe);
        PlacementResult placement = requestPlacement(helper, player, "crossbow_arrow_spitfire", false);
        boolean output = placement.menu().getSlot(WeaponTableRecipeBookPolicy.RESULT_SLOT).hasItem()
                && placement.menu().getSlot(WeaponTableRecipeBookPolicy.RESULT_SLOT).getItem().getItem()
                .equals(recipe.getResultItem(helper.getLevel().registryAccess()).getItem());
        helper.assertTrue(placement.placed() && output,
                "the second shapeless Weapon Table recipe must remain placeable and craftable; placed="
                        + placement.placed() + " output=" + output
                        + " grid=" + describeGrid(placement.menu()));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void placementReturnsExistingGridItemsWithoutLosingIngredients(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation id = new ResourceLocation("vampirism", "weapontable/basic_crossbow");
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + id);
            return;
        }
        player.awardRecipes(java.util.List.of(recipe));
        Map<Item, Integer> needed = ingredientCounts(recipe);
        installIngredients(player.getInventory(), recipe);
        WeaponTableMenu menu = createMenu(helper, player);
        menu.getSlot(1).set(new ItemStack(net.minecraft.world.item.Items.STONE, 3));
        menu.handlePlacement(false, recipe, player);

        int gridSlots = countGridSlots(menu);
        int gridItems = countGridItems(menu);
        boolean conserved = needed.entrySet().stream()
                .allMatch(entry -> countItemAcross(player.getInventory(), menu, entry.getKey()) == entry.getValue());
        int returnedStone = player.getInventory().items.stream()
                .filter(stack -> stack.is(net.minecraft.world.item.Items.STONE)).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(gridSlots == needed.values().stream().mapToInt(Integer::intValue).sum()
                        && gridItems == gridSlots && conserved && returnedStone == 3,
                "existing grid items must return to inventory and selected recipe ingredients remain conserved; grid="
                        + gridSlots + '/' + gridItems + " returnedStone=" + returnedStone + " conserved=" + conserved);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void insufficientIngredientsLeaveInventoryUnchangedAndGridEmpty(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation id = new ResourceLocation("vampirism", "weapontable/basic_crossbow");
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + id);
            return;
        }
        player.awardRecipes(java.util.List.of(recipe));
        Map<Item, Integer> needed = ingredientCounts(recipe);
        installIngredients(player.getInventory(), recipe);
        Item removed = needed.keySet().iterator().next();
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            ItemStack stack = player.getInventory().items.get(slot);
            if (!stack.isEmpty() && stack.is(removed)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    player.getInventory().items.set(slot, ItemStack.EMPTY);
                }
                break;
            }
        }
        player.getInventory().setChanged();
        Map<Item, Integer> before = new LinkedHashMap<>();
        for (Item item : needed.keySet()) {
            before.put(item, countItemAcross(player.getInventory(), null, item));
        }
        WeaponTableMenu menu = createMenu(helper, player);
        menu.handlePlacement(true, recipe, player);
        boolean emptyGrid = countGridSlots(menu) == 0;
        boolean conserved = before.entrySet().stream()
                .allMatch(entry -> countItemAcross(player.getInventory(), menu, entry.getKey()) == entry.getValue());
        helper.assertTrue(emptyGrid && conserved,
                "an uncraftable request should leave its partial inputs unchanged and keep the grid empty; empty="
                        + emptyGrid + " conserved=" + conserved);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void fullInventoryKeepsExistingGridItemAndDoesNotPlaceRecipe(GameTestHelper helper) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation id = new ResourceLocation("vampirism", "weapontable/basic_crossbow");
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + id);
            return;
        }
        player.awardRecipes(java.util.List.of(recipe));
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 64));
        }
        player.getInventory().setChanged();
        WeaponTableMenu menu = createMenu(helper, player);
        menu.getSlot(1).set(new ItemStack(net.minecraft.world.item.Items.STONE, 3));
        menu.handlePlacement(false, recipe, player);
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        int gridStone = java.util.stream.IntStream.rangeClosed(1, 16).mapToObj(menu::getSlot)
                .filter(slot -> slot.hasItem() && slot.getItem().is(net.minecraft.world.item.Items.STONE))
                .mapToInt(slot -> slot.getItem().getCount()).sum();
        int inventoryStone = player.getInventory().items.stream()
                .filter(stack -> stack.is(net.minecraft.world.item.Items.STONE)).mapToInt(ItemStack::getCount).sum();
        int droppedStone = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new net.minecraft.world.phys.AABB(tablePos).inflate(4))
                .stream().filter(entity -> entity.getItem().is(net.minecraft.world.item.Items.STONE))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        boolean inventoryFull = player.getInventory().items.stream().allMatch(stack -> stack.is(net.minecraft.world.item.Items.DIAMOND)
                && stack.getCount() == 64);
        int totalStone = gridStone + inventoryStone + droppedStone;
        helper.assertTrue(inventoryFull && totalStone == 3,
                "existing grid items must remain conserved when placement is requested with a full inventory; inventoryFull="
                        + inventoryFull + " gridStone=" + gridStone + " inventoryStone=" + inventoryStone
                        + " droppedStone=" + droppedStone + " totalStone=" + totalStone);
        helper.succeed();
    }

    private static void assertRecipePlacement(GameTestHelper helper, String id, boolean shift) {
        ServerPlayer player = withSavedHunterSkills(helper, "weapon_table");
        ResourceLocation recipeId = new ResourceLocation("vampirism", "weapontable/" + id);
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(recipeId).orElse(null);
        if (recipe == null) {
            helper.fail("registered recipe missing: " + recipeId);
            return;
        }
        player.awardRecipes(java.util.List.of(recipe));
        Map<Item, Integer> needed = ingredientCounts(recipe);
        installIngredients(player.getInventory(), recipe);
        PlacementResult placement = requestPlacement(helper, player, id, shift);
        int gridSlots = countGridSlots(placement.menu());
        int gridItems = countGridItems(placement.menu());
        int expected = needed.values().stream().mapToInt(Integer::intValue).sum();
        boolean conserved = needed.entrySet().stream().allMatch(entry ->
                countItemAcross(player.getInventory(), placement.menu(), entry.getKey()) == entry.getValue());
        boolean nbtIngredientPreserved = !id.equals("crossbow_arrow_teleport")
                || java.util.stream.IntStream.rangeClosed(1, 16).mapToObj(placement.menu()::getSlot)
                .filter(slot -> slot.hasItem() && slot.getItem().is(de.teamlapen.vampirism.core.ModItems.OIL_BOTTLE))
                .anyMatch(slot -> slot.getItem().getTag() != null && slot.getItem().getTag().contains("oil"));
        helper.assertTrue(placement.placed() && gridSlots == expected && gridItems == expected && conserved && nbtIngredientPreserved,
                "production placement handler should place every ingredient exactly once for " + id + " shift=" + shift
                        + " expected=" + expected + " gridSlots=" + gridSlots + " gridItems=" + gridItems
                        + " conserved=" + conserved + " nbtIngredientPreserved=" + nbtIngredientPreserved);
        helper.succeed();
    }

    private static PlacementResult requestPlacement(GameTestHelper helper, ServerPlayer player, String id, boolean shift) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState()
                .setValue(WeaponTableBlock.LAVA, WeaponTableBlock.MAX_LAVA));
        player.setPos(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        WeaponTableMenu menu = createMenu(helper, player);
        Recipe<?> recipe = helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("vampirism", "weapontable/" + id)).orElse(null);
        if (recipe == null) {
            return new PlacementResult(false, menu);
        }
        menu.handlePlacement(shift, recipe, player);
        return new PlacementResult(countGridSlots(menu) > 0, menu);
    }

    private static WeaponTableMenu createMenu(GameTestHelper helper, ServerPlayer player) {
        BlockPos tablePos = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(BlockPos.ZERO, ModBlocks.WEAPON_TABLE.defaultBlockState()
                .setValue(WeaponTableBlock.LAVA, WeaponTableBlock.MAX_LAVA));
        player.setPos(tablePos.getX() + 0.5D, tablePos.getY() + 1.0D, tablePos.getZ() + 0.5D);
        WeaponTableMenu menu = new WeaponTableMenu(77, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), tablePos));
        player.containerMenu = menu;
        return menu;
    }

    private static Map<Item, Integer> ingredientCounts(Recipe<?> recipe) {
        Map<Item, Integer> needed = new LinkedHashMap<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            ItemStack[] choices = ingredient.getItems();
            if (choices.length > 0) {
                needed.merge(choices[0].getItem(), 1, Integer::sum);
            }
        }
        return needed;
    }

    private static void installIngredients(Inventory inventory, Recipe<?> recipe) {
        Map<Item, ItemStack> needed = new LinkedHashMap<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            ItemStack[] choices = ingredient.getItems();
            if (choices.length == 0) {
                continue;
            }
            ItemStack required = choices[0].copy();
            ItemStack existing = needed.get(required.getItem());
            if (existing == null) {
                required.setCount(1);
                needed.put(required.getItem(), required);
            } else {
                existing.grow(1);
            }
        }
        int slot = 0;
        for (ItemStack required : needed.values()) {
            inventory.items.set(slot++, required);
        }
        inventory.setChanged();
    }

    private static ServerPlayer withSavedHunterSkills(GameTestHelper helper, String... skillIds) {
        return withSavedFactionSkills(helper, VReference.HUNTER_FACTION, skillIds);
    }

    private static ServerPlayer withSavedVampireFactionAndHunterSkill(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        ServerGamePacketListenerImpl connection = player.connection;
        player.connection = null;
        boolean factionSet = VampirismComponentKeys.FACTION_HANDLER.get(player)
                .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1);
        HunterPlayer hunter = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(player);
        disableHunterSkills(hunter);
        loadSavedSkills(hunter, "weapon_table");
        player.connection = connection;
        if (!factionSet) {
            helper.fail("test fixture could not assign Vampire faction");
        }
        return player;
    }

    private static ServerPlayer withSavedFactionSkills(GameTestHelper helper,
                                                        de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction,
                                                        String... skillIds) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        ServerGamePacketListenerImpl connection = player.connection;
        player.connection = null;
        boolean factionSet = VampirismComponentKeys.FACTION_HANDLER.get(player).setFactionAndLevel(faction, 1);
        HunterPlayer hunter = (HunterPlayer) VampirismComponentKeys.HUNTER_PLAYER.get(player);
        disableHunterSkills(hunter);
        loadSavedSkills(hunter, skillIds);
        player.connection = connection;
        if (!factionSet) {
            helper.fail("test fixture could not assign requested faction " + faction.getID());
        }
        return player;
    }

    private static void disableHunterSkills(HunterPlayer hunter) {
        for (ISkill<IHunterPlayer> skill : VampirismAPI.skillManager().getSkillsForFaction(VReference.HUNTER_FACTION)) {
            hunter.getSkillHandler().disableSkill(skill);
        }
    }

    private static void loadSavedSkills(HunterPlayer hunter, String... skillIds) {
        CompoundTag savedSkills = new CompoundTag();
        for (String skillId : skillIds) {
            savedSkills.putBoolean("vampirism:" + skillId, true);
        }
        CompoundTag savedPlayerData = new CompoundTag();
        savedPlayerData.put("skills", savedSkills);
        hunter.readFromNbt(savedPlayerData);
    }

    private static int countWeaponTableRecipes(GameTestHelper helper) {
        return (int) helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(WeaponTableRecipeBookPolicy::isWeaponTableRecipe).count();
    }

    private static int countKnownWeaponTableRecipes(GameTestHelper helper, ServerPlayer player) {
        return (int) helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(WeaponTableRecipeBookPolicy::isWeaponTableRecipe)
                .filter(player.getRecipeBook()::contains).count();
    }

    private static int countVisibleWhenUnfiltered(GameTestHelper helper, ServerPlayer player) {
        IHunterPlayer hunter = VampirismComponentKeys.HUNTER_PLAYER.get(player);
        return (int) helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(WeaponTableRecipeBookPolicy::isWeaponTableRecipe)
                .filter(player.getRecipeBook()::contains)
                .filter(recipe -> recipe instanceof IWeaponTableRecipe weaponRecipe
                        && java.util.Arrays.stream(weaponRecipe.getRequiredSkills())
                        .allMatch(hunter.getSkillHandler()::isSkillEnabled))
                .filter(recipe -> !recipe.isSpecial() && !recipe.isIncomplete()
                        && recipe.canCraftInDimensions(4, 4))
                .count();
    }

    private static String describeVisibilityExclusions(GameTestHelper helper, ServerPlayer player) {
        IHunterPlayer hunter = VampirismComponentKeys.HUNTER_PLAYER.get(player);
        return helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(WeaponTableRecipeBookPolicy::isWeaponTableRecipe)
                .filter(recipe -> !player.getRecipeBook().contains(recipe)
                        || !(recipe instanceof IWeaponTableRecipe weaponRecipe)
                        || java.util.Arrays.stream(((IWeaponTableRecipe) recipe).getRequiredSkills())
                        .anyMatch(skill -> !hunter.getSkillHandler().isSkillEnabled(skill))
                        || recipe.isSpecial() || recipe.isIncomplete() || !recipe.canCraftInDimensions(4, 4))
                .map(recipe -> recipe.getId() + "[known=" + player.getRecipeBook().contains(recipe)
                        + ",skills=" + (recipe instanceof IWeaponTableRecipe weaponRecipe
                        ? java.util.Arrays.stream(weaponRecipe.getRequiredSkills())
                        .map(skill -> RegUtil.id(skill) + ":" + hunter.getSkillHandler().isSkillEnabled(skill)).toList()
                        : "not_iwt") + ",special=" + recipe.isSpecial() + ",incomplete=" + recipe.isIncomplete()
                        + ",fits=" + recipe.canCraftInDimensions(4, 4) + "]")
                .toList().toString();
    }

    private static int countGridSlots(WeaponTableMenu menu) {
        return (int) java.util.stream.IntStream.rangeClosed(1, 16)
                .mapToObj(menu::getSlot).filter(slot -> slot.hasItem()).count();
    }

    private static int countGridItems(WeaponTableMenu menu) {
        return java.util.stream.IntStream.rangeClosed(1, 16)
                .mapToObj(menu::getSlot).filter(slot -> slot.hasItem())
                .mapToInt(slot -> slot.getItem().getCount()).sum();
    }

    private static List<Integer> captureOccupiedSlots(Recipe<?> recipe) {
        List<Integer> occupiedSlots = new ArrayList<>();
        PlaceRecipe<Ingredient> capture = new PlaceRecipe<>() {
            @Override
            public void addItemToSlot(Iterator<Ingredient> ingredients, int slotIndex, int x, int y, int occupied) {
                if (!ingredients.next().isEmpty()) {
                    occupiedSlots.add(slotIndex);
                }
            }
        };
        capture.placeRecipe(4, 4, WeaponTableRecipeBookPolicy.RESULT_SLOT, recipe,
                recipe.getIngredients().iterator(), 0);
        return occupiedSlots;
    }

    private static Recipe<?> syntheticShapedRecipe(int width, int height) {
        NonNullList<Ingredient> ingredients = NonNullList.withSize(width * height, Ingredient.EMPTY);
        ingredients.replaceAll(ignored -> Ingredient.of(net.minecraft.world.item.Items.STICK));
        return new ShapedRecipe(new ResourceLocation("vampirism", "test_shape_" + width + "x" + height), "",
                CraftingBookCategory.MISC, width, height, ingredients,
                new ItemStack(net.minecraft.world.item.Items.STONE), true);
    }

    private static JsonObject readRecipeJson(ResourceLocation id) throws Exception {
        String resource = "data/" + id.getNamespace() + "/recipes/" + id.getPath() + ".json";
        try (java.io.InputStream stream = WeaponTableRecipeBookGameTest.class.getClassLoader()
                .getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("missing classpath recipe resource " + resource);
            }
            try (java.io.InputStreamReader reader = new java.io.InputStreamReader(stream,
                    java.nio.charset.StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static PatternGeometry expectedGeometryFromJson(JsonArray rawPattern) {
        List<String> rows = new ArrayList<>();
        for (int row = 0; row < rawPattern.size(); row++) {
            rows.add(rawPattern.get(row).getAsString());
        }
        int firstRow = 0;
        int lastRow = rows.size() - 1;
        while (firstRow <= lastRow && rows.get(firstRow).isBlank()) firstRow++;
        while (lastRow >= firstRow && rows.get(lastRow).isBlank()) lastRow--;
        int firstColumn = Integer.MAX_VALUE;
        int lastColumn = -1;
        for (int row = firstRow; row <= lastRow; row++) {
            for (int column = 0; column < rows.get(row).length(); column++) {
                if (rows.get(row).charAt(column) != ' ') {
                    firstColumn = Math.min(firstColumn, column);
                    lastColumn = Math.max(lastColumn, column);
                }
            }
        }
        int width = lastColumn - firstColumn + 1;
        int height = lastRow - firstRow + 1;
        int xOffset = width < 4.0F / 2.0F ? (int) Math.floor(4.0F / 2.0F - width / 2.0F) : 0;
        int yOffset = height < 4.0F / 2.0F ? (int) Math.floor(4.0F / 2.0F - height / 2.0F) : 0;
        List<Integer> menuSlots = new ArrayList<>();
        for (int row = firstRow; row <= lastRow; row++) {
            for (int column = firstColumn; column <= lastColumn; column++) {
                if (rows.get(row).charAt(column) != ' ') {
                    menuSlots.add(WeaponTableRecipeBookPolicy.FIRST_GRID_SLOT
                            + (yOffset + row - firstRow) * 4 + xOffset + column - firstColumn);
                }
            }
        }
        return new PatternGeometry(width, height, menuSlots);
    }

    private static String describeGrid(WeaponTableMenu menu) {
        return java.util.stream.IntStream.rangeClosed(1, 16)
                .mapToObj(index -> menu.getSlot(index).hasItem()
                        ? index + "=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                        menu.getSlot(index).getItem().getItem())
                        : index + "=.")
                .toList().toString();
    }

    private static int countItemAcross(Inventory inventory, WeaponTableMenu menu, Item item) {
        int inventoryCount = inventory.items.stream().filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount).sum();
        if (menu == null) {
            return inventoryCount;
        }
        int gridCount = java.util.stream.IntStream.rangeClosed(1, 16).mapToObj(menu::getSlot)
                .filter(slot -> slot.hasItem() && slot.getItem().is(item))
                .mapToInt(slot -> slot.getItem().getCount()).sum();
        return inventoryCount + gridCount;
    }

    private static boolean hasRecipe(GameTestHelper helper, ServerPlayer player, String id) {
        Recipe<?> recipe = helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("vampirism", "weapontable/" + id)).orElse(null);
        return recipe != null && player.getRecipeBook().contains(recipe);
    }

    private record PlacementResult(boolean placed, WeaponTableMenu menu) {
    }

    private record PatternGeometry(int width, int height, List<Integer> menuSlots) {
    }
}
