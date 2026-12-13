package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * Shared tag keys used by server-side entity and damage systems.
 *
 * <p>This is intentionally a narrow Phase 9E slice of Forge {@code ModTags}.
 * It defines only keys future vampire mob code can honestly depend on without
 * registering entities, renderers, blocks, or generated tag contents.
 */
public final class ModTags {

    private ModTags() {
    }

    private static @NotNull ResourceLocation id(@NotNull String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }

    public static final class Blocks {
        public static final TagKey<Block> CURSED_EARTH = tag("cursed_earth");
        public static final TagKey<Block> DARK_STONE = tag("dark_stone");
        public static final TagKey<Block> DARK_STONE_BRICKS = tag("dark_stone_bricks");
        public static final TagKey<Block> POLISHED_DARK_STONE = tag("polished_dark_brick");
        public static final TagKey<Block> COBBLED_DARK_STONE = tag("cobbled_dark_brick");
        public static final TagKey<Block> DARK_STONE_TILES = tag("dark_brick_tiles");
        public static final TagKey<Block> NO_SPAWN = tag("no_spawn");
        public static final TagKey<Block> VAMPIRE_SPAWN = tag("vampire_spawn");
        public static final TagKey<Block> VAMPIRE_BEACON_BASE_BLOCKS = tag("vampire_beacon_base_blocks");
        public static final TagKey<Block> VAMPIRE_BEACON_BASE_ENHANCED_BLOCKS = tag("vampire_beacon_base_enhanced_blocks");
        public static final TagKey<Block> REMAINS = tag("remains");
        public static final TagKey<Block> ACTIVE_REMAINS = tag("active_remains");
        public static final TagKey<Block> VULNERABLE_REMAINS = tag("vulnerable_remains");

        private Blocks() {
        }

        private static @NotNull TagKey<Block> tag(@NotNull String path) {
            return TagKey.create(Registries.BLOCK, id(path));
        }
    }

    public static final class Entities {
        public static final TagKey<EntityType<?>> HUNTER = tag("hunter");
        public static final TagKey<EntityType<?>> VAMPIRE = tag("vampire");
        public static final TagKey<EntityType<?>> ADVANCED_HUNTER = tag("advanced_hunter");
        public static final TagKey<EntityType<?>> ADVANCED_VAMPIRE = tag("advanced_vampire");
        public static final TagKey<EntityType<?>> ZOMBIES = tag("zombies");
        public static final TagKey<EntityType<?>> IGNORE_VAMPIRE_SWORD_FINISHER = tag("ignore_vampire_sword_finisher");

        private Entities() {
        }

        private static @NotNull TagKey<EntityType<?>> tag(@NotNull String path) {
            return TagKey.create(Registries.ENTITY_TYPE, id(path));
        }
    }

    public static final class Biomes {
        public static final TagKey<Biome> IS_FACTION_BIOME = tag("has_faction");
        public static final TagKey<Biome> IS_VAMPIRE_BIOME = tag("has_faction/vampire");
        public static final TagKey<Biome> IS_HUNTER_BIOME = tag("has_faction/hunter");

        private Biomes() {
        }

        private static @NotNull TagKey<Biome> tag(@NotNull String path) {
            return TagKey.create(Registries.BIOME, id(path));
        }

        public static final class HasSpawn {
            public static final TagKey<Biome> VAMPIRE = tag("has_spawn/vampire");
            public static final TagKey<Biome> ADVANCED_VAMPIRE = tag("has_spawn/advanced_vampire");
            public static final TagKey<Biome> HUNTER = tag("has_spawn/hunter");
            public static final TagKey<Biome> ADVANCED_HUNTER = tag("has_spawn/advanced_hunter");

            private HasSpawn() {
            }
        }

        public static final class NoSpawn {
            public static final TagKey<Biome> VAMPIRE = tag("no_spawn/vampire");
            public static final TagKey<Biome> ADVANCED_VAMPIRE = tag("no_spawn/advanced_vampire");
            public static final TagKey<Biome> HUNTER = tag("no_spawn/hunter");
            public static final TagKey<Biome> ADVANCED_HUNTER = tag("no_spawn/advanced_hunter");

            private NoSpawn() {
            }
        }

        public static final class HasStructure {
            public static final TagKey<Biome> VAMPIRE_HUT = tag("has_structure/vampire_hut");
            public static final TagKey<Biome> CRYPT = tag("has_structure/crypt");
            public static final TagKey<Biome> VAMPIRE_DUNGEON = tag("has_structure/vampire_dungeon");

            private HasStructure() {
            }
        }
    }

    public static final class DamageTypes {
        public static final TagKey<DamageType> ENTITY_PHYSICAL = tag("entity_physical");
        public static final TagKey<DamageType> MOTHER_RESISTANT_TO = tag("mother_resistant_to");

        private DamageTypes() {
        }

        private static @NotNull TagKey<DamageType> tag(@NotNull String path) {
            return TagKey.create(Registries.DAMAGE_TYPE, id(path));
        }
    }

    public static final class Items {
        public static final TagKey<Item> DARK_STONE = tag("dark_stone");
        public static final TagKey<Item> DARK_STONE_BRICKS = tag("dark_stone_bricks");
        public static final TagKey<Item> POLISHED_DARK_STONE = tag("polished_dark_brick");
        public static final TagKey<Item> COBBLED_DARK_STONE = tag("cobbled_dark_brick");
        public static final TagKey<Item> DARK_STONE_TILES = tag("dark_brick_tiles");
        public static final TagKey<Item> NO_SPAWN = tag("no_spawn");
        public static final TagKey<Item> VAMPIRE_SPAWN = tag("vampire_spawn");
        public static final TagKey<Item> HUNTER_COAT = tag("armo/hunter_coat");
        public static final TagKey<Item> ARMOR_OF_SWIFTNESS = tag("armor/armor_of_swiftness");
        public static final TagKey<Item> VAMPIRE_CLOAK = tag("vampire_cloak");
        public static final TagKey<Item> APPLICABLE_OIL_SWORD = tag("applicable_oil/sword");
        public static final TagKey<Item> APPLICABLE_OIL_PICKAXE = tag("applicable_oil/pickaxe");
        public static final TagKey<Item> APPLICABLE_OIL_ARMOR = tag("applicable_oil/armor");
        public static final TagKey<Item> PURE_BLOOD = tag("pure_blood");
        public static final TagKey<Item> VAMPIRE_BEACON_PAYMENT_ITEM = tag("vampire_beacon_payment_item");

        private Items() {
        }

        private static @NotNull TagKey<Item> tag(@NotNull String path) {
            return TagKey.create(Registries.ITEM, id(path));
        }
    }

    public static final class Tasks {
        public static final TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> IS_UNIQUE = tag("is_unique");
        public static final TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> HAS_FACTION = tag("has_faction");
        public static final TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> IS_VAMPIRE = tag("has_faction/vampire");
        public static final TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> IS_HUNTER = tag("has_faction/hunter");
        public static final TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> AWARDS_LORD_LEVEL = tag("awards_lord_level");

        private Tasks() {
        }

        private static @NotNull TagKey<de.teamlapen.vampirism.api.entity.player.task.Task> tag(@NotNull String path) {
            return TagKey.create(de.teamlapen.vampirism.api.VampirismRegistries.TASK_ID, id(path));
        }
    }

    public static final class PoiTypes {
        public static final TagKey<PoiType> HAS_FACTION = tag("has_faction");
        public static final TagKey<PoiType> IS_VAMPIRE = tag("is_vampire");
        public static final TagKey<PoiType> IS_HUNTER = tag("is_hunter");

        private PoiTypes() {
        }

        private static TagKey<PoiType> tag(String path) {
            return TagKey.create(Registries.POINT_OF_INTEREST_TYPE, id(path));
        }
    }

    public static final class Professions {
        public static final TagKey<VillagerProfession> HAS_FACTION = tag("has_faction");
        public static final TagKey<VillagerProfession> IS_VAMPIRE = tag("is_vampire");
        public static final TagKey<VillagerProfession> IS_HUNTER = tag("is_hunter");

        private Professions() {
        }

        private static TagKey<VillagerProfession> tag(String path) {
            return TagKey.create(Registries.VILLAGER_PROFESSION, id(path));
        }
    }
}
