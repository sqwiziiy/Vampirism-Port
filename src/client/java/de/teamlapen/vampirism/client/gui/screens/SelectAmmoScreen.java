package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.screens.radialmenu.GuiRadialMenu;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.IRadialMenuSlot;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenu;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenuSlot;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.network.ServerboundSelectAmmoTypePacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Forge-parity radial selector for single and double crossbow ammunition. */
@Environment(EnvType.CLIENT)
public final class SelectAmmoScreen extends GuiRadialMenu<SelectAmmoScreen.AmmoType> {
    private static final ResourceLocation NO_RESTRICTION = new ResourceLocation("textures/gui/spectator_widgets.png");

    private SelectAmmoScreen(List<AmmoType> ammoTypes) {
        super(getRadialMenu(ammoTypes), true);
    }

    public static void show() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.isInFaction(VReference.HUNTER_FACTION)).orElse(false)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IVampirismCrossbow crossbow) || !crossbow.canSelectAmmunition(stack)) {
            return;
        }

        List<AmmoType> choices = new ArrayList<>();
        BuiltInRegistries.ITEM.stream()
                .filter(IVampirismCrossbowArrow.class::isInstance)
                .sorted((left, right) -> BuiltInRegistries.ITEM.getKey(left).compareTo(BuiltInRegistries.ITEM.getKey(right)))
                .forEach(item -> choices.add(new AmmoType(item, player.getInventory().countItem(item))));
        choices.add(new AmmoType(null, 0));
        mc.setScreen(new SelectAmmoScreen(choices));
    }

    private static RadialMenu<AmmoType> getRadialMenu(List<AmmoType> choices) {
        List<IRadialMenuSlot<AmmoType>> slots = choices.stream()
                .map(choice -> (IRadialMenuSlot<AmmoType>) new RadialMenuSlot<>(choice.getDisplayName(), choice))
                .toList();
        return new RadialMenu<>(index -> {
            if (index >= 0 && index < slots.size()) {
                AmmoType choice = slots.get(index).primarySlotIcon();
                VampirismModFabric.dispatcher.sendToServer(new ServerboundSelectAmmoTypePacket(
                        choice.item != null,
                        choice.item == null ? null : BuiltInRegistries.ITEM.getKey(choice.item)));
            }
        }, slots, SelectAmmoScreen::drawAmmoType, 0);
    }

    private static void drawAmmoType(AmmoType type, GuiGraphics graphics, int x, int y,
                                    int size, boolean transparent) {
        if (type.item != null) {
            ItemStack stack = new ItemStack(type.item);
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(Minecraft.getInstance().font, stack, x, y, Integer.toString(type.count));
        } else {
            graphics.blit(NO_RESTRICTION, x, y, 128, 0, 16, 16, 256, 256);
        }
    }

    @Override
    public void drawSliceName(GuiGraphics graphics, String name, ItemStack stack, int x, int y) {
    }

    public record AmmoType(@Nullable Item item, int count) {
        public Component getDisplayName() {
            return item == null ? Component.translatable("text.vampirism.crossbow.no_restriction")
                    : item.getDescription();
        }
    }
}
