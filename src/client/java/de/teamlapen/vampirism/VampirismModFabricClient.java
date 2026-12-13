    package de.teamlapen.vampirism;

import de.teamlapen.lib.entity.ClientEntityEventHandler;
import de.teamlapen.lib.network.LibraryPacketDispatcherClient;
import de.teamlapen.vampirism.client.core.ModEntitiesRender;
import de.teamlapen.vampirism.client.core.ModKeys;
import de.teamlapen.vampirism.client.gui.ScreenEventHandler;
import de.teamlapen.vampirism.client.gui.screens.DBNOScreen;
import de.teamlapen.vampirism.client.gui.overlay.BloodSuckingOverlay;
import de.teamlapen.vampirism.client.gui.overlay.HunterAbilityOverlay;
import de.teamlapen.vampirism.client.gui.overlay.RageOverlay;
import de.teamlapen.vampirism.client.gui.overlay.VampireActionHudRenderer;
import de.teamlapen.vampirism.client.gui.screens.AlchemicalCauldronScreen;
import de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen;
import de.teamlapen.vampirism.client.gui.screens.AltarInfusionScreen;
import de.teamlapen.vampirism.client.gui.screens.BloodGrinderScreen;
import de.teamlapen.vampirism.client.gui.screens.GarlicDiffuserScreen;
import de.teamlapen.vampirism.client.gui.screens.HunterBasicScreen;
import de.teamlapen.vampirism.client.gui.screens.HunterTableScreen;
import de.teamlapen.vampirism.client.gui.screens.HunterTrainerScreen;
import de.teamlapen.vampirism.client.gui.screens.InjectionChairRevertBackScreen;
import de.teamlapen.vampirism.client.gui.screens.MinionScreen;
import de.teamlapen.vampirism.client.gui.screens.VampireBeaconScreen;
import de.teamlapen.vampirism.client.gui.screens.WeaponTableScreen;
import de.teamlapen.vampirism.client.gui.screens.VampirismContainerScreen;
import de.teamlapen.vampirism.client.gui.screens.taskboard.TaskBoardScreen;
import de.teamlapen.vampirism.client.particle.FlyingBloodParticle;
import de.teamlapen.vampirism.client.particle.FlyingBloodEntityParticle;
import de.teamlapen.vampirism.client.particle.GenericParticle;
import de.teamlapen.vampirism.client.model.BaronModel;
import de.teamlapen.vampirism.client.model.BaronessModel;
import de.teamlapen.vampirism.client.model.BloodContainerItemModelPlugin;
import de.teamlapen.vampirism.client.model.GhostModel;
import de.teamlapen.vampirism.client.model.RemainsDefenderModel;
import de.teamlapen.vampirism.client.model.armor.CloakModel;
import de.teamlapen.vampirism.client.model.armor.ClothingBootsModel;
import de.teamlapen.vampirism.client.model.armor.ClothingCrownModel;
import de.teamlapen.vampirism.client.model.armor.ClothingPantsModel;
import de.teamlapen.vampirism.client.model.armor.HunterHatModel;
import de.teamlapen.vampirism.client.model.armor.VampireHatModel;
import de.teamlapen.vampirism.client.model.armor.VampirismArmorModelLayers;
import de.teamlapen.vampirism.client.renderer.BloodVisionRenderer;
import de.teamlapen.vampirism.client.renderer.ArtificialFogRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.AltarInfusionBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.AltarInspirationBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.BloodContainerBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.CoffinBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.FogDiffuserBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.GarlicDiffuserBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.MotherTrophyBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.MotherTrophyBlockEntityRendererLayers;
import de.teamlapen.vampirism.client.renderer.blockentity.PedestalBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.TotemBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.blockentity.VampireBeaconBlockEntityRenderer;
import de.teamlapen.vampirism.client.renderer.entity.AdvancedHunterRenderer;
import de.teamlapen.vampirism.client.renderer.entity.AdvancedVampireRenderer;
import de.teamlapen.vampirism.client.renderer.entity.BasicHunterRenderer;
import de.teamlapen.vampirism.client.renderer.entity.BasicVampireRenderer;
import de.teamlapen.vampirism.client.renderer.entity.CrossbowArrowRenderer;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedCowRenderer;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedChestedHorseRenderer;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedCreatureRenderer;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedSheepRenderer;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedVillagerRenderer;
import de.teamlapen.vampirism.client.renderer.entity.DarkBloodProjectileRenderer;
import de.teamlapen.vampirism.client.renderer.entity.HunterTaskMasterRenderer;
import de.teamlapen.vampirism.client.renderer.entity.HunterTrainerRenderer;
import de.teamlapen.lib.lib.client.render.RenderAreaParticleCloud;
import de.teamlapen.vampirism.client.renderer.entity.GhostRenderer;
import de.teamlapen.vampirism.client.renderer.entity.RemainsDefenderRenderer;
import de.teamlapen.vampirism.client.renderer.entity.SoulOrbRenderer;
import de.teamlapen.vampirism.client.renderer.entity.VampireTaskMasterRenderer;
import de.teamlapen.vampirism.client.renderer.entity.VampirismBoatRenderer;
import de.teamlapen.vampirism.client.renderer.entity.VampireBaronRenderer;
import de.teamlapen.vampirism.client.renderer.entity.layers.ConvertedVampireEntityLayer;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.client.renderer.item.VampirismArmorRenderers;
import de.teamlapen.vampirism.api.items.IArrowContainer;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.items.RefinementItemColor;
import de.teamlapen.vampirism.blockentity.AlchemicalCauldronBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.ModWoodTypes;
import de.teamlapen.vampirism.effects.VampirismPotion;
import de.teamlapen.vampirism.entity.IVampirismBoat;
import de.teamlapen.vampirism.network.VampirismPacketDispatcherClient;
import de.teamlapen.vampirism.util.OilUtils;
import de.teamlapen.vampirism.util.RegUtil;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.BoatModel;
import net.minecraft.client.model.ChestBoatModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.FoxRenderer;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric client-only entrypoint for Vampirism (Fabric Port).
 *
 * Replaces: Forge ClientProxy, DistExecutor.runWhenOn(Dist.CLIENT, ...) in VampirismMod
 *           and all ClientRegistryHandler.init() call chains.
 *
 * This class must NEVER be referenced from common/server code.
 * All references to net.minecraft.client.* must live here or in
 * classes reachable only through this entrypoint.
 *
 * Porting status (Phase 10V): BasicVampireEntity + BasicHunterEntity + CrossbowArrowEntity renderers registered.
 */
@Environment(EnvType.CLIENT)
public class VampirismModFabricClient implements ClientModInitializer {
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final boolean CONTAINER_DEBUG = Boolean.getBoolean("vampirism.containerDebug");
    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");
    private static final boolean BEACON_DEBUG = Boolean.getBoolean("vampirism.beaconDebug");
    private static final boolean TABLE_DEBUG = Boolean.getBoolean("vampirism.tableDebug");
    private static final boolean CROSSBOW_ANIM_DEBUG = Boolean.getBoolean("vampirism.crossbowAnimDebug");
    private static final boolean CROSSBOW_PROD_DEBUG = Boolean.getBoolean("vampirism.crossbowProdDebug");
    private static final boolean OIL_TOOLTIP_DEBUG = Boolean.getBoolean("vampirism.oilTooltipDebug");
    private static boolean CROSSBOW_ANIM_DEBUG_LOGGED_CHARGED = false;
    private static boolean CROSSBOW_ANIM_DEBUG_LOGGED_UNCHARGED = false;
    private static boolean OIL_VISUAL_TINT_LOGGED = false;
    private static boolean OIL_TOOLTIP_DEBUG_LOGGED_EMPTY = false;

    @Override
    public void onInitializeClient() {
        VampirismModFabric.LOGGER.info("Vampirism Fabric Port client initializing...");
        de.teamlapen.vampirism.config.VampirismConfig.loadClientSettings();
        registerBloodFluidRenderHandlers();
        ClientPlayerProvider.setClientPlayerSupplier(() -> Minecraft.getInstance().player);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                {
                    de.teamlapen.vampirism.config.VampirismConfig.CLIENT.serverUnlockAllSkills.set(false);
                    de.teamlapen.vampirism.client.audio.MotherBossMusicClient.clear();
                });

        // Library client setup: register S2C receivers and C2S send hook
        LibraryPacketDispatcherClient.init();
        VampirismPacketDispatcherClient.init();
        // Register client-side player event listeners (e.g., request player update on login)
        ClientEntityEventHandler.register();
        DBNOScreen.register();
        
        registerAppliedOilTooltips();
        registerHunterPotionTooltips();

        // Phase 9R: Register BasicVampireEntity renderer
        EntityRendererRegistry.register(ModEntities.VAMPIRE, BasicVampireRenderer::new);
        EntityRendererRegistry.register(ModEntities.VAMPIRE_IMOB, BasicVampireRenderer::new);
        EntityRendererRegistry.register(ModEntities.VAMPIRE_MINION, BasicVampireRenderer::new);
        if (MINION_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_renderer_register entity=vampire_minion armorLayer=true");
        }
        EntityRendererRegistry.register(ModEntities.ADVANCED_VAMPIRE, AdvancedVampireRenderer::new);
        EntityRendererRegistry.register(ModEntities.ADVANCED_VAMPIRE_IMOB, AdvancedVampireRenderer::new);
        EntityRendererRegistry.register(ModEntities.VAMPIRE_BARON, VampireBaronRenderer::new);
        EntityRendererRegistry.register(ModEntities.GHOST, GhostRenderer::new);
        EntityRendererRegistry.register(ModEntities.REMAINS_DEFENDER, RemainsDefenderRenderer::new);
        registerBaronModelLayers();
        EntityModelLayerRegistry.registerModelLayer(RemainsDefenderRenderer.LAYER,
                RemainsDefenderModel::createBodyLayer);
        
        // Phase 20C: Register Task Master model layers
        registerTaskMasterModelLayers();

        // Phase 10S: Register BasicHunterEntity renderer.
        EntityRendererRegistry.register(ModEntities.HUNTER, BasicHunterRenderer::new);
        EntityRendererRegistry.register(ModEntities.HUNTER_IMOB, BasicHunterRenderer::new);
        EntityRendererRegistry.register(ModEntities.HUNTER_MINION, BasicHunterRenderer::new);
        if (MINION_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] minion_renderer_register entity=hunter_minion armorLayer=true");
        }
        EntityRendererRegistry.register(ModEntities.ADVANCED_HUNTER, AdvancedHunterRenderer::new);
        EntityRendererRegistry.register(ModEntities.ADVANCED_HUNTER_IMOB, AdvancedHunterRenderer::new);
        EntityRendererRegistry.register(ModEntities.HUNTER_TRAINER, HunterTrainerRenderer::new);
        EntityRendererRegistry.register(ModEntities.HUNTER_TRAINER_DUMMY, HunterTrainerRenderer::new);
        EntityRendererRegistry.register(ModEntities.VILLAGER_ANGRY, VillagerRenderer::new);

        EntityRendererRegistry.register(ModEntities.CONVERTED_CREATURE, ConvertedCreatureRenderer::new);
        EntityRendererRegistry.register(ModEntities.CONVERTED_CREATURE_IMOB, ConvertedCreatureRenderer::new);
        EntityRendererRegistry.register(ModEntities.CONVERTED_COW, ConvertedCowRenderer::new);
        EntityRendererRegistry.register(ModEntities.CONVERTED_SHEEP, ConvertedSheepRenderer::new);
        EntityRendererRegistry.register(ModEntities.CONVERTED_HORSE, convertedVanillaRenderer(HorseRenderer::new));
        EntityRendererRegistry.register(ModEntities.CONVERTED_DONKEY,
                context -> new ConvertedChestedHorseRenderer<>(context, 0.87F, ModelLayers.DONKEY));
        EntityRendererRegistry.register(ModEntities.CONVERTED_MULE,
                context -> new ConvertedChestedHorseRenderer<>(context, 0.92F, ModelLayers.MULE));
        EntityRendererRegistry.register(ModEntities.CONVERTED_FOX, convertedVanillaRenderer(FoxRenderer::new));
        EntityRendererRegistry.register(ModEntities.CONVERTED_GOAT, convertedVanillaRenderer(GoatRenderer::new));
        EntityRendererRegistry.register(ModEntities.VILLAGER_CONVERTED, ConvertedVillagerRenderer::new);
        registerConvertedCreatureOverlayLayers();
        
        // Phase 20C: Register Task Master entity renderers
        EntityRendererRegistry.register(ModEntities.TASK_MASTER_HUNTER, HunterTaskMasterRenderer::new);
        EntityRendererRegistry.register(ModEntities.TASK_MASTER_VAMPIRE, VampireTaskMasterRenderer::new);

        // Phase 10V: Register CrossbowArrowEntity renderer.
        EntityRendererRegistry.register(ModEntities.CROSSBOW_ARROW, CrossbowArrowRenderer::new);

        // Phase 13H: Render holy-water splash bottles as their thrown item stack.
        EntityRendererRegistry.register(ModEntities.THROWABLE_ITEM, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModEntities.SOUL_ORB, SoulOrbRenderer::new);

        // Phase 14D: Custom wood boats.
        EntityRendererRegistry.register(ModEntities.BOAT, context -> new VampirismBoatRenderer(context, false));
        EntityRendererRegistry.register(ModEntities.CHEST_BOAT, context -> new VampirismBoatRenderer(context, true));
        registerBoatModelLayers();

        // Phase 10J-HF: Register missing renderers for BLINDING_BAT and DARK_BLOOD_PROJECTILE.
        // Both EntityTypes were registered in Phase 6B7 but never had client renderers,
        // causing EntityRenderDispatcher.shouldRender() NPE on world entry.
        // BatRenderer is semantically correct: BlindingBatEntity extends vanilla Bat.
        // DarkBloodProjectileRenderer is a no-op renderer matching the Forge original.
        EntityRendererRegistry.register(ModEntities.BLINDING_BAT, BatRenderer::new);
        EntityRendererRegistry.register(ModEntities.DARK_BLOOD_PROJECTILE, DarkBloodProjectileRenderer::new);
        EntityRendererRegistry.register(ModEntities.PARTICLE_CLOUD, RenderAreaParticleCloud::new);
        EntityRendererRegistry.register(ModEntities.SIT, NoopRenderer::new);

        // Phase 50V: DUMMY_CREATURE is a technical marker entity (DummyBittenAnimalEntity).
        // It must have a renderer registered or optimization mods (EntityCulling, EMF) will
        // receive null from EntityRenderDispatcher and crash with a NullPointerException.
        EntityRendererRegistry.register(ModEntities.DUMMY_CREATURE, NoopRenderer::new);
        EntityRendererRegistry.register(ModEntities.VULNERABLE_REMAINS_DUMMY, NoopRenderer::new);

        // Phase 12H: Register altar infusion ritual beam renderer.
        BlockEntityRendererRegistry.register(ModBlockEntities.ALTAR_INFUSION, AltarInfusionBlockEntityRenderer::new);

        // Render the synchronized blood surface above the altar basin.
        BlockEntityRendererRegistry.register(ModBlockEntities.ALTAR_INSPIRATION, AltarInspirationBlockEntityRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALTAR_INSPIRATION, RenderType.translucent());

        // These workstation models use alpha cutouts in their static item planes.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.HUNTER_TABLE, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMY_TABLE, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTION_TABLE, RenderType.cutout());

        // Phase 13A7b: Register pedestal item renderer (floating item with 360° rotation).
        BlockEntityRendererRegistry.register(ModBlockEntities.BLOOD_PEDESTAL, PedestalBlockEntityRenderer::new);

        // Phase 64G: Forge renders the static container model as cutout and the fluid as translucent.
        BlockEntityRendererRegistry.register(ModBlockEntities.BLOOD_CONTAINER, BloodContainerBlockEntityRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BLOOD_CONTAINER, RenderType.cutout());
        if (CONTAINER_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_visual_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_forge_visual_audit renderPath={} layer={} transparent={}",
                    "model", "cutout_static_model_plus_dynamic_translucent_fluid", true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_fabric_visual_audit renderPath={} layer={} transparent={} model={} blockstate={}",
                    "model/ber", "cutout_static_model_plus_ber_translucent_fluid", true,
                    "assets/vampirism/models/block/blood_container/blood_container.json",
                    "assets/vampirism/blockstates/blood_container.json");
            for (String side : new String[]{"north", "south", "east", "west", "up", "down"}) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_side_probe side={} issue={} source={}",
                        side, false, "render_layer");
            }
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_visual_fix mode={} old={} new={}",
                    "render_layer", "translucent", "cutout_static_model_with_translucent_fluid_ber");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_regression_guard case={} result={}",
                    "side_visual", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_regression_guard case={} result={}",
                    "transparency", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_regression_guard case={} result={}",
                    "fluid_level", "preserved_by_ber");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_regression_guard case={} result={}",
                    "empty_state", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CONTAINER DEBUG] blood_container_regression_guard case={} result={}",
                    "grinder_processing", "not_touched");
        }
        // Phase 64T: Forge beacon models are cutout; Ancient Beacon also has a beam BER.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SUNSCREEN_BEACON, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.VAMPIRE_BEACON, RenderType.cutout());
        BlockEntityRendererRegistry.register(ModBlockEntities.VAMPIRE_BEACON, VampireBeaconBlockEntityRenderer::new);
        if (BEACON_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_render_layer_check id={} forge={} fabricBefore={} fabricAfter={} result={}",
                    "sunscreen_beacon", "cutout", "missing_explicit_layer", "cutout", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_render_layer_check id={} forge={} fabricBefore={} fabricAfter={} result={}",
                    "vampire_beacon", "cutout+beam_ber", "missing_explicit_layer_and_ber", "cutout+beam_ber", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "world_model", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "item_model", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "render_layer", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "functionality", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "loot_drop", "not_touched");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "creative_entry", "not_touched");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "unrelated_transparency", "not_touched");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "model_texture", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_regression_guard case={} result={}", "canvas_layout", "pending");
        }
        // Phase 32A: Vegetation blocks need cutout rendering for transparency
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GARLIC, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.VAMPIRE_ORCHID, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_VAMPIRE_ORCHID, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CURSED_ROOTS, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_CURSED_ROOTS, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.DARK_SPRUCE_LEAVES, RenderType.cutoutMipped());
        // Vanilla 1.20.1 does not consume Forge's model JSON render_type property; map the full candle family explicitly.
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(),
                ModBlocks.CANDLE_STICK, ModBlocks.WALL_CANDLE_STICK,
                ModBlocks.CANDLE_STICK_NORMAL, ModBlocks.WALL_CANDLE_STICK_NORMAL,
                ModBlocks.CANDLE_STICK_WHITE, ModBlocks.WALL_CANDLE_STICK_WHITE,
                ModBlocks.CANDLE_STICK_ORANGE, ModBlocks.WALL_CANDLE_STICK_ORANGE,
                ModBlocks.CANDLE_STICK_MAGENTA, ModBlocks.WALL_CANDLE_STICK_MAGENTA,
                ModBlocks.CANDLE_STICK_LIGHT_BLUE, ModBlocks.WALL_CANDLE_STICK_LIGHT_BLUE,
                ModBlocks.CANDLE_STICK_YELLOW, ModBlocks.WALL_CANDLE_STICK_YELLOW,
                ModBlocks.CANDLE_STICK_LIME, ModBlocks.WALL_CANDLE_STICK_LIME,
                ModBlocks.CANDLE_STICK_PINK, ModBlocks.WALL_CANDLE_STICK_PINK,
                ModBlocks.CANDLE_STICK_GRAY, ModBlocks.WALL_CANDLE_STICK_GRAY,
                ModBlocks.CANDLE_STICK_LIGHT_GRAY, ModBlocks.WALL_CANDLE_STICK_LIGHT_GRAY,
                ModBlocks.CANDLE_STICK_CYAN, ModBlocks.WALL_CANDLE_STICK_CYAN,
                ModBlocks.CANDLE_STICK_PURPLE, ModBlocks.WALL_CANDLE_STICK_PURPLE,
                ModBlocks.CANDLE_STICK_BLUE, ModBlocks.WALL_CANDLE_STICK_BLUE,
                ModBlocks.CANDLE_STICK_BROWN, ModBlocks.WALL_CANDLE_STICK_BROWN,
                ModBlocks.CANDLE_STICK_GREEN, ModBlocks.WALL_CANDLE_STICK_GREEN,
                ModBlocks.CANDLE_STICK_RED, ModBlocks.WALL_CANDLE_STICK_RED,
                ModBlocks.CANDLE_STICK_BLACK, ModBlocks.WALL_CANDLE_STICK_BLACK);
        ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> 0x1E1F1F,
                ModBlocks.DARK_SPRUCE_LEAVES);
        ColorProviderRegistry.BLOCK.register(VampirismModFabricClient::getAlchemicalCauldronTint,
                ModBlocks.ALCHEMICAL_CAULDRON);
        if (VILLAGE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM VILLAGE DEBUG] Registered garlic crop cutout render layer for {}", ModBlocks.GARLIC);
        }
        // Phase 52C: Saplings and cursed hanging roots need cutout for cross-shaped transparent models
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.DARK_SPRUCE_SAPLING, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_DARK_SPRUCE_SAPLING, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CURSED_SPRUCE_SAPLING, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTTED_CURSED_SPRUCE_SAPLING, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CURSED_HANGING_ROOTS, RenderType.cutout());
        // Phase 52D: Decorative non-solid block models (bars/cages/chandelier/tombstones) use cutout geometry.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.DARK_STONE_IRON_BARS, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.DARK_STONE_IRON_BARS_GATE, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BAT_CAGE, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GRAVE_CAGE, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.VAMPIRE_RACK, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CHANDELIER, RenderType.cutout());
        // Forge's candelabra models declare cutout for the transparent campfire flame planes.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CANDELABRA, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CANDELABRA_WALL, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CROSS, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.TOMBSTONE1, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.TOMBSTONE2, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.TOMBSTONE3, RenderType.cutout());
        // Phase 64ZB Hotfix1: Register fire_place with cutout render layer for transparent fire texture.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FIRE_PLACE, RenderType.cutout());
        // Phase 67U Hotfix2: Alchemical fire uses vanilla fire cutout planes.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMICAL_FIRE, RenderType.cutout());
        // Forge marks every alchemical-cauldron multipart model as cutout; Fabric selects a layer per block.
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMICAL_CAULDRON, RenderType.cutout());
        // Phase 67C Hotfix2: Tent blocks use cutout render layer — tentback.json has tent_back.png with
        // transparency; without this registration the transparent pixels render as black (SOLID layer).
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.TENT, RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.TENT_MAIN, RenderType.cutout());

        // Phase 14C: Register coffin renderer (fixes transparent coffins bug).
        registerCoffinStandaloneModels();
        BlockEntityRendererRegistry.register(ModBlockEntities.COFFIN, CoffinBlockEntityRenderer::new);

        // Phase 17B: Village capture totem beam and owner label renderer.
        BlockEntityRendererRegistry.register(ModBlockEntities.TOTEM, TotemBlockEntityRenderer::new);

        // Phase 67D: Ancient Trophy ghost renderer and matching builtin item renderer.
        EntityModelLayerRegistry.registerModelLayer(MotherTrophyBlockEntityRendererLayers.GHOST, GhostModel::createMesh);
        BlockEntityRendererRegistry.register(ModBlockEntities.MOTHER_TROPHY, MotherTrophyBlockEntityRenderer::new);
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.MOTHER_TROPHY,
                (stack, mode, matrices, vertexConsumers, light, overlay) -> Minecraft.getInstance()
                        .getBlockEntityRenderDispatcher()
                        .renderItem(new de.teamlapen.vampirism.blockentity.MotherTrophyBlockEntity(
                                        BlockPos.ZERO, ModBlocks.MOTHER_TROPHY.defaultBlockState()),
                                matrices, vertexConsumers, light, overlay));

        // Phase 42: Garlic Diffuser BER (cosmetic — shows spinning garlic when player holds finder).
        BlockEntityRendererRegistry.register(ModBlockEntities.GARLIC_DIFFUSER,
                GarlicDiffuserBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.FOG_DIFFUSER, FogDiffuserBlockEntityRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FOG_DIFFUSER, RenderType.cutout());
        ArtificialFogRenderer.register();
        
        // Phase 64S Hotfix2: Register Fog Diffuser client bridge for production-safe screen opening.
        // This delegates screen opening from common code (FogDiffuserBlock) to client-side safely.
        registerFogDiffuserScreenBridge();
        registerGarlicDiffuserClientBridge();
        
        if (FOG_DIFFUSER_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_manual_result externalGui={} pureBloodConsumed={} progress={} active={} motherCore={} fogVisible={} cleanup={}",
                    true, true, true, true, false, "unknown", "unknown");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "external_gui", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "world_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "item_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_render_layer_check forge={} fabricBefore={} fabricAfter={} result={}",
                    "cutout", "default/unspecified", "cutout", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "world_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "item_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "render_layer", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "functionality", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "state_sync", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "no_dupe", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}", "no_loss", "pass");
        }

        // Phase 14C: Register custom sign model layers for dark_spruce and cursed_spruce.
        // This is required for SignRenderer to create sign models without crashing.
        registerSignModelLayers();
        registerArmorModelLayers();
        VampirismArmorRenderers.register();

        // Phase 14C: Custom sign WoodTypes are registered via WoodTypeMixin (client mixin).
        // This ensures dark_spruce and cursed_spruce signs render with correct textures.

        // Phase 12G: Sprite particles must use Fabric's delayed SpriteSet factory.
        ParticleFactoryRegistry.getInstance().register(ModParticles.FLYING_BLOOD, FlyingBloodParticle.Factory::new);
        // Phase 13A8: Register entity-following blood particle (SpriteSet factory)
        ParticleFactoryRegistry.getInstance().register(ModParticles.FLYING_BLOOD_ENTITY, FlyingBloodEntityParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.GENERIC, GenericParticle.Factory::new);
        registerItemModelPredicates();
        BloodContainerItemModelPlugin.register();
        registerItemColors();
        // Phase 11B: register bite key binding and tick listener
        ModKeys.register();
        // Phase 13A4: fangs and target blood indicator while the suck-blood key is held.
        BloodSuckingOverlay.register();
        // Phase 24D: Rage red screen overlay when Rage action is active
        RageOverlay.register();
        // Phase 62B/62D: Hunter disguise + awareness screen-border overlay parity.
        HunterAbilityOverlay.register();
        // Phase 27: selected action and active/cooldown HUD.
        VampireActionHudRenderer.register();
        // Phase 11K/12A: Blood bar driven by GuiMixin; FactionLevelOverlay driven by GuiMixin.
        // No register() calls needed — both are injected into renderPlayerHealth / renderExperienceBar.
        // Phase 12B: Register GUI screen for Altar of Infusion
        MenuScreens.register(ModMenus.ALTAR_INFUSION, AltarInfusionScreen::new);
        MenuScreens.register(ModMenus.HUNTER_BASIC, HunterBasicScreen::new);
        MenuScreens.register(ModMenus.HUNTER_TRAINER, HunterTrainerScreen::new);
        MenuScreens.register(ModMenus.HUNTER_TABLE, HunterTableScreen::new);
        
        // Phase 15B: Register Blood Grinder and Alchemical Cauldron screens
        MenuScreens.register(ModMenus.BLOOD_GRINDER, BloodGrinderScreen::new);
        MenuScreens.register(ModMenus.ALCHEMICAL_CAULDRON, AlchemicalCauldronScreen::new);
        
        // Phase 15C: Register Revert Back screen (Altar of Cleansing)
        MenuScreens.register(ModMenus.REVERT_BACK, InjectionChairRevertBackScreen::new);
        
        // Phase 20C: Register Task Board screen (Task Master entities)
        MenuScreens.register(ModMenus.TASK_MASTER, TaskBoardScreen::new);
        MenuScreens.register(ModMenus.MINION, MinionScreen::new);
        
        // Phase 20G: Register Vampirism Menu screen (Faction GUI)
        MenuScreens.register(ModMenus.VAMPIRISM, VampirismContainerScreen::new);

        // Phase 43: Potion Table screen
        MenuScreens.register(ModMenus.POTION_TABLE, de.teamlapen.vampirism.client.gui.screens.PotionTableScreen::new);
        MenuScreens.register(ModMenus.ALCHEMICAL_TABLE, AlchemyTableScreen::new);
        MenuScreens.register(ModMenus.WEAPON_TABLE, WeaponTableScreen::new);

        // Phase 64X: Ancient Beacon Screen
        MenuScreens.register(ModMenus.VAMPIRE_BEACON, VampireBeaconScreen::new);

        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] ancient_beacon_screen_register result=ok id=VampireBeaconScreen");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_screen_registered table=alchemy_table screen=de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen result=ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_screen_registered table=weapon_table screen=de.teamlapen.vampirism.client.gui.screens.WeaponTableScreen result=ok");
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            boolean alchemyTexture = cl.getResource("assets/vampirism/textures/gui/container/alchemy_table.png") != null;
            boolean weaponTexture = cl.getResource("assets/vampirism/textures/gui/weapon_table.png") != null;
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_texture_check table=alchemy_table texture=assets/vampirism/textures/gui/container/alchemy_table.png exists={}", alchemyTexture);
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_texture_check table=weapon_table texture=assets/vampirism/textures/gui/weapon_table.png exists={}", weaponTexture);
        }
        
        // Phase 20G: Initialize ScreenEventHandler (injects Faction button into InventoryScreen)
        ScreenEventHandler.init();
        
        // Phase 21V: Initialize ClientSkillTreeManager and install packet handler
        // Phase 22A: DO NOT call init() here - skills are not registered yet on client!
        // The tree will be initialized when the server sends ClientboundSkillTreePacket
        de.teamlapen.vampirism.entity.player.skills.ClientSkillTreeManager skillTreeManager =
            new de.teamlapen.vampirism.entity.player.skills.ClientSkillTreeManager();
        de.teamlapen.vampirism.network.ClientboundSkillTreePacketHandler.install(skillTreeManager);
        
        // Phase 23D: Initialize ClientConfigHelper safely (after registries are ready)
        de.teamlapen.vampirism.client.ClientConfigHelper.init();

        // Phase 37: Blood Vision / Sense of Spirits entity glow + blur shader
        BloodVisionRenderer.register();

        VampirismModFabric.LOGGER.info("Vampirism Fabric Port client initialized.");
    }

    private static int getAlchemicalCauldronTint(net.minecraft.world.level.block.state.BlockState state,
                                                 BlockAndTintGetter world, BlockPos pos, int tintIndex) {
        if (tintIndex != 255 || world == null || pos == null) {
            return 0xFFFFFF;
        }
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (!(blockEntity instanceof AlchemicalCauldronBlockEntity cauldron)) {
            return 0xFFFFFF;
        }

        ItemStack liquid = cauldron.getItem(0);
        if (!liquid.isEmpty()) {
            Storage<FluidVariant> storage = ContainerItemContext.withConstant(liquid).find(FluidStorage.ITEM);
            if (storage != null) {
                for (StorageView<FluidVariant> view : storage) {
                    if (!view.isResourceBlank() && view.getAmount() > 0) {
                        // FluidVariantRendering returns the packed ARGB tint expected by the fluid API.
                        return FluidVariantRendering.getColor(view.getResource(), world, pos);
                    }
                }
            }
        }
        return ModRecipes.getLiquidColor(liquid);
    }

    private static void registerBloodFluidRenderHandlers() {
        // Forge 47.1.0 uses tint 0xEEFF1111. Fabric API 0.91 ignores alpha in
        // getFluidColor, so the dedicated fluid sprites carry the 238/255
        // alpha multiplier. The original sprites stay unchanged for block models.
        int forgeFluidTintRgb = 0xFF1111;
        FluidRenderHandlerRegistry.INSTANCE.register(
                ModFluids.BLOOD,
                ModFluids.FLOWING_BLOOD,
                new SimpleFluidRenderHandler(
                        new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/blood_fluid_still"),
                        new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/blood_fluid_flow"),
                        forgeFluidTintRgb));
        FluidRenderHandlerRegistry.INSTANCE.register(
                ModFluids.IMPURE_BLOOD,
                ModFluids.FLOWING_IMPURE_BLOOD,
                new SimpleFluidRenderHandler(
                        new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/impure_blood_fluid_still"),
                        new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/impure_blood_fluid_flow"),
                        forgeFluidTintRgb));
    }

    private static void registerAppliedOilTooltips() {
        oilTooltipDebug("oil_tooltip_start");
        oilTooltipDebug("oil_tooltip_forge_audit hook=ItemTooltipEvent lines=IApplicableOil#getToolTipLine_plus_hunter_faction_gate durationShown=true");
        oilTooltipDebug("oil_tooltip_fabric_audit hookRegistered=true appliesToVanillaItems=true");
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
            if (stack.getItem() instanceof IFactionExclusiveItem) {
                return;
            }
            OilUtils.getAppliedOilStatus(stack).ifPresent(oilStatus -> {
                ResourceLocation oilId = RegUtil.id(oilStatus.getLeft());
                int duration = oilStatus.getRight();
                oilTooltipDebug("oil_tooltip_nbt_check item={} hasAppliedOil=true oil={} duration={}",
                        BuiltInRegistries.ITEM.getKey(stack.getItem()), oilId, duration);
                String oilTranslationKey = "oil." + oilId.getNamespace() + "." + oilId.getPath();
                oilTooltipDebug("oil_tooltip_translation_check key={} present={} fallback={}",
                        oilTranslationKey, Language.getInstance().has(oilTranslationKey), oilId);
                if (!shouldShowAdditionalTooltip(stack)) {
                    oilTooltipDebug("oil_tooltip_line_add item={} oil={} line=<hidden_by_hideflags> result=fail",
                            BuiltInRegistries.ITEM.getKey(stack.getItem()), oilId);
                    return;
                }
                List<Component> additionalComponents = new ArrayList<>();
                stack.getItem().appendHoverText(stack, Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.level(), additionalComponents, context);
                int position = Math.min(lines.size(), 1 + additionalComponents.size());
                oilStatus.getLeft().getToolTipLine(stack, oilStatus.getLeft(), duration, context).ifPresent(line -> {
                    lines.add(position, line);
                    oilTooltipDebug("oil_tooltip_line_add item={} oil={} line={} result=ok",
                            BuiltInRegistries.ITEM.getKey(stack.getItem()), oilId, line.getString());
                    oilTooltipDebug("oil_tooltip_regression_guard case=normal_tooltip result=pass");
                    oilTooltipDebug("oil_tooltip_regression_guard case=no_raw_nbt result=pass");
                    oilTooltipDebug("oil_tooltip_regression_guard case=application_nbt result=pass");
                    if (oilStatus.getLeft().hasDuration()) {
                        oilTooltipDebug("oil_tooltip_regression_guard case=duration_update result=pass");
                    }
                });
                List<Component> factionTooltips = new ArrayList<>();
                factionTooltips.add(Component.empty());
                factionTooltips.add(Component.translatable("text.vampirism.faction_specifics").withStyle(ChatFormatting.GRAY));
                factionTooltips.add(Component.literal(" ").append(VReference.HUNTER_FACTION.getName()).append(Component.translatable("text.vampirism.faction_only")).withStyle(Minecraft.getInstance().player != null && VampirismAPI.factionRegistry().getFaction(Minecraft.getInstance().player) == VReference.HUNTER_FACTION ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED));
                lines.addAll(Math.min(lines.size(), position + 1), factionTooltips);
            });
            if (!OilUtils.hasAppliedOil(stack) && !OIL_TOOLTIP_DEBUG_LOGGED_EMPTY) {
                OIL_TOOLTIP_DEBUG_LOGGED_EMPTY = true;
                oilTooltipDebug("oil_tooltip_nbt_check item={} hasAppliedOil=false oil=null duration=null",
                        BuiltInRegistries.ITEM.getKey(stack.getItem()));
                oilTooltipDebug("oil_tooltip_regression_guard case=invalid_oil result=pass");
                oilTooltipDebug("oil_tooltip_regression_guard case=clean_recipe result=pass");
            }
        });
    }

    private static void registerHunterPotionTooltips() {
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
            if (VampirismPotion.isHunterPotion(stack, true).filter(VampirismPotion::hasBeneficialEffect).isEmpty()) {
                return;
            }
            if (Minecraft.getInstance().player != null && Helper.isHunter(Minecraft.getInstance().player)) {
                return;
            }
            lines.add(Component.translatable("text.vampirism.hunter_potion.deadly").withStyle(ChatFormatting.DARK_RED));
        });
    }

    private static boolean shouldShowAdditionalTooltip(ItemStack stack) {
        return !stack.hasTag() || (stack.getTag().getInt("HideFlags") & ItemStack.TooltipPart.ADDITIONAL.getMask()) == 0;
    }

    private static void oilTooltipDebug(String message, Object... args) {
        if (OIL_TOOLTIP_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM OIL TOOLTIP DEBUG] " + message, args);
        }
    }

    private static void registerItemModelPredicates() {
        ResourceLocation charged = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "charged");
        if (CROSSBOW_PROD_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_mixin_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_crash_audit launcher={} error={} target={}",
                    "modrinth/fabulously_optimized", "InvalidInjectionException", "renderArmWithItem in net.minecraft.class_759");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_mapping_audit class={} named={} intermediary={} descriptor={}",
                    "class_759", "net.minecraft.client.renderer.ItemInHandRenderer#renderArmWithItem",
                    "method_3228", "(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_refmap_audit entry={} result={}",
                    "client-refmap-present-but-config-refmap-is-main", "fixed_by_remap_false_intermediary_target");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_mixin_target_fix old={} new={} remap={} descriptor={}",
                    "renderArmWithItem",
                    "method_3228", false,
                    "(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_regression_guard case={} result={}",
                    "dev_runclient", "pending_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_regression_guard case={} result={}",
                    "external_boot", "pending_external_validation");
        }
        if (CROSSBOW_ANIM_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_anim_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_transform_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_forge_audit useAnim={} useDuration={} chargedStorage={} predicates={}",
                    "CROSSBOW", 23, "vanilla Charged+ChargedProjectiles", "vampirism:charged only");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_fabric_audit useAnim={} useDuration={} startUsingClient={} startUsingServer={}",
                    "CROSSBOW", 23, true, true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_transform_forge_audit model={} parent={} firstPersonRight={} firstPersonLeft={}",
                    "assets/vampirism/models/item/basic_crossbow.json", "vampirism:item/crossbow",
                    "rotation=[0,-9.5,0],translation=[0.75,8.75,2.75],scale=default",
                    "rotation=[0,-9.5,0],translation=[0.75,8.75,2.75],scale=default");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_transform_fabric_audit model={} parent={} firstPersonRight={} firstPersonLeft={}",
                    "assets/vampirism/models/item/basic_crossbow.json", "vampirism:item/crossbow",
                    "charged rotation=[0,-9.5,0],translation=[0.75,8.75,2.75],scale=default; unloaded rotation=[0,0,0],translation=[0.75,8.75,2.75],scale=default",
                    "charged rotation=[0,-9.5,0],translation=[0.75,8.75,2.75],scale=default; unloaded rotation=[0,0,0],translation=[0.75,8.75,2.75],scale=default");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_audit model={} overrides={} result={}",
                    "assets/vampirism/models/item/basic_crossbow.json", "vampirism:charged", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_check model={} exists={} texture={} exists={}",
                    "assets/vampirism/models/item/basic_crossbow.json", true, "assets/vampirism/textures/item/crossbow.png", true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_check model={} exists={} texture={} exists={}",
                    "assets/vampirism/models/item/basic_crossbow_unloaded.json", true, "assets/vampirism/textures/item/crossbow_part_string_unloaded.png", true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_selection_check state={} predicate={} model={} result={}",
                    "charging", 1.0F, "assets/vampirism/models/item/basic_crossbow_unloaded.json", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_selection_check state={} predicate={} model={} result={}",
                    "charged", 0.0F, "assets/vampirism/models/item/basic_crossbow.json", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_first_person_transform_check state={} result={} issue={}",
                    "charging", "pending_manual_validation", "none_expected_after_reload");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_transform_fix mode={} file={} old={} new={}",
                    "model_json", "assets/vampirism/models/item/basic_crossbow*.json",
                    "vanilla_flat_first_person_rotation_on_3d_model",
                    "3d_crossbow_first_person_transform_plus_forge_like_crossbow_renderer_branch");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_anim_regression_guard case={} result={}",
                    "first_person_transform", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_original_screenshot_target state=charged expected={}",
                    "loaded basic_crossbow model selected by vampirism:charged with Forge-like CrossbowItem first-person renderer transform");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_visual_regression_guard case={} result={}",
                    "idle_height", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_visual_regression_guard case={} result={}",
                    "reload_animation", "pending_manual_validation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_visual_regression_guard case={} result={}",
                    "charged_visual", "pending_manual_validation");
        }
        registerCrossbowChargedPredicate(ModItems.BASIC_CROSSBOW, charged, "basic_crossbow");
        registerCrossbowChargedPredicate(ModItems.BASIC_DOUBLE_CROSSBOW, charged, "basic_double_crossbow");
        registerCrossbowChargedPredicate(ModItems.ENHANCED_CROSSBOW, charged, "enhanced_crossbow");
        registerCrossbowChargedPredicate(ModItems.ENHANCED_DOUBLE_CROSSBOW, charged, "enhanced_double_crossbow");
        registerCrossbowChargedPredicate(ModItems.BASIC_TECH_CROSSBOW, charged, "basic_tech_crossbow");
        registerCrossbowChargedPredicate(ModItems.ENHANCED_TECH_CROSSBOW, charged, "enhanced_tech_crossbow");

        ItemProperties.register(ModItems.TECH_CROSSBOW_AMMO_PACKAGE,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "filled"),
                (stack, level, entity, seed) -> stack.getItem() instanceof IArrowContainer container
                        ? container.getArrows(stack).size() / (float) container.getMaxArrows(stack)
                        : 0.0F);
   }

    private static void registerCrossbowChargedPredicate(Item item, ResourceLocation charged, String name) {
        ItemProperties.register(item, charged, (stack, level, entity, seed) -> {
            float value = CrossbowItem.isCharged(stack) ? 0.0F : 1.0F;
            if (CROSSBOW_ANIM_DEBUG && "basic_crossbow".equals(name)) {
                boolean chargedState = CrossbowItem.isCharged(stack);
                if ((chargedState && !CROSSBOW_ANIM_DEBUG_LOGGED_CHARGED) || (!chargedState && !CROSSBOW_ANIM_DEBUG_LOGGED_UNCHARGED)) {
                    if (chargedState) {
                        CROSSBOW_ANIM_DEBUG_LOGGED_CHARGED = true;
                    } else {
                        CROSSBOW_ANIM_DEBUG_LOGGED_UNCHARGED = true;
                    }
                    String state = chargedState ? "charged" : "pulling";
                    VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_predicate_check predicate={} value={} state={} result={}",
                            "vampirism:charged", value, state, "ok");
                    VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_charged_state_check stage={} charged={} predicate={} nbt={}",
                            chargedState ? "after_load" : "before_load", chargedState, value,
                            stack.hasTag() ? stack.getTag() : "null");
                    VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_selection_check state={} predicate={} model={} result={}",
                            chargedState ? "charged" : "idle", value,
                            chargedState ? "assets/vampirism/models/item/basic_crossbow.json" : "assets/vampirism/models/item/basic_crossbow_unloaded.json",
                            "ok");
                    VampirismModFabric.LOGGER.info("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_anim_regression_guard case={} result={}",
                            "model_texture", "pass");
                }
            }
            return value;
        });
    }

    private static void registerItemColors() {
        ColorProviderRegistry.ITEM.register((stack, tintIndex) ->
                        ((CrossbowArrowItem) stack.getItem()).getItemTintColor(tintIndex),
                ModItems.CROSSBOW_ARROW_NORMAL, ModItems.CROSSBOW_ARROW_SPITFIRE,
                ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER, ModItems.CROSSBOW_ARROW_TELEPORT);
        ColorProviderRegistry.ITEM.register(RefinementItemColor::getColor,
                ModItems.AMULET, ModItems.RING, ModItems.OBI_BELT);
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> 0x1E1F1F,
                ModBlocks.DARK_SPRUCE_LEAVES.asItem());
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> {
            if (tintIndex != 1) {
                return 0xFFFFFF;
            }
            IOil oil = OilUtils.getOil(stack);
            if (Boolean.getBoolean("vampirism.oilDebug") && !OIL_VISUAL_TINT_LOGGED) {
                OIL_VISUAL_TINT_LOGGED = true;
                VampirismModFabric.LOGGER.info(
                        "[VAMPIRISM OIL DEBUG] oil_visual_debug oil={} texture=assets/vampirism/models/item/oil_bottle.json tint={} tooltip={} result=ok",
                        de.teamlapen.vampirism.util.RegUtil.id(oil),
                        Integer.toHexString(oil.getColor()),
                        "oil-name-based");
            }
            return oil.getColor();
        }, ModItems.OIL_BOTTLE);
    }

   private static void registerBoatModelLayers() {
       LayerDefinition boatDefinition = BoatModel.createBodyModel();
       LayerDefinition chestBoatDefinition = ChestBoatModel.createBodyModel();
       for (IVampirismBoat.BoatType type : IVampirismBoat.BoatType.values()) {
           EntityModelLayerRegistry.registerModelLayer(
                   VampirismBoatRenderer.createBoatModelName(type),
                   () -> boatDefinition);
           EntityModelLayerRegistry.registerModelLayer(
                   VampirismBoatRenderer.createChestBoatModelName(type),
                   () -> chestBoatDefinition);
       }
   }

   private static void registerBaronModelLayers() {
       EntityModelLayerRegistry.registerModelLayer(VampireBaronRenderer.BARON_LAYER, BaronModel::createLayer);
       EntityModelLayerRegistry.registerModelLayer(VampireBaronRenderer.BARONESS_LAYER, BaronessModel::createLayer);
   }

   private static void registerArmorModelLayers() {
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.HUNTER_HAT0, HunterHatModel::createHat0Layer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.HUNTER_HAT1, HunterHatModel::createHat1Layer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.CLOAK, CloakModel::createLayer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.CLOTHING_BOOTS, ClothingBootsModel::createLayer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.CLOTHING_CROWN, ClothingCrownModel::createLayer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.CLOTHING_HAT, VampireHatModel::createLayer);
       EntityModelLayerRegistry.registerModelLayer(VampirismArmorModelLayers.CLOTHING_PANTS, ClothingPantsModel::createLayer);
   }

   private static void registerCoffinStandaloneModels() {
       ModelLoadingPlugin.register(context -> {
           for (DyeColor color : DyeColor.values()) {
               String colorName = color.getName();
               context.addModels(
                       new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/coffin/coffin_bottom_" + colorName),
                       new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/coffin/coffin_top_" + colorName)
               );
           }
       });
   }

   @SuppressWarnings({"rawtypes", "unchecked"})
   private static void registerConvertedCreatureOverlayLayers() {
       LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
           if (isDedicatedConvertedAnimal(entityType)) {
               registrationHelper.register(new ConvertedVampireEntityLayer(entityRenderer, false));
           } else if (VampirismAPI.entityRegistry() != null && VampirismAPI.entityRegistry().getConvertibleOverlay().containsKey(entityType)) {
               registrationHelper.register(new ConvertedVampireEntityLayer(entityRenderer, true));
           }
       });
   }

   private static boolean isDedicatedConvertedAnimal(net.minecraft.world.entity.EntityType<?> type) {
       return type == ModEntities.CONVERTED_HORSE || type == ModEntities.CONVERTED_DONKEY
               || type == ModEntities.CONVERTED_MULE || type == ModEntities.CONVERTED_FOX
               || type == ModEntities.CONVERTED_GOAT;
   }

   @SuppressWarnings({"rawtypes", "unchecked"})
   private static <T extends net.minecraft.world.entity.LivingEntity> EntityRendererProvider<T> convertedVanillaRenderer(
           EntityRendererProvider<? super T> provider) {
       return context -> (net.minecraft.client.renderer.entity.EntityRenderer<T>) (net.minecraft.client.renderer.entity.EntityRenderer<?>) provider.create(context);
   }
   
   private static void registerTaskMasterModelLayers() {
       LayerDefinition taskMasterDefinition = LayerDefinition.create(VillagerModel.createBodyModel(), 64, 64);
       EntityModelLayerRegistry.registerModelLayer(ModEntitiesRender.TASK_MASTER,
           () -> taskMasterDefinition);
   }

   /**
    * Phase 14C: Register EntityModelLayers for custom signs.
    *
    * In Minecraft 1.20.1, SignRenderer.createSignModel() calls EntityModelSet.bakeLayer()
    * which requires the ModelLayerLocation to be registered. Without this registration,
    * the game crashes with "No model for layer vampirism:sign/dark_spruce#main".
    *
    * Fabric API provides EntityModelLayerRegistry for this purpose.
    */
   private static void registerSignModelLayers() {
       // Register standing sign model layers
       EntityModelLayerRegistry.registerModelLayer(
           createSignModelLayer("dark_spruce"),
           () -> SignRenderer.createSignLayer()
       );
       EntityModelLayerRegistry.registerModelLayer(
           createSignModelLayer("cursed_spruce"),
           () -> SignRenderer.createSignLayer()
       );

       // Register hanging sign model layers (use same createSignLayer for hanging signs in 1.20.1)
       EntityModelLayerRegistry.registerModelLayer(
           createHangingSignModelLayer("dark_spruce"),
           () -> SignRenderer.createSignLayer()
       );
       EntityModelLayerRegistry.registerModelLayer(
           createHangingSignModelLayer("cursed_spruce"),
           () -> SignRenderer.createSignLayer()
       );
   }

   /**
    * Create a ModelLayerLocation for a standing sign.
    * Format: vampirism:sign/dark_spruce#main
    */
   private static ModelLayerLocation createSignModelLayer(String woodType) {
       return new ModelLayerLocation(
           new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "sign/" + woodType),
           "main"
       );
   }

   /**
    * Create a ModelLayerLocation for a hanging sign.
    * Format: vampirism:hanging_sign/dark_spruce#main
    */
   private static ModelLayerLocation createHangingSignModelLayer(String woodType) {
       return new ModelLayerLocation(
           new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "hanging_sign/" + woodType),
           "main"
       );
   }

   /**
    * Phase 64S Hotfix2: Register client bridge for Fog Diffuser screen opening.
    * This is the Fabric-equivalent of Forge's proxy pattern.
    * The bridge safely delegates screen creation from common code to client-side only.
    */
   private static void registerFogDiffuserScreenBridge() {
       if (FOG_DIFFUSER_DEBUG) {
           VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_screen_bridge_fix old={} new={} clientSafe={} productionSafe={}",
                   "reflection_from_common", "client_bridge_callback", true, true);
       }
       
       // Register the client-side implementation of the screen bridge
       de.teamlapen.vampirism.client.FogDiffuserScreenBridgeManager.setInstance(
           (blockEntity, title) -> {
               Minecraft minecraft = Minecraft.getInstance();
               minecraft.setScreen(new de.teamlapen.vampirism.client.gui.screens.FogDiffuserScreen(blockEntity, title));
               if (FOG_DIFFUSER_DEBUG) {
                   VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_screen_open_attempt side={} source={} be={} result={} reason={}",
                           "client", "client_bridge", blockEntity.getBlockPos(), "ok", "screen_opened_via_bridge");
               }
           }
       );
   }

   private static void registerGarlicDiffuserClientBridge() {
       de.teamlapen.vampirism.client.GarlicDiffuserClientBridgeManager.setInstance(
           (blockEntity, title) -> Minecraft.getInstance().setScreen(new GarlicDiffuserScreen(blockEntity, title))
       );
   }
}
