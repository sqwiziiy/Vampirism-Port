package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.world.loot.conditions.WeakHumanHeartLootCondition;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemDamageFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/**
 * Central registry for Vampirism loot table {@link ResourceLocation} constants.
 *
 * <p>In Fabric 1.20.1 loot tables are data-driven — the JSON files in
 * {@code data/vampirism/loot_tables/} are loaded automatically. No Java registration
 * is required for mod-owned tables.
 *
 * <p>Also registers Fabric's {@link LootTableEvents#MODIFY} handler to inject Vampirism
 * loot pools into several vanilla chest loot tables (equivalent to Forge's
 * {@code LootTableLoadEvent} inject approach).
 *
 * <p>Call {@link #registerVanillaInjections()} during mod initialization (after
 * Fabric API is ready).
 */
public final class ModLootTables {

    // ── Chest tables ─────────────────────────────────────────────────────────
    public static final ResourceLocation CHEST_VAMPIRE_ALTAR =
            new ResourceLocation("vampirism", "chests/vampire_altar");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_SMITH =
            new ResourceLocation("vampirism", "chests/hunter_outpost_smith");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_TENT =
            new ResourceLocation("vampirism", "chests/hunter_outpost_tent");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_ALCHEMY =
            new ResourceLocation("vampirism", "chests/hunter_outpost_alchemy");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_TOWER_BASIC =
            new ResourceLocation("vampirism", "chests/hunter_outpost_tower_basic");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_TOWER_FOOD =
            new ResourceLocation("vampirism", "chests/hunter_outpost_tower_food");
    public static final ResourceLocation CHEST_HUNTER_OUTPOST_TOWER_SPECIAL =
            new ResourceLocation("vampirism", "chests/hunter_outpost_tower_special");
    public static final ResourceLocation CHEST_CRYPT =
            new ResourceLocation("vampirism", "chests/crypt");
    public static final ResourceLocation CHEST_VAMPIRE_HUT =
            new ResourceLocation("vampirism", "chests/vampire_hut");
    public static final ResourceLocation CHEST_VAMPIRE_DUNGEON =
            new ResourceLocation("vampirism", "chests/dungeon/vampire_dungeon");
    public static final ResourceLocation CHEST_VILLAGE_HUNTER_TRAINER =
            new ResourceLocation("vampirism", "chests/village/hunter_trainer");

    // ── Entity tables ─────────────────────────────────────────────────────────
    public static final ResourceLocation ENTITIES_VAMPIRE =
            new ResourceLocation("vampirism", "entities/vampire");
    public static final ResourceLocation ENTITIES_VAMPIRE_BARON =
            new ResourceLocation("vampirism", "entities/vampire_baron");
    public static final ResourceLocation ENTITIES_ADVANCED_VAMPIRE =
            new ResourceLocation("vampirism", "entities/advanced_vampire");
    public static final ResourceLocation ENTITIES_HUNTER =
            new ResourceLocation("vampirism", "entities/hunter");
    public static final ResourceLocation ENTITIES_ADVANCED_HUNTER =
            new ResourceLocation("vampirism", "entities/advanced_hunter");
    public static final ResourceLocation ENTITIES_HUNTER_TRAINER =
            new ResourceLocation("vampirism", "entities/hunter_trainer");
    public static final ResourceLocation ENTITIES_BLINDING_BAT =
            new ResourceLocation("vampirism", "entities/blinding_bat");

    private ModLootTables() {}

    /**
     * Registers Fabric's {@link LootTableEvents#MODIFY} to inject Vampirism loot pools
     * into vanilla chest loot tables. Mirrors the Forge {@code inject/*.json} data files.
     *
     * <p>Must be called once during mod initialization.
     */
    public static void registerVanillaInjections() {
        LootTableEvents.MODIFY.register((resourceManager, lootManager, id, tableBuilder, source) -> {
            if (!source.isBuiltin()) return;

            String ns = id.getNamespace();
            String path = id.getPath();
            if ("minecraft".equals(ns)) {
                switch (path) {
                    case "chests/abandoned_mineshaft" -> tableBuilder.withPool(buildMineshaftPool());
                    case "chests/jungle_temple" -> tableBuilder.withPool(buildJungleTemplePool());
                    case "chests/simple_dungeon" -> tableBuilder.withPool(buildDesertPyramidPool());
                    case "chests/stronghold_corridor" -> tableBuilder.withPool(buildStrongholdCorridorPool());
                    case "chests/stronghold_library" -> tableBuilder.withPool(buildStrongholdLibraryPool());
                }
            }

            // Prior pools remain in their exact order and retain their original probabilities.
            // These are new weak-only themed chest opportunities, not replacements of normal hearts.
            if (isWeakHeartChest(id)) {
                tableBuilder.withPool(buildWeakHeartChestPool());
            }
        });
    }

    public static boolean isWeakHeartChest(ResourceLocation id) {
        return CHEST_VAMPIRE_DUNGEON.equals(id)
                || CHEST_CRYPT.equals(id)
                || CHEST_VAMPIRE_HUT.equals(id)
                || new ResourceLocation("minecraft", "chests/simple_dungeon").equals(id)
                || new ResourceLocation("minecraft", "chests/abandoned_mineshaft").equals(id);
    }

    private static LootPool.Builder buildWeakHeartChestPool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                // Disabled means no random roll; condition order is intentional.
                .when(WeakHumanHeartLootCondition.builder())
                .when(LootItemRandomChanceCondition.randomChance(0.20F))
                .add(LootItem.lootTableItem(ModItems.WEAK_HUMAN_HEART));
    }

    // ── Vanilla inject pool builders ──────────────────────────────────────────

    private static LootPool.Builder buildMineshaftPool() {
        return LootPool.lootPool()
                .setRolls(UniformGenerator.between(0, 4))
                .add(LootItem.lootTableItem(ModItems.ITEM_GARLIC).setWeight(20))
                .add(LootItem.lootTableItem(ModItems.VAMPIRE_FANG).setWeight(20))
                .add(LootItem.lootTableItem(ModItems.BLOOD_BOTTLE)
                        .setWeight(15)
                        .apply(SetItemDamageFunction.setDamage(ConstantValue.exactly(1.0f))))
                .add(EmptyLootItem.emptyItem().setWeight(40));
    }

    private static LootPool.Builder buildJungleTemplePool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(2))
                .add(LootItem.lootTableItem(ModItems.ITEM_GARLIC).setWeight(20))
                .add(LootItem.lootTableItem(ModItems.BLOOD_BOTTLE)
                        .setWeight(20)
                        .apply(SetItemDamageFunction.setDamage(ConstantValue.exactly(1.0f))))
                .add(LootItem.lootTableItem(ModItems.VAMPIRE_FANG).setWeight(20))
                .add(EmptyLootItem.emptyItem().setWeight(30));
    }

    private static LootPool.Builder buildDesertPyramidPool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(ModItems.ITEM_GARLIC).setWeight(15))
                .add(LootItem.lootTableItem(ModItems.BLOOD_BOTTLE)
                        .setWeight(20)
                        .apply(SetItemDamageFunction.setDamage(ConstantValue.exactly(0.6f))))
                .add(EmptyLootItem.emptyItem().setWeight(60));
    }

    private static LootPool.Builder buildStrongholdCorridorPool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(2))
                .add(LootItem.lootTableItem(ModItems.ITEM_GARLIC).setWeight(50))
                .add(EmptyLootItem.emptyItem().setWeight(27));
    }

    private static LootPool.Builder buildStrongholdLibraryPool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(ModItems.ITEM_GARLIC).setWeight(50))
                .add(EmptyLootItem.emptyItem().setWeight(27));
    }
}
