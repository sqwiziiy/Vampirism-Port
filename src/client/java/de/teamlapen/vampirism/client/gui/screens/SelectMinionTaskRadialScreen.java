package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.lib.lib.client.gui.screens.radialmenu.IRadialMenuSlot;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenu;
import de.teamlapen.lib.lib.client.gui.screens.radialmenu.RadialMenuSlot;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.client.ClientConfigHelper;
import de.teamlapen.vampirism.client.core.ModKeys;
import de.teamlapen.vampirism.client.gui.screens.radial.DualSwitchingRadialMenu;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.network.ServerboundSelectMinionTaskPacket;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Environment(EnvType.CLIENT)
public class SelectMinionTaskRadialScreen extends DualSwitchingRadialMenu<SelectMinionTaskRadialScreen.Entry> {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    public static final Map<ResourceLocation, Entry> CUSTOM_ENTRIES = Stream.of(
            new Entry(new ResourceLocation(REFERENCE.MODID, "call_single"), Component.translatable("text.vampirism.minion.call_single"), new ResourceLocation(REFERENCE.MODID, "textures/minion_tasks/recall_single.png"), SelectMinionTaskRadialScreen::callSingle, true, true, null),
            new Entry(new ResourceLocation(REFERENCE.MODID, "call_all"), Component.translatable("text.vampirism.minion.call_all"), new ResourceLocation(REFERENCE.MODID, "textures/minion_tasks/recall.png"), SelectMinionTaskRadialScreen::callAll, true, true, null),
            new Entry(new ResourceLocation(REFERENCE.MODID, "respawn"), Component.translatable("text.vampirism.minion.respawn"), new ResourceLocation(REFERENCE.MODID, "textures/minion_tasks/respawn.png"), SelectMinionTaskRadialScreen::callRespawn, true, true, null)
    ).collect(Collectors.toMap(Entry::getId, entry -> entry, (left, right) -> left, java.util.LinkedHashMap::new));

    static {
        logMinionDebug("call_single_entry_registered id={} label={}", new ResourceLocation(REFERENCE.MODID, "call_single"), "text.vampirism.minion.call_single");
    }

    private SelectMinionTaskRadialScreen(@NotNull Collection<Entry> entries, @NotNull KeyMapping keyMapping) {
        super(getRadialMenu(entries), keyMapping, SelectActionRadialScreen::show);
    }

    public static void show() {
        show(ModKeys.MINION);
    }

    public static void show(@NotNull KeyMapping mapping) {
        FactionPlayerHandler.getOpt(Minecraft.getInstance().player)
                .filter(player -> player.getLordLevel() > 0)
                .ifPresent(player -> {
                    Collection<Entry> tasks = getTasks(player);
                    if (tasks.isEmpty()) {
                        Minecraft.getInstance().player.displayClientMessage(Component.translatable("text.vampirism.no_minion_tasks"), true);
                        Minecraft.getInstance().setScreen(null);
                    } else {
                        Minecraft.getInstance().setScreen(new SelectMinionTaskRadialScreen(tasks, mapping));
                    }
                });
    }

    private static @NotNull List<Entry> getTasks(@NotNull IFactionPlayerHandler playerHandler) {
        if (playerHandler.getLordLevel() == 0) return List.of();
        return playerHandler.getCurrentFactionPlayer()
                .map(player -> ClientConfigHelper.getMinionTaskOrder(playerHandler.getCurrentFaction()).stream()
                        .filter(entry -> entry.isGameplayVisibleFor(playerHandler.getCurrentFaction()))
                        .filter(entry -> Optional.ofNullable(entry.getTask())
                                .map(task -> task.isAvailable(player.getFaction(), playerHandler))
                                .orElse(true))
                        .collect(Collectors.toList()))
                .orElseGet(List::of);
    }

    public static @NotNull List<Entry> getDefaultEntries(@Nullable IPlayableFaction<?> faction) {
        return CUSTOM_ENTRIES.values().stream()
                .filter(entry -> entry.isEditorVisibleFor(faction))
                .collect(Collectors.toList());
    }

    private static @NotNull RadialMenu<Entry> getRadialMenu(@NotNull Collection<Entry> entries) {
        List<IRadialMenuSlot<Entry>> slots = entries.stream()
                .map(entry -> (IRadialMenuSlot<Entry>) new RadialMenuSlot<>(entry.text, entry))
                .toList();
        return new RadialMenu<>(index -> {
            if (index < 0 || index >= slots.size()) {
                return;
            }
            Entry entry = slots.get(index).primarySlotIcon();
            if (entry.getId().equals(new ResourceLocation(REFERENCE.MODID, "call_single"))) {
                logMinionDebug("call_single_visible_entry_clicked id={}", entry.getId());
            }
            entry.onSelected.run();
            logMinionDebug("radial_callback_after screen={}", Minecraft.getInstance().screen == null ? "null" : Minecraft.getInstance().screen.getClass().getSimpleName());
        }, slots, SelectMinionTaskRadialScreen::drawActionPart, 0);
    }

    private static void drawActionPart(@NotNull Entry entry, @NotNull GuiGraphics graphics, int posX, int posY, int size, boolean transparent) {
        graphics.blit(entry.getIconLoc(), posX, posY, 0, 0, 0, 16, 16, 16, 16);
    }

    private static void callAll() {
        VampirismModFabric.dispatcher.sendToServer(new ServerboundSelectMinionTaskPacket(-1, ServerboundSelectMinionTaskPacket.RECALL));
    }

    private static void callRespawn() {
        VampirismModFabric.dispatcher.sendToServer(new ServerboundSelectMinionTaskPacket(-1, ServerboundSelectMinionTaskPacket.RESPAWN));
    }

    private static void callSingle() {
        logMinionDebug("call_single_callback_entered currentScreen={}", Minecraft.getInstance().screen == null ? "null" : Minecraft.getInstance().screen.getClass().getSimpleName());
        SelectMinionScreen.openFromRadial();
    }

    private static void sendTask(@NotNull IMinionTask<?, ?> task) {
        ResourceLocation id = RegUtil.id(task);
        if (MINION_DEBUG && "collect_blood".equals(id.getPath())) {
            logMinionDebug("collect_blood_button_pressed player={}", Minecraft.getInstance().player == null ? "null" : Minecraft.getInstance().player.getGameProfile().getName());
        }
        if (MINION_DEBUG && "collect_hunter_items".equals(id.getPath())) {
            logMinionDebug("collect_hunter_items_option_visible minion=global visible=true reason=radial_available");
        }
        VampirismModFabric.dispatcher.sendToServer(new ServerboundSelectMinionTaskPacket(-1, id));
    }

    public static class Entry {

        private final ResourceLocation id;
        private final Component text;
        private final ResourceLocation loc;
        private final Runnable onSelected;
        private final IMinionTask<?, ?> task;
        private final boolean locked;
        private final boolean gameplayVisible;
        private final @Nullable ResourceLocation factionId;

        public Entry(@NotNull IMinionTask<?, ?> task) {
            this(RegUtil.id(task), task.getName(), new ResourceLocation(RegUtil.id(task).getNamespace(), "textures/minion_tasks/" + RegUtil.id(task).getPath() + ".png"), () -> sendTask(task), task, false, true, null);
        }

        public Entry(@NotNull ResourceLocation id, @NotNull Component text, @NotNull ResourceLocation icon, @NotNull Runnable onSelected) {
            this(id, text, icon, onSelected, null, false, true, null);
        }

        public Entry(@NotNull ResourceLocation id, @NotNull Component text, @NotNull ResourceLocation icon, @NotNull Runnable onSelected, boolean locked) {
            this(id, text, icon, onSelected, null, locked, true, null);
        }

        public Entry(@NotNull ResourceLocation id, @NotNull Component text, @NotNull ResourceLocation icon, @NotNull Runnable onSelected, boolean locked, boolean gameplayVisible, @Nullable ResourceLocation factionId) {
            this(id, text, icon, onSelected, null, locked, gameplayVisible, factionId);
        }

        public Entry(@NotNull ResourceLocation id, @NotNull Component text, @NotNull ResourceLocation icon, @NotNull Runnable onSelected, @Nullable IMinionTask<?, ?> task) {
            this(id, text, icon, onSelected, task, false, true, null);
        }

        public Entry(@NotNull ResourceLocation id, @NotNull Component text, @NotNull ResourceLocation icon, @NotNull Runnable onSelected, @Nullable IMinionTask<?, ?> task, boolean locked, boolean gameplayVisible, @Nullable ResourceLocation factionId) {
            this.id = id;
            this.text = text;
            this.loc = icon;
            this.onSelected = onSelected;
            this.task = task;
            this.locked = locked;
            this.gameplayVisible = gameplayVisible;
            this.factionId = factionId;
        }

        @NotNull
        public ResourceLocation getIconLoc() {
            return loc;
        }

        @NotNull
        public ResourceLocation getId() {
            return id;
        }

        @NotNull
        public Component getText() {
            return text;
        }

        @Nullable
        public IMinionTask<?, ?> getTask() {
            return this.task;
        }

        public boolean isLocked() {
            return this.locked;
        }

        public boolean isGameplayVisibleFor(@Nullable IPlayableFaction<?> faction) {
            return this.gameplayVisible && this.isEditorVisibleFor(faction);
        }

        public boolean isEditorVisibleFor(@Nullable IPlayableFaction<?> faction) {
            return this.factionId == null || (faction != null && this.factionId.equals(faction.getID()));
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof Entry other && id.equals(other.id);
        }

        @Override
        public int hashCode() {
            return id.hashCode();
        }
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
