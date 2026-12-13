package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class WeaponTableScreen extends AbstractContainerScreen<WeaponTableMenu> implements RecipeUpdateListener {

    private static final ResourceLocation TABLE_GUI_TEXTURES = new ResourceLocation("vampirism", "textures/gui/weapon_table.png");
    private static final ResourceLocation TABLE_GUI_TEXTURES_LAVA = new ResourceLocation("vampirism", "textures/gui/weapon_table_lava.png");
    private static final ResourceLocation TABLE_GUI_TEXTURES_MISSING_LAVA = new ResourceLocation("vampirism", "textures/gui/weapon_table_missing_lava.png");
    private static final ResourceLocation RECIPE_BUTTON_TEXTURE = new ResourceLocation("minecraft", "textures/gui/recipe_button.png");

    private final WeaponTableRecipeBookPanel recipeBook = new WeaponTableRecipeBookPanel();
    private boolean widthTooNarrow;
    private ImageButton recipeButton;

    public WeaponTableScreen(@NotNull WeaponTableMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
        this.imageWidth = 196;
        this.imageHeight = 191;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public RecipeBookComponent getRecipeBookComponent() {
        return this.recipeBook;
    }

    @Override
    protected void init() {
        super.init();
        this.widthTooNarrow = this.width < 379;
        this.recipeBook.initialize(this.minecraft, this.menu, this.width, this.height, this.widthTooNarrow);
        this.leftPos = this.recipeBook.updateScreenPosition(this.width, this.imageWidth - 18);
        this.recipeButton = new ImageButton(this.leftPos + 5, this.height / 2 - 49, 20, 18,
                0, 0, 19, RECIPE_BUTTON_TEXTURE, button -> {
            this.recipeBook.toggleVisibility();
            repositionRecipeBookButton();
        });
        this.addRenderableWidget(this.recipeButton);
    }

    @Override
    public void recipesUpdated() {
        this.recipeBook.recipesUpdated();
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        if (this.recipeBook.isVisible() && this.widthTooNarrow) {
            this.renderBg(graphics, partialTicks, mouseX, mouseY);
            this.recipeBook.render(graphics, mouseX, mouseY, partialTicks);
            this.recipeButton.render(graphics, mouseX, mouseY, partialTicks);
        } else {
            this.recipeBook.render(graphics, mouseX, mouseY, partialTicks);
            super.render(graphics, mouseX, mouseY, partialTicks);
            this.recipeBook.renderGhostRecipe(graphics, this.leftPos, this.topPos, true, partialTicks);
        }
        this.renderTooltip(graphics, mouseX, mouseY);
        this.recipeBook.renderPanelTooltip(graphics, this.leftPos, this.topPos, mouseX, mouseY);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.recipeBook.tick();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.recipeButton != null && this.recipeButton.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (this.recipeBook.isVisible()) {
            if (this.recipeBook.mouseClicked(mouseX, mouseY, button)) {
                repositionRecipeBookButton();
                return true;
            }
            if (this.widthTooNarrow || this.recipeBook.contains(mouseX, mouseY)) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.recipeBook.keyPressed(keyCode, scanCode, modifiers)) {
            repositionRecipeBookButton();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.recipeBook.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        boolean outsideMenu = mouseX < this.leftPos || mouseY < this.topPos
                || mouseX >= this.leftPos + this.imageWidth || mouseY >= this.topPos + this.imageHeight;
        return outsideMenu && this.recipeBook.hasClickedOutside(mouseX, mouseY, this.leftPos, this.topPos,
                this.imageWidth, this.imageHeight, mouseButton);
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return (!this.widthTooNarrow || !this.recipeBook.isVisible())
                && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        super.slotClicked(slot, slotId, mouseButton, type);
        this.recipeBook.slotClicked(slot);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        int x = this.leftPos;
        int y = (this.height - this.imageHeight) / 2;
        graphics.blit(TABLE_GUI_TEXTURES, x, y, 0, 0, this.imageWidth, this.imageHeight);
        if (this.menu.hasLava()) {
            graphics.blit(TABLE_GUI_TEXTURES_LAVA, x, y, 0, 0, this.imageWidth, this.imageHeight);
        }
        if (this.menu.isMissingLava()) {
            graphics.blit(TABLE_GUI_TEXTURES_MISSING_LAVA, x, y, 0, 0, this.imageWidth, this.imageHeight);
        }
    }

    private void repositionRecipeBookButton() {
        this.leftPos = this.recipeBook.updateScreenPosition(this.width, this.imageWidth - 18);
        if (this.recipeButton != null) {
            this.recipeButton.setPosition(this.leftPos + 5, this.height / 2 - 49);
        }
    }
}
