package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.items.AlchemicalFireItem;
import de.teamlapen.vampirism.items.ArmorOfSwiftnessItem;
import de.teamlapen.vampirism.items.BloodBottleItem;
import de.teamlapen.vampirism.items.BlessableItem;
import de.teamlapen.vampirism.items.CrucifixItem;
import de.teamlapen.vampirism.items.ColoredVampireClothingItem;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.items.FeedingAdapterItem;
import de.teamlapen.vampirism.items.GarlicBreadItem;
import de.teamlapen.vampirism.items.InjectionItem;
import de.teamlapen.vampirism.items.GarlicItem;
import de.teamlapen.vampirism.items.HeartSeekerItem;
import de.teamlapen.vampirism.items.HeartStrikerItem;
import de.teamlapen.vampirism.items.HolyWaterBottleItem;
import de.teamlapen.vampirism.items.HolyWaterSplashBottleItem;
import de.teamlapen.vampirism.items.HunterAxeItem;
import de.teamlapen.vampirism.items.HunterCoatItem;
import de.teamlapen.vampirism.items.HunterHatItem;
import de.teamlapen.vampirism.items.HunterIntelItem;
import de.teamlapen.vampirism.items.MinionUpgradeItem;
import de.teamlapen.vampirism.items.OblivionPotionItem;
import de.teamlapen.vampirism.items.OilBottleItem;
import de.teamlapen.vampirism.items.PitchforkItem;
import de.teamlapen.vampirism.items.PureBloodItem;
import de.teamlapen.vampirism.items.RefinementItem;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.items.PurifiedGarlicItem;
import de.teamlapen.vampirism.items.StakeItem;
import de.teamlapen.vampirism.items.TentItem;
import de.teamlapen.vampirism.items.VampireClothingItem;
import de.teamlapen.vampirism.items.VampireFangItem;
import de.teamlapen.vampirism.items.VampireBloodBottleItem;
import de.teamlapen.vampirism.items.VampireBookItem;
import de.teamlapen.vampirism.items.VampirismBoatItem;
import de.teamlapen.vampirism.items.VampirismFluidBucketItem;
import de.teamlapen.vampirism.items.VampirismItemBloodFoodItem;
import de.teamlapen.vampirism.items.UmbrellaItem;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.items.crossbow.ArrowContainer;
import de.teamlapen.vampirism.items.crossbow.BasicCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.DoubleCrossbowItem;
import de.teamlapen.vampirism.items.crossbow.HunterOnlyCrossbowStubItem;
import de.teamlapen.vampirism.items.crossbow.TechCrossbowItem;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.entity.IVampirismBoat;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;


/**
 * Item registration for Vampirism Fabric Port — Phase 11D: full item manifest.
 * Functional logic deferred; custom classes used only where already ported.
 */
public final class ModItems {
    // ── Spawn eggs ──────────────────────────────────────────────────────────────
    public static SpawnEggItem VAMPIRE_SPAWN_EGG;
    public static SpawnEggItem VAMPIRE_HUNTER_SPAWN_EGG;
    public static SpawnEggItem ADVANCED_VAMPIRE_SPAWN_EGG;
    public static SpawnEggItem ADVANCED_VAMPIRE_HUNTER_SPAWN_EGG;
    public static SpawnEggItem VAMPIRE_BARON_SPAWN_EGG;
    public static Item HUNTER_TRAINER_SPAWN_EGG;

    // ── Armor of Swiftness ───────────────────────────────────────────────────────
    public static Item ARMOR_OF_SWIFTNESS_CHEST_NORMAL;
    public static Item ARMOR_OF_SWIFTNESS_CHEST_ENHANCED;
    public static Item ARMOR_OF_SWIFTNESS_CHEST_ULTIMATE;
    public static Item ARMOR_OF_SWIFTNESS_FEET_NORMAL;
    public static Item ARMOR_OF_SWIFTNESS_FEET_ENHANCED;
    public static Item ARMOR_OF_SWIFTNESS_FEET_ULTIMATE;
    public static Item ARMOR_OF_SWIFTNESS_HEAD_NORMAL;
    public static Item ARMOR_OF_SWIFTNESS_HEAD_ENHANCED;
    public static Item ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE;
    public static Item ARMOR_OF_SWIFTNESS_LEGS_NORMAL;
    public static Item ARMOR_OF_SWIFTNESS_LEGS_ENHANCED;
    public static Item ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE;

    // ── Crossbows ────────────────────────────────────────────────────────────────
    public static BasicCrossbowItem BASIC_CROSSBOW;
    public static Item BASIC_DOUBLE_CROSSBOW;
    public static TechCrossbowItem BASIC_TECH_CROSSBOW;
    public static Item ENHANCED_CROSSBOW;
    public static Item ENHANCED_DOUBLE_CROSSBOW;
    public static TechCrossbowItem ENHANCED_TECH_CROSSBOW;

    // ── Crossbow arrows ─────────────────────────────────────────────────────────
    public static CrossbowArrowItem CROSSBOW_ARROW_NORMAL;
    public static CrossbowArrowItem CROSSBOW_ARROW_SPITFIRE;
    public static CrossbowArrowItem CROSSBOW_ARROW_VAMPIRE_KILLER;
    public static CrossbowArrowItem CROSSBOW_ARROW_TELEPORT;
    public static ArrowContainer TECH_CROSSBOW_AMMO_PACKAGE;

    // ── Blood items ──────────────────────────────────────────────────────────────
    public static BloodBottleItem BLOOD_BOTTLE;
    public static Item BLOOD_BUCKET;
    public static Item BLOOD_INFUSED_IRON_INGOT;
    public static Item BLOOD_INFUSED_ENHANCED_IRON_INGOT;
    public static Item IMPURE_BLOOD_BUCKET;

    // ── Garlic items ─────────────────────────────────────────────────────────────
    public static Item ITEM_GARLIC;
    public static Item GARLIC_BREAD;
    public static Item GARLIC_DIFFUSER_CORE;
    public static Item GARLIC_DIFFUSER_CORE_IMPROVED;
    public static Item GARLIC_FINDER;
    public static Item PURIFIED_GARLIC;
    public static Item PURE_SALT;
    public static Item PURE_SALT_WATER;

    // ── Heart weapons ────────────────────────────────────────────────────────────
    public static Item HEART_SEEKER_NORMAL;
    public static Item HEART_SEEKER_ENHANCED;
    public static Item HEART_SEEKER_ULTIMATE;
    public static Item HEART_STRIKER_NORMAL;
    public static Item HEART_STRIKER_ENHANCED;
    public static Item HEART_STRIKER_ULTIMATE;

    // ── Holy water ───────────────────────────────────────────────────────────────
    public static Item HOLY_WATER_BOTTLE_NORMAL;
    public static Item HOLY_WATER_BOTTLE_ENHANCED;
    public static Item HOLY_WATER_BOTTLE_ULTIMATE;
    public static Item HOLY_WATER_SPLASH_BOTTLE_NORMAL;
    public static Item HOLY_WATER_SPLASH_BOTTLE_ENHANCED;
    public static Item HOLY_WATER_SPLASH_BOTTLE_ULTIMATE;

    // ── Hunter axe ───────────────────────────────────────────────────────────────
    public static Item HUNTER_AXE_NORMAL;
    public static Item HUNTER_AXE_ENHANCED;
    public static Item HUNTER_AXE_ULTIMATE;

    // ── Hunter coat ──────────────────────────────────────────────────────────────
    public static Item HUNTER_COAT_CHEST_NORMAL;
    public static Item HUNTER_COAT_CHEST_ENHANCED;
    public static Item HUNTER_COAT_CHEST_ULTIMATE;
    public static Item HUNTER_COAT_FEET_NORMAL;
    public static Item HUNTER_COAT_FEET_ENHANCED;
    public static Item HUNTER_COAT_FEET_ULTIMATE;
    public static Item HUNTER_COAT_HEAD_NORMAL;
    public static Item HUNTER_COAT_HEAD_ENHANCED;
    public static Item HUNTER_COAT_HEAD_ULTIMATE;
    public static Item HUNTER_COAT_LEGS_NORMAL;
    public static Item HUNTER_COAT_LEGS_ENHANCED;
    public static Item HUNTER_COAT_LEGS_ULTIMATE;

    // ── Hunter hat ───────────────────────────────────────────────────────────────
    public static Item HUNTER_HAT_HEAD_0;
    public static Item HUNTER_HAT_HEAD_1;

    // ── Hunter intel ─────────────────────────────────────────────────────────────
    public static HunterIntelItem HUNTER_INTEL_0;
    public static HunterIntelItem HUNTER_INTEL_1;
    public static HunterIntelItem HUNTER_INTEL_2;
    public static HunterIntelItem HUNTER_INTEL_3;
    public static HunterIntelItem HUNTER_INTEL_4;
    public static HunterIntelItem HUNTER_INTEL_5;
    public static HunterIntelItem HUNTER_INTEL_6;
    public static HunterIntelItem HUNTER_INTEL_7;
    public static HunterIntelItem HUNTER_INTEL_8;
    public static HunterIntelItem HUNTER_INTEL_9;

    // ── Injections ───────────────────────────────────────────────────────────────
    public static Item INJECTION_EMPTY;
    public static Item INJECTION_GARLIC;
    public static Item INJECTION_SANGUINARE;

    // ── Food items ───────────────────────────────────────────────────────────────
    public static VampirismItemBloodFoodItem HUMAN_HEART;
    public static VampirismItemBloodFoodItem WEAK_HUMAN_HEART;
    public static Item ITEM_ALCHEMICAL_FIRE;
    public static Item ITEM_TENT;
    public static Item ITEM_TENT_SPAWNER;
    public static Item PITCHFORK;

    // ── Pure blood ───────────────────────────────────────────────────────────────
    public static PureBloodItem PURE_BLOOD_0;
    public static PureBloodItem PURE_BLOOD_1;
    public static PureBloodItem PURE_BLOOD_2;
    public static PureBloodItem PURE_BLOOD_3;
    public static PureBloodItem PURE_BLOOD_4;

    // ── Soul / misc ──────────────────────────────────────────────────────────────
    public static Item SOUL_ORB_VAMPIRE;
    public static StakeItem STAKE;
    public static Item UMBRELLA;
    public static VampireBookItem VAMPIRE_BOOK;
    public static Item OIL_BOTTLE;
    public static Item MOTHER_CORE;
    public static Item OBLIVION_POTION;
    public static Item GARLIC_FINDER_ITEM; // alias kept for compat; field name matches Forge

    // ── Vampire clothing ─────────────────────────────────────────────────────────
    public static Item VAMPIRE_CLOAK_BLACK_BLUE;
    public static Item VAMPIRE_CLOAK_BLACK_RED;
    public static Item VAMPIRE_CLOAK_BLACK_WHITE;
    public static Item VAMPIRE_CLOAK_RED_BLACK;
    public static Item VAMPIRE_CLOAK_WHITE_BLACK;
    public static Item VAMPIRE_CLOTHING_CROWN;
    public static Item VAMPIRE_CLOTHING_LEGS;
    public static Item VAMPIRE_CLOTHING_BOOTS;
    public static Item VAMPIRE_CLOTHING_HAT;

    // ── Refinement ───────────────────────────────────────────────────────────────
    public static Item AMULET;
    public static Item RING;
    public static Item OBI_BELT;

    // ── Loot/blood items (functional in prior phases) ─────────────────────────────
    public static VampireFangItem VAMPIRE_FANG;
    public static Item VAMPIRE_BLOOD_BOTTLE;

    // ── Minion items ─────────────────────────────────────────────────────────────
    public static Item HUNTER_MINION_EQUIPMENT;
    public static Item HUNTER_MINION_UPGRADE_SIMPLE;
    public static Item HUNTER_MINION_UPGRADE_ENHANCED;
    public static Item HUNTER_MINION_UPGRADE_SPECIAL;
    public static Item FEEDING_ADAPTER;
    public static Item VAMPIRE_MINION_BINDING;
    public static Item VAMPIRE_MINION_UPGRADE_SIMPLE;
    public static Item VAMPIRE_MINION_UPGRADE_ENHANCED;
    public static Item VAMPIRE_MINION_UPGRADE_SPECIAL;

    // ── Block items (signs/boats/candles; blocks not yet ported → stubs) ─────────
    public static Item ITEM_CANDELABRA;
    public static Item DARK_SPRUCE_SIGN;
    public static Item CURSED_SPRUCE_SIGN;
    public static Item DARK_SPRUCE_BOAT;
    public static Item CURSED_SPRUCE_BOAT;
    public static Item DARK_SPRUCE_CHEST_BOAT;
    public static Item CURSED_SPRUCE_CHEST_BOAT;
    public static Item DARK_SPRUCE_HANGING_SIGN;
    public static Item CURSED_SPRUCE_HANGING_SIGN;
    public static Item CANDLE_STICK;
    public static Item MOTHER_TROPHY;

    // ── Crucifix ─────────────────────────────────────────────────────────────────
    public static Item CRUCIFIX_NORMAL;
    public static Item CRUCIFIX_ENHANCED;
    public static Item CRUCIFIX_ULTIMATE;

    private ModItems() {}

    private static <T extends Item> T reg(String name, T item) {
        return Registry.register(BuiltInRegistries.ITEM, new ResourceLocation("vampirism", name), item);
    }
    private static Item stub() { return new Item(new Item.Properties()); }
    private static ResourceLocation id(String name) { return new ResourceLocation("vampirism", name); }

    public static void register() {
        // ── Spawn eggs ───────────────────────────────────────────────────────────
        VAMPIRE_SPAWN_EGG = reg("vampire_spawn_egg",
                new SpawnEggItem(ModEntities.VAMPIRE, 0x8B15A3, 0xa735e3, new Item.Properties()));
        VAMPIRE_HUNTER_SPAWN_EGG = reg("vampire_hunter_spawn_egg",
                new SpawnEggItem(ModEntities.HUNTER, 0x2d05f2, 0x2600e0, new Item.Properties()));
        ADVANCED_VAMPIRE_SPAWN_EGG = reg("advanced_vampire_spawn_egg",
                new SpawnEggItem(ModEntities.ADVANCED_VAMPIRE, 0x8B15A3, 0x560A7E, new Item.Properties()));
        ADVANCED_VAMPIRE_HUNTER_SPAWN_EGG = reg("advanced_vampire_hunter_spawn_egg",
                new SpawnEggItem(ModEntities.ADVANCED_HUNTER, 0x2D05F2, 0x1A028C, new Item.Properties()));
        VAMPIRE_BARON_SPAWN_EGG = reg("vampire_baron_spawn_egg",
                new SpawnEggItem(ModEntities.VAMPIRE_BARON, 0x8B15A3, 0x15ACDA, new Item.Properties()));
        HUNTER_TRAINER_SPAWN_EGG         = reg("hunter_trainer_spawn_egg",
                new SpawnEggItem(ModEntities.HUNTER_TRAINER, 0x2d05f2, 0x1cdb49, new Item.Properties()));

        // Add real spawn eggs to vanilla creative tab
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> {
            entries.accept(VAMPIRE_SPAWN_EGG);
            entries.accept(VAMPIRE_HUNTER_SPAWN_EGG);
            entries.accept(ADVANCED_VAMPIRE_SPAWN_EGG);
            entries.accept(ADVANCED_VAMPIRE_HUNTER_SPAWN_EGG);
            entries.accept(VAMPIRE_BARON_SPAWN_EGG);
            entries.accept(HUNTER_TRAINER_SPAWN_EGG);
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(BLOOD_BUCKET);
            entries.accept(IMPURE_BLOOD_BUCKET);
            entries.accept(DARK_SPRUCE_BOAT);
            entries.accept(CURSED_SPRUCE_BOAT);
            entries.accept(DARK_SPRUCE_CHEST_BOAT);
            entries.accept(CURSED_SPRUCE_CHEST_BOAT);
        });

        // ── Armor of Swiftness ───────────────────────────────────────────────────
        ARMOR_OF_SWIFTNESS_CHEST_NORMAL   = reg("armor_of_swiftness_chest_normal",   new ArmorOfSwiftnessItem(ArmorItem.Type.CHESTPLATE, ArmorOfSwiftnessItem.NORMAL));
        ARMOR_OF_SWIFTNESS_CHEST_ENHANCED = reg("armor_of_swiftness_chest_enhanced", new ArmorOfSwiftnessItem(ArmorItem.Type.CHESTPLATE, ArmorOfSwiftnessItem.ENHANCED));
        ARMOR_OF_SWIFTNESS_CHEST_ULTIMATE = reg("armor_of_swiftness_chest_ultimate", new ArmorOfSwiftnessItem(ArmorItem.Type.CHESTPLATE, ArmorOfSwiftnessItem.ULTIMATE));
        ARMOR_OF_SWIFTNESS_FEET_NORMAL    = reg("armor_of_swiftness_feet_normal",    new ArmorOfSwiftnessItem(ArmorItem.Type.BOOTS, ArmorOfSwiftnessItem.NORMAL));
        ARMOR_OF_SWIFTNESS_FEET_ENHANCED  = reg("armor_of_swiftness_feet_enhanced",  new ArmorOfSwiftnessItem(ArmorItem.Type.BOOTS, ArmorOfSwiftnessItem.ENHANCED));
        ARMOR_OF_SWIFTNESS_FEET_ULTIMATE  = reg("armor_of_swiftness_feet_ultimate",  new ArmorOfSwiftnessItem(ArmorItem.Type.BOOTS, ArmorOfSwiftnessItem.ULTIMATE));
        ARMOR_OF_SWIFTNESS_HEAD_NORMAL    = reg("armor_of_swiftness_head_normal",    new ArmorOfSwiftnessItem(ArmorItem.Type.HELMET, ArmorOfSwiftnessItem.NORMAL));
        ARMOR_OF_SWIFTNESS_HEAD_ENHANCED  = reg("armor_of_swiftness_head_enhanced",  new ArmorOfSwiftnessItem(ArmorItem.Type.HELMET, ArmorOfSwiftnessItem.ENHANCED));
        ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE  = reg("armor_of_swiftness_head_ultimate",  new ArmorOfSwiftnessItem(ArmorItem.Type.HELMET, ArmorOfSwiftnessItem.ULTIMATE));
        ARMOR_OF_SWIFTNESS_LEGS_NORMAL    = reg("armor_of_swiftness_legs_normal",    new ArmorOfSwiftnessItem(ArmorItem.Type.LEGGINGS, ArmorOfSwiftnessItem.NORMAL));
        ARMOR_OF_SWIFTNESS_LEGS_ENHANCED  = reg("armor_of_swiftness_legs_enhanced",  new ArmorOfSwiftnessItem(ArmorItem.Type.LEGGINGS, ArmorOfSwiftnessItem.ENHANCED));
        ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE  = reg("armor_of_swiftness_legs_ultimate",  new ArmorOfSwiftnessItem(ArmorItem.Type.LEGGINGS, ArmorOfSwiftnessItem.ULTIMATE));

        // ── Crossbows ────────────────────────────────────────────────────────────
        BASIC_CROSSBOW         = reg("basic_crossbow",
                new BasicCrossbowItem(new Item.Properties().defaultDurability(465)));
        BASIC_DOUBLE_CROSSBOW  = reg("basic_double_crossbow",
                new DoubleCrossbowItem(new Item.Properties().defaultDurability(465), 1.0F, 20, Tiers.WOOD));
        BASIC_TECH_CROSSBOW    = reg("basic_tech_crossbow",
                new TechCrossbowItem(new Item.Properties().defaultDurability(930), 1.6F, 40, Tiers.DIAMOND));
        ENHANCED_CROSSBOW      = reg("enhanced_crossbow",
                new BasicCrossbowItem(new Item.Properties().defaultDurability(930), 1.5F, 15, Tiers.IRON));
        ENHANCED_DOUBLE_CROSSBOW= reg("enhanced_double_crossbow",
                new DoubleCrossbowItem(new Item.Properties().defaultDurability(930), 1.5F, 15, Tiers.IRON));
        ENHANCED_TECH_CROSSBOW = reg("enhanced_tech_crossbow",
                new TechCrossbowItem(new Item.Properties().defaultDurability(1860), 1.7F, 30, Tiers.DIAMOND));

        // ── Crossbow arrows ──────────────────────────────────────────────────────
        CROSSBOW_ARROW_NORMAL        = reg("crossbow_arrow_normal",
                new CrossbowArrowItem(CrossbowArrowItem.EnumArrowType.NORMAL));
        CROSSBOW_ARROW_SPITFIRE      = reg("crossbow_arrow_spitfire",
                new CrossbowArrowItem(CrossbowArrowItem.EnumArrowType.SPITFIRE));
        CROSSBOW_ARROW_VAMPIRE_KILLER= reg("crossbow_arrow_vampire_killer",
                new CrossbowArrowItem(CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER));
        CROSSBOW_ARROW_TELEPORT      = reg("crossbow_arrow_teleport",
                new CrossbowArrowItem(CrossbowArrowItem.EnumArrowType.TELEPORT));
        TECH_CROSSBOW_AMMO_PACKAGE   = reg("tech_crossbow_ammo_package",
                new ArrowContainer(new Item.Properties().stacksTo(1), 12,
                        stack -> stack.is(CROSSBOW_ARROW_NORMAL)));

        // ── Blood items ──────────────────────────────────────────────────────────
        BLOOD_BOTTLE                    = reg("blood_bottle",                    new BloodBottleItem());
        BLOOD_BUCKET                    = reg("blood_bucket",
                new VampirismFluidBucketItem(ModFluids.BLOOD, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        BLOOD_INFUSED_IRON_INGOT        = reg("blood_infused_iron_ingot",        stub());
        BLOOD_INFUSED_ENHANCED_IRON_INGOT=reg("blood_infused_enhanced_iron_ingot",stub());
        IMPURE_BLOOD_BUCKET             = reg("impure_blood_bucket",
                new VampirismFluidBucketItem(ModFluids.IMPURE_BLOOD, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

        // ── Garlic items ─────────────────────────────────────────────────────────
        ITEM_GARLIC             = reg("item_garlic",             new GarlicItem(ModBlocks.GARLIC, new Item.Properties()));
        GARLIC_BREAD            = reg("garlic_bread",            new GarlicBreadItem());
        GARLIC_DIFFUSER_CORE    = reg("garlic_diffuser_core",    stub());
        GARLIC_DIFFUSER_CORE_IMPROVED = reg("garlic_diffuser_core_improved", stub());
        GARLIC_FINDER           = reg("garlic_finder",           new Item(new Item.Properties().rarity(Rarity.RARE)));
        GARLIC_FINDER_ITEM      = GARLIC_FINDER; // alias
        PURIFIED_GARLIC         = reg("purified_garlic",         new PurifiedGarlicItem(new Item.Properties()));
        PURE_SALT               = reg("pure_salt",               stub());
        PURE_SALT_WATER         = reg("pure_salt_water",         new BlessableItem(new Item.Properties().stacksTo(1), () -> HOLY_WATER_BOTTLE_NORMAL, () -> HOLY_WATER_BOTTLE_ENHANCED) {
            @Override
            public boolean isFoil(@NotNull ItemStack stack) {
                return true;
            }
        });

        // ── Heart weapons ────────────────────────────────────────────────────────
        HEART_SEEKER_NORMAL   = reg("heart_seeker_normal",   new HeartSeekerItem(HeartSeekerItem.NORMAL));
        HEART_SEEKER_ENHANCED = reg("heart_seeker_enhanced", new HeartSeekerItem(HeartSeekerItem.ENHANCED));
        HEART_SEEKER_ULTIMATE = reg("heart_seeker_ultimate", new HeartSeekerItem(HeartSeekerItem.ULTIMATE));
        HEART_STRIKER_NORMAL  = reg("heart_striker_normal",  new HeartStrikerItem(HeartStrikerItem.NORMAL));
        HEART_STRIKER_ENHANCED= reg("heart_striker_enhanced",new HeartStrikerItem(HeartStrikerItem.ENHANCED));
        HEART_STRIKER_ULTIMATE= reg("heart_striker_ultimate",new HeartStrikerItem(HeartStrikerItem.ULTIMATE));

        // ── Holy water ───────────────────────────────────────────────────────────
        HOLY_WATER_BOTTLE_NORMAL         = reg("holy_water_bottle_normal",         new HolyWaterBottleItem(IItemWithTier.TIER.NORMAL));
        HOLY_WATER_BOTTLE_ENHANCED       = reg("holy_water_bottle_enhanced",       new HolyWaterBottleItem(IItemWithTier.TIER.ENHANCED));
        HOLY_WATER_BOTTLE_ULTIMATE       = reg("holy_water_bottle_ultimate",       new HolyWaterBottleItem(IItemWithTier.TIER.ULTIMATE));
        HOLY_WATER_SPLASH_BOTTLE_NORMAL  = reg("holy_water_splash_bottle_normal",  new HolyWaterSplashBottleItem(IItemWithTier.TIER.NORMAL));
        HOLY_WATER_SPLASH_BOTTLE_ENHANCED= reg("holy_water_splash_bottle_enhanced",new HolyWaterSplashBottleItem(IItemWithTier.TIER.ENHANCED));
        HOLY_WATER_SPLASH_BOTTLE_ULTIMATE= reg("holy_water_splash_bottle_ultimate",new HolyWaterSplashBottleItem(IItemWithTier.TIER.ULTIMATE));

        // ── Hunter axes ──────────────────────────────────────────────────────────
        HUNTER_AXE_NORMAL    = reg("hunter_axe_normal",    new HunterAxeItem(HunterAxeItem.NORMAL));
        HUNTER_AXE_ENHANCED  = reg("hunter_axe_enhanced",  new HunterAxeItem(HunterAxeItem.ENHANCED));
        HUNTER_AXE_ULTIMATE  = reg("hunter_axe_ultimate",  new HunterAxeItem(HunterAxeItem.ULTIMATE));

        // ── Hunter coat ──────────────────────────────────────────────────────────
        HUNTER_COAT_CHEST_NORMAL   = reg("hunter_coat_chest_normal",   new HunterCoatItem(ArmorItem.Type.CHESTPLATE, HunterCoatItem.NORMAL));
        HUNTER_COAT_CHEST_ENHANCED = reg("hunter_coat_chest_enhanced", new HunterCoatItem(ArmorItem.Type.CHESTPLATE, HunterCoatItem.ENHANCED));
        HUNTER_COAT_CHEST_ULTIMATE = reg("hunter_coat_chest_ultimate", new HunterCoatItem(ArmorItem.Type.CHESTPLATE, HunterCoatItem.ULTIMATE));
        HUNTER_COAT_FEET_NORMAL    = reg("hunter_coat_feet_normal",    new HunterCoatItem(ArmorItem.Type.BOOTS, HunterCoatItem.NORMAL));
        HUNTER_COAT_FEET_ENHANCED  = reg("hunter_coat_feet_enhanced",  new HunterCoatItem(ArmorItem.Type.BOOTS, HunterCoatItem.ENHANCED));
        HUNTER_COAT_FEET_ULTIMATE  = reg("hunter_coat_feet_ultimate",  new HunterCoatItem(ArmorItem.Type.BOOTS, HunterCoatItem.ULTIMATE));
        HUNTER_COAT_HEAD_NORMAL    = reg("hunter_coat_head_normal",    new HunterCoatItem(ArmorItem.Type.HELMET, HunterCoatItem.NORMAL));
        HUNTER_COAT_HEAD_ENHANCED  = reg("hunter_coat_head_enhanced",  new HunterCoatItem(ArmorItem.Type.HELMET, HunterCoatItem.ENHANCED));
        HUNTER_COAT_HEAD_ULTIMATE  = reg("hunter_coat_head_ultimate",  new HunterCoatItem(ArmorItem.Type.HELMET, HunterCoatItem.ULTIMATE));
        HUNTER_COAT_LEGS_NORMAL    = reg("hunter_coat_legs_normal",    new HunterCoatItem(ArmorItem.Type.LEGGINGS, HunterCoatItem.NORMAL));
        HUNTER_COAT_LEGS_ENHANCED  = reg("hunter_coat_legs_enhanced",  new HunterCoatItem(ArmorItem.Type.LEGGINGS, HunterCoatItem.ENHANCED));
        HUNTER_COAT_LEGS_ULTIMATE  = reg("hunter_coat_legs_ultimate",  new HunterCoatItem(ArmorItem.Type.LEGGINGS, HunterCoatItem.ULTIMATE));

        // ── Hunter hat ───────────────────────────────────────────────────────────
        HUNTER_HAT_HEAD_0 = reg("hunter_hat_head_0", new HunterHatItem(0));
        HUNTER_HAT_HEAD_1 = reg("hunter_hat_head_1", new HunterHatItem(1));

        // ── Hunter intel ─────────────────────────────────────────────────────────
        HUNTER_INTEL_0 = reg("hunter_intel_0", new HunterIntelItem(0));
        HUNTER_INTEL_1 = reg("hunter_intel_1", new HunterIntelItem(1));
        HUNTER_INTEL_2 = reg("hunter_intel_2", new HunterIntelItem(2));
        HUNTER_INTEL_3 = reg("hunter_intel_3", new HunterIntelItem(3));
        HUNTER_INTEL_4 = reg("hunter_intel_4", new HunterIntelItem(4));
        HUNTER_INTEL_5 = reg("hunter_intel_5", new HunterIntelItem(5));
        HUNTER_INTEL_6 = reg("hunter_intel_6", new HunterIntelItem(6));
        HUNTER_INTEL_7 = reg("hunter_intel_7", new HunterIntelItem(7));
        HUNTER_INTEL_8 = reg("hunter_intel_8", new HunterIntelItem(8));
        HUNTER_INTEL_9 = reg("hunter_intel_9", new HunterIntelItem(9));

        // ── Injections ───────────────────────────────────────────────────────────
        INJECTION_EMPTY      = reg("injection_empty",      new InjectionItem(InjectionItem.TYPE.EMPTY));
        INJECTION_GARLIC     = reg("injection_garlic",     new InjectionItem(InjectionItem.TYPE.GARLIC));
        INJECTION_SANGUINARE = reg("injection_sanguinare", new InjectionItem(InjectionItem.TYPE.SANGUINARE));

        // ── Food / combat ────────────────────────────────────────────────────────
        HUMAN_HEART = reg("human_heart",
                new VampirismItemBloodFoodItem(
                        new FoodProperties.Builder().nutrition(20).saturationMod(1.5F).build(),
                        new FoodProperties.Builder().nutrition(5).saturationMod(1f).build()));
        WEAK_HUMAN_HEART = reg("weak_human_heart",
                new VampirismItemBloodFoodItem(
                        new FoodProperties.Builder().nutrition(10).saturationMod(0.9F).build(),
                        new FoodProperties.Builder().nutrition(3).saturationMod(1f).build()));
        ITEM_ALCHEMICAL_FIRE = reg("item_alchemical_fire", new AlchemicalFireItem());
        ITEM_TENT             = reg("item_tent",            new TentItem(false));
        ITEM_TENT_SPAWNER     = reg("item_tent_spawner",    new TentItem(true));
        PITCHFORK             = reg("pitchfork",            new PitchforkItem());

        // ── Pure blood ───────────────────────────────────────────────────────────
        PURE_BLOOD_0 = reg("pure_blood_0", new PureBloodItem(0));
        PURE_BLOOD_1 = reg("pure_blood_1", new PureBloodItem(1));
        PURE_BLOOD_2 = reg("pure_blood_2", new PureBloodItem(2));
        PURE_BLOOD_3 = reg("pure_blood_3", new PureBloodItem(3));
        PURE_BLOOD_4 = reg("pure_blood_4", new PureBloodItem(4));

        // ── Soul / misc ──────────────────────────────────────────────────────────
        SOUL_ORB_VAMPIRE = reg("soul_orb_vampire", stub());
        STAKE            = reg("stake",            new StakeItem());
        UMBRELLA         = reg("umbrella",         new UmbrellaItem());
        VAMPIRE_BOOK     = reg("vampire_book",     new VampireBookItem());
        OIL_BOTTLE       = reg("oil_bottle",       new OilBottleItem(new Item.Properties().stacksTo(1)));
        MOTHER_CORE      = reg("mother_core",      new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
        OBLIVION_POTION  = reg("oblivion_potion",  new OblivionPotionItem(new Item.Properties()));

        // ── Vampire clothing / cloaks ────────────────────────────────────────────
        VAMPIRE_CLOAK_BLACK_BLUE  = reg("vampire_cloak_black_blue",  new ColoredVampireClothingItem(ArmorItem.Type.CHESTPLATE, ColoredVampireClothingItem.EnumModel.CLOAK, "vampire_cloak", ColoredVampireClothingItem.EnumClothingColor.BLACKBLUE));
        VAMPIRE_CLOAK_BLACK_RED   = reg("vampire_cloak_black_red",   new ColoredVampireClothingItem(ArmorItem.Type.CHESTPLATE, ColoredVampireClothingItem.EnumModel.CLOAK, "vampire_cloak", ColoredVampireClothingItem.EnumClothingColor.BLACKRED));
        VAMPIRE_CLOAK_BLACK_WHITE = reg("vampire_cloak_black_white", new ColoredVampireClothingItem(ArmorItem.Type.CHESTPLATE, ColoredVampireClothingItem.EnumModel.CLOAK, "vampire_cloak", ColoredVampireClothingItem.EnumClothingColor.BLACKWHITE));
        VAMPIRE_CLOAK_RED_BLACK   = reg("vampire_cloak_red_black",   new ColoredVampireClothingItem(ArmorItem.Type.CHESTPLATE, ColoredVampireClothingItem.EnumModel.CLOAK, "vampire_cloak", ColoredVampireClothingItem.EnumClothingColor.REDBLACK));
        VAMPIRE_CLOAK_WHITE_BLACK = reg("vampire_cloak_white_black", new ColoredVampireClothingItem(ArmorItem.Type.CHESTPLATE, ColoredVampireClothingItem.EnumModel.CLOAK, "vampire_cloak", ColoredVampireClothingItem.EnumClothingColor.WHITEBLACK));
        VAMPIRE_CLOTHING_CROWN    = reg("vampire_clothing_crown",    new VampireClothingItem(ArmorItem.Type.HELMET));
        VAMPIRE_CLOTHING_LEGS     = reg("vampire_clothing_legs",     new VampireClothingItem(ArmorItem.Type.LEGGINGS));
        VAMPIRE_CLOTHING_BOOTS    = reg("vampire_clothing_boots",    new VampireClothingItem(ArmorItem.Type.BOOTS));
        VAMPIRE_CLOTHING_HAT      = reg("vampire_clothing_hat",      new VampireClothingItem(ArmorItem.Type.HELMET));

        // ── Refinement ───────────────────────────────────────────────────────────
        // Phase 25I: Replaced stub() with RefinementItem (Trinkets integration pending)
        AMULET   = reg("amulet",   new RefinementItem(new Item.Properties(), IRefinementItem.AccessorySlotType.AMULET, VReference.VAMPIRE_FACTION));
        RING     = reg("ring",     new RefinementItem(new Item.Properties(), IRefinementItem.AccessorySlotType.RING, VReference.VAMPIRE_FACTION));
        OBI_BELT = reg("obi_belt", new RefinementItem(new Item.Properties(), IRefinementItem.AccessorySlotType.OBI_BELT, VReference.VAMPIRE_FACTION));

        // ── Loot/blood items ─────────────────────────────────────────────────────
        VAMPIRE_FANG        = reg("vampire_fang",        new VampireFangItem());
        VAMPIRE_BLOOD_BOTTLE= reg("vampire_blood_bottle",new VampireBloodBottleItem());

        // ── Minion items ─────────────────────────────────────────────────────────
        HUNTER_MINION_EQUIPMENT       = reg("hunter_minion_equipment",       stub());
        HUNTER_MINION_UPGRADE_SIMPLE  = reg("hunter_minion_upgrade_simple",  new MinionUpgradeItem(1, 2, VReference.HUNTER_FACTION));
        HUNTER_MINION_UPGRADE_ENHANCED= reg("hunter_minion_upgrade_enhanced",new MinionUpgradeItem(3, 4, VReference.HUNTER_FACTION));
        HUNTER_MINION_UPGRADE_SPECIAL = reg("hunter_minion_upgrade_special", new MinionUpgradeItem(5, 6, VReference.HUNTER_FACTION));
        FEEDING_ADAPTER               = reg("feeding_adapter",               new FeedingAdapterItem());
        VAMPIRE_MINION_BINDING        = reg("vampire_minion_binding",        stub());
        VAMPIRE_MINION_UPGRADE_SIMPLE  = reg("vampire_minion_upgrade_simple",  new MinionUpgradeItem(1, 2, VReference.VAMPIRE_FACTION));
        VAMPIRE_MINION_UPGRADE_ENHANCED= reg("vampire_minion_upgrade_enhanced",new MinionUpgradeItem(3, 4, VReference.VAMPIRE_FACTION));
        VAMPIRE_MINION_UPGRADE_SPECIAL = reg("vampire_minion_upgrade_special", new MinionUpgradeItem(5, 6, VReference.VAMPIRE_FACTION));

        // ── Crucifix ─────────────────────────────────────────────────────────────
        CRUCIFIX_NORMAL   = reg("crucifix_normal",   new CrucifixItem(IItemWithTier.TIER.NORMAL));
        CRUCIFIX_ENHANCED = reg("crucifix_enhanced", new CrucifixItem(IItemWithTier.TIER.ENHANCED));
        CRUCIFIX_ULTIMATE = reg("crucifix_ultimate", new CrucifixItem(IItemWithTier.TIER.ULTIMATE));

        // ── Block-item stubs (blocks not yet ported) ─────────────────────────────
        ITEM_CANDELABRA        = reg("item_candelabra",
                new StandingAndWallBlockItem(ModBlocks.CANDELABRA, ModBlocks.CANDELABRA_WALL, new Item.Properties(), Direction.DOWN));
        DARK_SPRUCE_SIGN       = reg("dark_spruce_sign",
                new SignItem(new Item.Properties().stacksTo(16), ModBlocks.DARK_SPRUCE_SIGN, ModBlocks.DARK_SPRUCE_WALL_SIGN));
        CURSED_SPRUCE_SIGN     = reg("cursed_spruce_sign",
                new SignItem(new Item.Properties().stacksTo(16), ModBlocks.CURSED_SPRUCE_SIGN, ModBlocks.CURSED_SPRUCE_WALL_SIGN));
        DARK_SPRUCE_BOAT       = reg("dark_spruce_boat",
                new VampirismBoatItem(IVampirismBoat.BoatType.DARK_SPRUCE, false, new Item.Properties().stacksTo(1)));
        CURSED_SPRUCE_BOAT     = reg("cursed_spruce_boat",
                new VampirismBoatItem(IVampirismBoat.BoatType.CURSED_SPRUCE, false, new Item.Properties().stacksTo(1)));
        DARK_SPRUCE_CHEST_BOAT = reg("dark_spruce_chest_boat",
                new VampirismBoatItem(IVampirismBoat.BoatType.DARK_SPRUCE, true, new Item.Properties().stacksTo(1)));
        CURSED_SPRUCE_CHEST_BOAT=reg("cursed_spruce_chest_boat",
                new VampirismBoatItem(IVampirismBoat.BoatType.CURSED_SPRUCE, true, new Item.Properties().stacksTo(1)));
        DARK_SPRUCE_HANGING_SIGN  = reg("dark_spruce_hanging_sign",
                new HangingSignItem(ModBlocks.DARK_SPRUCE_HANGING_SIGN, ModBlocks.DARK_SPRUCE_WALL_HANGING_SIGN, new Item.Properties().stacksTo(16)));
        CURSED_SPRUCE_HANGING_SIGN= reg("cursed_spruce_hanging_sign",
                new HangingSignItem(ModBlocks.CURSED_SPRUCE_HANGING_SIGN, ModBlocks.CURSED_SPRUCE_WALL_HANGING_SIGN, new Item.Properties().stacksTo(16)));
        CANDLE_STICK           = reg("candle_stick",
                new StandingAndWallBlockItem(ModBlocks.CANDLE_STICK, ModBlocks.WALL_CANDLE_STICK, new Item.Properties(), net.minecraft.core.Direction.DOWN));

        // ── Phase 11C: coffin BlockItems — one per DyeColor ──────────────────────
        for (java.util.Map.Entry<DyeColor, CoffinBlock> entry : CoffinBlock.COFFIN_BLOCKS.entrySet()) {
            String itemName = "coffin_" + entry.getKey().getName();
            reg(itemName, new BlockItem(entry.getValue(), new Item.Properties()));
        }

        // ── Phase 12B: altar BlockItems ───────────────────────────────────────────
        reg("altar_infusion",    new BlockItem(ModBlocks.ALTAR_INFUSION,    new Item.Properties()));
        reg("altar_cleansing",   new BlockItem(ModBlocks.ALTAR_CLEANSING,   new Item.Properties()));
        reg("altar_inspiration", new BlockItem(ModBlocks.ALTAR_INSPIRATION, new Item.Properties()));
        reg("altar_pillar",      new BlockItem(ModBlocks.ALTAR_PILLAR,      new Item.Properties()));
        reg("altar_tip",         new BlockItem(ModBlocks.ALTAR_TIP,         new Item.Properties()));
        reg("blood_container",    new BlockItem(ModBlocks.BLOOD_CONTAINER,   new Item.Properties().stacksTo(1)));
        reg("blood_pedestal",     new BlockItem(ModBlocks.BLOOD_PEDESTAL,    new Item.Properties()));
        reg("hunter_table",       new BlockItem(ModBlocks.HUNTER_TABLE,       new Item.Properties()));
        reg("med_chair",          new BlockItem(ModBlocks.MED_CHAIR,          new Item.Properties()));
        reg("totem_base",         new BlockItem(ModBlocks.TOTEM_BASE,         new Item.Properties()));
        reg("totem_top",          new BlockItem(ModBlocks.TOTEM_TOP,          new Item.Properties()));
        reg("totem_top_crafted",  new BlockItem(ModBlocks.TOTEM_TOP_CRAFTED,  new Item.Properties()));
        reg("garlic_diffuser_improved", new BlockItem(ModBlocks.GARLIC_DIFFUSER_IMPROVED, new Item.Properties()));
        reg("garlic_diffuser_normal",   new BlockItem(ModBlocks.GARLIC_DIFFUSER_NORMAL,   new Item.Properties()));
        reg("garlic_diffuser_weak",     new BlockItem(ModBlocks.GARLIC_DIFFUSER_WEAK,     new Item.Properties()));
        reg("potion_table",             new BlockItem(ModBlocks.POTION_TABLE,             new Item.Properties()));

        // ── Phase 14A/14B: Wood/Stone set BlockItems ──────────────────────────────
        // Dark Spruce wood set
        reg("dark_spruce_planks",         new BlockItem(ModBlocks.DARK_SPRUCE_PLANKS,         new Item.Properties()));
        reg("dark_spruce_stairs",         new BlockItem(ModBlocks.DARK_SPRUCE_STAIRS,         new Item.Properties()));
        reg("dark_spruce_slab",           new BlockItem(ModBlocks.DARK_SPRUCE_SLAB,           new Item.Properties()));
        reg("dark_spruce_fence",          new BlockItem(ModBlocks.DARK_SPRUCE_FENCE,          new Item.Properties()));
        reg("dark_spruce_fence_gate",     new BlockItem(ModBlocks.DARK_SPRUCE_FENCE_GATE,     new Item.Properties()));
        reg("dark_spruce_door",           new BlockItem(ModBlocks.DARK_SPRUCE_DOOR,           new Item.Properties()));
        reg("dark_spruce_trapdoor",       new BlockItem(ModBlocks.DARK_SPRUCE_TRAPDOOR,       new Item.Properties()));
        reg("dark_spruce_pressure_place", new BlockItem(ModBlocks.DARK_SPRUCE_PRESSURE_PLACE, new Item.Properties()));
        reg("dark_spruce_button",         new BlockItem(ModBlocks.DARK_SPRUCE_BUTTON,         new Item.Properties()));

        // Cursed Spruce wood set
        reg("cursed_spruce_planks",         new BlockItem(ModBlocks.CURSED_SPRUCE_PLANKS,         new Item.Properties()));
        reg("cursed_spruce_stairs",         new BlockItem(ModBlocks.CURSED_SPRUCE_STAIRS,         new Item.Properties()));
        reg("cursed_spruce_fence",          new BlockItem(ModBlocks.CURSED_SPRUCE_FENCE,          new Item.Properties()));
        reg("cursed_spruce_fence_gate",     new BlockItem(ModBlocks.CURSED_SPRUCE_FENCE_GATE,     new Item.Properties()));
        reg("cursed_spruce_door",           new BlockItem(ModBlocks.CURSED_SPRUCE_DOOR,           new Item.Properties()));
        reg("cursed_spruce_slab",           new BlockItem(ModBlocks.CURSED_SPRUCE_SLAB,           new Item.Properties()));
        reg("cursed_spruce_trapdoor",       new BlockItem(ModBlocks.CURSED_SPRUCE_TRAPDOOR,       new Item.Properties()));
        reg("cursed_spruce_pressure_place", new BlockItem(ModBlocks.CURSED_SPRUCE_PRESSURE_PLACE, new Item.Properties()));
        reg("cursed_spruce_button",         new BlockItem(ModBlocks.CURSED_SPRUCE_BUTTON,         new Item.Properties()));

        // Dark Stone set
        reg("dark_stone",                new BlockItem(ModBlocks.DARK_STONE,                new Item.Properties()));
        reg("infested_dark_stone",       new BlockItem(ModBlocks.INFESTED_DARK_STONE,       new Item.Properties()));
        reg("dark_stone_slab",           new BlockItem(ModBlocks.DARK_STONE_SLAB,           new Item.Properties()));
        reg("dark_stone_wall",           new BlockItem(ModBlocks.DARK_STONE_WALL,           new Item.Properties()));
        reg("dark_stone_stairs",         new BlockItem(ModBlocks.DARK_STONE_STAIRS,         new Item.Properties()));
        reg("dark_stone_bricks",         new BlockItem(ModBlocks.DARK_STONE_BRICKS,         new Item.Properties()));
        reg("dark_stone_brick_stairs",   new BlockItem(ModBlocks.DARK_STONE_BRICK_STAIRS,   new Item.Properties()));
        reg("dark_stone_brick_slab",     new BlockItem(ModBlocks.DARK_STONE_BRICK_SLAB,     new Item.Properties()));
        reg("dark_stone_brick_wall",     new BlockItem(ModBlocks.DARK_STONE_BRICK_WALL,     new Item.Properties()));
        reg("cracked_dark_stone_bricks", new BlockItem(ModBlocks.CRACKED_DARK_STONE_BRICKS, new Item.Properties()));
        reg("bloody_dark_stone_bricks",  new BlockItem(ModBlocks.BLOODY_DARK_STONE_BRICKS,  new Item.Properties()));

        // ── Phase 31C3: Ground block BlockItems (required for creative tab) ─────────
        reg("cursed_grass",      new BlockItem(ModBlocks.CURSED_GRASS,      new Item.Properties()));
        reg("cursed_earth",      new BlockItem(ModBlocks.CURSED_EARTH,      new Item.Properties()));
        reg("cursed_earth_path", new BlockItem(ModBlocks.CURSED_EARTH_PATH, new Item.Properties()));
        // ── Phase 32A: Vegetation block BlockItems ────────────────────────────────────
        reg("vampire_orchid", new BlockItem(ModBlocks.VAMPIRE_ORCHID, new Item.Properties()));
        reg("cursed_roots", new BlockItem(ModBlocks.CURSED_ROOTS, new Item.Properties()));
        reg("dark_spruce_leaves", new BlockItem(ModBlocks.DARK_SPRUCE_LEAVES, new Item.Properties()));
        reg("direct_cursed_bark", new BlockItem(ModBlocks.DIRECT_CURSED_BARK, new Item.Properties()));
        // ── Phase 32B: Dark Spruce wood set BlockItems ────────────────────────────────
        reg("dark_spruce_log", new BlockItem(ModBlocks.DARK_SPRUCE_LOG, new Item.Properties()));
        reg("dark_spruce_wood", new BlockItem(ModBlocks.DARK_SPRUCE_WOOD, new Item.Properties()));
        reg("stripped_dark_spruce_log", new BlockItem(ModBlocks.STRIPPED_DARK_SPRUCE_LOG, new Item.Properties()));
        reg("stripped_dark_spruce_wood", new BlockItem(ModBlocks.STRIPPED_DARK_SPRUCE_WOOD, new Item.Properties()));
        // ── Phase 32B: Cursed Spruce wood set BlockItems ──────────────────────────────
        reg("cursed_spruce_log", new BlockItem(ModBlocks.CURSED_SPRUCE_LOG, new Item.Properties()));
        reg("cursed_spruce_wood", new BlockItem(ModBlocks.CURSED_SPRUCE_WOOD, new Item.Properties()));
        reg("stripped_cursed_spruce_log", new BlockItem(ModBlocks.STRIPPED_CURSED_SPRUCE_LOG, new Item.Properties()));
        reg("stripped_cursed_spruce_wood", new BlockItem(ModBlocks.STRIPPED_CURSED_SPRUCE_WOOD, new Item.Properties()));
        reg("cursed_spruce_log_cured", new BlockItem(ModBlocks.CURSED_SPRUCE_LOG_CURED, new Item.Properties()));
        reg("cursed_spruce_wood_cured", new BlockItem(ModBlocks.CURSED_SPRUCE_WOOD_CURED, new Item.Properties()));

        // ── Phase 52B: Missing BlockItems for blocks with loot/recipe references ──────
        // Special functional blocks
        reg("alchemical_cauldron", new BlockItem(ModBlocks.ALCHEMICAL_CAULDRON, new Item.Properties()));
        reg("alchemy_table",       new BlockItem(ModBlocks.ALCHEMY_TABLE,       new Item.Properties()));
        reg("bat_cage",            new BlockItem(ModBlocks.BAT_CAGE,            new Item.Properties()));
        reg("weapon_table",        new BlockItem(ModBlocks.WEAPON_TABLE,        new Item.Properties()));
        reg("vampire_beacon",      new BlockItem(ModBlocks.VAMPIRE_BEACON,      new Item.Properties()));
        reg("chandelier",          new BlockItem(ModBlocks.CHANDELIER,          new Item.Properties()));
        reg("cross",               new BlockItem(ModBlocks.CROSS,               new Item.Properties()));
        reg("tombstone1",          new BlockItem(ModBlocks.TOMBSTONE1,          new Item.Properties()));
        reg("tombstone2",          new BlockItem(ModBlocks.TOMBSTONE2,          new Item.Properties()));
        reg("tombstone3",          new BlockItem(ModBlocks.TOMBSTONE3,          new Item.Properties()));
        reg("grave_cage",          new BlockItem(ModBlocks.GRAVE_CAGE,          new Item.Properties()));
        reg("vampire_rack",        new BlockItem(ModBlocks.VAMPIRE_RACK,        new Item.Properties()));
        reg("blood_sieve",         new BlockItem(ModBlocks.BLOOD_SIEVE,         new Item.Properties()));
        reg("blood_grinder",       new BlockItem(ModBlocks.BLOOD_GRINDER,       new Item.Properties()));
        // Phase 53C: Missing BlockItems from loot tables / recipes
        MOTHER_TROPHY = reg("mother_trophy", new BlockItem(ModBlocks.MOTHER_TROPHY,
                new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
        reg("throne",              new BlockItem(ModBlocks.THRONE,              new Item.Properties()));
        reg("sunscreen_beacon",    new BlockItem(ModBlocks.SUNSCREEN_BEACON,    new Item.Properties().rarity(Rarity.RARE)));
        reg("fire_place",          new BlockItem(ModBlocks.FIRE_PLACE,          new Item.Properties()));
        reg("fog_diffuser",        new BlockItem(ModBlocks.FOG_DIFFUSER,        new Item.Properties()));
        // Cobbled Dark Stone family
        reg("cobbled_dark_stone",        new BlockItem(ModBlocks.COBBLED_DARK_STONE,        new Item.Properties()));
        reg("cobbled_dark_stone_slab",   new BlockItem(ModBlocks.COBBLED_DARK_STONE_SLAB,   new Item.Properties()));
        reg("cobbled_dark_stone_stairs", new BlockItem(ModBlocks.COBBLED_DARK_STONE_STAIRS, new Item.Properties()));
        reg("cobbled_dark_stone_wall",   new BlockItem(ModBlocks.COBBLED_DARK_STONE_WALL,   new Item.Properties()));
        // Polished Dark Stone family
        reg("polished_dark_stone",        new BlockItem(ModBlocks.POLISHED_DARK_STONE,        new Item.Properties()));
        reg("polished_dark_stone_slab",   new BlockItem(ModBlocks.POLISHED_DARK_STONE_SLAB,   new Item.Properties()));
        reg("polished_dark_stone_stairs", new BlockItem(ModBlocks.POLISHED_DARK_STONE_STAIRS, new Item.Properties()));
        reg("polished_dark_stone_wall",   new BlockItem(ModBlocks.POLISHED_DARK_STONE_WALL,   new Item.Properties()));
        // Dark Stone Tiles family
        reg("dark_stone_tiles",         new BlockItem(ModBlocks.DARK_STONE_TILES,         new Item.Properties()));
        reg("dark_stone_tiles_slab",    new BlockItem(ModBlocks.DARK_STONE_TILES_SLAB,    new Item.Properties()));
        reg("dark_stone_tiles_stairs",  new BlockItem(ModBlocks.DARK_STONE_TILES_STAIRS,  new Item.Properties()));
        reg("dark_stone_tiles_wall",    new BlockItem(ModBlocks.DARK_STONE_TILES_WALL,    new Item.Properties()));
        reg("cracked_dark_stone_tiles", new BlockItem(ModBlocks.CRACKED_DARK_STONE_TILES, new Item.Properties()));
        reg("chiseled_dark_stone_bricks",new BlockItem(ModBlocks.CHISELED_DARK_STONE_BRICKS,new Item.Properties()));
        // Purple Stone Bricks family
        reg("purple_stone_bricks",        new BlockItem(ModBlocks.PURPLE_STONE_BRICKS,        new Item.Properties()));
        reg("purple_stone_brick_slab",    new BlockItem(ModBlocks.PURPLE_STONE_BRICK_SLAB,    new Item.Properties()));
        reg("purple_stone_brick_stairs",  new BlockItem(ModBlocks.PURPLE_STONE_BRICK_STAIRS,  new Item.Properties()));
        reg("purple_stone_brick_wall",    new BlockItem(ModBlocks.PURPLE_STONE_BRICK_WALL,    new Item.Properties()));
        // Purple Stone Tiles family
        reg("purple_stone_tiles",        new BlockItem(ModBlocks.PURPLE_STONE_TILES,        new Item.Properties()));
        reg("purple_stone_tiles_slab",   new BlockItem(ModBlocks.PURPLE_STONE_TILES_SLAB,   new Item.Properties()));
        reg("purple_stone_tiles_stairs", new BlockItem(ModBlocks.PURPLE_STONE_TILES_STAIRS, new Item.Properties()));
        reg("purple_stone_tiles_wall",   new BlockItem(ModBlocks.PURPLE_STONE_TILES_WALL,   new Item.Properties()));
        // Blood Infused Blocks
        reg("blood_infused_iron_block",          new BlockItem(ModBlocks.BLOOD_INFUSED_IRON_BLOCK,          new Item.Properties()));
        reg("blood_infused_enhanced_iron_block", new BlockItem(ModBlocks.BLOOD_INFUSED_ENHANCED_IRON_BLOCK, new Item.Properties()));
        // Saplings
        reg("dark_spruce_sapling",    new BlockItem(ModBlocks.DARK_SPRUCE_SAPLING,    new Item.Properties()));
        reg("cursed_spruce_sapling",  new BlockItem(ModBlocks.CURSED_SPRUCE_SAPLING,  new Item.Properties()));
        reg("cursed_hanging_roots",   new BlockItem(ModBlocks.CURSED_HANGING_ROOTS,   new Item.Properties()));
    }
}
