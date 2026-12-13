package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.inventory.HunterTableMenu;
import de.teamlapen.vampirism.items.PureBloodItem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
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
public class HunterTableScreen extends AbstractContainerScreen<HunterTableMenu> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("vampirism", "textures/gui/hunter_table.png");
    private static final ResourceLocation EMPTY_BOOK = new ResourceLocation("vampirism", "item/empty_book");
    private static final ResourceLocation EMPTY_FANG = new ResourceLocation("vampirism", "item/empty_vampire_fang");
    private static final ResourceLocation EMPTY_PURE_BLOOD = new ResourceLocation("vampirism", "item/empty_pure_blood");
    private static final ResourceLocation EMPTY_VAMPIRE_BOOK = new ResourceLocation("vampirism", "item/empty_vampire_book");

    private final CyclingSlotBackground bookIcon = new CyclingSlotBackground(0);
    private final CyclingSlotBackground fangsIcon = new CyclingSlotBackground(1);
    private final CyclingSlotBackground bloodIcon = new CyclingSlotBackground(2);
    private final CyclingSlotBackground vampireBookIcon = new CyclingSlotBackground(3);

    public HunterTableScreen(@NotNull HunterTableMenu menu, @NotNull Inventory inventory, @NotNull Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.renderRequirementTooltips(graphics, mouseX, mouseY);
    }

    private void renderRequirementTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot == null) {
            return;
        }
        if (this.hoveredSlot.index < 4) {
            Optional<Component> tooltip = Optional.empty();
            Optional<HunterLeveling.HunterTableRequirement> requirement = this.menu.getRequirement();
            ItemStack stack = this.hoveredSlot.getItem();
            int missing = requirement.map(req -> switch (this.hoveredSlot.index) {
                case 0 -> req.bookQuantity() - stack.getCount();
                case 1 -> req.vampireFangQuantity() - stack.getCount();
                case 2 -> req.pureBloodQuantity() - stack.getCount();
                case 3 -> req.vampireBookQuantity() - stack.getCount();
                default -> 0;
            }).orElse(0);
            if (missing > 0) {
                tooltip = Optional.of(Component.translatable("text.vampirism.hunter_table.ritual_missing_items", missing,
                        switch (this.hoveredSlot.index) {
                            case 0 -> Items.BOOK.getDefaultInstance().getHoverName();
                            case 1 -> ModItems.VAMPIRE_FANG.getDefaultInstance().getHoverName();
                            case 2 -> requirement.map(HunterLeveling.HunterTableRequirement::pureBloodLevel)
                                    .map(PureBloodItem::getBloodItemForLevel)
                                    .map(PureBloodItem::getCustomName).orElseGet(Component::empty);
                            case 3 -> ModItems.VAMPIRE_BOOK.getDefaultInstance().getHoverName();
                            default -> Component.empty();
                        }));
            }
            tooltip.ifPresent(component -> graphics.renderTooltip(this.font,
                    this.font.split(component, 115), mouseX, mouseY));
        } else if (this.hoveredSlot.index == 4) {
            Optional<Component> error = Optional.empty();
            Optional<HunterLeveling.HunterTableRequirement> requirement = this.menu.getRequirement();
            if (requirement.isEmpty()) {
                error = Optional.of(Component.translatable("container.vampirism.hunter_table.level_wrong"));
            } else if (requirement.filter(this.menu::doesTableFulfillRequirement).isEmpty()) {
                error = Optional.of(Component.translatable("container.vampirism.hunter_table.structure_level_wrong"));
            }
            error.ifPresent(component -> graphics.renderTooltip(this.font,
                    this.font.split(component, 115), mouseX, mouseY));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        var requirement = this.menu.getRequirement();
        this.bookIcon.tick(requirement.filter(req -> req.bookQuantity() > 0)
                .map(req -> List.of(EMPTY_BOOK)).orElse(List.of()));
        this.fangsIcon.tick(requirement.filter(req -> req.vampireFangQuantity() > 0)
                .map(req -> List.of(EMPTY_FANG)).orElse(List.of()));
        this.bloodIcon.tick(requirement.filter(req -> req.pureBloodQuantity() > 0)
                .map(req -> List.of(EMPTY_PURE_BLOOD)).orElse(List.of()));
        this.vampireBookIcon.tick(requirement.filter(req -> req.vampireBookQuantity() > 0)
                .map(req -> List.of(EMPTY_VAMPIRE_BOOK)).orElse(List.of()));
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.bookIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
        this.fangsIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
        this.bloodIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
        this.vampireBookIcon.render(this.menu, graphics, partialTick, this.leftPos, this.topPos);
    }
}
