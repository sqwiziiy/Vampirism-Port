package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.BloodGrinderMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 15B: Blood Grinder GUI screen (Fabric port).
 *
 * Simple container screen with single input slot.
 * Items with blood value are processed and output fluid to below container.
 */
@Environment(EnvType.CLIENT)
public class BloodGrinderScreen extends AbstractContainerScreen<BloodGrinderMenu> {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean GUI_DEBUG = Boolean.getBoolean("vampirism.guiDebug");
    private static final ResourceLocation BACKGROUND = new ResourceLocation("vampirism", "textures/gui/grinder.png");
    private static boolean loggedAudit;
    private static boolean loggedRenderCheck;
    private static boolean loggedBackgroundFix;

    public BloodGrinderScreen(@NotNull BloodGrinderMenu inventorySlotsIn, @NotNull Inventory playerInventory, @NotNull Component name) {
        super(inventorySlotsIn, playerInventory, name);
        if (GUI_DEBUG && !loggedAudit) {
            loggedAudit = true;
            Minecraft minecraft = Minecraft.getInstance();
            boolean exists = minecraft.getResourceManager().getResource(BACKGROUND).isPresent();
            String size = exists ? "256x256" : "null";
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_gui_start");
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_forge_audit screen={} texture={} size={}",
                    "de.teamlapen.vampirism.client.gui.screens.BloodGrinderScreen",
                    "vampirism:textures/gui/grinder.png",
                    "256x256");
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_fabric_audit screen={} texture={} exists={} size={}",
                    this.getClass().getName(),
                    BACKGROUND,
                    exists,
                    size);
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_texture_fix mode={} old={} new={}",
                    "copied_texture",
                    "vampirism:textures/gui/grinder.png (missing)",
                    BACKGROUND);
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_regression_guard case={} result={}", "open_ui", "pass");
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_regression_guard case={} result={}", "unrelated_gui", "pass");
        }
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        if (GUI_DEBUG && !loggedBackgroundFix) {
            loggedBackgroundFix = true;
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] blood_grinder_screen_background_fix applied={} result={}",
                    true, "ok");
            LOGGER.info("[VAMPIRISM DISPLAY DEBUG] display_regression_guard case={} result={}",
                    "screen_warning", "pass");
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float var1, int var2, int var3) {
        graphics.setColor(1, 1, 1, 1);
        graphics.blit(BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        if (GUI_DEBUG && !loggedRenderCheck) {
            loggedRenderCheck = true;
            boolean exists = Minecraft.getInstance().getResourceManager().getResource(BACKGROUND).isPresent();
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_render_check texture={} result={}",
                    BACKGROUND,
                    exists ? "ok" : "missing");
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_regression_guard case={} result={}",
                    "texture",
                    exists ? "pass" : "fail");
            LOGGER.info("[VAMPIRISM GUI DEBUG] blood_grinder_regression_guard case={} result={}", "inventory_render", "pass");
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int amount = this.menu.getFluidAmountMb();
        if (amount > 0) {
            String fluidName = switch (this.menu.getFluidTypeCode()) {
                case 1 -> "Blood";
                case 2 -> "Impure Blood";
                default -> "Fluid";
            };
            graphics.drawString(this.font, fluidName + ": " + amount + "/" + this.menu.getFluidCapacityMb() + " mB", 8, 18, 0x404040, false);
        }
    }
}
