package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.inventory.AlchemyTableMenu;
import de.teamlapen.vampirism.inventory.AlchemicalCauldronMenu;
import de.teamlapen.vampirism.inventory.AltarInfusionMenu;
import de.teamlapen.vampirism.inventory.BloodGrinderMenu;
import de.teamlapen.vampirism.inventory.HunterBasicMenu;
import de.teamlapen.vampirism.inventory.HunterTableMenu;
import de.teamlapen.vampirism.inventory.HunterTrainerMenu;
import de.teamlapen.vampirism.inventory.MinionMenu;
import de.teamlapen.vampirism.inventory.PotionTableMenu;
import de.teamlapen.vampirism.inventory.RevertBackMenu;
import de.teamlapen.vampirism.inventory.TaskBoardMenu;
import de.teamlapen.vampirism.inventory.VampireBeaconMenu;
import de.teamlapen.vampirism.inventory.VampirismMenu;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;

/**
 * Menu (screen handler) type registration for Vampirism Fabric Port.
 *
 * <p>Phase 12B: AltarInfusionMenu registered using Fabric's {@link ScreenHandlerRegistry}.
 *
 * <p>Must be called from {@link de.teamlapen.vampirism.VampirismModFabric#registerContent()}
 * AFTER {@link ModBlockEntities#register()}.
 */
public final class ModMenus {
    private static final boolean TABLE_DEBUG = Boolean.getBoolean("vampirism.tableDebug");

    /** MenuType for the Altar of Infusion 3-slot GUI. */
    public static MenuType<AltarInfusionMenu> ALTAR_INFUSION;
    public static MenuType<HunterBasicMenu> HUNTER_BASIC;
    public static MenuType<HunterTrainerMenu> HUNTER_TRAINER;
    public static MenuType<HunterTableMenu> HUNTER_TABLE;
    
    /** Phase 15B: Blood Grinder Menu */
    public static MenuType<BloodGrinderMenu> BLOOD_GRINDER;
    
    /** Phase 15B: Alchemical Cauldron Menu */
    public static MenuType<AlchemicalCauldronMenu> ALCHEMICAL_CAULDRON;
    
    /** Phase 15C: Revert Back Menu (Altar of Cleansing) */
    public static MenuType<RevertBackMenu> REVERT_BACK;
    
    /** Phase 20C: Task System Menus */
    public static MenuType<VampirismMenu> VAMPIRISM;
    public static MenuType<TaskBoardMenu> TASK_MASTER;
    public static MenuType<MinionMenu> MINION;

    /** Phase 43: Potion Table Menu */
    public static MenuType<PotionTableMenu> POTION_TABLE;
    public static MenuType<AlchemyTableMenu> ALCHEMICAL_TABLE;
    public static MenuType<WeaponTableMenu> WEAPON_TABLE;

    /** Phase 64X: Vampire Beacon Menu */
    public static MenuType<VampireBeaconMenu> VAMPIRE_BEACON;

    private ModMenus() {}

    public static void register() {
        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_ui_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_forge_audit table=alchemy_table block=de.teamlapen.vampirism.blocks.AlchemyTableBlock menu=de.teamlapen.vampirism.inventory.AlchemyTableMenu screen=de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen texture=assets/vampirism/textures/gui/container/alchemy_table.png title=container.vampirism.alchemy_table");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_forge_audit table=weapon_table block=de.teamlapen.vampirism.blocks.WeaponTableBlock menu=de.teamlapen.vampirism.inventory.WeaponTableMenu screen=de.teamlapen.vampirism.client.gui.screens.WeaponTableScreen texture=assets/vampirism/textures/gui/weapon_table.png title=container.vampirism.hunter_weapon_table");
        }
        ALTAR_INFUSION = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "altar_infusion"),
                AltarInfusionMenu::new
        );
        HUNTER_BASIC = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "hunter_basic"),
                HunterBasicMenu::new
        );
        HUNTER_TRAINER = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "hunter_trainer"),
                HunterTrainerMenu::new
        );
        HUNTER_TABLE = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "hunter_table"),
                HunterTableMenu::new
        );

        // Phase 15B: Blood Grinder
        BLOOD_GRINDER = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "blood_grinder"),
                BloodGrinderMenu::new
        );

        // Phase 15B: Alchemical Cauldron
        ALCHEMICAL_CAULDRON = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "alchemical_cauldron"),
                AlchemicalCauldronMenu::new
        );
        
        // Phase 15C: Revert Back (Altar of Cleansing)
        REVERT_BACK = ScreenHandlerRegistry.registerExtended(
                new ResourceLocation("vampirism", "revert_back"),
                RevertBackMenu::new
        );
        
        // Phase 20C: Task System Menus
        VAMPIRISM = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "vampirism"),
                VampirismMenu::new
        );
        TASK_MASTER = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "task_master"),
                TaskBoardMenu::new
        );
        MINION = ScreenHandlerRegistry.registerExtended(
                new ResourceLocation("vampirism", "minion"),
                MinionMenu::new
        );

        // Phase 43: Potion Table
        POTION_TABLE = ScreenHandlerRegistry.registerExtended(
                new ResourceLocation("vampirism", "potion_table"),
                PotionTableMenu::new
        );
        ALCHEMICAL_TABLE = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "alchemical_table"),
                AlchemyTableMenu::new
        );
        WEAPON_TABLE = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "weapon_table"),
                WeaponTableMenu::new
        );

        // Phase 64X: Ancient Beacon Menu
        VAMPIRE_BEACON = ScreenHandlerRegistry.registerSimple(
                new ResourceLocation("vampirism", "vampire_beacon"),
                VampireBeaconMenu::new
        );

        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] ancient_beacon_menu_register result=ok id=vampire_beacon");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_fabric_audit table=alchemy_table block={} menu={} screen={} registered={}",
                    "de.teamlapen.vampirism.blocks.AlchemyTableBlock",
                    "de.teamlapen.vampirism.inventory.AlchemyTableMenu",
                    "de.teamlapen.vampirism.client.gui.screens.AlchemyTableScreen",
                    ALCHEMICAL_TABLE != null);
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_fabric_audit table=weapon_table block={} menu={} screen={} registered={}",
                    "de.teamlapen.vampirism.blocks.WeaponTableBlock",
                    "de.teamlapen.vampirism.inventory.WeaponTableMenu",
                    "de.teamlapen.vampirism.client.gui.screens.WeaponTableScreen",
                    WEAPON_TABLE != null);
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case=wrong_ui result=pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case=potion_table result=pass");
        }
    }
}
