package de.teamlapen.vampirism;

import de.teamlapen.lib.HelperRegistry;
import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.lib.entity.IEntityComponentKey;
import de.teamlapen.lib.lib.network.AbstractPacketDispatcher;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.api.entity.player.task.Task;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModAi;
import de.teamlapen.vampirism.core.ModBiomes;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModStructures;
import de.teamlapen.vampirism.core.ModCommands;
import de.teamlapen.vampirism.core.ModConverters;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModFeatures;
import de.teamlapen.vampirism.core.ModEntityActions;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModEnchantments;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModLoot;
import de.teamlapen.vampirism.core.ModLootTables;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModOils;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModPotions;
import de.teamlapen.vampirism.core.ModRegistries;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModRefinementSets;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModTreeDecorators;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.ModTabs;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.core.ModVillage;
import de.teamlapen.vampirism.misc.SettingsProvider;
import de.teamlapen.vampirism.util.VampireBookManager;
import de.teamlapen.vampirism.util.SupporterManager;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.core.VampirismLifecycleEvents;
import de.teamlapen.vampirism.core.VampirismPlayerLifecycleCoordinator;
import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.SundamageRegistry;
import de.teamlapen.vampirism.entity.action.EntityActionManager;
import de.teamlapen.vampirism.entity.converted.DefaultConvertingHandler;
import de.teamlapen.vampirism.entity.converted.SpecialConvertingHandler;
import de.teamlapen.vampirism.entity.converted.VampirismEntityRegistry;
import de.teamlapen.vampirism.entity.factions.FactionRegistry;
import de.teamlapen.vampirism.entity.minion.management.MinionTasks;
import de.teamlapen.vampirism.entity.player.CoffinSleepHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionManager;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.lord.actions.LordActions;
import de.teamlapen.vampirism.entity.player.lord.skills.LordSkills;
import de.teamlapen.vampirism.entity.player.skills.SkillManager;
import de.teamlapen.vampirism.entity.player.vampire.BloodVision;
import de.teamlapen.vampirism.entity.player.vampire.NightVision;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.network.VampirismPacketDispatcher;
import de.teamlapen.vampirism.recipes.ExtendedBrewingRecipeRegistry;
import de.teamlapen.vampirism.util.LordTitles;
import de.teamlapen.vampirism.util.HunterVillage;
import de.teamlapen.vampirism.util.VampireVillage;
import de.teamlapen.vampirism.util.VampireVisionRegistry;
import de.teamlapen.vampirism.world.ModBiomeModifications;
import de.teamlapen.vampirism.world.VampirismSurfaceRules;
import de.teamlapen.vampirism.world.gen.VillageStructurePoolInjection;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.blocks.mother.MotherBlock;
import de.teamlapen.vampirism.blocks.TotemBaseBlock;
import de.teamlapen.vampirism.blocks.TotemTopBlock;
import de.teamlapen.vampirism.blocks.TotemBreakPolicy;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.blocks.TentBlock;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Fabric mod entrypoint for Vampirism (Fabric Port).
 * Replaces: Forge @Mod(REFERENCE.MODID) constructor / VampirismMod
 */
public class VampirismModFabric implements ModInitializer {

    public static final String MOD_ID = "vampirism_port";

    /**
     * Registry namespace used in all ResourceLocations.
     * Intentionally "vampirism" (not "vampirism_port") to preserve save/registry
     * compatibility with existing world data.
     */
    public static final String REGISTRY_NAMESPACE = "vampirism";

    /** Level cap for both factions (matches Forge REFERENCE.HIGHEST_VAMPIRE/HUNTER_LEVEL = 14). */
    public static final int HIGHEST_VAMPIRE_LEVEL = 14;
    public static final int HIGHEST_HUNTER_LEVEL  = 14;

    /** Lord level cap (matches Forge REFERENCE.HIGHEST_VAMPIRE/HUNTER_LORD = 5). */
    public static final int HIGHEST_VAMPIRE_LORD = 5;
    public static final int HIGHEST_HUNTER_LORD  = 5;

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final AbstractPacketDispatcher dispatcher = new VampirismPacketDispatcher();

    @Override
    public void onInitialize() {
        LOGGER.info("Vampirism Fabric Port initializing...");
        LOGGER.info("VampirismModFabric: Initializing common registries");
        LOGGER.info("This should happen BEFORE CCA initializes VampirismComponents");

        // Phase 20E: Register dynamic datapack registries BEFORE any registry access
        // This must happen before ModRegistries.init() and before any component initialization
        registerDynamicRegistries();

        // Phase 4: Register all custom Vampirism registries (before any content registration)
        ModRegistries.init();
        ModAttributes.register();
        ModAttributes.initHolders();
        ModAttributes.registerPlayerAttributes();
        ModSounds.register();
        ModSounds.initHolders();
        
        // Phase 7C: Register player event listeners BEFORE VampLib.onCommonInit() calls HelperRegistry.finish()
        // Create IEntityComponentKey wrappers for CCA ComponentKeys
        IEntityComponentKey<de.teamlapen.lib.lib.entity.IPlayerEventListener> vampirePlayerKey = 
            entity -> VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(entity).map(v -> (de.teamlapen.lib.lib.entity.IPlayerEventListener) v);
        
        HelperRegistry.registerPlayerEventReceivingCapability(vampirePlayerKey, de.teamlapen.lib.lib.entity.IPlayerEventListener.class);
        // TODO Phase 7C+: Register HunterPlayer when it implements IPlayerEventListener

        VampirismLifecycleEvents.registerEarlyPlayerDamageAdmissionHook();
        
        VampLib.onCommonInit();

        // Phase 64YH: Single owner for COPY_FROM, JOIN, DISCONNECT lifecycle events.
        // Must be called after VampLib.onCommonInit() (so EEH's ALLOW_DAMAGE/AFTER_DEATH are registered first)
        // and before VampirismLifecycleEvents.register() (which registers AFTER_DEATH, dim-change, disguise, tick).
        VampirismPlayerLifecycleCoordinator.register();

        // Initialize config (stub for now)
        VampirismConfig.init();

        // Phase 5C: Set up VampirismAPI registries and wire VReference faction singletons.
        // Mirrors Forge VampirismMod.prepareAPI().
        prepareAPI();

        // Phase 6B2: Register content (skills, actions, refinements, etc.)
        registerContent();
        VampireBookManager.getInstance().init();

        // Converted mobs must be registered after prepareAPI() and entity type registration.
        registerConverters();

        // Phase 6A: Register Fabric C2S receivers and record S2C packet codecs.
        dispatcher.registerPackets();

        // Phase 5B: Register server-side player lifecycle events (blood tick, respawn copy, login sync)
        VampirismLifecycleEvents.register();

        registerBlockBreakProtection();

        // Phase 11H: Register /vampirism command tree via CommandRegistrationCallback
        ModCommands.register();

        // Phase 21V: Register GeneralEventHandler for player login events
        GeneralEventHandler.register();

        // Phase 31C1: Creative Inventory integration for cursed ground blocks
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> {
            entries.addAfter(Items.GRASS_BLOCK, ModBlocks.CURSED_GRASS);
            entries.addAfter(ModBlocks.CURSED_GRASS, ModBlocks.CURSED_EARTH);
        });

        // Phase 34A: Register axe stripping for dark/cursed spruce logs and wood
        StrippableBlockRegistry.register(ModBlocks.DARK_SPRUCE_LOG,           ModBlocks.STRIPPED_DARK_SPRUCE_LOG);
        StrippableBlockRegistry.register(ModBlocks.DARK_SPRUCE_WOOD,          ModBlocks.STRIPPED_DARK_SPRUCE_WOOD);
        StrippableBlockRegistry.register(ModBlocks.CURSED_SPRUCE_LOG,         ModBlocks.STRIPPED_CURSED_SPRUCE_LOG);
        StrippableBlockRegistry.register(ModBlocks.CURSED_SPRUCE_WOOD,        ModBlocks.STRIPPED_CURSED_SPRUCE_WOOD);

        // TODO Phase 7: register remaining Fabric event callbacks (replaces MinecraftForge.EVENT_BUS listeners)
        // TODO Phase 9: register resource reload listeners
        // TODO Phase 11: load config (Cloth Config)

        LOGGER.info("Vampirism Fabric Port initialized.");
    }

    private static void registerBlockBreakProtection() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (world.isClientSide()) {
                return true;
            }
            if (state.is(ModBlocks.MOTHER)) {
                return !MotherBlock.isLockedAt(world, pos);
            }

            boolean totemPart = state.getBlock() instanceof TotemTopBlock;
            TotemBlockEntity totem = totemPart && blockEntity instanceof TotemBlockEntity entity ? entity : null;
            if (!totemPart && state.getBlock() instanceof TotemBaseBlock
                    && world.getBlockState(pos.above()).getBlock() instanceof TotemTopBlock) {
                totemPart = true;
                if (world.getBlockEntity(pos.above()) instanceof TotemBlockEntity entity) {
                    totem = entity;
                }
            }
            return TotemBreakPolicy.isAllowed(false, totemPart, totem != null,
                    totem == null || totem.canPlayerRemoveBlock(player, true));
        });
    }

    /**
     * Wires VampirismAPI registries and builds VReference.VAMPIRE_FACTION / HUNTER_FACTION.
     *
     * <p>Faction IDs must match Forge ("vampirism:vampire", "vampirism:hunter") so that
     * level data saved under the Forge mod can be reloaded without migration.
     *
     * <p>ComponentKey suppliers pass the CCA keys so PlayableFaction.getPlayerCapability()
     * uses VampirismComponentKeys.VAMPIRE_PLAYER / HUNTER_PLAYER instead of Forge capabilities.
     */
    private static void prepareAPI() {
        FactionRegistry factionRegistry = new FactionRegistry();

        VampirismAPI.setUpRegistries(
                factionRegistry,
                new SundamageRegistry(),
                new VampirismEntityRegistry(),
                new ActionManager(),
                new SkillManager(),
                new VampireVisionRegistry(),
                new EntityActionManager(),
                new ExtendedBrewingRecipeRegistry(),
                new SettingsProvider(REFERENCE.SETTINGS_API)
        );
        VampirismAPI.skillManager().registerSkillType(SkillType.LEVEL);
        VampirismAPI.skillManager().registerSkillType(SkillType.LORD);
        VReference.vision_nightVision = VampirismAPI.vampireVisionRegistry()
                .registerVision(new ResourceLocation(REGISTRY_NAMESPACE, "night_vision"), new NightVision());
        VReference.vision_bloodVision = VampirismAPI.vampireVisionRegistry()
                .registerVision(new ResourceLocation(REGISTRY_NAMESPACE, "blood_vision"), new BloodVision());

        // ── Vampire faction ──────────────────────────────────────────────────
        VReference.VAMPIRE_FACTION = VampirismAPI.factionRegistry()
                .<IVampirePlayer>createPlayableFaction(
                        new ResourceLocation(REGISTRY_NAMESPACE, "vampire"),
                        IVampirePlayer.class,
                        () -> VampirismComponentKeys.VAMPIRE_PLAYER)
                .color(0xAA00AA)                          // dark magenta (matches Forge)
                .chatColor(ChatFormatting.DARK_PURPLE)
                .name("text.vampirism.vampire")
                .namePlural("text.vampirism.vampires")
                .hostileTowardsNeutral()
                .village(VampireVillage::vampireVillage)
                .refinementItems(VampirismModFabric::getVampireRefinementItem)
                .highestLevel(HIGHEST_VAMPIRE_LEVEL)
                .addTag(VampirismRegistries.TASK_ID, ModTags.Tasks.IS_VAMPIRE)
                .lord()
                    .lordLevel(HIGHEST_VAMPIRE_LORD)
                    .lordTitle(LordTitles::getVampireTitle)
                    .enableLordSkills()
                    .minion(new ResourceLocation(REGISTRY_NAMESPACE, "vampire_minion"))
                        .build()        // IMinionBuilder → ILordPlayerBuilder
                    .build()            // ILordPlayerBuilder → IPlayableFactionBuilder
                .register();

        // ── Hunter faction ───────────────────────────────────────────────────
        VReference.HUNTER_FACTION = VampirismAPI.factionRegistry()
                .<IHunterPlayer>createPlayableFaction(
                        new ResourceLocation(REGISTRY_NAMESPACE, "hunter"),
                        IHunterPlayer.class,
                        () -> VampirismComponentKeys.HUNTER_PLAYER)
                .color(0x0000AA)                          // dark blue (matches Forge)
                .chatColor(ChatFormatting.BLUE)
                .name("text.vampirism.hunter")
                .namePlural("text.vampirism.hunters")
                .village(HunterVillage::hunterVillage)
                .highestLevel(HIGHEST_HUNTER_LEVEL)
                .addTag(VampirismRegistries.TASK_ID, ModTags.Tasks.IS_HUNTER)
                .lord()
                    .lordLevel(HIGHEST_HUNTER_LORD)
                    .lordTitle(LordTitles::getHunterTitle)
                    .enableLordSkills()
                    .minion(new ResourceLocation(REGISTRY_NAMESPACE, "hunter_minion"))
                        .build()
                    .build()
                .register();

        VampirismAPI.onSetupComplete();
        SupporterManager.init();

        LOGGER.info("VampirismAPI prepared: VAMPIRE_FACTION={}, HUNTER_FACTION={}",
                VReference.VAMPIRE_FACTION.getID(), VReference.HUNTER_FACTION.getID());
    }

    private static IRefinementItem getVampireRefinementItem(IRefinementItem.AccessorySlotType type) {
        return switch (type) {
            case AMULET -> (IRefinementItem) ModItems.AMULET;
            case RING -> (IRefinementItem) ModItems.RING;
            case OBI_BELT -> (IRefinementItem) ModItems.OBI_BELT;
        };
    }

    /**
     * Registers all Vampirism content into the custom registries.
     * Must be called after prepareAPI() so that factions are initialized.
     */
    private static void registerContent() {
        LOGGER.info("Registering Vampirism content...");

        // Register skills
        LordSkills.register();
        VampireSkills.register();
        HunterSkills.register();

        // Register actions (currently stubs - implementations need to be ported)
        VampireActions.register();
        HunterActions.register();
        LordActions.register();
        ModStats.registerCustomStats();
        ModAdvancements.register();

        // Phase 6B4: Register refinements, refinement sets, and oils
        ModRefinements.register();
        ModRefinementSets.register();
        ModOils.register();

        // Phase 6B6: Register MobEffects (must precede entity actions that use them)
        ModEffects.register();

        // Phase 79F: Register the garlic potion foundation after the garlic effect exists.
        ModPotions.register();

        // Phase 12F: Register custom particle types before any server-side particle dispatch.
        ModParticles.register();

        // Register this sensor before any converted-villager Brain provider is constructed.
        ModAi.register();

        // Phase 15E: Register storage-only blood fluids before buckets and machines reference them.
        ModFluids.register();

        // Phase 6B7: Register minimal entity/projectile slice for remaining entity actions
        ModEntities.register();

        // Phase 10M: Register custom loot condition/function types (must be before ModItems
        // so that loot table JSON can reference vampirism:with_stake and vampirism:add_refinement_set)
        ModLoot.register();

        // Phase 38: Register Fabric loot table events for vanilla chest injection
        ModLootTables.registerVanillaInjections();

        // Phase 15D: Register custom recipe serializers/types before datapacks load recipe JSON.
        ModRecipes.register();

        // Phase 36A: Register structure types and piece types (must be before any worldgen JSON loads them)
        ModStructures.register();
        // Register custom configured-feature type before the worldgen datapack is loaded.
        ModFeatures.register();

        // Phase 11A: Register blocks (must be before ModItems so BlockItems can reference block instances)
        ModBlocks.register();
        // TerraBlender is initialized before Vampirism's main entrypoint; register
        // surface states only after the custom blocks have been created.
        VampirismSurfaceRules.register();
        // Register the tree decorator codec before worldgen datapacks are loaded.
        ModTreeDecorators.register();

        // Phase 11C: Register block entity types (must be after ModBlocks so COFFIN_BLOCKS is populated)
        ModBlockEntities.register();

        // Phase 10J: Register spawn egg for vampirism:vampire (must be after ModEntities)
        ModEnchantments.register();
        ModItems.register();
        ModVillage.register();
        ModFluids.registerStorageApis();
        ModRecipes.registerDefaultLiquidColors();

        // Phase 12B: Register menu types (must be after ModItems)
        ModMenus.register();

        // Phase 11G: Register creative mode tab (must be after ModItems so icon item exists)
        ModTabs.register();

        // Phase 11C: Register coffin sleep events (after all blocks and items are registered)
        registerCoffinSleepEvents();
        // Phase 67C Hotfix2: Register tent sleep events (hunters can sleep in tents at night).
        registerTentSleepEvents();

        // Phase 10A: Register natural spawn data for entities (after entity registration)
        ModBiomeModifications.register();
        VillageStructurePoolInjection.register();

        // Phase 35: Register vampire_forest as a no-sun-damage biome so NPC vampires do not burn there.
        // Must be called after prepareAPI() has initialised the SundamageRegistry singleton.
        VampirismAPI.sundamageRegistry().addNoSundamageBiomes(ModBiomes.VAMPIRE_FOREST);

        // Phase 6B9: Register converting handler codecs (default, special)
        ModConverters.register();

        // Phase 6B10: Register task reward/unlocker/requirement codecs.
        ModTasks.register();

        // Phase 6B12: Register minion task definitions that do not require full minion runtime.
        MinionTasks.register();

        // Phase 6B5 + 6B6 + 6B7: Register entity actions
        ModEntityActions.register();

        // TODO Phase 6B2 continued:
        // - EntityActions.register();
        // - ModRefinements.register();
        // - ModRefinementSets.register();
        // - ModOils.register();

        LOGGER.info("Vampirism content registered.");
    }

    private static void registerConverters() {
        if (!(VampirismAPI.entityRegistry() instanceof VampirismEntityRegistry registry)) {
            LOGGER.warn("Entity registry is not VampirismEntityRegistry. Skipping converter registration.");
            return;
        }

        java.util.function.Function<String, ResourceLocation> overlay =
                name -> new ResourceLocation(REFERENCE.MODID, "textures/entity/vanilla/" + name + "_overlay.png");

        registry.addConvertible(EntityType.COW, overlay.apply("cow"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_COW, overlay.apply("cow")));
        registry.addConvertible(EntityType.SHEEP, overlay.apply("sheep"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_SHEEP, overlay.apply("sheep")));
        registry.addConvertible(EntityType.VILLAGER, overlay.apply("villager"),
                new SpecialConvertingHandler<>(() -> ModEntities.VILLAGER_CONVERTED, overlay.apply("villager")));
        registry.addConvertible(EntityType.PIG, overlay.apply("pig"),
                new DefaultConvertingHandler<>(null, overlay.apply("pig")));
        registry.addConvertible(EntityType.HORSE, overlay.apply("horse"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_HORSE, overlay.apply("horse")));
        registry.addConvertible(EntityType.DONKEY, overlay.apply("horse"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_DONKEY, overlay.apply("horse")));
        registry.addConvertible(EntityType.MULE, overlay.apply("horse"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_MULE, overlay.apply("horse")));
        registry.addConvertible(EntityType.LLAMA, overlay.apply("llama"),
                new DefaultConvertingHandler<>(null, overlay.apply("llama")));
        registry.addConvertible(EntityType.FOX, overlay.apply("fox"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_FOX, overlay.apply("fox")));
        registry.addConvertible(EntityType.WOLF, overlay.apply("wolf"),
                new DefaultConvertingHandler<>(null, overlay.apply("wolf")));
        registry.addConvertible(EntityType.CAT, overlay.apply("cat"),
                new DefaultConvertingHandler<>(null, overlay.apply("cat")));
        registry.addConvertible(EntityType.OCELOT, overlay.apply("cat"),
                new DefaultConvertingHandler<>(null, overlay.apply("cat")));
        registry.addConvertible(EntityType.RABBIT, overlay.apply("rabbit"),
                new DefaultConvertingHandler<>(null, overlay.apply("rabbit")));
        registry.addConvertible(EntityType.GOAT, overlay.apply("goat"),
                new SpecialConvertingHandler<>(() -> ModEntities.CONVERTED_GOAT, overlay.apply("goat")));
        registry.addConvertible(EntityType.PANDA, overlay.apply("panda"),
                new DefaultConvertingHandler<>(null, overlay.apply("panda")));
        registry.addConvertible(EntityType.POLAR_BEAR, overlay.apply("polarbear"),
                new DefaultConvertingHandler<>(null, overlay.apply("polarbear")));

        LOGGER.info("Registered converted-mob handlers for the standard animal set.");
    }

    /**
     * Registers dynamic datapack registries using Fabric's DynamicRegistries API.
     *
     * <p>Phase 20E: This MUST be called before any component initialization or registry access.
     * The Task registry is a datapack-driven registry that loads JSON files from data/vampirism/tasks/.
     *
     * <p>In Forge, this is handled automatically by the registry system. In Fabric, we must explicitly
     * register synced datapack registries so they are available on both client and server.
     */
    private static void registerDynamicRegistries() {
        // Register the Task datapack registry (vampirism:tasks)
        // This allows JSON task definitions to be loaded from datapacks
        DynamicRegistries.registerSynced(VampirismRegistries.TASK_ID, Task.CODEC);
        
        LOGGER.info("Registered dynamic datapack registry: {}", VampirismRegistries.TASK_ID.location());
    }

    /**
     * Registers Fabric EntitySleepEvents so that {@link CoffinBlock} works as a custom sleeping block.
     *
     * <p>Fabric does not have a Forge-style {@code isBed()} hook. Instead, we use the Fabric
     * entity-events-v1 API:
     * <ul>
     *   <li>{@link EntitySleepEvents#ALLOW_BED} — makes the coffin count as a valid bed each tick
     *       (prevents automatic wakeup). Matches Forge's {@code CoffinBlock.isBed()} logic:
     *       {@code !CLOSED || OCCUPIED}.</li>
     *   <li>{@link EntitySleepEvents#SET_BED_OCCUPATION_STATE} — called by Fabric's patched
     *       {@code LivingEntity.startSleeping()} to set/clear the coffin's OCCUPIED and CLOSED
     *       blockstates when the player sleeps or wakes.</li>
     *   <li>{@link EntitySleepEvents#ALLOW_SLEEP_TIME} — allows vampires to sleep in coffins
     *       during the day and rejects coffin sleep at night.</li>
     *   <li>{@link EntitySleepEvents#ALLOW_RESETTING_TIME} — prevents vanilla from turning
     *       coffin sleep into a dawn skip; a server-level hook advances coffin sleepers to dusk.</li>
     *   <li>{@link EntitySleepEvents#MODIFY_WAKE_UP_POSITION} — provides the correct wake-up
     *       position using {@link CoffinBlock#getRespawnPosition} (Forge-only override replaced
     *       by this event).</li>
     * </ul>
     *
     * <p>Must be called after {@link ModBlocks#register()} and {@link ModBlockEntities#register()}.
     */
    private static void registerCoffinSleepEvents() {
        // ── ALLOW_BED ────────────────────────────────────────────────────────
        // Match Forge's CoffinBlock.isBed(): isBed = !CLOSED || OCCUPIED
        // (closed unoccupied coffin is NOT a valid bed — player would immediately wake up)
        EntitySleepEvents.ALLOW_BED.register((entity, sleepingPos, bedState, vanillaResult) -> {
            if (!(bedState.getBlock() instanceof CoffinBlock)) return InteractionResult.PASS;
            boolean valid = !CoffinBlock.isClosed(entity.level(), sleepingPos)
                         || CoffinBlock.isOccupied(entity.level(), sleepingPos);
            return valid ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        });

        // ── SET_BED_OCCUPATION_STATE ─────────────────────────────────────────
        // Fabric calls this instead of BedBlock.setBedOccupied() for non-BedBlock sleeping blocks.
        // Always navigate to the HEAD block before calling setBedOccupied().
        EntitySleepEvents.SET_BED_OCCUPATION_STATE.register((entity, sleepingPos, bedState, occupied) -> {
            if (!(bedState.getBlock() instanceof CoffinBlock coffinBlock)) return false;
            // Navigate to HEAD block (sleep position may be FOOT for vertical coffins)
            BlockPos headPos = sleepingPos;
            BlockState headState = bedState;
            if (headState.getValue(CoffinBlock.PART) != CoffinBlock.CoffinPart.HEAD) {
                headPos   = coffinBlock.getOtherPos(sleepingPos, headState);
                headState = entity.level().getBlockState(headPos);
            }
            if (headState.getBlock() instanceof CoffinBlock) {
                coffinBlock.setBedOccupied(headState, entity.level(), headPos, entity, occupied);
            }
            return true;
        });

        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, sleepingPos, sleepingDirection) -> {
            BlockState state = entity.level().getBlockState(sleepingPos);
            if (state.getBlock() instanceof CoffinBlock) {
                return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            }
            return sleepingDirection == null ? Direction.NORTH : sleepingDirection;
        });

        // ── ALLOW_SLEEP_TIME ─────────────────────────────────────────────────
        // Forge: vampires can sleep in coffins only during the day.
        EntitySleepEvents.ALLOW_SLEEP_TIME.register((player, sleepingPos, vanillaResult) -> {
            if (CoffinSleepHandler.isCoffinAt(player.level(), sleepingPos)) {
                if (!Helper.isVampire(player)) {
                    return InteractionResult.FAIL;
                }
                return Helper.isDay(player.level()) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        EntitySleepEvents.ALLOW_RESETTING_TIME.register(player ->
                !(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                        || !CoffinSleepHandler.isSleepingInCoffin(serverPlayer));

        // ── MODIFY_WAKE_UP_POSITION ──────────────────────────────────────────
        // Provides the wake-up position for coffins (replaces BedBlock.findWakeUpPosition call).
        // Forge used Block.getRespawnPosition() override; Fabric uses this event instead.
        EntitySleepEvents.MODIFY_WAKE_UP_POSITION.register((entity, sleepingPos, bedState, wakeUpPos) -> {
            if (!(bedState.getBlock() instanceof CoffinBlock coffinBlock)) return wakeUpPos;
            return coffinBlock.getRespawnPosition(
                    bedState, entity.getType(), entity.level(), sleepingPos,
                    entity.getYRot(), entity)
                .orElse(sleepingPos.getCenter());
        });
    }

    /**
     * Phase 67C Hotfix2: Registers Fabric EntitySleepEvents so that {@link TentBlock} works as a
     * custom sleeping block for hunters.
     * <ul>
     *   <li>{@link EntitySleepEvents#ALLOW_BED} — makes the tent count as a valid bed each tick</li>
     *   <li>{@link EntitySleepEvents#SET_BED_OCCUPATION_STATE} — mirrors successful sleep and wake state</li>
     *   <li>{@link EntitySleepEvents#MODIFY_SLEEPING_DIRECTION} — returns the correct facing direction</li>
     *   <li>{@link EntitySleepEvents#ALLOW_SLEEP_TIME} — only hunters can sleep in tents, at night only</li>
     * </ul>
     */
    private static void registerTentSleepEvents() {
        // ── ALLOW_BED ────────────────────────────────────────────────────────
        // Makes the tent count as a valid bed so Fabric does not immediately wake the player.
        EntitySleepEvents.ALLOW_BED.register((entity, sleepingPos, bedState, vanillaResult) -> {
            if (!(bedState.getBlock() instanceof TentBlock)) return InteractionResult.PASS;
            return InteractionResult.SUCCESS;
        });

        // Fabric needs this callback for non-BedBlock sleep targets. Keep the four tent parts in
        // sync through TentBlock.updateShape, and let vanilla's successful sleep/wake lifecycle
        // be the only source of occupancy transitions.
        EntitySleepEvents.SET_BED_OCCUPATION_STATE.register((entity, sleepingPos, bedState, occupied) -> {
            if (!(bedState.getBlock() instanceof TentBlock)) return false;
            entity.level().setBlock(sleepingPos,
                    bedState.setValue(BlockStateProperties.OCCUPIED, occupied), 3);
            return true;
        });

        // ── MODIFY_SLEEPING_DIRECTION ─────────────────────────────────────────
        // Provide the horizontal facing so the player faces into the tent entrance.
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, sleepingPos, sleepingDirection) -> {
            net.minecraft.world.level.block.state.BlockState state = entity.level().getBlockState(sleepingPos);
            if (state.getBlock() instanceof TentBlock) {
                return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getOpposite();
            }
            return sleepingDirection;
        });

        // ── ALLOW_SLEEP_TIME ─────────────────────────────────────────────────
        // Forge: hunters can sleep in tents only at night; vampires cannot.
        EntitySleepEvents.ALLOW_SLEEP_TIME.register((player, sleepingPos, vanillaResult) -> {
            net.minecraft.world.level.block.state.BlockState state = player.level().getBlockState(sleepingPos);
            if (!(state.getBlock() instanceof TentBlock)) return InteractionResult.PASS;
            if (Helper.isHunter(player)) {
                return Helper.isDay(player.level()) ? InteractionResult.FAIL : InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        });
    }
}
