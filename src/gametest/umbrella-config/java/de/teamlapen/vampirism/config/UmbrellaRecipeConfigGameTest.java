package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.items.BloodBottleItem;
import de.teamlapen.vampirism.items.UmbrellaItem;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;

/** Checks recipes loaded by the actual server data reload against the early common config value. */
public final class UmbrellaRecipeConfigGameTest {
    private static final ResourceLocation UMBRELLA_RECIPE = new ResourceLocation("vampirism", "general/umbrella");
    private static final ResourceLocation BLOOD_BOTTLE_RECIPE = new ResourceLocation("vampirism", "vampire/blood_bottle");
    private static final ResourceLocation UMBRELLA_RECIPE_ADVANCEMENT = new ResourceLocation("vampirism", "recipes/misc/general/umbrella");
    private static final ResourceLocation UNCONDITIONAL_CONTROL = new ResourceLocation("vampirism", "hunter/stake");
    private static final TagKey<net.minecraft.world.item.Item> WOODEN_RODS = TagKey.create(
            Registries.ITEM, new ResourceLocation("c", "rods/wooden"));

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 80)
    public void umbrellaRecipeManagerFollowsCommonConfigAndMatchesForgeGrid(GameTestHelper helper) {
        var recipeManager = helper.getLevel().getServer().getRecipeManager();
        boolean enabled = VampirismConfig.COMMON.umbrella.get();
        boolean autoConvert = VampirismConfig.COMMON.autoConvertGlassBottles.get();
        var loadedUmbrella = recipeManager.byKey(UMBRELLA_RECIPE);
        helper.assertTrue(loadedUmbrella.isPresent() == enabled,
                "the server recipe manager must expose the umbrella only when the loaded common option is true; enabled="
                        + enabled + " loaded=" + loadedUmbrella.isPresent());
        helper.assertTrue(recipeManager.byKey(BLOOD_BOTTLE_RECIPE).isPresent() == !autoConvert,
                "the explicit blood bottle recipe is available exactly when automatic conversion is disabled");
        var umbrellaAdvancement = helper.getLevel().getServer().getAdvancements().getAdvancement(UMBRELLA_RECIPE_ADVANCEMENT);
        helper.assertTrue((umbrellaAdvancement != null) == enabled,
                "the recipe-book unlock advancement is gated by the same umbrella option");
        helper.assertTrue(recipeManager.byKey(UNCONDITIONAL_CONTROL).isPresent(),
                "unconditional Vampirism recipes remain loaded independently of the umbrella option");
        helper.assertTrue(Items.STICK.builtInRegistryHolder().is(WOODEN_RODS),
                "the actual wooden rod tag used by the umbrella JSON must include sticks");

        var player = helper.makeMockPlayer();
        UmbrellaItem umbrella = (UmbrellaItem) ModItems.UMBRELLA;
        var mainHandModifiers = umbrella.getAttributeModifiers(new ItemStack(ModItems.UMBRELLA), EquipmentSlot.MAINHAND);
        helper.assertTrue(mainHandModifiers.size() == 1, "umbrella must provide only its intended main-hand modifier");
        AttributeModifier speed = mainHandModifiers.get(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                .stream().findFirst().orElse(null);
        helper.assertTrue(speed != null && speed.getAmount() == -0.35D
                        && speed.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE,
                "umbrella main-hand slowdown must remain -0.35 MULTIPLY_BASE");
        helper.assertTrue(umbrella.getAttributeModifiers(new ItemStack(ModItems.UMBRELLA), EquipmentSlot.OFFHAND).isEmpty(),
                "umbrella must not apply its movement modifier from the offhand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.UMBRELLA));
        helper.assertTrue(UmbrellaItem.isHoldingUmbrella(player), "main-hand umbrella must satisfy the production sun-shield predicate");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.UMBRELLA));
        helper.assertTrue(!UmbrellaItem.isHoldingUmbrella(player), "off-hand umbrella must not satisfy the main-hand-only sun-shield predicate");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getInventory().setItem(5, new ItemStack(ModItems.UMBRELLA));
        helper.assertTrue(!UmbrellaItem.isHoldingUmbrella(player), "inventory umbrella must not satisfy the main-hand-only sun-shield predicate");

        ItemStack disabledConversionBottle = new ItemStack(ModItems.BLOOD_BOTTLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, disabledConversionBottle);
        VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
        BloodBottleItem.replaceEmptyBottleIfNeeded(disabledConversionBottle, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.BLOOD_BOTTLE),
                "disabled conversion must leave the empty blood bottle in the hand");
        ItemStack enabledConversionBottle = new ItemStack(ModItems.BLOOD_BOTTLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, enabledConversionBottle);
        VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
        BloodBottleItem.replaceEmptyBottleIfNeeded(enabledConversionBottle, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.GLASS_BOTTLE),
                "enabled conversion must replace one empty blood bottle with one glass bottle");

        ItemStack disabledDrinkBottle = new ItemStack(ModItems.BLOOD_BOTTLE);
        BloodBottleItem.setBlood(disabledDrinkBottle, VReference.FOOD_TO_FLUID_BLOOD);
        VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
        ItemStack disabledDrinkResult = ((BloodBottleItem) ModItems.BLOOD_BOTTLE)
                .finishUsingItem(disabledDrinkBottle, helper.getLevel(), player);
        helper.assertTrue(disabledDrinkResult.is(ModItems.BLOOD_BOTTLE) && BloodBottleItem.getBlood(disabledDrinkResult) == 0,
                "drinking the last unit with conversion disabled must preserve an empty blood bottle");

        ItemStack enabledDrinkBottle = new ItemStack(ModItems.BLOOD_BOTTLE);
        BloodBottleItem.setBlood(enabledDrinkBottle, VReference.FOOD_TO_FLUID_BLOOD);
        VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
        ItemStack enabledDrinkResult = ((BloodBottleItem) ModItems.BLOOD_BOTTLE)
                .finishUsingItem(enabledDrinkBottle, helper.getLevel(), player);
        helper.assertTrue(enabledDrinkResult.is(Items.GLASS_BOTTLE),
                "drinking the last unit with conversion enabled must return one glass bottle");
        VampirismConfig.COMMON.autoConvertGlassBottles.set(autoConvert);

        if (enabled) {
            CraftingMenu menu = new CraftingMenu(0, player.getInventory());
            CraftingContainer grid = new TransientCraftingContainer(menu, 3, 3);
            grid.setItem(0, new ItemStack(Items.WHITE_WOOL));
            grid.setItem(1, new ItemStack(Items.RED_WOOL));
            grid.setItem(2, new ItemStack(Items.BLACK_WOOL));
            grid.setItem(3, new ItemStack(de.teamlapen.vampirism.core.ModBlocks.VAMPIRE_ORCHID.asItem()));
            grid.setItem(4, new ItemStack(Items.STICK));
            grid.setItem(5, new ItemStack(de.teamlapen.vampirism.core.ModBlocks.VAMPIRE_ORCHID.asItem()));
            grid.setItem(7, new ItemStack(Items.STICK));
            CraftingRecipe matched = recipeManager.getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).orElse(null);
            helper.assertTrue(matched != null && matched.getId().equals(UMBRELLA_RECIPE)
                            && matched.matches(grid, helper.getLevel()),
                    "Forge-equivalent 3x3 grid with mixed wool, two sticks and two vampire orchids must match");
            ItemStack result = matched.assemble(grid, helper.getLevel().registryAccess());
            helper.assertTrue(result.is(ModItems.UMBRELLA) && result.getCount() == 1,
                    "enabled recipe must assemble exactly one registered umbrella");

            grid.setItem(0, ItemStack.EMPTY);
            grid.setItem(6, new ItemStack(Items.WHITE_WOOL));
            helper.assertTrue(!matched.matches(grid, helper.getLevel()),
                    "a shifted, incorrect pattern must not match the umbrella recipe");
        }
        if (!autoConvert) {
            CraftingMenu bloodBottleMenu = new CraftingMenu(1, player.getInventory());
            CraftingContainer bloodBottleGrid = new TransientCraftingContainer(bloodBottleMenu, 3, 3);
            bloodBottleGrid.setItem(0, new ItemStack(Items.GLASS));
            bloodBottleGrid.setItem(1, new ItemStack(Items.ROTTEN_FLESH));
            bloodBottleGrid.setItem(2, new ItemStack(Items.GLASS));
            bloodBottleGrid.setItem(4, new ItemStack(Items.GLASS));
            CraftingRecipe bloodBottleRecipe = recipeManager.getRecipeFor(RecipeType.CRAFTING, bloodBottleGrid, helper.getLevel()).orElse(null);
            helper.assertTrue(bloodBottleRecipe != null && bloodBottleRecipe.getId().equals(BLOOD_BOTTLE_RECIPE)
                            && bloodBottleRecipe.matches(bloodBottleGrid, helper.getLevel()),
                    "disabled automatic conversion must expose the actual conditional blood-bottle craft");
            ItemStack bottleResult = bloodBottleRecipe.assemble(bloodBottleGrid, helper.getLevel().registryAccess());
            helper.assertTrue(bottleResult.is(ModItems.BLOOD_BOTTLE) && bottleResult.getCount() == 1,
                    "the conditional craft must produce one registered blood bottle");
        }
        helper.succeed();
    }
}
