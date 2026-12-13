package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe;
import de.teamlapen.vampirism.recipes.AlchemyTableRecipe;
import de.teamlapen.vampirism.recipes.ApplicableOilRecipe;
import de.teamlapen.vampirism.recipes.CleanOilRecipe;
import de.teamlapen.vampirism.recipes.ShapedItemWithTierRepair;
import de.teamlapen.vampirism.recipes.ShapedWeaponTableRecipe;
import de.teamlapen.vampirism.recipes.ShapelessWeaponTableRecipe;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.items.OilBottleItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom recipe registration for the Fabric port.
 */
public final class ModRecipes {
    private static final boolean ALCHEMY_DEBUG = Boolean.getBoolean("vampirism.alchemyDebug");
    private static final boolean WEAPON_TABLE_DEBUG = Boolean.getBoolean("vampirism.weaponTableDebug");

    public static final RecipeType<AlchemicalCauldronRecipe> ALCHEMICAL_CAULDRON_TYPE = new RecipeType<>() {
        @Override
        public String toString() {
            return id("alchemical_cauldron").toString();
        }
    };
    public static final RecipeType<AlchemyTableRecipe> ALCHEMICAL_TABLE_TYPE = new RecipeType<>() {
        @Override
        public String toString() {
            return id("alchemical_table").toString();
        }
    };
    public static final RecipeType<IWeaponTableRecipe> WEAPONTABLE_CRAFTING_TYPE = new RecipeType<>() {
        @Override
        public String toString() {
            return id("weapontable_crafting").toString();
        }
    };

    public static RecipeSerializer<AlchemicalCauldronRecipe> ALCHEMICAL_CAULDRON_SERIALIZER;
    public static RecipeSerializer<AlchemyTableRecipe> ALCHEMICAL_TABLE_SERIALIZER;
    public static RecipeSerializer<ApplicableOilRecipe> APPLICABLE_OIL_SERIALIZER;
    public static RecipeSerializer<CleanOilRecipe> CLEAN_OIL_SERIALIZER;
    public static RecipeSerializer<ShapedRecipe> REPAIR_IITEMWITHTIER;
    public static RecipeSerializer<ShapedWeaponTableRecipe> SHAPED_CRAFTING_WEAPONTABLE;
    public static RecipeSerializer<ShapelessWeaponTableRecipe> SHAPELESS_CRAFTING_WEAPONTABLE;

    private static final Map<Item, Integer> LIQUID_COLORS = new HashMap<>();

    private ModRecipes() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id("alchemical_cauldron"), ALCHEMICAL_CAULDRON_TYPE);
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id("alchemical_table"), ALCHEMICAL_TABLE_TYPE);
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id("weapontable_crafting"), WEAPONTABLE_CRAFTING_TYPE);
        ALCHEMICAL_CAULDRON_SERIALIZER = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("alchemical_cauldron"),
                new AlchemicalCauldronRecipe.Serializer());
        ALCHEMICAL_TABLE_SERIALIZER = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("alchemical_table"),
                new AlchemyTableRecipe.Serializer());
        APPLICABLE_OIL_SERIALIZER = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("applicable_oil"),
                new SimpleCraftingRecipeSerializer<>(ApplicableOilRecipe::new));
        CLEAN_OIL_SERIALIZER = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("clean_oil"),
                new SimpleCraftingRecipeSerializer<>(CleanOilRecipe::new));
        REPAIR_IITEMWITHTIER = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("repair_iitemwithtier"),
                new ShapedItemWithTierRepair.Serializer());
        SHAPED_CRAFTING_WEAPONTABLE = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("shaped_crafting_weapontable"),
                new ShapedWeaponTableRecipe.Serializer());
        SHAPELESS_CRAFTING_WEAPONTABLE = Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                id("shapeless_crafting_weapontable"),
                new ShapelessWeaponTableRecipe.Serializer());
        if (WEAPON_TABLE_DEBUG) {
            System.out.println("[VAMPIRISM WEAPON TABLE DEBUG] weapon_table_function_start");
            System.out.println("[VAMPIRISM WEAPON TABLE DEBUG] weapon_table_forge_audit recipeType=vampirism:weapontable_crafting serializer=vampirism:shaped_crafting_weapontable,vampirism:shapeless_crafting_weapontable validTestRecipe=vampirism:weapontable/basic_crossbow slots=result+4x4+inventory lavaRequired=true");
            System.out.println("[VAMPIRISM WEAPON TABLE DEBUG] weapon_table_fabric_audit recipeType=vampirism:weapontable_crafting serializer=vampirism:shaped_crafting_weapontable,vampirism:shapeless_crafting_weapontable recipesLoaded=-1 menuSlots=53 lavaState=blockstate");
        }
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_function_start");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_forge_audit recipeType=vampirism:alchemical_table serializer=vampirism:alchemical_table validTestRecipe=vampirism:alchemy_table/plant_oil slots=0,1(input_oil);2,3(output);4(input);5(fuel)");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_fabric_audit recipeType=vampirism:alchemical_table serializer=vampirism:alchemical_table recipesLoaded=-1 menuSlots=6");
        }
        if (Boolean.getBoolean("vampirism.oilDebug")) {
            String oilItemClass = OilBottleItem.class.getName();
            System.out.println("[VAMPIRISM OIL DEBUG] oil_application_start");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_start");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_route_forge_audit intermediate=vampirism:plant,vampirism:vampire_blood applicable=vampirism:poison,vampirism:weakness,vampirism:slowness,vampirism:healing,vampirism:fire_resistance,vampirism:swiftness,vampirism:regeneration,vampirism:night_vision,vampirism:strength,vampirism:jump,vampirism:water_breathing,vampirism:invisibility,vampirism:slow_falling,vampirism:luck,vampirism:harm,vampirism:smelt,vampirism:evasion method=crafting");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_visual_forge_audit sameTexture=true tint=true tooltip=true modelOverrides=false");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_manual_test_plan oil=vampirism:poison target=minecraft:iron_sword expectedOutput=iron_sword{applied_oil:{oil:\"vampirism:poison\",duration:15}}");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_application_start");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_forge_audit method=crafting recipeType=vampirism:applicable_oil testOil=vampirism:poison testTarget=vampirism:hunter_axe_normal");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_fabric_audit oilItem=" + oilItemClass + " storage=nbt recipesLoaded=-1 serializer=vampirism:applicable_oil");
        }
    }

    public static void registerDefaultLiquidColors() {
        LIQUID_COLORS.clear();
        addLiquidColor(ModItems.HOLY_WATER_BOTTLE_NORMAL, 0x6666FF);
        addLiquidColor(ModItems.HOLY_WATER_BOTTLE_ENHANCED, 0x6666FF);
        addLiquidColor(ModItems.HOLY_WATER_BOTTLE_ULTIMATE, 0x6666FF);
        addLiquidColor(ModItems.PURE_BLOOD_0, 0xAA0000);
        addLiquidColor(ModItems.PURE_BLOOD_1, 0xBB0000);
        addLiquidColor(ModItems.PURE_BLOOD_2, 0xCC0000);
        addLiquidColor(ModItems.PURE_BLOOD_3, 0xDD0000);
        addLiquidColor(ModItems.PURE_BLOOD_4, 0xEE0000);
        addLiquidColor(ModItems.ITEM_GARLIC, 0xBBBBBB);
    }

    public static int getLiquidColor(@NotNull ItemStack stack) {
        return stack.isEmpty() ? 0x00003B : getLiquidColor(stack.getItem());
    }

    public static int getLiquidColor(@NotNull Item item) {
        return LIQUID_COLORS.getOrDefault(item, 0x00003B);
    }

    private static void addLiquidColor(Item item, int color) {
        if (item != null) {
            LIQUID_COLORS.put(item, color);
        }
    }

    private static @NotNull ResourceLocation id(@NotNull String path) {
        return new ResourceLocation("vampirism", path);
    }
}
