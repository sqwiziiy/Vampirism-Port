package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.network.ServerboundUpgradeMinionStatPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class MinionStatsScreen extends Screen {
    private static final ResourceLocation BACKGROUND = new ResourceLocation(REFERENCE.MODID, "textures/gui/appearance.png");

    private final MinionInventoryAccess minion;
    private final Screen backScreen;
    private final List<Button> statButtons = new ArrayList<>();
    private Button resetButton;
    private boolean waitingForResetSync;
    private int guiLeft;
    private int guiTop;

    public MinionStatsScreen(@NotNull MinionInventoryAccess minion, @NotNull Screen backScreen) {
        super(Component.translatable("gui.vampirism.minion_stats"));
        this.minion = minion;
        this.backScreen = backScreen;
    }

    @Override
    protected void init() {
        this.statButtons.clear();
        this.guiLeft = (this.width - 256) / 2;
        this.guiTop = (this.height - 177) / 2;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), button -> Minecraft.getInstance().setScreen(this.backScreen))
                .bounds(this.guiLeft + 20, this.guiTop + 152, 80, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose())
                .bounds(this.guiLeft + 156, this.guiTop + 152, 80, 20)
                .build());
        this.resetButton = this.addRenderableWidget(Button.builder(Component.translatable("controls.reset"), button -> sendReset())
                .bounds(this.guiLeft + 204, this.guiTop + 7, 42, 20)
                .build());
        this.resetButton.setTooltip(Tooltip.create(Component.translatable(
                "text.vampirism.minion_screen.reset_stats",
                ModItems.OBLIVION_POTION.getDescription()
        )));
        for (int i = 0; i < 4; i++) {
            int stat = i;
            Button button = this.addRenderableWidget(Button.builder(Component.literal("+"), b -> sendUpgrade(stat))
                    .bounds(this.guiLeft + 225, this.guiTop + 43 + 26 * i, 20, 20)
                    .build());
            this.statButtons.add(button);
        }
        debug("stats_screen_pause_check isPauseScreen={}", this.isPauseScreen());
        updateButtonStates();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        updateButtonStates();
    }

    public void onMinionSynced() {
        updateButtonStates();
        if (this.waitingForResetSync) {
            this.waitingForResetSync = false;
            debug("stats_screen_refresh_after_reset");
        }
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.blit(BACKGROUND, this.guiLeft, this.guiTop, 0, 0, 0, 256, 177, 300, 256);
        graphics.drawString(this.font, this.title, this.guiLeft + 10, this.guiTop + 10, 0xFFFFFF, true);
        renderStats(graphics);
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    private void renderStats(@NotNull GuiGraphics graphics) {
        graphics.drawString(this.font, Component.translatable("text.vampirism.level"), guiLeft + 10, guiTop + 30, 0x0, false);
        graphics.drawString(this.font, (minion.getMinionLevel() + 1) + "/7", guiLeft + 145, guiTop + 30, 0x404040, false);
        if (minion.getRemainingStatPoints() > 0) {
            graphics.drawString(this.font, "(" + minion.getRemainingStatPoints() + ")", guiLeft + 228, guiTop + 30, 0x404040, false);
        }
        graphics.hLine(guiLeft + 10, guiLeft + 246, guiTop + 40, 0xF0303030);
        renderStatRow(graphics, 0, Component.translatable("text.vampirism.minion.stats.inventory_level"), Component.literal(String.valueOf(minion.getInventorySize())), minion.getInventoryLevel() + 1, 3);
        renderStatRow(graphics, 1, Component.translatable(Attributes.MAX_HEALTH.getDescriptionId()), Component.literal(String.format("%.1f", minion.asLivingEntity().getMaxHealth())), minion.getHealthLevel() + 1, 4);
        renderStatRow(graphics, 2, Component.translatable(Attributes.ATTACK_DAMAGE.getDescriptionId()), Component.literal(String.format("%.1f", minion.asLivingEntity().getAttributeValue(Attributes.ATTACK_DAMAGE))), minion.getStrengthLevel() + 1, 4);
        Component extra = minion instanceof HunterMinionEntity
                ? Component.translatable("text.vampirism.minion.stats.resource_level")
                : Component.translatable(Attributes.MOVEMENT_SPEED.getDescriptionId());
        Component extraValue = minion instanceof HunterMinionEntity
                ? Component.literal(String.valueOf(minion.getExtraStatLevel() + 1))
                : Component.literal(String.format("%.2f", minion.asLivingEntity().getAttributeValue(Attributes.MOVEMENT_SPEED)));
        renderStatRow(graphics, 3, extra, extraValue, minion.getExtraStatLevel() + 1, minion instanceof HunterMinionEntity ? 3 : 4);
    }

    private void renderStatRow(@NotNull GuiGraphics graphics, int row, @NotNull Component name, @NotNull Component value, int level, int maxLevel) {
        int y = guiTop + 50 + 26 * row;
        graphics.drawString(this.font, name.copy().append(":"), guiLeft + 10, y, 0x404040, false);
        graphics.drawString(this.font, value, guiLeft + 145, y, 0x404040, false);
        graphics.drawString(this.font, Component.translatable("text.vampirism.level_short").append(": " + level + "/" + maxLevel), guiLeft + 175, y, 0x404040, false);
    }

    private void updateButtonStates() {
        for (int i = 0; i < statButtons.size(); i++) {
            statButtons.get(i).active = minion.getRemainingStatPoints() > 0 && switch (i) {
                case 0 -> minion.getInventoryLevel() < 2;
                case 1 -> minion.getHealthLevel() < 3;
                case 2 -> minion.getStrengthLevel() < 3;
                case 3 -> minion.getExtraStatLevel() < (minion instanceof HunterMinionEntity ? 2 : 3);
                default -> false;
            };
        }
        if (this.resetButton != null) {
            this.resetButton.active = canResetStats();
        }
    }

    private void sendUpgrade(int statId) {
        VampirismModFabric.dispatcher.sendToServer(new ServerboundUpgradeMinionStatPacket(minion.asLivingEntity().getId(), statId));
    }

    private void sendReset() {
        if (!canResetStats()) {
            return;
        }
        this.waitingForResetSync = true;
        debug("stats_reset_button_pressed client minion={}", minion.asLivingEntity().getId());
        sendUpgrade(-1);
    }

    private boolean canResetStats() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return false;
        }
        return minion.hasUsedSkillPoints() && minion.hasOblivionPotion(minecraft.player);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
