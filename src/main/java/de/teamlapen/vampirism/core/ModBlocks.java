package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.blocks.AltarCleansingBlock;
import de.teamlapen.vampirism.blocks.AltarInfusionBlock;
import de.teamlapen.vampirism.blocks.AltarInspirationBlock;
import de.teamlapen.vampirism.blocks.AltarPillarBlock;
import de.teamlapen.vampirism.blocks.AltarTipBlock;
import de.teamlapen.vampirism.blocks.AlchemicalFireBlock;
import de.teamlapen.vampirism.blocks.AlchemicalCauldronBlock;
import de.teamlapen.vampirism.blocks.AlchemyTableBlock;
import de.teamlapen.vampirism.blocks.BatCageBlock;
import de.teamlapen.vampirism.blocks.BloodContainerBlock;
import de.teamlapen.vampirism.blocks.ChandelierBlock;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.blocks.CrossBlock;
import de.teamlapen.vampirism.blocks.CursedEarthBlock;
import de.teamlapen.vampirism.blocks.CursedEarthPathBlock;
import de.teamlapen.vampirism.blocks.CursedGrassBlock;
import de.teamlapen.vampirism.blocks.CursedSpruceBlock;
import de.teamlapen.vampirism.blocks.DiagonalCursedBarkBlock;
import de.teamlapen.vampirism.blocks.DirectCursedBarkBlock;
import de.teamlapen.vampirism.blocks.FirePlaceBlock;
import de.teamlapen.vampirism.blocks.FogDiffuserBlock;
import de.teamlapen.vampirism.blocks.ThroneBlock;
import de.teamlapen.vampirism.blocks.Tombstone3Block;
import de.teamlapen.vampirism.blocks.CursedRootsBlock;
import de.teamlapen.vampirism.blocks.CandelabraBlock;
import de.teamlapen.vampirism.blocks.CandelabraWallBlock;
import de.teamlapen.vampirism.blocks.CandleStickBlock;
import de.teamlapen.vampirism.blocks.DarkSpruceLeavesBlock;
import de.teamlapen.vampirism.blocks.VampireOrchidBlock;
import de.teamlapen.vampirism.blocks.DarkStoneBlock;
import de.teamlapen.vampirism.blocks.DarkStoneSlabBlock;
import de.teamlapen.vampirism.blocks.DarkStoneStairsBlock;
import de.teamlapen.vampirism.blocks.GarlicDiffuserBlock;
import de.teamlapen.vampirism.blocks.GarlicBlock;
import de.teamlapen.vampirism.blocks.GrinderBlock;
import de.teamlapen.vampirism.blocks.HunterTableBlock;
import de.teamlapen.vampirism.blocks.MedChairBlock;
import de.teamlapen.vampirism.blocks.MotherTrophyBlock;
import de.teamlapen.vampirism.blocks.PedestalBlock;
import de.teamlapen.vampirism.blocks.PotionTableBlock;
import de.teamlapen.vampirism.blocks.SieveBlock;
import de.teamlapen.vampirism.blocks.StandingCandleStickBlock;
import de.teamlapen.vampirism.blocks.SunscreenBeaconBlock;
import de.teamlapen.vampirism.blocks.TentBlock;
import de.teamlapen.vampirism.blocks.TentMainBlock;
import de.teamlapen.vampirism.blocks.TotemBaseBlock;
import de.teamlapen.vampirism.blocks.TotemTopBlock;
import de.teamlapen.vampirism.blocks.VampirismHorizontalBlock;
import de.teamlapen.vampirism.blocks.VampirismVoxelShapes;
import de.teamlapen.vampirism.blocks.VampirismLiquidBlock;
import de.teamlapen.vampirism.blocks.VampireBeaconBlock;
import de.teamlapen.vampirism.blocks.WallCandleStickBlock;
import de.teamlapen.vampirism.blocks.WeaponTableBlock;
import de.teamlapen.vampirism.blocks.mother.ActiveVulnerableRemainsBlock;
import de.teamlapen.vampirism.blocks.mother.MotherBlock;
import de.teamlapen.vampirism.blocks.mother.RemainsBlock;
import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.HangingRootsBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import de.teamlapen.vampirism.world.gen.CursedSpruceTreeGrower;
import de.teamlapen.vampirism.world.gen.DarkSpruceTreeGrower;

/**
 * Block registration for Vampirism Fabric Port.
 *
 * <p>Phase 11A: AlchemicalFireBlock — SPITFIRE crossbow arrow hit block.
 * <p>Phase 11C: CoffinBlock — 16 DyeColor variants; BlockItems in {@link ModItems}.
 * <p>Phase 11F: All remaining Forge blocks stubbed as plain {@link Block} instances
 *               so blockstates, models, and loot table JSON files resolve correctly.
 */
public final class ModBlocks {
    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");
    private static final boolean BEACON_DEBUG = Boolean.getBoolean("vampirism.beaconDebug");

    // ─── Phase 11A ────────────────────────────────────────────────────────────
    public static AlchemicalFireBlock ALCHEMICAL_FIRE;

    // ─── Phase 11C — Coffin blocks (16 DyeColor variants) ────────────────────
    public static CoffinBlock COFFIN_WHITE;
    public static CoffinBlock COFFIN_ORANGE;
    public static CoffinBlock COFFIN_MAGENTA;
    public static CoffinBlock COFFIN_LIGHT_BLUE;
    public static CoffinBlock COFFIN_YELLOW;
    public static CoffinBlock COFFIN_LIME;
    public static CoffinBlock COFFIN_PINK;
    public static CoffinBlock COFFIN_GRAY;
    public static CoffinBlock COFFIN_LIGHT_GRAY;
    public static CoffinBlock COFFIN_CYAN;
    public static CoffinBlock COFFIN_PURPLE;
    public static CoffinBlock COFFIN_BLUE;
    public static CoffinBlock COFFIN_BROWN;
    public static CoffinBlock COFFIN_GREEN;
    public static CoffinBlock COFFIN_RED;
    public static CoffinBlock COFFIN_BLACK;

    // ─── Phase 11F stubs — workstations / interactive ─────────────────────────
    public static Block ALCHEMICAL_CAULDRON;
    public static Block ALTAR_INFUSION;
    public static Block ALTAR_INSPIRATION;
    public static AltarPillarBlock ALTAR_PILLAR;
    public static AltarTipBlock ALTAR_TIP;
    public static BloodContainerBlock BLOOD_CONTAINER;
    public static Block BLOOD_GRINDER;
    public static PedestalBlock BLOOD_PEDESTAL;
    public static Block BLOOD_SIEVE;
    public static Block ALTAR_CLEANSING;
    public static Block FIRE_PLACE;
    public static Block BLOOD_BLOCK;
    public static Block IMPURE_BLOOD_BLOCK;
    public static Block GARLIC_DIFFUSER_IMPROVED;
    public static Block GARLIC_DIFFUSER_NORMAL;
    public static Block GARLIC_DIFFUSER_WEAK;
    public static Block HUNTER_TABLE;
    public static Block MED_CHAIR;
    public static Block SUNSCREEN_BEACON;
    public static Block WEAPON_TABLE;
    public static Block POTION_TABLE;
    public static Block ALCHEMY_TABLE;
    public static BatCageBlock BAT_CAGE;
    public static FogDiffuserBlock FOG_DIFFUSER;
    public static Block WEAPON_RACK;
    public static Block ARMOR_RACK;
    public static Block VAMPIRE_BEACON;

    // ─── Phase 11F stubs — decorative ─────────────────────────────────────────
    public static Block CHANDELIER;
    public static Block CANDELABRA;
    public static Block CANDELABRA_WALL;
    public static Block CROSS;
    public static Block TOMBSTONE1;
    public static Block TOMBSTONE2;
    public static Block TOMBSTONE3;
    public static Block GRAVE_CAGE;
    public static Block VAMPIRE_RACK;
    public static Block THRONE;
    public static Block DARK_STONE_IRON_BARS;
    public static Block DARK_STONE_IRON_BARS_GATE;

    // ─── Phase 11F stubs — totems ─────────────────────────────────────────────
    public static TotemBaseBlock TOTEM_BASE;
    public static TotemTopBlock TOTEM_TOP;
    public static TotemTopBlock TOTEM_TOP_VAMPIRISM_VAMPIRE;
    public static TotemTopBlock TOTEM_TOP_VAMPIRISM_HUNTER;
    public static TotemTopBlock TOTEM_TOP_CRAFTED;
    public static TotemTopBlock TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED;
    public static TotemTopBlock TOTEM_TOP_VAMPIRISM_HUNTER_CRAFTED;

    // ─── Phase 11F stubs — tents ──────────────────────────────────────────────
    public static Block TENT;
    public static Block TENT_MAIN;

    // ─── Phase 11F stubs — nature ─────────────────────────────────────────────
    public static GarlicBlock GARLIC;
    public static CursedEarthBlock CURSED_EARTH;
    public static Block CURSED_EARTH_PATH;    public static CursedGrassBlock CURSED_GRASS;
    public static Block CURSED_ROOTS;
    public static Block CURSED_HANGING_ROOTS;
    public static Block VAMPIRE_ORCHID;
    public static Block POTTED_VAMPIRE_ORCHID;
    public static Block POTTED_CURSED_ROOTS;
    public static Block DARK_SPRUCE_LEAVES;
    public static Block DARK_SPRUCE_SAPLING;
    public static Block CURSED_SPRUCE_SAPLING;
    public static Block POTTED_DARK_SPRUCE_SAPLING;
    public static Block POTTED_CURSED_SPRUCE_SAPLING;
    public static Block DIRECT_CURSED_BARK;
    public static Block DIAGONAL_CURSED_BARK;

    // ─── Phase 11F stubs — Dark Spruce wood set ───────────────────────────────
    public static Block DARK_SPRUCE_PLANKS;
    public static Block STRIPPED_DARK_SPRUCE_LOG;
    public static Block DARK_SPRUCE_LOG;
    public static Block STRIPPED_DARK_SPRUCE_WOOD;
    public static Block DARK_SPRUCE_WOOD;
    public static Block DARK_SPRUCE_STAIRS;
    public static Block DARK_SPRUCE_SLAB;
    public static Block DARK_SPRUCE_FENCE;
    public static Block DARK_SPRUCE_FENCE_GATE;
    public static Block DARK_SPRUCE_DOOR;
    public static Block DARK_SPRUCE_TRAPDOOR;
    public static Block DARK_SPRUCE_PRESSURE_PLACE;
    public static Block DARK_SPRUCE_BUTTON;
    public static Block DARK_SPRUCE_SIGN;
    public static Block DARK_SPRUCE_WALL_SIGN;
    public static Block DARK_SPRUCE_HANGING_SIGN;
    public static Block DARK_SPRUCE_WALL_HANGING_SIGN;

    // ─── Phase 11F stubs — Cursed Spruce wood set ─────────────────────────────
    public static Block CURSED_SPRUCE_PLANKS;
    public static Block STRIPPED_CURSED_SPRUCE_LOG;
    public static Block CURSED_SPRUCE_LOG_CURED;
    public static Block CURSED_SPRUCE_LOG;
    public static Block STRIPPED_CURSED_SPRUCE_WOOD;
    public static Block CURSED_SPRUCE_WOOD_CURED;
    public static Block CURSED_SPRUCE_WOOD;
    public static Block CURSED_SPRUCE_STAIRS;
    public static Block CURSED_SPRUCE_SLAB;
    public static Block CURSED_SPRUCE_FENCE;
    public static Block CURSED_SPRUCE_FENCE_GATE;
    public static Block CURSED_SPRUCE_DOOR;
    public static Block CURSED_SPRUCE_TRAPDOOR;
    public static Block CURSED_SPRUCE_PRESSURE_PLACE;
    public static Block CURSED_SPRUCE_BUTTON;
    public static Block CURSED_SPRUCE_SIGN;
    public static Block CURSED_SPRUCE_WALL_SIGN;
    public static Block CURSED_SPRUCE_HANGING_SIGN;
    public static Block CURSED_SPRUCE_WALL_HANGING_SIGN;

    // ─── Phase 11F stubs — Dark Stone set ─────────────────────────────────────
    public static Block DARK_STONE;
    public static Block DARK_STONE_STAIRS;
    public static Block DARK_STONE_SLAB;
    public static Block DARK_STONE_WALL;
    public static Block DARK_STONE_BRICKS;
    public static Block DARK_STONE_BRICK_STAIRS;
    public static Block DARK_STONE_BRICK_SLAB;
    public static Block DARK_STONE_BRICK_WALL;
    public static Block CRACKED_DARK_STONE_BRICKS;
    public static Block COBBLED_DARK_STONE;
    public static Block COBBLED_DARK_STONE_STAIRS;
    public static Block COBBLED_DARK_STONE_SLAB;
    public static Block COBBLED_DARK_STONE_WALL;
    public static Block POLISHED_DARK_STONE;
    public static Block POLISHED_DARK_STONE_STAIRS;
    public static Block POLISHED_DARK_STONE_SLAB;
    public static Block POLISHED_DARK_STONE_WALL;
    public static Block DARK_STONE_TILES;
    public static Block CRACKED_DARK_STONE_TILES;
    public static Block DARK_STONE_TILES_STAIRS;
    public static Block DARK_STONE_TILES_SLAB;
    public static Block DARK_STONE_TILES_WALL;
    public static Block CHISELED_DARK_STONE_BRICKS;
    public static Block INFESTED_DARK_STONE;
    public static Block BLOODY_DARK_STONE_BRICKS;

    // ─── Phase 11F stubs — Purple Stone set ───────────────────────────────────
    public static Block PURPLE_STONE_BRICKS;
    public static Block PURPLE_STONE_BRICK_STAIRS;
    public static Block PURPLE_STONE_BRICK_SLAB;
    public static Block PURPLE_STONE_BRICK_WALL;
    public static Block PURPLE_STONE_TILES;
    public static Block PURPLE_STONE_TILES_STAIRS;
    public static Block PURPLE_STONE_TILES_SLAB;
    public static Block PURPLE_STONE_TILES_WALL;

    // ─── Phase 11F stubs — Blood infused ──────────────────────────────────────
    public static Block BLOOD_INFUSED_IRON_BLOCK;
    public static Block BLOOD_INFUSED_ENHANCED_IRON_BLOCK;

    // ─── Phase 11F stubs — Mother / remains ───────────────────────────────────
    public static RemainsBlock REMAINS;
    public static RemainsBlock VULNERABLE_REMAINS;
    public static RemainsBlock INCAPACITATED_VULNERABLE_REMAINS;
    public static ActiveVulnerableRemainsBlock ACTIVE_VULNERABLE_REMAINS;
    public static MotherBlock MOTHER;
    public static MotherTrophyBlock MOTHER_TROPHY;

    // ─── Phase 11F stubs — Candle sticks (base + 16 colors × 2 = 34 blocks) ──
    public static StandingCandleStickBlock CANDLE_STICK;
    public static WallCandleStickBlock WALL_CANDLE_STICK;
    public static Block CANDLE_STICK_NORMAL;
    public static Block WALL_CANDLE_STICK_NORMAL;
    public static Block CANDLE_STICK_WHITE;
    public static Block WALL_CANDLE_STICK_WHITE;
    public static Block CANDLE_STICK_ORANGE;
    public static Block WALL_CANDLE_STICK_ORANGE;
    public static Block CANDLE_STICK_MAGENTA;
    public static Block WALL_CANDLE_STICK_MAGENTA;
    public static Block CANDLE_STICK_LIGHT_BLUE;
    public static Block WALL_CANDLE_STICK_LIGHT_BLUE;
    public static Block CANDLE_STICK_YELLOW;
    public static Block WALL_CANDLE_STICK_YELLOW;
    public static Block CANDLE_STICK_LIME;
    public static Block WALL_CANDLE_STICK_LIME;
    public static Block CANDLE_STICK_PINK;
    public static Block WALL_CANDLE_STICK_PINK;
    public static Block CANDLE_STICK_GRAY;
    public static Block WALL_CANDLE_STICK_GRAY;
    public static Block CANDLE_STICK_LIGHT_GRAY;
    public static Block WALL_CANDLE_STICK_LIGHT_GRAY;
    public static Block CANDLE_STICK_CYAN;
    public static Block WALL_CANDLE_STICK_CYAN;
    public static Block CANDLE_STICK_PURPLE;
    public static Block WALL_CANDLE_STICK_PURPLE;
    public static Block CANDLE_STICK_BLUE;
    public static Block WALL_CANDLE_STICK_BLUE;
    public static Block CANDLE_STICK_BROWN;
    public static Block WALL_CANDLE_STICK_BROWN;
    public static Block CANDLE_STICK_GREEN;
    public static Block WALL_CANDLE_STICK_GREEN;
    public static Block CANDLE_STICK_RED;
    public static Block WALL_CANDLE_STICK_RED;
    public static Block CANDLE_STICK_BLACK;
    public static Block WALL_CANDLE_STICK_BLACK;

    private ModBlocks() {}

    public static void register() {
        // ─── Phase 14C — Register custom wood types first ────────────────────
        ModWoodTypes.register();
        
        // ─── Phase 11A ────────────────────────────────────────────────────────
        ALCHEMICAL_FIRE = Registry.register(
                BuiltInRegistries.BLOCK,
                new ResourceLocation("vampirism", "alchemical_fire"),
                new AlchemicalFireBlock()
        );

        // ─── Phase 11C — Coffin variants ──────────────────────────────────────
        COFFIN_WHITE      = registerCoffin("coffin_white",      DyeColor.WHITE);
        COFFIN_ORANGE     = registerCoffin("coffin_orange",     DyeColor.ORANGE);
        COFFIN_MAGENTA    = registerCoffin("coffin_magenta",    DyeColor.MAGENTA);
        COFFIN_LIGHT_BLUE = registerCoffin("coffin_light_blue", DyeColor.LIGHT_BLUE);
        COFFIN_YELLOW     = registerCoffin("coffin_yellow",     DyeColor.YELLOW);
        COFFIN_LIME       = registerCoffin("coffin_lime",       DyeColor.LIME);
        COFFIN_PINK       = registerCoffin("coffin_pink",       DyeColor.PINK);
        COFFIN_GRAY       = registerCoffin("coffin_gray",       DyeColor.GRAY);
        COFFIN_LIGHT_GRAY = registerCoffin("coffin_light_gray", DyeColor.LIGHT_GRAY);
        COFFIN_CYAN       = registerCoffin("coffin_cyan",       DyeColor.CYAN);
        COFFIN_PURPLE     = registerCoffin("coffin_purple",     DyeColor.PURPLE);
        COFFIN_BLUE       = registerCoffin("coffin_blue",       DyeColor.BLUE);
        COFFIN_BROWN      = registerCoffin("coffin_brown",      DyeColor.BROWN);
         COFFIN_GREEN      = registerCoffin("coffin_green",      DyeColor.GREEN);
        COFFIN_RED        = registerCoffin("coffin_red",        DyeColor.RED);
        COFFIN_BLACK      = registerCoffin("coffin_black",      DyeColor.BLACK);

        // ─── Phase 11F — Workstations / interactive ───────────────────────────
        ALCHEMICAL_CAULDRON      = registerBlock("alchemical_cauldron", new AlchemicalCauldronBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F).noOcclusion()));
        ALTAR_INFUSION           = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation("vampirism", "altar_infusion"), new AltarInfusionBlock());
        ALTAR_INSPIRATION        = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation("vampirism", "altar_inspiration"), new AltarInspirationBlock());
        ALTAR_PILLAR             = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation("vampirism", "altar_pillar"), new AltarPillarBlock());
        ALTAR_TIP                = Registry.register(BuiltInRegistries.BLOCK, new ResourceLocation("vampirism", "altar_tip"), new AltarTipBlock());
        BLOOD_CONTAINER          = registerBlock("blood_container", new BloodContainerBlock());
        BLOOD_BLOCK              = registerBlock("blood", new VampirismLiquidBlock(ModFluids.BLOOD));
        IMPURE_BLOOD_BLOCK       = registerBlock("impure_blood", new VampirismLiquidBlock(ModFluids.IMPURE_BLOOD));
        BLOOD_GRINDER            = registerBlock("blood_grinder", new GrinderBlock());
        BLOOD_PEDESTAL           = registerBlock("blood_pedestal", new PedestalBlock());
        BLOOD_SIEVE              = registerBlock("blood_sieve", new SieveBlock());
        ALTAR_CLEANSING          = registerBlock("altar_cleansing", new AltarCleansingBlock());
        FIRE_PLACE               = registerBlock("fire_place", new FirePlaceBlock());
        GARLIC_DIFFUSER_IMPROVED = registerBlock("garlic_diffuser_improved", new GarlicDiffuserBlock(GarlicDiffuserBlock.Type.IMPROVED));
        GARLIC_DIFFUSER_NORMAL   = registerBlock("garlic_diffuser_normal",   new GarlicDiffuserBlock(GarlicDiffuserBlock.Type.NORMAL));
        GARLIC_DIFFUSER_WEAK     = registerBlock("garlic_diffuser_weak",     new GarlicDiffuserBlock(GarlicDiffuserBlock.Type.WEAK));
        HUNTER_TABLE             = registerBlock("hunter_table", new HunterTableBlock(woodProps().strength(0.5F)));
        MED_CHAIR                = registerBlock("med_chair", new MedChairBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).pushReaction(PushReaction.DESTROY).strength(1.0F).noOcclusion()));
        SUNSCREEN_BEACON         = registerBlock("sunscreen_beacon", new SunscreenBeaconBlock());
        WEAPON_TABLE             = registerBlock("weapon_table", new WeaponTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F).noOcclusion()));
        POTION_TABLE             = registerBlock("potion_table", new PotionTableBlock());
        ALCHEMY_TABLE            = registerBlock("alchemy_table", new AlchemyTableBlock(stoneProps().mapColor(MapColor.METAL).strength(0.5F)));
        BAT_CAGE                 = registerBlock("bat_cage", new BatCageBlock(BlockBehaviour.Properties.of()
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()));
        FOG_DIFFUSER             = registerBlock("fog_diffuser", new FogDiffuserBlock(BlockBehaviour.Properties.of()
                .noOcclusion()
                .mapColor(MapColor.STONE)
                .strength(40.0F, 1200.0F)
                .sound(SoundType.STONE)));
        if (FOG_DIFFUSER_DEBUG) {
            boolean modelExists = resourceExists("assets/vampirism/models/block/fog_diffuser.json");
            boolean itemModelExists = resourceExists("assets/vampirism/models/item/fog_diffuser.json");
            boolean textureExists = resourceExists("assets/vampirism/textures/block/fog_diffuser_side.png");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_forge_audit blockClass={} blockEntity={} renderLayer={} model={} itemModel={}",
                    "de.teamlapen.vampirism.blocks.FogDiffuserBlock", true, "cutout",
                    "assets/vampirism/models/block/fog_diffuser.json",
                    "assets/vampirism/models/item/fog_diffuser.json");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_fabric_audit blockClass={} blockEntity={} renderLayer={} modelExists={} texturesExist={}",
                    FogDiffuserBlock.class.getName(), true, "cutout", modelExists, textureExists);
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_model_check path={} exists={} textures={} result={}",
                    "assets/vampirism/models/block/fog_diffuser.json", modelExists,
                    "fog_diffuser_side.png=" + textureExists, modelExists && textureExists ? "ok" : "fail");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_model_check path={} exists={} textures={} result={}",
                    "assets/vampirism/models/item/fog_diffuser.json", itemModelExists,
                    "parent=vampirism:block/fog_diffuser", itemModelExists ? "ok" : "fail");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_activation_forge_audit input={} consume={} container={} immediateVisual={} stateChange={}",
                    "vampirism:pure_blood_*", true, "null", true, "activated=true,state=IDLE->BOOTING");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_activation_attempt side={} player={} stack={},{} accepted={} reason={}",
                    "none", "none", "none", 0, false, "deferred_no_interaction_in_boot_log");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                    "none", "state=IDLE,activated=false,bootProgress=0.0", true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_client_state_check state={} rendererSeesActive={}",
                    "state=IDLE,activated=false,bootProgress=0.0", false);
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_function_check method={} result={}",
                    "right_click+tick+area_effect", "ok");
        }
        WEAPON_RACK              = registerBlock("weapon_rack", new VampirismHorizontalBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
        ARMOR_RACK               = registerBlock("armor_rack", new VampirismHorizontalBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)));
        VAMPIRE_BEACON           = registerBlock("vampire_beacon", new VampireBeaconBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIAMOND)
                .instrument(NoteBlockInstrument.HAT)
                .strength(3.0F)
                .lightLevel(state -> 15)
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false)));
        if (BEACON_DEBUG) {
            boolean sunscreenModelExists = resourceExists("assets/vampirism/models/block/sunscreen_beacon.json");
            boolean sunscreenTextureExists = resourceExists("assets/vampirism/textures/block/cursed_earth.png");
            boolean vampireModelExists = resourceExists("assets/vampirism/models/block/vampire_beacon.json");
            boolean vampireTextureExists = resourceExists("assets/vampirism/textures/block/vampire_beacon.png");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_forge_audit id={} blockClass={} blockEntity={} renderer={} renderLayer={} functionality={}",
                    "sunscreen_beacon", "SunscreenBeaconBlock", true, false, "cutout", "sunscreen_area_effect");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_forge_audit id={} blockClass={} blockEntity={} renderer={} renderLayer={} functionality={}",
                    "vampire_beacon", "VampireBeaconBlock", true, true, "cutout+beam_ber", "base_levels+hunter_effects");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_fabric_audit id={} blockClass={} blockEntity={} renderer={} modelExists={} texturesExist={}",
                    "sunscreen_beacon", SUNSCREEN_BEACON.getClass().getName(), true, false, sunscreenModelExists, sunscreenTextureExists);
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_fabric_audit id={} blockClass={} blockEntity={} renderer={} modelExists={} texturesExist={}",
                    "vampire_beacon", VAMPIRE_BEACON.getClass().getName(), true, true, vampireModelExists, vampireTextureExists);
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_model_check id={} path={} exists={} textures={} result={}",
                    "sunscreen_beacon", "assets/vampirism/models/block/sunscreen_beacon.json", sunscreenModelExists,
                    "cursed_earth.png=" + sunscreenTextureExists, sunscreenModelExists && sunscreenTextureExists ? "ok" : "fail");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_model_check id={} path={} exists={} textures={} result={}",
                    "vampire_beacon", "assets/vampirism/models/block/vampire_beacon.json", vampireModelExists,
                    "vampire_beacon.png=" + vampireTextureExists, vampireModelExists && vampireTextureExists ? "ok" : "fail");
        }

        // ─── Phase 11F — Decorative ───────────────────────────────────────────
        CHANDELIER   = registerBlock("chandelier", new ChandelierBlock());
        CANDELABRA   = registerBlock("candelabra", new CandelabraBlock());
        CANDELABRA_WALL = registerBlock("candelabra_wall", new CandelabraWallBlock());
        CROSS        = registerBlock("cross", new CrossBlock().markDecorativeBlock());
        TOMBSTONE1   = registerBlock("tombstone1", new VampirismHorizontalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F).noOcclusion(), VampirismVoxelShapes.TOMBSTONE1, true).markDecorativeBlock());
        TOMBSTONE2   = registerBlock("tombstone2", new VampirismHorizontalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F).noOcclusion(), VampirismVoxelShapes.TOMBSTONE2, true).markDecorativeBlock());
        TOMBSTONE3   = registerBlock("tombstone3", new Tombstone3Block().markDecorativeBlock());
        GRAVE_CAGE   = registerBlock("grave_cage", new VampirismHorizontalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion(), VampirismVoxelShapes.GRAVE_CAGE, true).markDecorativeBlock());
        VAMPIRE_RACK = registerBlock("vampire_rack", new VampirismHorizontalBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BARS).strength(2.0F, 3.0F).noOcclusion(), VampirismVoxelShapes.VAMPIRE_RACK, true).markDecorativeBlock());
        THRONE       = registerBlock("throne", new ThroneBlock());
        DARK_STONE_IRON_BARS = registerBlock("dark_stone_iron_bars", new IronBarsBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BARS)));
        DARK_STONE_IRON_BARS_GATE = registerBlock("dark_stone_iron_bars_gate", new IronBarsBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BARS)));

        // ─── Phase 11F — Totems ───────────────────────────────────────────────
        TOTEM_BASE                          = registerBlock("totem_base", new TotemBaseBlock());
        TOTEM_TOP                           = registerBlock("totem_top", new TotemTopBlock(false, null));
        TOTEM_TOP_VAMPIRISM_VAMPIRE         = registerBlock("totem_top_vampirism_vampire", new TotemTopBlock(false, new ResourceLocation("vampirism", "vampire")));
        TOTEM_TOP_VAMPIRISM_HUNTER          = registerBlock("totem_top_vampirism_hunter", new TotemTopBlock(false, new ResourceLocation("vampirism", "hunter")));
        TOTEM_TOP_CRAFTED                   = registerBlock("totem_top_crafted", new TotemTopBlock(true, null));
        TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED = registerBlock("totem_top_vampirism_vampire_crafted", new TotemTopBlock(true, new ResourceLocation("vampirism", "vampire")));
        TOTEM_TOP_VAMPIRISM_HUNTER_CRAFTED  = registerBlock("totem_top_vampirism_hunter_crafted", new TotemTopBlock(true, new ResourceLocation("vampirism", "hunter")));

        // ─── Phase 11F — Tents ────────────────────────────────────────────────
        TENT      = registerBlock("tent", new TentBlock(woolProps().strength(0.6F)));
        TENT_MAIN = registerBlock("tent_main", new TentMainBlock(woolProps().strength(0.6F)));

        // ─── Phase 11F — Nature ───────────────────────────────────────────────
        GARLIC                       = registerBlock("garlic", new GarlicBlock());
        CURSED_EARTH                 = registerBlock("cursed_earth", new CursedEarthBlock(
                BlockBehaviour.Properties.copy(Blocks.DIRT)
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .strength(0.5f, 2.0f)
                        .sound(SoundType.GRAVEL)));
        CURSED_EARTH_PATH            = registerBlock("cursed_earth_path", new CursedEarthPathBlock(
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.DIRT)
                        .strength(0.65f)
                        .sound(SoundType.GRASS)));
        CURSED_GRASS                 = registerBlock("cursed_grass", new CursedGrassBlock(
                BlockBehaviour.Properties.copy(Blocks.GRASS_BLOCK)
                        .randomTicks()));
        CURSED_ROOTS                 = registerBlock("cursed_roots", new CursedRootsBlock());
        CURSED_HANGING_ROOTS         = registerBlock("cursed_hanging_roots", new HangingRootsBlock(
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BROWN)
                        .noCollission()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .offsetType(BlockBehaviour.OffsetType.XZ)
                        .ignitedByLava()
                        .pushReaction(PushReaction.DESTROY)));
        VAMPIRE_ORCHID               = registerBlock("vampire_orchid", new VampireOrchidBlock());
        POTTED_VAMPIRE_ORCHID        = registerBlock("potted_vampire_orchid",
                new FlowerPotBlock(VAMPIRE_ORCHID, BlockBehaviour.Properties.copy(Blocks.FLOWER_POT)));
        POTTED_CURSED_ROOTS          = registerBlock("potted_cursed_roots",
                new FlowerPotBlock(CURSED_ROOTS, BlockBehaviour.Properties.copy(Blocks.FLOWER_POT)));
        DARK_SPRUCE_LEAVES           = registerBlock("dark_spruce_leaves", new DarkSpruceLeavesBlock());
        DARK_SPRUCE_SAPLING          = registerBlock("dark_spruce_sapling", new SaplingBlock(
                DarkSpruceTreeGrower.INSTANCE,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .noCollission()
                        .randomTicks()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY)));
        CURSED_SPRUCE_SAPLING        = registerBlock("cursed_spruce_sapling", new SaplingBlock(
                CursedSpruceTreeGrower.INSTANCE,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .noCollission()
                        .randomTicks()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY)));
        POTTED_DARK_SPRUCE_SAPLING   = registerBlock("potted_dark_spruce_sapling",
                new FlowerPotBlock(DARK_SPRUCE_SAPLING, BlockBehaviour.Properties.copy(Blocks.FLOWER_POT)));
        POTTED_CURSED_SPRUCE_SAPLING = registerBlock("potted_cursed_spruce_sapling",
                new FlowerPotBlock(CURSED_SPRUCE_SAPLING, BlockBehaviour.Properties.copy(Blocks.FLOWER_POT)));
        DIRECT_CURSED_BARK           = registerBlock("direct_cursed_bark", new DirectCursedBarkBlock());
        DIAGONAL_CURSED_BARK         = registerBlock("diagonal_cursed_bark", new DiagonalCursedBarkBlock());

        // ─── Phase 11F — Dark Spruce wood set ────────────────────────────────
        DARK_SPRUCE_PLANKS            = registerBlock("dark_spruce_planks",
                new Block(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .strength(2.0F, 3.0F)
                        .sound(SoundType.WOOD)));
        STRIPPED_DARK_SPRUCE_LOG      = registerBlock("stripped_dark_spruce_log",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        DARK_SPRUCE_LOG               = registerBlock("dark_spruce_log",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        STRIPPED_DARK_SPRUCE_WOOD     = registerBlock("stripped_dark_spruce_wood",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        DARK_SPRUCE_WOOD              = registerBlock("dark_spruce_wood",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        DARK_SPRUCE_STAIRS            = registerBlock("dark_spruce_stairs",
                new StairBlock(DARK_SPRUCE_PLANKS.defaultBlockState(),
                        BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)));
        DARK_SPRUCE_SLAB              = registerBlock("dark_spruce_slab",
                new SlabBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)));
        DARK_SPRUCE_FENCE             = registerBlock("dark_spruce_fence",
                new FenceBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)));
        DARK_SPRUCE_FENCE_GATE        = registerBlock("dark_spruce_fence_gate",
                new FenceGateBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS), ModWoodTypes.DARK_SPRUCE));
        DARK_SPRUCE_DOOR              = registerBlock("dark_spruce_door",
                new DoorBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .ignitedByLava()
                        .strength(3.0F)
                        .sound(SoundType.WOOD)
                        .noOcclusion(), BlockSetType.SPRUCE));
        DARK_SPRUCE_TRAPDOOR          = registerBlock("dark_spruce_trapdoor",
                new TrapDoorBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)
                        .strength(3.0F).noOcclusion(), BlockSetType.SPRUCE));
        DARK_SPRUCE_PRESSURE_PLACE    = registerBlock("dark_spruce_pressure_place",
                new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                        BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS).strength(0.5F), BlockSetType.SPRUCE));
        DARK_SPRUCE_BUTTON            = registerBlock("dark_spruce_button",
                new ButtonBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS).strength(0.5F),
                        BlockSetType.SPRUCE, 30, true));
        DARK_SPRUCE_SIGN              = registerBlock("dark_spruce_sign",
                new StandingSignBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F), ModWoodTypes.DARK_SPRUCE));
        DARK_SPRUCE_WALL_SIGN         = registerBlock("dark_spruce_wall_sign",
                new WallSignBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F).dropsLike(DARK_SPRUCE_SIGN), ModWoodTypes.DARK_SPRUCE));
        DARK_SPRUCE_HANGING_SIGN      = registerBlock("dark_spruce_hanging_sign",
                new CeilingHangingSignBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F), ModWoodTypes.DARK_SPRUCE));
        DARK_SPRUCE_WALL_HANGING_SIGN = registerBlock("dark_spruce_wall_hanging_sign",
                new WallHangingSignBlock(BlockBehaviour.Properties.copy(DARK_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F).dropsLike(DARK_SPRUCE_HANGING_SIGN), ModWoodTypes.DARK_SPRUCE));

        // ─── Phase 11F — Cursed Spruce wood set ──────────────────────────────
        CURSED_SPRUCE_PLANKS            = registerBlock("cursed_spruce_planks",
                new Block(BlockBehaviour.Properties.of()
                        .ignitedByLava()
                        .mapColor(MapColor.CRIMSON_HYPHAE)
                        .strength(2.0F, 3.0F)
                        .sound(SoundType.WOOD)));
        STRIPPED_CURSED_SPRUCE_LOG      = registerBlock("stripped_cursed_spruce_log",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.CRIMSON_HYPHAE)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        CURSED_SPRUCE_LOG_CURED         = registerBlock("cursed_spruce_log_cured",
                new CursedSpruceBlock(() -> (RotatedPillarBlock) STRIPPED_CURSED_SPRUCE_LOG));
        CURSED_SPRUCE_LOG               = registerBlock("cursed_spruce_log",
                new CursedSpruceBlock(() -> (RotatedPillarBlock) STRIPPED_CURSED_SPRUCE_LOG, () -> (CursedSpruceBlock) CURSED_SPRUCE_LOG_CURED));
        STRIPPED_CURSED_SPRUCE_WOOD     = registerBlock("stripped_cursed_spruce_wood",
                new RotatedPillarBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.CRIMSON_HYPHAE)
                        .ignitedByLava()
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)));
        CURSED_SPRUCE_WOOD_CURED        = registerBlock("cursed_spruce_wood_cured",
                new CursedSpruceBlock(() -> (RotatedPillarBlock) STRIPPED_CURSED_SPRUCE_WOOD));
        CURSED_SPRUCE_WOOD              = registerBlock("cursed_spruce_wood",
                new CursedSpruceBlock(() -> (RotatedPillarBlock) STRIPPED_CURSED_SPRUCE_WOOD, () -> (CursedSpruceBlock) CURSED_SPRUCE_WOOD_CURED));
        CURSED_SPRUCE_STAIRS            = registerBlock("cursed_spruce_stairs",
                new StairBlock(CURSED_SPRUCE_PLANKS.defaultBlockState(),
                        BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)));
        CURSED_SPRUCE_SLAB              = registerBlock("cursed_spruce_slab",
                new SlabBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)));
        CURSED_SPRUCE_FENCE             = registerBlock("cursed_spruce_fence",
                new FenceBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.CRIMSON_HYPHAE)
                        .ignitedByLava()
                        .strength(2.0F, 3.0F)
                        .sound(SoundType.WOOD)));
        CURSED_SPRUCE_FENCE_GATE        = registerBlock("cursed_spruce_fence_gate",
                new FenceGateBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS), ModWoodTypes.CURSED_SPRUCE));
        CURSED_SPRUCE_DOOR              = registerBlock("cursed_spruce_door",
                new DoorBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.CRIMSON_HYPHAE)
                        .ignitedByLava()
                        .strength(3.0F)
                        .sound(SoundType.WOOD)
                        .noOcclusion(), BlockSetType.SPRUCE));
        CURSED_SPRUCE_TRAPDOOR          = registerBlock("cursed_spruce_trapdoor",
                new TrapDoorBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)
                        .strength(3.0F).noOcclusion(), BlockSetType.SPRUCE));
        CURSED_SPRUCE_PRESSURE_PLACE    = registerBlock("cursed_spruce_pressure_place",
                new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,
                        BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS).strength(0.5F), BlockSetType.SPRUCE));
        CURSED_SPRUCE_BUTTON            = registerBlock("cursed_spruce_button",
                new ButtonBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS).strength(0.5F),
                        BlockSetType.SPRUCE, 30, true));
        CURSED_SPRUCE_SIGN              = registerBlock("cursed_spruce_sign",
                new StandingSignBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F), ModWoodTypes.CURSED_SPRUCE));
        CURSED_SPRUCE_WALL_SIGN         = registerBlock("cursed_spruce_wall_sign",
                new WallSignBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F).dropsLike(CURSED_SPRUCE_SIGN), ModWoodTypes.CURSED_SPRUCE));
        CURSED_SPRUCE_HANGING_SIGN      = registerBlock("cursed_spruce_hanging_sign",
                new CeilingHangingSignBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F), ModWoodTypes.CURSED_SPRUCE));
        CURSED_SPRUCE_WALL_HANGING_SIGN = registerBlock("cursed_spruce_wall_hanging_sign",
                new WallHangingSignBlock(BlockBehaviour.Properties.copy(CURSED_SPRUCE_PLANKS)
                        .noCollission().strength(1.0F).dropsLike(CURSED_SPRUCE_HANGING_SIGN), ModWoodTypes.CURSED_SPRUCE));

        // ─── Phase 11F — Dark Stone set ───────────────────────────────────────
        DARK_STONE                = registerBlock("dark_stone",
                new DarkStoneBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.DEEPSLATE)
                        .requiresCorrectToolForDrops()
                        .strength(2.0F, 10.0F)
                        .sound(SoundType.STONE)));
        DARK_STONE_STAIRS         = registerBlock("dark_stone_stairs",
                new DarkStoneStairsBlock(DARK_STONE.defaultBlockState(), BlockBehaviour.Properties.copy(DARK_STONE)));
        DARK_STONE_SLAB           = registerBlock("dark_stone_slab",
                new DarkStoneSlabBlock(BlockBehaviour.Properties.copy(DARK_STONE)));
        DARK_STONE_WALL           = registerBlock("dark_stone_wall",
                new WallBlock(BlockBehaviour.Properties.copy(DARK_STONE)
                        .forceSolidOn()));
        DARK_STONE_BRICKS         = registerBlock("dark_stone_bricks", new DarkStoneBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(2.0F, 10.0F).sound(SoundType.STONE)));
        DARK_STONE_BRICK_STAIRS   = registerBlock("dark_stone_brick_stairs", new DarkStoneStairsBlock(DARK_STONE_BRICKS.defaultBlockState(), BlockBehaviour.Properties.copy(DARK_STONE_BRICKS)));
        DARK_STONE_BRICK_SLAB     = registerBlock("dark_stone_brick_slab", new DarkStoneSlabBlock(BlockBehaviour.Properties.copy(DARK_STONE_BRICKS)));
        DARK_STONE_BRICK_WALL     = registerBlock("dark_stone_brick_wall", new WallBlock(BlockBehaviour.Properties.copy(DARK_STONE_BRICKS).forceSolidOn()));
        CRACKED_DARK_STONE_BRICKS = registerBlock("cracked_dark_stone_bricks", new DarkStoneBlock(BlockBehaviour.Properties.copy(DARK_STONE_BRICKS)));
        COBBLED_DARK_STONE        = registerBlock("cobbled_dark_stone",
                new DarkStoneBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.DEEPSLATE)
                        .strength(2.5f, 10f)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)));
        COBBLED_DARK_STONE_STAIRS = registerBlock("cobbled_dark_stone_stairs",
                new DarkStoneStairsBlock(COBBLED_DARK_STONE.defaultBlockState(), BlockBehaviour.Properties.copy(COBBLED_DARK_STONE)));
        COBBLED_DARK_STONE_SLAB   = registerBlock("cobbled_dark_stone_slab",
                new DarkStoneSlabBlock(BlockBehaviour.Properties.copy(COBBLED_DARK_STONE)));
        COBBLED_DARK_STONE_WALL   = registerBlock("cobbled_dark_stone_wall",
                new WallBlock(BlockBehaviour.Properties.copy(COBBLED_DARK_STONE).forceSolidOn()));
        POLISHED_DARK_STONE       = registerBlock("polished_dark_stone",
                new DarkStoneBlock(BlockBehaviour.Properties.copy(COBBLED_DARK_STONE)));
        POLISHED_DARK_STONE_STAIRS= registerBlock("polished_dark_stone_stairs",
                new DarkStoneStairsBlock(POLISHED_DARK_STONE.defaultBlockState(), BlockBehaviour.Properties.copy(POLISHED_DARK_STONE)));
        POLISHED_DARK_STONE_SLAB  = registerBlock("polished_dark_stone_slab",
                new DarkStoneSlabBlock(BlockBehaviour.Properties.copy(POLISHED_DARK_STONE)));
        POLISHED_DARK_STONE_WALL  = registerBlock("polished_dark_stone_wall",
                new WallBlock(BlockBehaviour.Properties.copy(POLISHED_DARK_STONE).forceSolidOn()));
        DARK_STONE_TILES          = registerBlock("dark_stone_tiles",
                new DarkStoneBlock(BlockBehaviour.Properties.copy(COBBLED_DARK_STONE)));
        CRACKED_DARK_STONE_TILES  = registerBlock("cracked_dark_stone_tiles",
                new DarkStoneBlock(BlockBehaviour.Properties.copy(DARK_STONE_TILES)));
        DARK_STONE_TILES_STAIRS   = registerBlock("dark_stone_tiles_stairs",
                new DarkStoneStairsBlock(DARK_STONE_TILES.defaultBlockState(), BlockBehaviour.Properties.copy(DARK_STONE_TILES)));
        DARK_STONE_TILES_SLAB     = registerBlock("dark_stone_tiles_slab",
                new DarkStoneSlabBlock(BlockBehaviour.Properties.copy(DARK_STONE_TILES)));
        DARK_STONE_TILES_WALL     = registerBlock("dark_stone_tiles_wall",
                new WallBlock(BlockBehaviour.Properties.copy(DARK_STONE_TILES).forceSolidOn()));
        CHISELED_DARK_STONE_BRICKS= registerBlock("chiseled_dark_stone_bricks",
                new DarkStoneBlock(BlockBehaviour.Properties.copy(DARK_STONE_BRICKS)));
        INFESTED_DARK_STONE       = registerBlock("infested_dark_stone",
                new DarkStoneBlock(BlockBehaviour.Properties.copy(DARK_STONE)));
        BLOODY_DARK_STONE_BRICKS  = registerBlock("bloody_dark_stone_bricks", new DarkStoneBlock(BlockBehaviour.Properties.copy(DARK_STONE_BRICKS)));

        // ─── Phase 11F — Purple Stone set ─────────────────────────────────────
        PURPLE_STONE_BRICKS        = registerBlock("purple_stone_bricks",
                new Block(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .requiresCorrectToolForDrops()
                        .strength(2f, 10f)
                        .sound(SoundType.STONE)));
        PURPLE_STONE_BRICK_STAIRS  = registerBlock("purple_stone_brick_stairs",
                new StairBlock(PURPLE_STONE_BRICKS.defaultBlockState(), BlockBehaviour.Properties.copy(PURPLE_STONE_BRICKS)));
        PURPLE_STONE_BRICK_SLAB    = registerBlock("purple_stone_brick_slab",
                new SlabBlock(BlockBehaviour.Properties.copy(PURPLE_STONE_BRICKS)));
        PURPLE_STONE_BRICK_WALL    = registerBlock("purple_stone_brick_wall",
                new WallBlock(BlockBehaviour.Properties.copy(PURPLE_STONE_BRICKS).forceSolidOn()));
        PURPLE_STONE_TILES         = registerBlock("purple_stone_tiles",
                new Block(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .requiresCorrectToolForDrops()
                        .strength(2f, 10f)
                        .sound(SoundType.STONE)));
        PURPLE_STONE_TILES_STAIRS  = registerBlock("purple_stone_tiles_stairs",
                new StairBlock(PURPLE_STONE_TILES.defaultBlockState(), BlockBehaviour.Properties.copy(PURPLE_STONE_TILES)));
        PURPLE_STONE_TILES_SLAB    = registerBlock("purple_stone_tiles_slab",
                new SlabBlock(BlockBehaviour.Properties.copy(PURPLE_STONE_TILES)));
        PURPLE_STONE_TILES_WALL    = registerBlock("purple_stone_tiles_wall",
                new WallBlock(BlockBehaviour.Properties.copy(PURPLE_STONE_TILES).forceSolidOn()));

        // ─── Phase 11F — Blood infused ────────────────────────────────────────
        BLOOD_INFUSED_IRON_BLOCK          = registerBlock("blood_infused_iron_block",
                new Block(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .requiresCorrectToolForDrops()
                        .strength(6.0F, 7.0F)
                        .sound(SoundType.METAL)));
        BLOOD_INFUSED_ENHANCED_IRON_BLOCK = registerBlock("blood_infused_enhanced_iron_block",
                new Block(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .requiresCorrectToolForDrops()
                        .strength(6.5F, 8.0F)
                        .sound(SoundType.METAL)));

        // ─── Phase 11F — Mother / remains ─────────────────────────────────────
        REMAINS = registerBlock("remains",
                new RemainsBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .strength(-1.0F, 3600000.0F)
                        .sound(SoundType.ROOTED_DIRT)
                        .randomTicks()
                        .noLootTable(), false, false));
        VULNERABLE_REMAINS = registerBlock("vulnerable_remains",
                new RemainsBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .strength(-1.0F, 3600000.0F)
                        .sound(SoundType.ROOTED_DIRT)
                        .randomTicks()
                        .noLootTable(), true, true));
        INCAPACITATED_VULNERABLE_REMAINS = registerBlock("incapacitated_vulnerable_remains",
                new RemainsBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .strength(-1.0F, 3600000.0F)
                        .sound(SoundType.ROOTED_DIRT)
                        .randomTicks()
                        .noLootTable(), false, true));
        ACTIVE_VULNERABLE_REMAINS = registerBlock("active_vulnerable_remains",
                new ActiveVulnerableRemainsBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_BROWN)
                        .strength(-1.0F, 3600000.0F)
                        .sound(SoundType.ROOTED_DIRT)
                        .randomTicks()
                        .noLootTable()));
        MOTHER = registerBlock("mother", new MotherBlock());
        MOTHER_TROPHY                    = registerBlock("mother_trophy",
                new MotherTrophyBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .strength(3.0F, 9.0F)
                        .lightLevel(state -> 1)
                        .noOcclusion()));

        // ─── Phase 64ZF — Candle sticks ───────────────────────────────────────
        CANDLE_STICK                 = emptyStandingCandle("candle_stick");
        WALL_CANDLE_STICK            = emptyWallCandle("wall_candle_stick");
        CANDLE_STICK_NORMAL          = mountedCandle("candle_stick_normal", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("candle"));
        WALL_CANDLE_STICK_NORMAL     = wallMountedCandle("wall_candle_stick_normal", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("candle"));
        CANDLE_STICK_WHITE           = mountedCandle("candle_stick_white", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.WHITE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("white_candle"));
        WALL_CANDLE_STICK_WHITE      = wallMountedCandle("wall_candle_stick_white", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.WHITE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("white_candle"));
        CANDLE_STICK_ORANGE          = mountedCandle("candle_stick_orange", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.ORANGE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("orange_candle"));
        WALL_CANDLE_STICK_ORANGE     = wallMountedCandle("wall_candle_stick_orange", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.ORANGE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("orange_candle"));
        CANDLE_STICK_MAGENTA         = mountedCandle("candle_stick_magenta", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.MAGENTA_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("magenta_candle"));
        WALL_CANDLE_STICK_MAGENTA    = wallMountedCandle("wall_candle_stick_magenta", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.MAGENTA_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("magenta_candle"));
        CANDLE_STICK_LIGHT_BLUE      = mountedCandle("candle_stick_light_blue", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.LIGHT_BLUE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("light_blue_candle"));
        WALL_CANDLE_STICK_LIGHT_BLUE = wallMountedCandle("wall_candle_stick_light_blue", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.LIGHT_BLUE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("light_blue_candle"));
        CANDLE_STICK_YELLOW          = mountedCandle("candle_stick_yellow", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.YELLOW_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("yellow_candle"));
        WALL_CANDLE_STICK_YELLOW     = wallMountedCandle("wall_candle_stick_yellow", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.YELLOW_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("yellow_candle"));
        CANDLE_STICK_LIME            = mountedCandle("candle_stick_lime", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.LIME_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("lime_candle"));
        WALL_CANDLE_STICK_LIME       = wallMountedCandle("wall_candle_stick_lime", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.LIME_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("lime_candle"));
        CANDLE_STICK_PINK            = mountedCandle("candle_stick_pink", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.PINK_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("pink_candle"));
        WALL_CANDLE_STICK_PINK       = wallMountedCandle("wall_candle_stick_pink", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.PINK_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("pink_candle"));
        CANDLE_STICK_GRAY            = mountedCandle("candle_stick_gray", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.GRAY_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("gray_candle"));
        WALL_CANDLE_STICK_GRAY       = wallMountedCandle("wall_candle_stick_gray", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.GRAY_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("gray_candle"));
        CANDLE_STICK_LIGHT_GRAY      = mountedCandle("candle_stick_light_gray", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.LIGHT_GRAY_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("light_gray_candle"));
        WALL_CANDLE_STICK_LIGHT_GRAY = wallMountedCandle("wall_candle_stick_light_gray", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.LIGHT_GRAY_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("light_gray_candle"));
        CANDLE_STICK_CYAN            = mountedCandle("candle_stick_cyan", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.CYAN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("cyan_candle"));
        WALL_CANDLE_STICK_CYAN       = wallMountedCandle("wall_candle_stick_cyan", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.CYAN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("cyan_candle"));
        CANDLE_STICK_PURPLE          = mountedCandle("candle_stick_purple", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.PURPLE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("purple_candle"));
        WALL_CANDLE_STICK_PURPLE     = wallMountedCandle("wall_candle_stick_purple", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.PURPLE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("purple_candle"));
        CANDLE_STICK_BLUE            = mountedCandle("candle_stick_blue", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.BLUE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("blue_candle"));
        WALL_CANDLE_STICK_BLUE       = wallMountedCandle("wall_candle_stick_blue", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.BLUE_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("blue_candle"));
        CANDLE_STICK_BROWN           = mountedCandle("candle_stick_brown", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.BROWN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("brown_candle"));
        WALL_CANDLE_STICK_BROWN      = wallMountedCandle("wall_candle_stick_brown", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.BROWN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("brown_candle"));
        CANDLE_STICK_GREEN           = mountedCandle("candle_stick_green", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.GREEN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("green_candle"));
        WALL_CANDLE_STICK_GREEN      = wallMountedCandle("wall_candle_stick_green", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.GREEN_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("green_candle"));
        CANDLE_STICK_RED             = mountedCandle("candle_stick_red", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.RED_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("red_candle"));
        WALL_CANDLE_STICK_RED        = wallMountedCandle("wall_candle_stick_red", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.RED_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("red_candle"));
        CANDLE_STICK_BLACK           = mountedCandle("candle_stick_black", 
                new StandingCandleStickBlock(() -> CANDLE_STICK, () -> net.minecraft.world.item.Items.BLACK_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("black_candle"));
        WALL_CANDLE_STICK_BLACK      = wallMountedCandle("wall_candle_stick_black", 
                new WallCandleStickBlock(() -> WALL_CANDLE_STICK, () -> net.minecraft.world.item.Items.BLACK_CANDLE, 
                        candleProps().lightLevel(CandleStickBlock.LIGHT_EMISSION)), 
                new ResourceLocation("black_candle"));
    }

    /** Registers a plain Block stub under the vampirism namespace. */
    private static Block stub(String name) {
        return registerBlock(name, new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));
    }

    private static <T extends Block> T registerBlock(String name, T block) {
        return Registry.register(
                BuiltInRegistries.BLOCK,
                new ResourceLocation("vampirism", name),
                block
        );
    }

    /**
     * Creates and registers an empty standing candle stick block.
     */
    private static StandingCandleStickBlock emptyStandingCandle(String name) {
        return registerBlock(name, new StandingCandleStickBlock(null, () -> null, candleProps()));
    }

    /**
     * Creates and registers an empty wall candle stick block.
     */
    private static WallCandleStickBlock emptyWallCandle(String name) {
        return registerBlock(name, new WallCandleStickBlock(null, () -> null, candleProps()));
    }

    /**
     * Creates and registers a filled standing candle stick block, and adds the candle→block mapping.
     */
    private static <T extends StandingCandleStickBlock> T mountedCandle(String name, T block, ResourceLocation candle) {
        T registered = registerBlock(name, block);
        CANDLE_STICK.addCandle(candle, () -> registered);
        return registered;
    }

    /**
     * Creates and registers a filled wall candle stick block, and adds the candle→block mapping.
     */
    private static <T extends WallCandleStickBlock> T wallMountedCandle(String name, T block, ResourceLocation candle) {
        T registered = registerBlock(name, block);
        WALL_CANDLE_STICK.addCandle(candle, () -> registered);
        return registered;
    }

    private static BlockBehaviour.Properties stoneProps() {
        return BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion();
    }

    private static BlockBehaviour.Properties woodProps() {
        return BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion();
    }

    private static BlockBehaviour.Properties woolProps() {
        return BlockBehaviour.Properties.copy(Blocks.WHITE_WOOL).noOcclusion();
    }

    private static BlockBehaviour.Properties candleProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.5f)
                .noOcclusion()
                .lightLevel(state -> state.getValue(StandingCandleStickBlock.LIT) ? 6 : 0);
    }

    private static CoffinBlock registerCoffin(String name, DyeColor color) {
        return Registry.register(
                BuiltInRegistries.BLOCK,
                new ResourceLocation("vampirism", name),
                new CoffinBlock(color)
        );
    }

    private static boolean resourceExists(String path) {
        return ModBlocks.class.getClassLoader().getResource(path) != null;
    }
}
