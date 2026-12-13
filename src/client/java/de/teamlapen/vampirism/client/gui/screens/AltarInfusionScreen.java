package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import de.teamlapen.vampirism.inventory.AltarInfusionMenu;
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

import java.util.List;
import java.util.Optional;

/**
 * GUI screen for the Altar of Infusion.
 *
 * <p>Phase 12B port from Forge {@code AltarInfusionScreen}.
 * Forge extended {@code ItemCombinerScreen<AltarInfusionMenu>} (Forge-only);
 * here we extend vanilla {@link AbstractContainerScreen}.
 *
 * <p>Background texture: {@code vampirism:textures/gui/altar4.png} (256×256).
 * The drawn region follows vanilla ItemCombinerScreen's 176x166 layout.
 *
 * <p>Ghost slot icons and missing-item tooltips mirror Forge's
 * {@code AltarInfusionScreen} behavior.
 */
@Environment(EnvType.CLIENT)
public class AltarInfusionScreen extends AbstractContainerScreen<AltarInfusionMenu> {

    private static final ResourceLocation BACKGROUND =
            new ResourceLocation("vampirism", "textures/gui/altar4.png");
    private static final ResourceLocation EMPTY_PURE_BLOOD =
            new ResourceLocation("vampirism", "item/empty_pure_blood");
    private static final ResourceLocation EMPTY_HUMAN_HEART =
            new ResourceLocation("vampirism", "item/empty_human_heart");
    private static final ResourceLocation EMPTY_VAMPIRE_BOOK =
            new ResourceLocation("vampirism", "item/empty_vampire_book");

    private final CyclingSlotBackground pureBloodIcon = new CyclingSlotBackground(0);
    private final CyclingSlotBackground humanHeartIcon = new CyclingSlotBackground(1);
    private final CyclingSlotBackground vampireBookIcon = new CyclingSlotBackground(2);

    public AltarInfusionScreen(AltarInfusionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        // Forge extends ItemCombinerScreen; keep the same inventory label baseline.
        this.imageWidth  = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 72;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        var requirement = this.menu.getRequirement();
        this.pureBloodIcon.tick(requirement.filter(req -> req.pureBloodQuantity() > 0).map(req -> List.of(EMPTY_PURE_BLOOD)).orElse(List.of()));
        this.humanHeartIcon.tick(requirement.filter(req -> req.humanHeartQuantity() > 0).map(req -> List.of(EMPTY_HUMAN_HEART)).orElse(List.of()));
        this.vampireBookIcon.tick(requirement.filter(req -> req.vampireBookQuantity() > 0).map(req -> List.of(EMPTY_VAMPIRE_BOOK)).orElse(List.of()));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.renderOnBoardingTooltips(graphics, mouseX, mouseY);
    }

    private void renderOnBoardingTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot != null && this.hoveredSlot.index < 3) {
            Optional<Component> optional = Optional.empty();
            var requirement = this.menu.getRequirement();
            ItemStack stack = this.hoveredSlot.getItem();
            int missing = requirement.map(req -> switch (this.hoveredSlot.index) {
                case 0 -> req.pureBloodQuantity() - stack.getCount();
                case 1 -> req.humanHeartQuantity() - stack.getCount();
                case 2 -> req.vampireBookQuantity() - stack.getCount();
                default -> 0;
            }).orElse(0);
            if (missing > 0) {
                optional = Optional.of(Component.translatable("text.vampirism.altar_infusion.ritual_missing_items", missing, switch (this.hoveredSlot.index) {
                    case 0 -> requirement.map(VampireLeveling.AltarInfusionRequirements::pureBloodLevel)
                            .map(PureBloodItem::getBloodItemForLevel)
                            .map(PureBloodItem::getCustomName)
                            .orElseGet(Component::empty);
                    case 1 -> ModItems.HUMAN_HEART.getDefaultInstance().getHoverName();
                    case 2 -> ModItems.VAMPIRE_BOOK.getDefaultInstance().getHoverName();
                    default -> Component.empty();
                }));
            }
            optional.ifPresent(component -> graphics.renderTooltip(this.font, component, mouseX, mouseY));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.renderErrorIcon(graphics);
        this.pureBloodIcon.render(this.menu, graphics, delta, this.leftPos, this.topPos);
        this.humanHeartIcon.render(this.menu, graphics, delta, this.leftPos, this.topPos);
        this.vampireBookIcon.render(this.menu, graphics, delta, this.leftPos, this.topPos);
    }

    private void renderErrorIcon(GuiGraphics graphics) {
        Optional<Component> component = Optional.empty();
        var requirement = this.menu.getRequirement();
        if (requirement.isEmpty()) {
            component = Optional.of(Component.translatable("text.vampirism.altar_infusion.ritual_level_wrong"));
        }
        component.ifPresent(message ->
                graphics.renderTooltip(this.font, this.font.split(message, 115), this.leftPos + 10, this.topPos + 60));
    }
}
