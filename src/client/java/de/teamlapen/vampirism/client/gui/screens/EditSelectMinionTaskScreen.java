package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IFactionMinionTask;
import de.teamlapen.vampirism.api.entity.minion.INoGlobalCommandTask;
import de.teamlapen.vampirism.api.util.ItemOrdering;
import de.teamlapen.vampirism.client.ClientConfigHelper;
import de.teamlapen.vampirism.client.gui.screens.radial.edit.ReorderingGuiRadialMenu;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Environment(EnvType.CLIENT)
public class EditSelectMinionTaskScreen extends ReorderingGuiRadialMenu<SelectMinionTaskRadialScreen.Entry> {

    public static void show() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        FactionPlayerHandler.getOpt(mc.player).ifPresent(playerHandler -> mc.setScreen(new EditSelectMinionTaskScreen(playerHandler)));
    }

    private static @NotNull ItemOrdering<SelectMinionTaskRadialScreen.Entry> getOrdering(@NotNull FactionPlayerHandler player) {
        return new ItemOrdering<>(ClientConfigHelper.getMinionTaskOrder(player.getCurrentFaction()), new ArrayList<>(), () ->
                Stream.concat(VampirismRegistries.MINION_TASKS.get().stream()
                                .filter(task -> !(task instanceof INoGlobalCommandTask<?, ?>))
                                .filter(task -> {
                                    if (task instanceof IFactionMinionTask<?, ?> factionTask) {
                                        return factionTask.getFaction() == null || (player.getCurrentFaction() != null && factionTask.getFaction().getID().equals(player.getCurrentFaction().getID()));
                                    }
                                    return true;
                                })
                                .map(SelectMinionTaskRadialScreen.Entry::new),
                        SelectMinionTaskRadialScreen.getDefaultEntries(player.getCurrentFaction()).stream()).collect(Collectors.toList()));
    }

    private static void drawActionPart(@Nullable SelectMinionTaskRadialScreen.Entry entry, @NotNull GuiGraphics graphics, int posX, int posY, int size, boolean transparent) {
        if (entry == null) return;
        graphics.blit(entry.getIconLoc(), posX, posY, 0, 0, 0, 16, 16, 16, 16);
    }

    private static boolean isEnabled(@NotNull FactionPlayerHandler player, @NotNull SelectMinionTaskRadialScreen.Entry item) {
        if (item.isLocked()) {
            return false;
        }
        return player.getCurrentFactionPlayer()
                .flatMap(factionPlayer -> Optional.ofNullable(item.getTask()).map(task -> task.isAvailable(factionPlayer.getFaction(), player)))
                .orElse(true);
    }

    private static void saveOrdering(@NotNull FactionPlayerHandler player, @NotNull ItemOrdering<SelectMinionTaskRadialScreen.Entry> ordering) {
        ClientConfigHelper.saveMinionTaskOrder(player.getCurrentFaction(), ordering.getOrdering());
    }

    private EditSelectMinionTaskScreen(@NotNull FactionPlayerHandler player) {
        super(getOrdering(player), entry -> entry.getText().copy(), EditSelectMinionTaskScreen::drawActionPart,
                ordering -> saveOrdering(player, ordering), item -> EditSelectMinionTaskScreen.isEnabled(player, item));
    }
}
