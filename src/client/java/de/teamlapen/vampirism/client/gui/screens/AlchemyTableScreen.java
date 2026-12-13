package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.AlchemyTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class AlchemyTableScreen extends AbstractContainerScreen<AlchemyTableMenu> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("vampirism", "textures/gui/container/alchemy_table.png");

    public AlchemyTableScreen(@NotNull AlchemyTableMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
        this.imageHeight = 181;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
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
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);
        int fuel = this.menu.getFuel();
        int fuelPixels = Mth.clamp((18 * fuel + 19) / 20, 0, 18);
        if (fuelPixels > 0) {
            graphics.blit(TEXTURE, x + 33, y + 60, 176, 9, fuelPixels, 4);
        }
        int brewTicks = this.menu.getBrewingTicks();
        if (brewTicks > 0) {
            float progress = 1.0F - ((float) brewTicks / 600.0F);
            if (progress > 0) {
                graphics.blit(TEXTURE, x + 73, y + 57, 176, 1, (int) (progress * 28), 8);
                int color = this.menu.getColor();
                graphics.setColor(((color >> 16) & 0xFF) / 255f, ((color >> 8) & 0xFF) / 255f, (color & 0xFF) / 255f, 1F);
                graphics.blit(TEXTURE, x + 104, y + 36, 176, 13, (int) (progress * 32), 32);
            }
        }
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
