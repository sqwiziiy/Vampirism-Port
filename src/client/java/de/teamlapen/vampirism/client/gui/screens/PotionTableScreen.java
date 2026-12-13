package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.PotionTableMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 43: Potion Table GUI screen (Fabric port).
 *
 * <p>Shows fuel bar, brew progress arrow/bubbles, and (up to 6 or 8) ingredient/bottle slots.
 * Renders with {@code potion_table.png} or {@code potion_table_extended.png} depending on whether
 * the extended table is unlocked.
 */
@Environment(EnvType.CLIENT)
public class PotionTableScreen extends AbstractContainerScreen<PotionTableMenu> {

    private static final int[] BUBBLE_LENGTHS = {29, 24, 20, 16, 11, 6, 0};

    private final ResourceLocation textureExtended =
            new ResourceLocation("vampirism", "textures/gui/potion_table_extended.png");
    private final ResourceLocation texture =
            new ResourceLocation("vampirism", "textures/gui/potion_table.png");

    public PotionTableScreen(@NotNull PotionTableMenu menu, @NotNull Inventory inventory,
                             @NotNull Component title) {
        super(menu, inventory, title);
        this.titleLabelY = 5;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        ResourceLocation tex = this.menu.isExtendedTable() ? textureExtended : texture;

        int cX = (this.width - this.imageWidth) / 2;
        int cY = (this.height - this.imageHeight) / 2;
        graphics.blit(tex, cX, cY, 0, 0, this.imageWidth, this.imageHeight);

        // Fuel bar
        int fuelTime = this.menu.getFuelTime();
        int fuelIconWidth = Mth.clamp((18 * fuelTime + 20 - 1) / 20, 0, 18);
        if (fuelIconWidth > 0) {
            graphics.blit(tex, cX + 66, cY + 41, 176, 29, fuelIconWidth, 4);
        }

        // Brew progress
        int brewTime = this.menu.getBrewTime();
        if (brewTime > 0) {
            int brewIconHeight = (int) (28.0F * (1.0F - (float) brewTime / 400.0F));
            if (brewIconHeight > 0) {
                graphics.blit(tex, cX + 145, cY + 17, 176, 0, 9, brewIconHeight);
            }
            brewIconHeight = BUBBLE_LENGTHS[brewTime / 2 % 7];
            if (brewIconHeight > 0) {
                graphics.blit(tex, cX + 69, cY + 14 + 26 - brewIconHeight,
                        185, 29 - brewIconHeight, 12, brewIconHeight);
            }
        }
    }
}
