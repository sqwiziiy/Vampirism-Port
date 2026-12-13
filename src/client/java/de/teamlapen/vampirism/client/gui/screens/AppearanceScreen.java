package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.REFERENCE;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Base screen for appearance customization (vampire/minion eyes, fangs, etc.).
 * Renders the entity using vanilla InventoryScreen.renderEntityInInventoryFollowsMouse().
 */
@Environment(EnvType.CLIENT)
public class AppearanceScreen<T extends LivingEntity> extends Screen {

    private static final ResourceLocation BACKGROUND = new ResourceLocation(REFERENCE.MODID, "textures/gui/appearance.png");

    protected final T entity;
    protected final int xSize = 256;
    protected final int ySize = 177;
    @Nullable
    private final Screen backScreen;
    protected int guiLeft;
    protected int guiTop;

    public AppearanceScreen(@NotNull Component titleIn, T entity, @Nullable Screen backScreen) {
        super(titleIn);
        this.entity = entity;
        this.backScreen = backScreen;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);

        this.renderGuiBackground(graphics);

        this.drawTitle(graphics);
        
        // CRITICAL: Use vanilla InventoryScreen.renderEntityInInventoryFollowsMouse for 1.20.1
        // This is the correct method for rendering entities in GUIs in Fabric 1.20.1
        InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics, 
                this.guiLeft + 200,  // x position
                this.guiTop + 145,   // y position  
                60,                  // scale
                (float) (this.guiLeft + 200) - mouseX,  // lookX offset
                (float) (this.guiTop + 45) - mouseY,    // lookY offset
                this.entity
        );

        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - this.xSize) / 2;
        this.guiTop = (this.height - this.ySize) / 2;

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.done"), 
                (context) -> this.onClose())
                .bounds(this.guiLeft + this.xSize - 80 - 10, this.guiTop + 152, 80, 20)
                .build());
        
        if (this.backScreen != null) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("gui.back"), 
                    (context) -> {
                        if (this.minecraft != null) this.minecraft.setScreen(this.backScreen);
                    })
                    .bounds(this.guiLeft + 10, this.guiTop + 152, 80, 20)
                    .build());
        }
    }

    protected void renderGuiBackground(@NotNull GuiGraphics graphics) {
        graphics.blit(BACKGROUND, this.guiLeft, this.guiTop, 0, 0, 0, this.xSize, this.ySize, 300, 256);
    }

    private void drawTitle(@NotNull GuiGraphics graphics) {
        graphics.drawString(this.font, title, this.guiLeft + 15, this.guiTop + 5, 0xFFFFFFFF, true);
    }
}
