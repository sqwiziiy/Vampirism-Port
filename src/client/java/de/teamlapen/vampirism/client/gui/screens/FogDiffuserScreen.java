package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.blockentity.FogDiffuserBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class FogDiffuserScreen extends Screen {

    private static final ResourceLocation BACKGROUND = new ResourceLocation("vampirism", "textures/gui/fog_diffuser.png");
    private static final int GUI_WIDTH = 220;
    private static final int GUI_HEIGHT = 79;
    private static final int BAR_X = 25;
    private static final int BAR_Y = 30;
    private static final int BAR_W = 170;
    private static final int BAR_H = 14;

    private int guiLeft;
    private int guiTop;
    private final FogDiffuserBlockEntity blockEntity;

    public FogDiffuserScreen(@NotNull FogDiffuserBlockEntity blockEntity, @NotNull Component title) {
        super(title);
        this.blockEntity = blockEntity;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - GUI_WIDTH) / 2;
        this.guiTop = (this.height - GUI_HEIGHT) / 2;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(BACKGROUND, this.guiLeft, this.guiTop, 0, 0, GUI_WIDTH, GUI_HEIGHT, 256, 256);

        int barLeft = this.guiLeft + BAR_X;
        int barTop = this.guiTop + BAR_Y;
        int fill = Math.max(0, Math.min(BAR_W, (int) (this.blockEntity.getBootProgress() * BAR_W)));
        graphics.fill(barLeft - 1, barTop - 1, barLeft + BAR_W + 1, barTop + BAR_H + 1, 0xFF2B2B2B);
        graphics.fill(barLeft, barTop, barLeft + BAR_W, barTop + BAR_H, 0xFF1A1A1A);
        graphics.fill(barLeft, barTop, barLeft + fill, barTop + BAR_H, 0xFFAAAAAA);

        graphics.drawString(this.font, this.title, this.guiLeft + 15, this.guiTop + 5, 0xFFFFFF, false);
        graphics.drawCenteredString(this.font, getStartupText(), barLeft + (BAR_W / 2), barTop + 3, 0xFFFFFF);
        graphics.drawCenteredString(this.font, (int) (this.blockEntity.getBootProgress() * 100) + "%", barLeft + (BAR_W / 2), barTop + BAR_H + 4, 0xBBBBBB);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private @NotNull Component getStartupText() {
        return switch (this.blockEntity.getState()) {
            case BOOTING -> Component.translatable("text.vampirism.fog_diffuser.booting");
            case IDLE -> Component.translatable("text.vampirism.fog_diffuser.idle");
            case ACTIVE -> Component.translatable("text.vampirism.fog_diffuser.active");
        };
    }
}
