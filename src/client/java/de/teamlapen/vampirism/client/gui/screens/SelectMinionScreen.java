package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.network.ServerboundCallSingleMinionPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Environment(EnvType.CLIENT)
public class SelectMinionScreen extends Screen {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final int BUTTON_WIDTH = 220;
    private static final int BUTTON_HEIGHT = 20;

    private final List<Candidate> candidates;
    private final Map<UUID, Integer> collectingSecondsByEntry = new HashMap<>();

    private SelectMinionScreen(@NotNull List<Candidate> candidates) {
        super(Component.translatable("text.vampirism.minion.call_single"));
        this.candidates = candidates;
    }

    public static void open() {
        openFromRadial();
    }

    public static void openFromRadial() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            debug("call_single_no_candidates reason=no_client_player_or_level");
            return;
        }
        debug("call_single_button_pressed player={}", player.getGameProfile().getName());
        debug("call_single_open_requested candidateScan=true");
        debug("call_single_open_scheduled nextTick=true");
        minecraft.tell(() -> openNow(minecraft));
    }

    private static void openNow(@NotNull Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            debug("call_single_no_candidates reason=no_client_player_or_level");
            return;
        }
        List<Candidate> candidates = collectCandidates(minecraft, player);
        debug("call_single_screen_open player={} candidates={}", player.getGameProfile().getName(), candidates.size());
        if (candidates.isEmpty()) {
            debug("call_single_no_candidates reason=no_owned_alive_loaded_minions");
            List<Component> recovering = PlayerMinionStorage.getOpt(player)
                    .map(PlayerMinionStorage::getRecoveringMinionNames)
                    .orElse(List.of());
            if (recovering.size() == 1) {
                debug("call_single_candidate_skip uuid=storage reason=recovering");
                player.displayClientMessage(Component.translatable("text.vampirism.minion_is_still_recovering", recovering.get(0)), true);
            } else if (recovering.size() > 1) {
                debug("call_single_candidate_skip uuid=storage reason=recovering");
                player.displayClientMessage(Component.translatable("text.vampirism.n_minions_are_still_recovering", recovering.size()), true);
            } else {
                debug("call_single_candidate_skip uuid=none reason=unloaded");
                player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_loaded_minion"), true);
            }
            minecraft.setScreen(null);
            return;
        }
        debug("call_single_set_screen screen=SelectMinionScreen");
        minecraft.setScreen(new SelectMinionScreen(candidates));
    }

    @Override
    protected void init() {
        debug("call_single_screen_init candidates={}", this.candidates.size());
        int x = (this.width - BUTTON_WIDTH) / 2;
        int y = Math.max(36, (this.height - (this.candidates.size() + 1) * 24) / 2);
        for (Candidate candidate : this.candidates) {
            this.addRenderableWidget(Button.builder(candidate.label(), button -> select(candidate))
                    .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build());
            y += 24;
        }
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> this.onClose())
                .bounds(x, y + 4, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build());
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) {
            return;
        }
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            return;
        }
        for (PlayerMinionStorage.MinionEntry entry : storage.getMinions()) {
            if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.COLLECTING) {
                continue;
            }
            int newSeconds = Math.max(0, entry.taskCooldown() / 20);
            Integer oldSeconds = collectingSecondsByEntry.put(entry.minionId(), newSeconds);
            if (oldSeconds != null && oldSeconds != newSeconds) {
                debug("collect_blood_countdown_refresh entry={} old={} new={}", entry.minionId(), oldSeconds, newSeconds);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        debug("call_single_screen_closed reason=onClose");
        super.onClose();
    }

    private void select(@NotNull Candidate candidate) {
        debug("call_single_selected uuid={}", candidate.uuid());
        VampirismModFabric.dispatcher.sendToServer(new ServerboundCallSingleMinionPacket(candidate.uuid()));
        this.onClose();
    }

    private static @NotNull List<Candidate> collectCandidates(@NotNull Minecraft minecraft, @NotNull Player player) {
        List<Candidate> candidates = new ArrayList<>();
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            return candidates;
        }
        for (PlayerMinionStorage.MinionEntry entry : storage.getMinions()) {
            if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.RECOVERING) {
                debug("call_single_candidate_skip uuid={} reason=recovering", entry.minionId());
                continue;
            }
            if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.DEAD_READY) {
                debug("call_single_candidate_skip uuid={} reason=dead_ready", entry.minionId());
                continue;
            }
            ResourceLocation typeId = entry.entityType();
            Component typeName = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId)
                    .map(type -> type.getDescription())
                    .orElse(Component.literal(typeId.toString()));
            if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE && entry.entityUuid() == null) {
                candidates.add(new Candidate(entry.minionId(), displayName(entry, null), typeName,
                        entry.taskLocked(), Component.translatable(MinionRecallStatus.forEntry(entry, false, false))));
                continue;
            }
            if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING) {
                int remainingTicks = Math.max(0, entry.taskCooldown());
                int displaySeconds = -1;
                Component taskName = entry.activeTaskId() == null
                        ? Component.translatable("text.vampirism.minion.command.collecting_label")
                        : Component.translatable("minion_task." + entry.activeTaskId().getNamespace() + "." + entry.activeTaskId().getPath());
                Component collectingDisplay = Component.translatable("text.vampirism.minion.command.collecting_task_label", taskName);
                debug("collect_blood_countdown_source screen=SelectMinionScreen entry={} storageRemaining={} displaySeconds={}",
                        entry.minionId(), remainingTicks, displaySeconds);
                debug("call_single_collecting_candidate entry={} lifecycle=collecting remaining={} display={}",
                        entry.minionId(), remainingTicks, collectingDisplay);
                candidates.add(new Candidate(
                        entry.minionId(),
                        displayName(entry, null),
                        typeName,
                        entry.taskLocked(),
                        collectingDisplay));
                continue;
            }
            if (entry.entityUuid() == null) {
                debug("call_single_candidate_skip uuid={} reason=not_loaded", entry.minionId());
                continue;
            }
            Entity loaded = null;
            for (Entity candidate : minecraft.level.entitiesForRendering()) {
                if (entry.entityUuid().equals(candidate.getUUID())) {
                    loaded = candidate;
                    break;
                }
            }
            if (!(loaded instanceof MinionInventoryAccess minion)) {
                if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.ACTIVE) {
                    String statusKey = MinionRecallStatus.forEntry(entry, loaded != null, false);
                    Component status = statusKey == null ? null : Component.translatable(statusKey);
                    debug("call_single_candidate uuid={} clientEntityPresent={} locationHintKnown={} locked={} status={}",
                            entry.minionId(), loaded != null, entry.lastKnownLocation() != null, entry.taskLocked(),
                            statusKey);
                    candidates.add(new Candidate(entry.minionId(), displayName(entry, null),
                            typeName, entry.taskLocked(), status));
                    continue;
                }
                debug("call_single_candidate_skip uuid={} reason=not_loaded", entry.minionId());
                continue;
            }
            LivingEntity living = minion.asLivingEntity();
            if (!living.isAlive() || !minion.isOwnedBy(player) || !minion.canEditMinion(player)) {
                String reason = !living.isAlive() ? "dead" : !minion.isOwnedBy(player) ? "not_owner" : "wrong_faction";
                debug("call_single_candidate_skip uuid={} reason={}", entry.minionId(), reason);
                continue;
            }
            boolean locked = minion.isTaskLocked();
            debug("call_single_candidate uuid={} type={} loaded=true alive={} locked={}", entry.minionId(), typeId, true, locked);
            String statusKey = MinionRecallStatus.forEntry(entry, true, true);
            candidates.add(new Candidate(entry.minionId(), displayName(entry, minion), typeName, locked,
                    statusKey == null ? null : Component.translatable(statusKey)));
        }
        return candidates;
    }

    private static @NotNull Component displayName(@NotNull PlayerMinionStorage.MinionEntry entry,
                                                  @Nullable MinionInventoryAccess loadedMinion) {
        if (entry.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                && entry.canonicalName() != null) {
            return Component.literal(entry.canonicalName());
        }
        if (entry.canonicalNameState() == PlayerMinionStorage.MinionNameState.UNNAMED) {
            return Component.translatable("text.vampirism.minion");
        }
        if (loadedMinion != null) {
            return loadedMinion.asLivingEntity().getName();
        }
        return Component.translatable("text.vampirism.minion");
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private record Candidate(@NotNull UUID uuid, @NotNull Component name, @NotNull Component typeName, boolean locked, @Nullable Component status) {
        @NotNull Component label() {
            MutableComponent label = Component.literal(this.name.getString()).append(" - ").append(this.typeName);
            if (this.status != null) {
                label.append(" - ").append(this.status);
            }
            if (this.locked) {
                label.append(" - ").append(Component.translatable("text.vampirism.minion.command.task_locked"));
            }
            return label;
        }
    }
}
