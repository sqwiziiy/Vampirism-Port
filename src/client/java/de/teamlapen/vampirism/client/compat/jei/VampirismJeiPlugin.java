package de.teamlapen.vampirism.client.compat.jei;

import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.api.items.IOilItem;
import de.teamlapen.vampirism.api.items.ExtendedPotionMix;
import de.teamlapen.vampirism.api.items.oil.IApplicableOil;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.items.BlessableItem;
import de.teamlapen.vampirism.inventory.AlchemicalCauldronMenu;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import de.teamlapen.vampirism.entity.player.tasks.reward.ItemReward;
import de.teamlapen.vampirism.api.entity.player.task.Task;
import de.teamlapen.vampirism.util.OilUtils;
import de.teamlapen.vampirism.util.RegUtil;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

/** Optional JEI integration. This class is discovered through Fabric's jei_mod_plugin entrypoint. */
@JeiPlugin
public final class VampirismJeiPlugin implements IModPlugin {
    public static final RecipeType<IWeaponTableRecipe> WEAPON_TABLE = RecipeType.create("vampirism", "hunter_weapon", IWeaponTableRecipe.class);
    public static final RecipeType<de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe> ALCHEMICAL_CAULDRON = RecipeType.create("vampirism", "alchemical_cauldron", de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe.class);
    public static final RecipeType<Task> TASK = RecipeType.create("vampirism", "task", Task.class);
    public static final RecipeType<BlessableItem.Recipe> BLESSING = RecipeType.create("vampirism", "blessing", BlessableItem.Recipe.class);
    public static final RecipeType<JeiPotionMix> POTION = RecipeType.create("vampirism", "potion", JeiPotionMix.class);
    public static final RecipeType<de.teamlapen.vampirism.recipes.AlchemyTableRecipe> ALCHEMY_TABLE = RecipeType.create("vampirism", "alchemy_table", de.teamlapen.vampirism.recipes.AlchemyTableRecipe.class);

    @Override
    public @NotNull ResourceLocation getPluginUid() {
        return new ResourceLocation(REFERENCE.MODID, "plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var helper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new VampirismJeiCategories.Cauldron(helper),
                new VampirismJeiCategories.WeaponTable(helper),
                new VampirismJeiCategories.TaskRewards(helper),
                new VampirismJeiCategories.PotionTable(helper),
                new VampirismJeiCategories.AlchemyTable(helper),
                new VampirismJeiCategories.Blessing(helper));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(de.teamlapen.vampirism.client.gui.screens.AlchemicalCauldronScreen.class, 80, 34, 20, 15, ALCHEMICAL_CAULDRON);
        registration.addRecipeClickArea(de.teamlapen.vampirism.client.gui.screens.WeaponTableScreen.class, 114, 46, 20, 15, WEAPON_TABLE);
        registration.addRecipeClickArea(de.teamlapen.vampirism.client.gui.screens.PotionTableScreen.class, 145, 17, 9, 28, POTION);
        registration.addRecipeClickArea(de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen.class, 73, 57, 28, 8, ALCHEMY_TABLE);
        registration.addRecipeClickArea(de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen.class, 104, 36, 32, 32, ALCHEMY_TABLE);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(AlchemicalCauldronMenu.class, ModMenus.ALCHEMICAL_CAULDRON,
                ALCHEMICAL_CAULDRON, 0, 2, 4, 36);
        registration.addRecipeTransferHandler(AlchemicalCauldronMenu.class, ModMenus.ALCHEMICAL_CAULDRON,
                RecipeTypes.FUELING, 3, 1, 4, 36);
        registration.addRecipeTransferHandler(WeaponTableMenu.class, ModMenus.WEAPON_TABLE,
                WEAPON_TABLE, 1, 16, 17, 36);
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(ModItems.OIL_BOTTLE, (stack, context) -> {
            if (!(stack.getItem() instanceof IOilItem oilItem)) {
                return IIngredientSubtypeInterpreter.NONE;
            }
            return RegUtil.id(oilItem.getOil(stack)).toString();
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var manager = level.getRecipeManager();
        registration.addRecipes(ALCHEMICAL_CAULDRON, manager.getAllRecipesFor(ModRecipes.ALCHEMICAL_CAULDRON_TYPE));
        registration.addRecipes(WEAPON_TABLE, manager.getAllRecipesFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE));
        registration.addRecipes(ALCHEMY_TABLE, manager.getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE));
        registration.addRecipes(TASK, level.registryAccess().registryOrThrow(VampirismRegistries.TASK_ID).stream()
                .filter(task -> task.getReward() instanceof ItemReward).toList());
        registration.addRecipes(POTION, VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream()
                .map(JeiPotionMix::createFromMix)
                .flatMap(java.util.Collection::stream)
                .toList());
        registration.addRecipes(RecipeTypes.BREWING, createHolyWaterBrewingRecipes(registration.getVanillaRecipeFactory()));
        registration.addRecipes(BLESSING, BlessableItem.getBlessableRecipes());
        registration.addRecipes(RecipeTypes.ANVIL, getRepairRecipes(registration.getVanillaRecipeFactory()));

        List<ShapelessRecipe> applicableOilRecipes = getApplicableOilRecipes();
        registration.addRecipes(RecipeTypes.CRAFTING, new ArrayList<CraftingRecipe>(applicableOilRecipes));
        registration.addRecipes(RecipeTypes.CRAFTING, new ArrayList<CraftingRecipe>(getCleanOilRecipes(applicableOilRecipes)));
    }

    private static List<IJeiBrewingRecipe> createHolyWaterBrewingRecipes(IVanillaRecipeFactory factory) {
        List<IJeiBrewingRecipe> recipes = new ArrayList<>(4);
        recipes.add(factory.createBrewingRecipe(
                List.of(new ItemStack(ModItems.PURE_SALT)),
                List.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER)),
                new ItemStack(ModItems.PURE_SALT_WATER),
                new ResourceLocation(REFERENCE.MODID, "pure_salt_water_brewing")));

        Item[] holyWater = {ModItems.HOLY_WATER_BOTTLE_NORMAL, ModItems.HOLY_WATER_BOTTLE_ENHANCED,
                ModItems.HOLY_WATER_BOTTLE_ULTIMATE};
        Item[] splashHolyWater = {ModItems.HOLY_WATER_SPLASH_BOTTLE_NORMAL, ModItems.HOLY_WATER_SPLASH_BOTTLE_ENHANCED,
                ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE};
        String[] tiers = {"normal", "enhanced", "ultimate"};
        for (int i = 0; i < holyWater.length; i++) {
            recipes.add(factory.createBrewingRecipe(
                    List.of(new ItemStack(Items.GUNPOWDER)),
                    List.of(new ItemStack(holyWater[i])),
                    new ItemStack(splashHolyWater[i]),
                    new ResourceLocation(REFERENCE.MODID, "holy_water_splash_" + tiers[i])));
        }
        return recipes;
    }

    private static List<ShapelessRecipe> getApplicableOilRecipes() {
        List<ShapelessRecipe> recipes = new ArrayList<>();
        StreamSupport.stream(VampirismRegistries.OILS.get().spliterator(), false)
                .filter(IApplicableOil.class::isInstance)
                .map(IApplicableOil.class::cast)
                .forEach(oil -> StreamSupport.stream(BuiltInRegistries.ITEM.spliterator(), false)
                        .map(Item::getDefaultInstance)
                        .filter(stack -> !(stack.getItem() instanceof IFactionExclusiveItem factionItem)
                                || factionItem.getExclusiveFaction(stack) == de.teamlapen.vampirism.api.VReference.HUNTER_FACTION)
                        .filter(oil::canBeApplied)
                        .forEach(stack -> {
                            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                            ResourceLocation recipeId = syntheticId(RegUtil.id(oil) + "_" + itemId);
                            ItemStack result = OilUtils.setAppliedOil(stack.copy(), oil);
                            ItemStack oilBottle = OilUtils.setOil(new ItemStack(ModItems.OIL_BOTTLE), oil);
                            recipes.add(new ShapelessRecipe(recipeId, "", CraftingBookCategory.EQUIPMENT, result,
                                    NonNullList.of(Ingredient.EMPTY, Ingredient.of(stack), Ingredient.of(oilBottle))));
                        }));
        return recipes;
    }

    private static List<ShapelessRecipe> getCleanOilRecipes(List<ShapelessRecipe> applicableOilRecipes) {
        List<ShapelessRecipe> recipes = new ArrayList<>(applicableOilRecipes.size());
        for (ShapelessRecipe applied : applicableOilRecipes) {
            ItemStack appliedItem = applied.getResultItem(Minecraft.getInstance().level.registryAccess());
            Optional<de.teamlapen.vampirism.api.items.oil.IApplicableOil> oil = OilUtils.getAppliedOil(appliedItem);
            if (oil.isEmpty()) continue;
            String path = "clean_" + RegUtil.id(oil.get()) + "_from_" + BuiltInRegistries.ITEM.getKey(appliedItem.getItem());
            recipes.add(new ShapelessRecipe(syntheticId(path), "", CraftingBookCategory.EQUIPMENT,
                    OilUtils.removeAppliedOil(appliedItem.copy()),
                    NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.PAPER), Ingredient.of(appliedItem))));
        }
        return recipes;
    }

    private static ResourceLocation syntheticId(String path) {
        return new ResourceLocation(REFERENCE.MODID, path.replace(':', '_'));
    }

    private static List<IJeiAnvilRecipe> getRepairRecipes(IVanillaRecipeFactory factory) {
        List<IJeiAnvilRecipe> recipes = new ArrayList<>();
        addRepairItems(factory, recipes, List.of(
                ModItems.HUNTER_AXE_NORMAL, ModItems.HUNTER_AXE_ENHANCED, ModItems.HUNTER_AXE_ULTIMATE,
                ModItems.HEART_SEEKER_NORMAL, ModItems.HEART_SEEKER_ENHANCED, ModItems.HEART_SEEKER_ULTIMATE,
                ModItems.HEART_STRIKER_NORMAL, ModItems.HEART_STRIKER_ENHANCED, ModItems.HEART_STRIKER_ULTIMATE),
                item -> item instanceof TieredItem tiered ? tiered.getTier().getRepairIngredient() : Ingredient.EMPTY);
        addRepairItems(factory, recipes, List.of(
                ModItems.HUNTER_COAT_CHEST_NORMAL, ModItems.HUNTER_COAT_CHEST_ENHANCED, ModItems.HUNTER_COAT_CHEST_ULTIMATE,
                ModItems.HUNTER_COAT_HEAD_NORMAL, ModItems.HUNTER_COAT_HEAD_ENHANCED, ModItems.HUNTER_COAT_HEAD_ULTIMATE,
                ModItems.HUNTER_COAT_LEGS_NORMAL, ModItems.HUNTER_COAT_LEGS_ENHANCED, ModItems.HUNTER_COAT_LEGS_ULTIMATE,
                ModItems.HUNTER_COAT_FEET_NORMAL, ModItems.HUNTER_COAT_FEET_ENHANCED, ModItems.HUNTER_COAT_FEET_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_CHEST_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_CHEST_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_CHEST_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_HEAD_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_HEAD_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_LEGS_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_LEGS_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_FEET_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_FEET_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_FEET_ULTIMATE,
                ModItems.VAMPIRE_CLOTHING_CROWN, ModItems.VAMPIRE_CLOTHING_HAT, ModItems.VAMPIRE_CLOTHING_LEGS,
                ModItems.VAMPIRE_CLOTHING_BOOTS, ModItems.VAMPIRE_CLOAK_RED_BLACK, ModItems.VAMPIRE_CLOAK_BLACK_RED,
                ModItems.VAMPIRE_CLOAK_BLACK_WHITE, ModItems.VAMPIRE_CLOAK_WHITE_BLACK, ModItems.VAMPIRE_CLOAK_BLACK_BLUE),
                item -> item instanceof ArmorItem armor ? armor.getMaterial().getRepairIngredient() : Ingredient.EMPTY);
        addRepairItems(factory, recipes, List.of(ModItems.BASIC_CROSSBOW, ModItems.BASIC_DOUBLE_CROSSBOW,
                ModItems.ENHANCED_CROSSBOW, ModItems.ENHANCED_DOUBLE_CROSSBOW), item -> Ingredient.of(Items.STRING));
        addRepairItems(factory, recipes, List.of(ModItems.BASIC_TECH_CROSSBOW, ModItems.ENHANCED_TECH_CROSSBOW), item -> Ingredient.of(Items.IRON_INGOT));
        return recipes;
    }

    private static void addRepairItems(IVanillaRecipeFactory factory, List<IJeiAnvilRecipe> recipes,
                                       List<Item> items, java.util.function.Function<Item, Ingredient> repairIngredient) {
        for (Item item : items) {
            ItemStack quarter = new ItemStack(item);
            quarter.setDamageValue(quarter.getMaxDamage() * 3 / 4);
            ItemStack half = new ItemStack(item);
            half.setDamageValue(half.getMaxDamage() / 2);
            recipes.add(factory.createAnvilRecipe(List.of(quarter), List.of(quarter), List.of(half)));

            Ingredient repair = repairIngredient.apply(item);
            if (repair != Ingredient.EMPTY && repair.getItems().length > 0) {
                ItemStack damaged = new ItemStack(item);
                damaged.setDamageValue(damaged.getMaxDamage());
                List<ItemStack> repairMaterials = List.of(repair.getItems());
                recipes.add(factory.createAnvilRecipe(List.of(damaged), repairMaterials, List.of(quarter)));
            }
        }
    }
}
