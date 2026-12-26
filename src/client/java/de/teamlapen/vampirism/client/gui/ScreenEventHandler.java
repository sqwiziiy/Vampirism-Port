package de.teamlapen.vampirism.client.gui;

import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.client.gui.hud.HudEditorAccess;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * ScreenEventHandler - Injects Faction button into InventoryScreen
 * Phase 20G: Ported to Fabric using ScreenEvents.AFTER_INIT API
 * Phase 21S: Added Recipe Book compatibility - button shifts when recipe book is open
 *
 * This replaces Forge's ScreenEvent.Init.Post with Fabric's ScreenEvents.AFTER_INIT
 *
 * The button visibility and offsets are configured in the client properties file.
 */
@Environment(EnvType.CLIENT)
public class ScreenEventHandler {

    private static final ResourceLocation INVENTORY_SKILLS = new ResourceLocation(REFERENCE.MODID, "textures/gui/inventory_skills.png");
    private static ImageButton factionButton;
    private static InventoryScreen currentInventoryScreen;
    
    // Phase 21S: Recipe book width offset
    private static final int RECIPE_BOOK_WIDTH = 77; // Width of the recipe book panel

    /**
     * Register screen event handlers
     * Called from VampirismModFabricClient.onInitializeClient()
     */
    public static void init() {
        HudEditorAccess.registerShortcut();
        // Register AFTER_INIT event for InventoryScreen
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof InventoryScreen inventoryScreen) {
                onInventoryScreenInit(client, inventoryScreen);
                
                // Phase 21S: Register tick event for this specific screen instance to update button position
                ScreenEvents.afterTick(screen).register((tickedScreen) -> {
                    if (factionButton != null && tickedScreen == currentInventoryScreen) {
                        updateButtonPosition((InventoryScreen) tickedScreen);
                    }
                });
            }
        });
    }

    /**
     * Inject faction button into InventoryScreen
     * Only shows if player has a faction and config allows it
     */
    private static void onInventoryScreenInit(@NotNull net.minecraft.client.Minecraft client, @NotNull InventoryScreen screen) {
        if (!VampirismConfig.CLIENT.guiSkillButton.get()) {
            return;
        }

        if (client.player == null) {
            return;
        }

        // Check if player has a faction
        boolean hasFaction = FactionPlayerHandler.getOpt(client.player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .isPresent();

        if (!hasFaction) {
            return;
        }

        // Store current screen reference
        currentInventoryScreen = screen;

        // Calculate initial button position
        int guiLeft = (screen.width - 176) / 2;
        int buttonX = calculateButtonX(screen, guiLeft);
        int buttonY = screen.height / 2 + VampirismConfig.CLIENT.overrideGuiSkillButtonY.get();

        // Create faction button
        // Phase 20J: Use extended constructor with explicit texture size (256x256)
        // to ensure proper rendering of inventory_skills.png
        factionButton = new ImageButton(
                buttonX,
                buttonY,
                20,  // Button width
                18,  // Button height
                178, // X position in texture (button sprite starts at X=178)
                0,   // Y position in texture (normal state at Y=0)
                19,  // Y offset for hover state (hover sprite at Y=19)
                INVENTORY_SKILLS,
                256, // Texture width (inventory_skills.png is 256x256)
                256, // Texture height
                (button) -> {
                    VampirismModFabric.dispatcher.sendToServer(new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.VAMPIRISM_MENU));
                }
        );

        // Add button to screen
        Screens.getButtons(screen).add(factionButton);
    }

    /**
     * Phase 21S: Calculate button X position based on recipe book state
     * Shifts button to the right when recipe book is open to avoid overlap
     */
    private static int calculateButtonX(@NotNull InventoryScreen screen, int guiLeft) {
        RecipeBookComponent recipeBook = screen.getRecipeBookComponent();
        boolean isRecipeBookVisible = recipeBook.isVisible();
        
        // If recipe book is open, shift button to the right
        int offset = isRecipeBookVisible ? RECIPE_BOOK_WIDTH : 0;
        return guiLeft + VampirismConfig.CLIENT.overrideGuiSkillButtonX.get() + offset;
    }

    /**
     * Phase 21S: Update button position dynamically when recipe book is toggled
     * Called every frame before rendering
     */
    private static void updateButtonPosition(@NotNull InventoryScreen screen) {
        if (factionButton == null) {
            return;
        }

        int guiLeft = (screen.width - 176) / 2;
        int newX = calculateButtonX(screen, guiLeft);
        
        // Only update if position changed (avoid unnecessary updates)
        if (factionButton.getX() != newX) {
            factionButton.setX(newX);
        }
    }
}
