package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.inventory.HunterTrainerMenu;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CyclingSlotBackground;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

@Environment(EnvType.CLIENT)
public class HunterTrainerScreen extends AbstractContainerScreen<HunterTrainerMenu> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("vampirism", "textures/gui/hunter_trainer.png");
    private static final ResourceLocation EMPTY_INGOT = new ResourceLocation("item/empty_slot_ingot");
    private static final ResourceLocation EMPTY_INTEL = new ResourceLocation("vampirism", "item/empty_hunter_intel");

    private Button levelUpButton;
    private final CyclingSlotBackground ironIcon = new CyclingSlotBackground(0);
    private final CyclingSlotBackground goldIcon = new CyclingSlotBackground(1);
    private final CyclingSlotBackground hunterIntelIcon = new CyclingSlotBackground(2);
    private final ItemStack iron = Items.IRON_INGOT.getDefaultInstance();
    private final ItemStack gold = Items.GOLD_INGOT.getDefaultInstance();

    public HunterTrainerScreen(@NotNull HunterTrainerMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        Component label = Component.translatable("text.vampirism.level_up");
        int width = this.font.width(label) + 10;
        this.levelUpButton = Button.builder(label, button -> {
                    VampirismModFabric.dispatcher.sendToServer(
                            new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TRAINER_LEVELUP));
                    this.onClose();
                })
                .bounds(this.leftPos + imageWidth - width - 6, this.topPos + 45, width, 20)
                .build();
        this.levelUpButton.active = false;
        this.addRenderableWidget(this.levelUpButton);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        var requirement = this.menu.getRequirement();
        this.ironIcon.tick(requirement.filter(req -> req.ironQuantity() > 0)
                .map(req -> List.of(EMPTY_INGOT)).orElse(List.of()));
        this.goldIcon.tick(requirement.filter(req -> req.goldQuantity() > 0)
                .map(req -> List.of(EMPTY_INGOT)).orElse(List.of()));
        this.hunterIntelIcon.tick(requirement.map(req -> List.of(EMPTY_INTEL)).orElse(List.of()));
        this.levelUpButton.active = this.menu.canLevelup();
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.renderMissingTooltips(graphics, mouseX, mouseY);
    }

    private void renderMissingTooltips(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot == null || this.hoveredSlot.index > 2) {
            return;
        }
        Optional<Component> tooltip = Optional.empty();
        var requirement = this.menu.getRequirement();
        ItemStack stack = this.hoveredSlot.getItem();
        int missing = requirement.map(req -> switch (this.hoveredSlot.index) {
            case 0 -> req.ironQuantity() - stack.getCount();
            case 1 -> req.goldQuantity() - stack.getCount();
            case 2 -> 1 - stack.getCount();
            default -> 0;
        }).orElse(0);
        if (missing > 0) {
            tooltip = Optional.of(Component.translatable("text.vampirism.hunter_trainer.ritual_missing_items", missing,
                    switch (this.hoveredSlot.index) {
                        case 0 -> this.iron.getHoverName();
                        case 1 -> this.gold.getHoverName();
                        case 2 -> requirement.map(req -> req.tableRequirement().resultIntelItem().get().getCustomName())
                                .orElseGet(Component::empty);
                        default -> Component.empty();
                    }));
        }
        tooltip.ifPresent(component -> graphics.renderTooltip(this.font, this.font.split(component, 115), mouseX, mouseY));
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.ironIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
        this.goldIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
        this.hunterIntelIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
    }
}
