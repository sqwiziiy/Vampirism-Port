package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.ITaskInstance;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.inventory.TaskMenu;
import de.teamlapen.vampirism.inventory.VampirismMenu;
import de.teamlapen.vampirism.network.ServerboundDeleteRefinementPacket;
import de.teamlapen.vampirism.util.Helper;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * VampirismContainerScreen - Main faction GUI screen
 * Phase 20G: Ported to Fabric with simplified layout (no SkillsScreen/Config dependencies)
 * 
 * TODO Phase 20G+: Enable Skills button when SkillsScreen is ported
 * TODO Phase 20G+: Enable refinement features when fully tested
 * TODO Phase 20G+: Add EditSelectActionScreen button when ported
 * TODO Phase 20G+: Add EditSelectMinionTaskScreen button when ported
 */
@Environment(EnvType.CLIENT)
public class VampirismContainerScreen extends AbstractContainerScreen<VampirismMenu> implements ExtendedScreen {

    private static final ResourceLocation BACKGROUND = new ResourceLocation(REFERENCE.MODID, "textures/gui/vampirism_menu.png");
    private static final ResourceLocation BACKGROUND_REFINEMENTS = new ResourceLocation(REFERENCE.MODID, "textures/gui/vampirism_menu_refinements.png");
    private static final int display_width = 234;
    private static final int display_height = 205;

    private final IFactionPlayer<?> factionPlayer;
    private int oldMouseX;
    private int oldMouseY;
    private TaskList list;
    private final Map<Integer, Button> refinementRemoveButtons = new Int2ObjectOpenHashMap<>(3);
    private Component level;

    public VampirismContainerScreen(@NotNull VampirismMenu container, @NotNull Inventory playerInventory, @NotNull Component titleIn) {
        super(container, playerInventory, titleIn);
        this.imageWidth = display_width;
        this.imageHeight = display_height;
        this.inventoryLabelX = 36;
        this.inventoryLabelY = this.imageHeight - 93;
        this.menu.setReloadListener(() -> this.list.updateContent());
        this.factionPlayer = FactionPlayerHandler.getCurrentFactionPlayer(playerInventory.player).orElseThrow(() -> new IllegalStateException("Cannot open Vampirism container without faction player"));
    }

    @Override
    public @NotNull TaskMenu getTaskContainer() {
        return this.menu;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        if (!this.isQuickCrafting) {
            this.list.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return true;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);

        // Render refinement items if available
        if (this.menu.areRefinementsAvailable()) {
            for (int i = 0; i < this.menu.getRefinementStacks().size(); i++) {
                ItemStack stack = this.menu.getRefinementStacks().get(i);
                Slot slot = this.menu.getSlot(i);
                int x = slot.x + this.leftPos;
                int y = slot.y + this.topPos;
                graphics.renderItem(stack, x, y);
                graphics.renderItemDecorations(this.font, stack, x, y, null);
            }
        }

        this.renderAccessorySlots(graphics, mouseX, mouseY, partialTicks);

        this.oldMouseX = mouseX;
        this.oldMouseY = mouseY;
        this.renderTooltip(graphics, mouseX, mouseY);
        
        if (this.menu.areRefinementsAvailable()) {
            this.renderHoveredRefinementTooltip(graphics, mouseX, mouseY);
        }
    }

    protected void renderAccessorySlots(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        for (Slot slot : this.menu.slots) {
            // Check if hovering over refinement slot
            if (slot instanceof VampirismMenu.RemovingSelectorSlot && !this.menu.getRefinementStacks().get(slot.index).isEmpty()) {
                if (this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                    Button removeButton = this.refinementRemoveButtons.get(slot.index);
                    if (removeButton != null) {
                        removeButton.render(graphics, mouseX, mouseY, partialTicks);
                    }
                }
            }
        }
    }

    @Override
    public void resize(Minecraft pMinecraft, int pWidth, int pHeight) {
        super.resize(pMinecraft, pWidth, pHeight);
        this.list.updateContent();
    }

    @Override
    protected void init() {
        super.init();
        
        // Display player level or lord title
        if (factionPlayer.getLevel() > 0) {
            this.level = FactionPlayerHandler.getOpt(factionPlayer.getRepresentingPlayer())
                    .filter(f -> f.getLordLevel() > 0)
                    .map(f -> f.getLordTitle().copy().append(" (" + f.getLordLevel() + ")"))
                    .orElseGet(() -> Component.translatable("text.vampirism.level").append(" " + factionPlayer.getLevel()))
                    .withStyle(style -> style.withColor(factionPlayer.getFaction().getChatColor()));
        } else {
            this.level = Component.empty();
        }

        // Task list
        this.list = this.addRenderableWidget(new TaskList(
                Minecraft.getInstance(), 
                this.menu, 
                factionPlayer, 
                this.leftPos + 83, 
                this.topPos + 7, 
                137, 
                104, 
                21, 
                () -> new ArrayList<>(this.menu.getTaskInfos())
        ));

        // Phase 21A: Restore all GUI tab buttons for visual parity
        
        // Button 1: Skills (leftPos + 7, topPos + 90)
        var button1 = this.addRenderableWidget(new ImageButton(
                this.leftPos + 7,
                this.topPos + 90,
                20,
                20,
                40,
                205,
                20,
                BACKGROUND,
                256,
                256,
                context -> {
                    // Phase 21I: Open SkillsScreen
                    if (this.minecraft != null) {
                        FactionPlayerHandler.getOpt(this.minecraft.player).ifPresent(fph -> {
                            fph.getCurrentFactionPlayer().ifPresent(fp -> {
                                this.minecraft.setScreen(new de.teamlapen.vampirism.client.gui.screens.skills.SkillsScreen(fp, this));
                            });
                        });
                    }
                },
                Component.empty()
        ));
        button1.setTooltip(Tooltip.create(Component.translatable("gui.vampirism.vampirism_menu.skill_screen")));
        // Phase 21A: Enable button for visual parity (stub callback for now)
        button1.active = true;

        // Button 2: Actions (leftPos + 7, topPos + 126)
        var button2 = this.addRenderableWidget(new ImageButton(
                this.leftPos + 7,
                this.topPos + 126,
                20,
                20,
                0,
                205,
                20,
                BACKGROUND,
                256,
                256,
                context -> {
                    EditSelectActionScreen.show();
                },
                Component.empty()
        ));
        button2.setTooltip(Tooltip.create(Component.translatable("gui.vampirism.vampirism_menu.edit_actions")));

        // Button 3: Minions (leftPos + 7, topPos + 147)
        var button3 = this.addRenderableWidget(new ImageButton(
                this.leftPos + 7,
                this.topPos + 147,
                20,
                20,
                0,
                205,
                20,
                BACKGROUND,
                256,
                256,
                context -> {
                    EditSelectMinionTaskScreen.show();
                },
                Component.empty()
        ));
        button3.setTooltip(Tooltip.create(Component.translatable("gui.vampirism.vampirism_menu.edit_tasks")));
        // Only show for lords (level > 0)
        button3.visible = FactionPlayerHandler.getOpt(factionPlayer.getRepresentingPlayer())
                .map(a -> a.getLordLevel() > 0)
                .orElse(false);

        // Button 4: Appearance (leftPos + 29, topPos + 90)
        Button appearanceButton = this.addRenderableWidget(new ImageButton(
                this.leftPos + 29,
                this.topPos + 90,
                20,
                20,
                20,
                205,
                20,
                BACKGROUND,
                256,
                256,
                context -> {
                    if (this.minecraft != null && this.minecraft.player != null
                            && Helper.isVampire(this.minecraft.player)) {
                        this.minecraft.setScreen(new VampirePlayerAppearanceScreen(this));
                    }
                },
                Component.empty()
        ));
        appearanceButton.setTooltip(Tooltip.create(Component.translatable("gui.vampirism.vampirism_menu.appearance_menu")));
        // Only show for vampires
        if (this.minecraft != null && this.minecraft.player != null) {
            if (!Helper.isVampire(this.minecraft.player)) {
                appearanceButton.active = false;
                appearanceButton.visible = false;
            }
        }

        // Refinement remove buttons
        NonNullList<ItemStack> refinementList = this.menu.getRefinementStacks();
        for (Slot slot : this.menu.slots) {
            if (slot instanceof VampirismMenu.RemovingSelectorSlot) {
                Button xButton = this.addRenderableWidget(new ImageButton(
                        this.leftPos + slot.x + 16 - 5, 
                        this.topPos + slot.y + 16 - 5, 
                        5, 
                        5, 
                        60, 
                        205, 
                        0, 
                        BACKGROUND_REFINEMENTS, 
                        256, 
                        256, 
                        (button) -> {
                            VampirismModFabric.dispatcher.sendToServer(new ServerboundDeleteRefinementPacket(IRefinementItem.AccessorySlotType.values()[slot.index]));
                            refinementList.set(slot.index, ItemStack.EMPTY);
                        }, 
                        Component.empty()
                ) {
                    @Override
                    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
                        // Only show button when hovering over non-empty slot and not dragging
                        this.visible = !refinementList.get(slot.index).isEmpty() 
                                && VampirismContainerScreen.this.getMenu().getCarried().isEmpty() 
                                && overSlot(slot, mouseX, mouseY);
                        super.render(graphics, mouseX, mouseY, partialTicks);
                    }

                    private boolean overSlot(@NotNull Slot slot, int mouseX, int mouseY) {
                        mouseX -= VampirismContainerScreen.this.leftPos;
                        mouseY -= VampirismContainerScreen.this.topPos;
                        return slot.x <= mouseX && slot.x + 16 > mouseX && slot.y <= mouseY && slot.y + 16 > mouseY;
                    }
                });
                xButton.setTooltip(Tooltip.create(Component.translatable("gui.vampirism.vampirism_menu.destroy_item").withStyle(ChatFormatting.RED)));
                refinementRemoveButtons.put(slot.index, xButton);
            }
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int width = this.font.width(this.level);
        graphics.drawString(this.font, this.level, (int) Math.max(5, 31 - (float) width / 2), 81, -1, false);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float v, int i, int i1) {
        this.renderBackground(graphics);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        var texture = this.menu.areRefinementsAvailable() ? BACKGROUND_REFINEMENTS : BACKGROUND;
        graphics.blit(texture, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, this.leftPos + 31, this.topPos + 72, 30, (float) (this.leftPos + 10) - this.oldMouseX, (float) (this.topPos + 75 - 50) - this.oldMouseY, this.minecraft.player);
    }

    protected void renderHoveredRefinementTooltip(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot != null) {
            int index = this.hoveredSlot.index;
            NonNullList<ItemStack> list = this.menu.getRefinementStacks();
            if (index < list.size() && index >= 0) {
                if (this.getMenu().getCarried().isEmpty() && !list.get(index).isEmpty()) {
                    Button removeButton = this.refinementRemoveButtons.get(this.hoveredSlot.index);
                    if (removeButton != null && !removeButton.isHoveredOrFocused()) {
                        graphics.renderTooltip(this.font, list.get(index), mouseX, mouseY);
                    }
                } else {
                    if (!list.get(index).isEmpty() && this.menu.getSlot(index).mayPlace(this.getMenu().getCarried())) {
                        graphics.renderTooltip(this.font, Component.translatable("gui.vampirism.vampirism_menu.destroy_item").withStyle(ChatFormatting.RED), mouseX, mouseY);
                    }
                }
            }
        }
    }

    /**
     * Inner TaskList class with locator button for non-unique tasks
     */
    private static class TaskList extends de.teamlapen.vampirism.client.gui.screens.taskboard.TaskList {

        public TaskList(Minecraft minecraft, TaskMenu menu, IFactionPlayer<?> factionPlayer, int x, int y, int width, int height, int itemHeight, Supplier<List<ITaskInstance>> itemSupplier) {
            super(minecraft, menu, factionPlayer, x, y, width, height, itemHeight, itemSupplier);
        }

        @Override
        protected TaskEntry createItem(ITaskInstance item) {
            return new TaskEntry(item);
        }

        @Override
        public void render(@NotNull GuiGraphics graphics, int pMouseX, int pMouseY, float pPartialTick) {
            super.render(graphics, pMouseX, pMouseY, pPartialTick);
            if (children().isEmpty()) {
                graphics.drawCenteredString(minecraft.font, Component.translatable("gui.vampirism.vampirism_menu.no_tasks"), this.x0 + width / 2, this.y0 + height / 2, 0x404040);
            }
        }

        private class TaskEntry extends de.teamlapen.vampirism.client.gui.screens.taskboard.TaskList.TaskEntry {

            private @Nullable ImageButton button;

            public TaskEntry(ITaskInstance taskInstance) {
                super(taskInstance);

                if (!taskInstance.isUnique(menu.getRegistry())) {
                    this.button = new ImageButton(0, 0, 8, 11, 0, 229, 11, TASKMASTER_GUI_TEXTURE, 256, 256, this::clickLocator, Component.empty());
                    this.button.setTooltip(Tooltip.create(createTooltip()));
                }
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
                if (this.button != null && button.mouseClicked(mouseX, mouseY, mouseButton)) {
                    return true;
                }
                return super.mouseClicked(mouseX, mouseY, mouseButton);
            }

            @Override
            protected void renderToolTips(Minecraft minecraft, int mouseX, int mouseY) {
                if (this.button != null && !button.isMouseOver(mouseX, mouseY)) {
                    super.renderToolTips(minecraft, mouseX, mouseY);
                }
            }

            private void clickLocator(Button button) {
                Player player = factionPlayer.getRepresentingPlayer();
                Component position = ((VampirismMenu) menu).taskWrapper.get(getItem().getTaskBoard()).getLastSeenPos().map(pos -> {
                    int i = Mth.floor(UtilLib.horizontalDistance(player.blockPosition(), pos));
                    MutableComponent itextcomponent = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", pos.getX(), "~", pos.getZ())).withStyle((p_241055_1_) -> {
                        return p_241055_1_.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + pos.getX() + " ~ " + pos.getZ())).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip")));
                    });
                    return itextcomponent.append(Component.translatable("gui.vampirism.vampirism_menu.distance", i));
                }).orElseGet(() -> Component.translatable("gui.vampirism.vampirism_menu.last_known_pos.unknown").withStyle(ChatFormatting.GOLD));
                player.displayClientMessage(Component.translatable("gui.vampirism.vampirism_menu.last_known_pos").append(position), false);
            }

            private Component createTooltip() {
                Component position = ((VampirismMenu) menu).taskWrapper.get(this.getItem().getTaskBoard()).getLastSeenPos().map(pos -> Component.literal("[" + pos.toShortString() + "]").withStyle(ChatFormatting.GREEN)).orElseGet(() -> Component.translatable("gui.vampirism.vampirism_menu.last_known_pos.unknown").withStyle(ChatFormatting.GOLD));
                return Component.translatable("gui.vampirism.vampirism_menu.last_known_pos").append(position);
            }

            @Override
            public void render(GuiGraphics graphics, int pIndex, int pTop, int pLeft, int pWidth, int pHeight, int pMouseX, int pMouseY, boolean pIsMouseOver, float pPartialTick) {
                super.render(graphics, pIndex, pTop, pLeft, pWidth, pHeight, pMouseX, pMouseY, pIsMouseOver, pPartialTick);
                if (this.button != null) {
                    this.button.setPosition(pLeft + pWidth - this.button.getWidth() - 1, pTop + 1);
                    this.button.render(graphics, pMouseX, pMouseY, pPartialTick);
                }
            }
        }
    }
}
