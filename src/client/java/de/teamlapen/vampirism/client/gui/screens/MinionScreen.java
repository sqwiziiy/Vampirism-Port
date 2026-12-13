package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.components.SimpleList;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.inventory.MinionMenu;
import de.teamlapen.vampirism.network.ServerboundSelectMinionTaskPacket;
import de.teamlapen.vampirism.network.ServerboundToggleMinionTaskLockPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.LockIconButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

public class MinionScreen extends AbstractContainerScreen<MinionMenu> {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final ResourceLocation GUI_TEXTURE = new ResourceLocation(REFERENCE.MODID, "textures/gui/minion_inventory.png");
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    private final int extraSlots;
    private ImageButton appearanceButton;
    private ImageButton statButton;
    private LockIconButton lockActionButton;
    private Button taskButton;
    private SimpleList<?> taskList;
    private ResourceLocation lastTaskId;
    private ResourceLocation pendingTaskId;

    public MinionScreen(@NotNull MinionMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
        this.imageWidth = 214;
        this.imageHeight = 185;
        this.extraSlots = menu.getExtraSlots();
    }

    @Override
    protected void init() {
        super.init();
        this.appearanceButton = this.addRenderableWidget(new ImageButton(
                this.leftPos + 6,
                this.topPos + 21,
                18,
                18,
                238,
                0,
                18,
                GUI_TEXTURE,
                256,
                256,
                button -> openAppearanceScreen()
        ));
        this.lockActionButton = this.addRenderableWidget(new LockIconButton(this.leftPos + 99, this.topPos + 19, button -> toggleTaskLock()));
        if (this.menu.getMinion() != null) {
            this.lockActionButton.setLocked(this.menu.getMinion().isTaskLocked());
        }
        this.taskButton = this.addRenderableWidget(Button.builder(this.menu.getSelectedTaskLabel(), button -> {
                    if (this.taskList != null) {
                        this.taskList.isVisible = !this.taskList.isVisible;
                        debug("minion_task_selector_{} minion={} current={}",
                                this.taskList.isVisible ? "open" : "close",
                                this.menu.getMinion() == null ? "<missing>" : this.menu.getMinion().asLivingEntity().getUUID(),
                                this.menu.getSelectedTaskId());
                    }
                }).bounds(this.leftPos + 119, this.topPos + 19, 88, 20)
                .build());
        this.statButton = this.addRenderableWidget(new ImageButton(
                this.leftPos + 6,
                this.topPos + 40,
                18,
                18,
                220,
                0,
                18,
                GUI_TEXTURE,
                256,
                256,
                button -> openStatsScreen()
        ));
        List<MinionMenu.TaskOption> options = this.menu.getTaskOptions();
        for (MinionMenu.TaskOption option : options) {
            debug("minion_screen_task_option option={} available={} reason={}", option.id(), option.available(), option.reason());
            debug("minion_task_selector_option task={} available={} reason={}", option.id(), option.available(), option.reason());
        }
        List<Component> taskNames = options.stream()
                .map(option -> option.available()
                        ? option.label()
                        : option.label().copy().append(" ").append(Component.translatable("text.vampirism.minion.command.locked")))
                .toList();
        this.taskList = this.addRenderableWidget(SimpleList.builder(this.leftPos + 119, this.topPos + 38, 88, Math.min(3 * 18, taskNames.size() * 18) + 2)
                .componentsWithClick(taskNames, this::selectTask)
                .build());
        this.taskList.isVisible = false;
        if (this.menu.getMinion() != null) {
            MinionInventoryAccess minion = this.menu.getMinion();
            debug("minion_screen_task_selector_open minion={} lifecycle=active current={}",
                    minion.asLivingEntity().getUUID(),
                    this.menu.getSelectedTaskId());
            this.lastTaskId = this.menu.getSelectedTaskId();
            debug("minion_task_label_source minion={} source=entity lifecycle=active task={} label={}",
                    minion.asLivingEntity().getUUID(),
                    this.lastTaskId,
                    this.menu.getSelectedTaskLabel().getString());
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshTaskButtonFromMenu("tick");
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTicks);
        if (Boolean.getBoolean("vampirism.minionDebug")) {
            renderArmorDebug(graphics);
        }
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(GUI_TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        for (int k = extraSlots; k < 15; k++) {
            graphics.blit(GUI_TEXTURE, this.leftPos + 29 + 18 * (k / 3), this.topPos + 44 + 18 * (k % 3), 236, 80, 13, 13);
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 5, 6, 0x404040, false);
        graphics.drawString(this.font, Component.translatable("gui.vampirism.minion.active_task"), 120, 10, 0x404040, false);
    }

    @Override
    protected void renderTooltip(@NotNull GuiGraphics graphics, int x, int y) {
        if (this.statButton != null && this.statButton.isMouseOver(x, y)) {
            graphics.renderTooltip(this.font, List.of(Component.translatable("gui.vampirism.minion_stats")), Optional.empty(), x, y);
            return;
        }
        if (this.appearanceButton != null && this.appearanceButton.isMouseOver(x, y)) {
            graphics.renderTooltip(this.font, List.of(Component.translatable("gui.vampirism.minion.appearance")), Optional.empty(), x, y);
            return;
        }
        if (this.lockActionButton != null && this.lockActionButton.isMouseOver(x, y)) {
            graphics.renderTooltip(this.font, List.of(Component.translatable("gui.vampirism.minion.lock_action")), Optional.empty(), x, y);
            return;
        }
        super.renderTooltip(graphics, x, y);
    }

    private void openAppearanceScreen() {
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion != null) {
            Minecraft.getInstance().setScreen(new MinionAppearanceScreen(minion, this));
        }
    }

    private void openStatsScreen() {
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion != null) {
            Minecraft.getInstance().setScreen(new MinionStatsScreen(minion, this));
        }
    }

    private void toggleTaskLock() {
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion == null || this.lockActionButton == null) {
            return;
        }
        boolean locked = !minion.isTaskLocked();
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] task_lock_button_pressed client minion={}", minion.asLivingEntity().getUUID());
        }
        VampirismModFabric.dispatcher.sendToServer(new ServerboundToggleMinionTaskLockPacket(minion.asLivingEntity().getId(), locked));
    }

    public void onMinionSynced() {
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion != null && this.lockActionButton != null) {
            this.lockActionButton.setLocked(minion.isTaskLocked());
            if (this.taskButton != null) {
                refreshTaskButtonFromMenu("sync");
            }
            if (MINION_DEBUG) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] task_lock_client_refresh minion={} locked={}", minion.asLivingEntity().getUUID(), minion.isTaskLocked());
                LOGGER.info("[VAMPIRISM MINION DEBUG] minion_screen_task_sync minion={} current={}", minion.asLivingEntity().getUUID(), this.menu.getSelectedTaskId());
            }
        }
    }

    private void selectTask(int index) {
        if (taskList != null) {
            taskList.isVisible = false;
            debug("minion_task_selector_close reason=selected");
        }
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion == null) {
            return;
        }
        List<MinionMenu.TaskOption> options = this.menu.getTaskOptions();
        if (index < 0 || index >= options.size()) {
            return;
        }
        MinionMenu.TaskOption option = options.get(index);
        debug("minion_screen_task_select minion={} task={}", minion.asLivingEntity().getUUID(), option.id());
        debug("minion_task_selector_select task={}", option.id());
        if (!option.available()) {
            minecraft.player.displayClientMessage(Component.translatable("text.vampirism.minion.command.locked"), true);
            debug("minion_task_selector_validate result=false reason={}", option.reason());
            return;
        }
        this.pendingTaskId = option.id();
        VampirismModFabric.dispatcher.sendToServer(new ServerboundSelectMinionTaskPacket(minion.asLivingEntity().getId(), option.id()));
    }

    private void refreshTaskButtonFromMenu(@NotNull String reason) {
        MinionInventoryAccess minion = this.menu.getMinion();
        if (minion == null || this.taskButton == null) {
            return;
        }
        ResourceLocation currentTaskId = this.menu.getSelectedTaskId();
        Component currentLabel = this.menu.getSelectedTaskLabel();
        if (!currentTaskId.equals(this.lastTaskId) || !currentLabel.equals(this.taskButton.getMessage())) {
            this.taskButton.setMessage(currentLabel);
            this.lastTaskId = currentTaskId;
            debug("minion_task_label_source minion={} source=entity lifecycle=active task={} label={}",
                    minion.asLivingEntity().getUUID(),
                    currentTaskId,
                    currentLabel.getString());
            debug("minion_task_selector_sync current={}", currentTaskId);
            if (this.pendingTaskId != null && this.pendingTaskId.equals(currentTaskId)) {
                debug("minion_task_selector_validate result=true reason=server_sync");
                this.pendingTaskId = null;
            }
        } else if ("sync".equals(reason)) {
            debug("minion_task_selector_sync current={}", currentTaskId);
        }
    }

    private void renderArmorDebug(@NotNull GuiGraphics graphics) {
        Slot[] armorSlots = {
                this.menu.slots.get(2),
                this.menu.slots.get(3),
                this.menu.slots.get(4),
                this.menu.slots.get(5)
        };
        String[] labels = {"H", "C", "L", "B"};
        int y = this.topPos + 37;
        for (int i = 0; i < armorSlots.length; i++) {
            ItemStack stack = armorSlots[i].getItem();
            String stackName = stack.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            graphics.drawCenteredString(this.font, Component.literal(labels[i] + ": " + stackName), this.leftPos + armorSlots[i].x + 8, y, 0xFFFFFF);
            if (this.menu.getMinion() != null) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] armor_client_render uiSlot={} slotGetItem={}", armorSlots[i].getContainerSlot(), stackName);
            }
        }
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
