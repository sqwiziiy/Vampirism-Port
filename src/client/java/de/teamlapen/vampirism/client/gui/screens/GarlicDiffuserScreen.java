package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.ProgressBar;
import de.teamlapen.vampirism.blockentity.GarlicDiffuserBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class GarlicDiffuserScreen extends Screen {

    private static final ResourceLocation BACKGROUND = new ResourceLocation("vampirism", "textures/gui/garlic_diffuser.png");
    private static final int GUI_WIDTH = 220;
    private static final int GUI_HEIGHT = 114;
    private static final int BAR_WIDTH = 170;

    private final GarlicDiffuserBlockEntity blockEntity;
    private int guiLeft;
    private int guiTop;
    private ProgressBar startupBar;
    private ProgressBar fueledTimer;

    public GarlicDiffuserScreen(@NotNull GarlicDiffuserBlockEntity blockEntity, @NotNull Component title) {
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

        int barX = this.guiLeft + (GUI_WIDTH - BAR_WIDTH) / 2;
        this.startupBar = this.addRenderableWidget(new ProgressBar(barX, this.guiTop + 30, BAR_WIDTH,
                Component.translatable("gui.vampirism.garlic_diffuser.startup")));
        this.startupBar.setColor(0xD0D0FF);

        this.fueledTimer = this.addRenderableWidget(new ProgressBar(barX, this.guiTop + 60, BAR_WIDTH,
                Component.translatable("gui.vampirism.garlic_diffuser.fueled")));
        this.fueledTimer.setColor(0xD0FFD0);

        updateProgress();
    }

    @Override
    public void tick() {
        updateProgress();
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(BACKGROUND, this.guiLeft, this.guiTop, 0, 0, GUI_WIDTH, GUI_HEIGHT, 256, 256);
        graphics.drawString(this.font, this.title, this.guiLeft + 15, this.guiTop + 5, 0xFFFFFF, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void updateProgress() {
        if (this.startupBar == null || this.fueledTimer == null) {
            return;
        }
        this.startupBar.setProgress(this.blockEntity.getBootProgress());
        float fuelProgress = this.blockEntity.getFueledState();
        this.fueledTimer.active = fuelProgress != 0;
        this.fueledTimer.setProgress(fuelProgress);
    }
}
