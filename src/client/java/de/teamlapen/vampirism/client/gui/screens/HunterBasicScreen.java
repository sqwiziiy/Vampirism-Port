package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.inventory.HunterBasicMenu;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class HunterBasicScreen extends AbstractContainerScreen<HunterBasicMenu> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("vampirism", "textures/gui/hunter_basic.png");

    private Button levelUpButton;
    private int missing = 0;
    private int timer = 0;

    public HunterBasicScreen(@NotNull HunterBasicMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        Component label = Component.translatable("text.vampirism.level_up");
        int width = this.font.width(label) + 5;
        this.levelUpButton = Button.builder(label, button -> {
                    VampirismModFabric.dispatcher.sendToServer(
                            new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.BASIC_HUNTER_LEVELUP));
                    this.onClose();
                })
                .bounds(this.leftPos + (this.imageWidth - width) / 2, this.topPos + 50, width, 20)
                .build();
        this.levelUpButton.active = false;
        this.addRenderableWidget(this.levelUpButton);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void containerTick() {
        timer = (timer + 1) % 10;
        if (timer == 0) {
            this.missing = menu.getMissingCount();
            this.levelUpButton.active = missing == 0;
        }
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        Component text = null;
        if (missing == 0) {
            text = Component.translatable("text.vampirism.basic_hunter.i_will_train_you");
        } else if (missing > 0) {
            text = Component.translatable("text.vampirism.basic_hunter.pay_n_vampire_blood_more", missing);
        }
        if (text != null) {
            int textX = Math.max(50, 12 + this.font.width(this.title));
            int textWidth = Math.max(0, this.imageWidth - textX - 6);
            graphics.drawWordWrap(this.font, text, textX, 12, textWidth, 0);
        }
    }
}
