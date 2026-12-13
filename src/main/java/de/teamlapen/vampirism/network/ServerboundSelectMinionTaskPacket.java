package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.MinionTasks;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService.RequestResult;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record ServerboundSelectMinionTaskPacket(int minionId, ResourceLocation taskId) implements IMessage.IServerBoundMessage {
    public static final ResourceLocation RECALL = new ResourceLocation(REFERENCE.MODID, "recall");
    public static final ResourceLocation RESPAWN = new ResourceLocation(REFERENCE.MODID, "respawn");
    public static final ResourceLocation COLLECT_BLOOD = new ResourceLocation(REFERENCE.MODID, "collect_blood");
    public static final ResourceLocation COLLECT_HUNTER_ITEMS = new ResourceLocation(REFERENCE.MODID, "collect_hunter_items");
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final Set<String> RESPAWN_UNSAFE_SNAPSHOT_KEYS = Set.of(
            "Health",
            "DeathTime",
            "HurtTime",
            "HurtByTimestamp",
            "UUID",
            "Pos",
            "Motion",
            "Rotation",
            "FallDistance",
            "Fire",
            "Air",
            "OnGround",
            "PortalCooldown",
            "Invulnerable",
            "NoAI",
            "SleepingX",
            "SleepingY",
            "SleepingZ"
    );

    static void encode(@NotNull ServerboundSelectMinionTaskPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.minionId);
        buf.writeResourceLocation(msg.taskId);
    }

    static @NotNull ServerboundSelectMinionTaskPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundSelectMinionTaskPacket(buf.readVarInt(), buf.readResourceLocation());
    }

    static void handle(@NotNull ServerboundSelectMinionTaskPacket msg, @NotNull ServerPlayer player) {
        debug("minion_screen_task_packet_received player={} task={} minionId={}", player.getGameProfile().getName(), msg.taskId, msg.minionId);
        debug("minion_task_selector_packet_received player={} minion={} task={}", player.getGameProfile().getName(), msg.minionId, msg.taskId);
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        if (handler == null || handler.getLordLevel() <= 0) {
            player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
            debug("minion_screen_task_validate result=false reason=not_lord task={} minionId={}", msg.taskId, msg.minionId);
            debug("minion_task_selector_validate result=false reason=not_lord");
            debug("task rejected player={} task={} minionId={} reason=not_lord", player.getGameProfile().getName(), msg.taskId, msg.minionId);
            return;
        }

        if (RECALL.equals(msg.taskId)) {
            RecallResult result = recallMinions(player, msg.minionId);
            if (result.count() == 0) {
                if (!printRecoveringMinions(player)) {
                    String key = result.unavailable()
                            ? "text.vampirism.minion.command.recall_unavailable"
                            : result.lockedSkipped()
                            ? "text.vampirism.minion.command.task_locked"
                            : "text.vampirism.minion.command.no_loaded_minion";
                    player.displayClientMessage(Component.translatable(key), true);
                } else {
                    debug("minion_command_skip_dead task={} minion={} state=recovering", msg.taskId, msg.minionId < 0 ? "all" : msg.minionId);
                }
            }
            debug("task applied player={} task={} minionId={} count={} unavailable={}",
                    player.getGameProfile().getName(), msg.taskId, msg.minionId, result.count(), result.unavailable());
            return;
        }
        if (RESPAWN.equals(msg.taskId)) {
            RespawnResult result = respawnDeadReadyMinions(player);
            if (result.respawned() > 0) {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.command.changed", Component.translatable("text.vampirism.minion.respawn")), true);
                debug("minion_respawn_applied player={} respawned={} deadReady={} recovering={} failures={}",
                        player.getGameProfile().getName(), result.respawned(), result.deadReady(), result.recovering(), result.failures());
            } else if (result.recovering() > 0) {
                debug("minion_command_skip_dead task={} minion=all state=recovering", msg.taskId);
            } else {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_dead_minion"), true);
                debug("minion_command_skip_dead task={} minion=all state=no_dead_minion", msg.taskId);
            }
            return;
        }
        if (COLLECT_BLOOD.equals(msg.taskId)) {
            handleCollectBlood(msg, player, handler);
            return;
        }
        if (COLLECT_HUNTER_ITEMS.equals(msg.taskId)) {
            handleCollectHunterItems(msg, player, handler);
            return;
        }

        MinionCommandState state = MinionCommandState.byTaskId(msg.taskId).orElse(null);
        boolean available = state != null && isTaskAvailable(handler, msg.taskId);
        debug("minion_screen_task_validate result={} reason={} task={} minionId={}",
                available, available ? "ok" : "invalid_or_locked", msg.taskId, msg.minionId);
        debug("minion_task_selector_validate result={} reason={}", available, available ? "ok" : "invalid_or_locked");
        debug("available task player={} task={} minionId={} available={}", player.getGameProfile().getName(), msg.taskId, msg.minionId, available);
        if (!available) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.locked"), true);
            debug("task rejected player={} task={} minionId={} reason=invalid_or_locked", player.getGameProfile().getName(), msg.taskId, msg.minionId);
            return;
        }

        int applied = 0;
        if (msg.minionId < 0) {
            for (Entity entity : getLoadedOwnedMinions(player)) {
                if (isTaskLocked(entity)) {
                    debug("global_task_apply task={} minion={} locked=true action=skip", msg.taskId, entity.getUUID());
                    continue;
                }
                if (applyTask(player, entity, state)) {
                    debug("global_task_apply task={} minion={} locked=false action=apply", msg.taskId, entity.getUUID());
                    applied++;
                }
            }
        } else {
            Entity entity = findLoadedEntity(player, msg.minionId);
            if (entity != null && applyTask(player, entity, state)) {
                applied++;
            }
        }
        if (applied == 0) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_loaded_minion"), true);
        } else {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.changed", Component.translatable(state.translationKey())), true);
        }
        debug("minion_screen_task_apply player={} task={} minionId={} applied={}", player.getGameProfile().getName(), msg.taskId, msg.minionId, applied);
        debug("minion_task_selector_apply old=<unknown> new={}", msg.taskId);
        debug("minion_task_selector_sync current={}", msg.taskId);
        debug("task applied player={} task={} state={} minionId={} applied={}", player.getGameProfile().getName(), msg.taskId, state, msg.minionId, applied);
    }

    private static void handleCollectBlood(@NotNull ServerboundSelectMinionTaskPacket msg, @NotNull ServerPlayer player, @NotNull FactionPlayerHandler handler) {
        debug("collect_blood_packet_received player={} minionId={}", player.getGameProfile().getName(), msg.minionId < 0 ? "global" : msg.minionId);
        boolean available = isTaskAvailable(handler, COLLECT_BLOOD);
        if (!available) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.locked"), true);
            debug("collect_blood_validate result=false reason=missing_skill_or_unavailable");
            debug("collect_blood_feedback key=text.vampirism.minion.command.locked");
            return;
        }
        debug("collect_blood_validate result=true reason=ok");

        int applied = 0;
        int lockedEligible = 0;
        int unlockedEligible = 0;
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_loaded_minion"), true);
            debug("collect_blood_no_targets player={} reason=no_storage", player.getGameProfile().getName());
            return;
        }
        if (msg.minionId < 0) {
            for (PlayerMinionStorage.MinionEntry entry : storage.getMinions()) {
                if (!"vampirism:vampire".equals(entry.faction().toString())) {
                    debug("collect_blood_skip minion={} reason=wrong_faction", entry.minionId());
                    continue;
                }
                if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
                    String reason = switch (entry.lifecycle()) {
                        case RECOVERING -> "recovering";
                        case COLLECTING -> "collecting";
                        case DEAD_READY -> "dead";
                        default -> "inactive";
                    };
                    debug("collect_blood_skip minion={} reason={}", entry.minionId(), reason);
                    continue;
                }
                if (entry.entityUuid() == null) {
                    debug("collect_blood_skip minion={} reason=not_loaded", entry.minionId());
                    continue;
                }
                Entity loaded = findLoadedEntityByUuid(player, entry.entityUuid());
                if (!(loaded instanceof VampireMinionEntity vampireMinion) || !vampireMinion.isOwnedBy(player)) {
                    debug("collect_blood_skip minion={} reason=not_owner", entry.minionId());
                    continue;
                }
                if (vampireMinion.isTaskLocked()) {
                    lockedEligible++;
                    debug("collect_blood_skip minion={} reason=locked", vampireMinion.getUUID());
                    continue;
                }
                unlockedEligible++;
                if (releaseMinionForCollecting(player, storage, vampireMinion, "packet_collect_blood_global")) {
                    applied++;
                    debug("collect_blood_assign minion={} task={} cooldown={}",
                            vampireMinion.getUUID(), COLLECT_BLOOD, Math.max(0, de.teamlapen.vampirism.config.VampirismConfig.BALANCE.miResourceCooldown.get()));
                }
            }
        } else {
            Entity entity = findLoadedEntity(player, msg.minionId);
            if (entity instanceof VampireMinionEntity vampireMinion && vampireMinion.isOwnedBy(player)) {
                if (releaseMinionForCollecting(player, storage, vampireMinion, "packet_collect_blood_single")) {
                    applied++;
                    debug("collect_blood_assign minion={} task={} cooldown={}",
                            vampireMinion.getUUID(), COLLECT_BLOOD, Math.max(0, de.teamlapen.vampirism.config.VampirismConfig.BALANCE.miResourceCooldown.get()));
                }
            } else if (entity instanceof HunterMinionEntity hunterMinion && hunterMinion.isOwnedBy(player)) {
                debug("collect_blood_skip minion={} reason=wrong_faction", hunterMinion.getUUID());
            } else {
                debug("collect_blood_skip minion={} reason=not_loaded", msg.minionId);
            }
        }

        if (applied == 0) {
            String feedbackKey = lockedEligible > 0 && unlockedEligible == 0
                    ? "text.vampirism.minion.command.all_task_locked"
                    : "text.vampirism.minion.command.no_loaded_minion";
            player.displayClientMessage(Component.translatable(feedbackKey), true);
            debug("collect_blood_no_targets player={}", player.getGameProfile().getName());
            debug("collect_blood_feedback key={}", feedbackKey);
            return;
        }
        Component taskName = MinionTasks.COLLECT_BLOOD == null
                ? Component.translatable("minion_task.vampirism.collect_blood")
                : MinionTasks.COLLECT_BLOOD.getName();
        player.displayClientMessage(Component.translatable("text.vampirism.minion.command.changed", taskName), true);
        player.displayClientMessage(Component.translatable("minion_task.vampirism.collect_blood.start"), true);
        debug("collect_blood_feedback key=text.vampirism.minion.command.changed");
        debug("collect_blood_feedback key=minion_task.vampirism.collect_blood.start");
    }

    private static void handleCollectHunterItems(@NotNull ServerboundSelectMinionTaskPacket msg, @NotNull ServerPlayer player, @NotNull FactionPlayerHandler handler) {
        debug("collect_hunter_items_packet_received player={} minionId={}", player.getGameProfile().getName(), msg.minionId < 0 ? "global" : msg.minionId);
        boolean available = isTaskAvailable(handler, COLLECT_HUNTER_ITEMS);
        debug("collect_hunter_items_available player={} faction={} minion={} available={} reason={}",
                player.getGameProfile().getName(),
                handler.getCurrentFaction() == null ? null : handler.getCurrentFaction().getID(),
                msg.minionId < 0 ? "global" : msg.minionId,
                available,
                available ? "ok" : "missing_skill_or_unavailable");
        if (!available) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.locked"), true);
            debug("collect_hunter_items_reject reason=missing_skill_or_unavailable");
            return;
        }

        int applied = 0;
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_loaded_minion"), true);
            debug("collect_hunter_items_reject reason=no_storage");
            return;
        }
        if (msg.minionId < 0) {
            for (PlayerMinionStorage.MinionEntry entry : storage.getMinions()) {
                if (!"vampirism:hunter".equals(entry.faction().toString())) {
                    debug("collect_hunter_items_option_visible minion={} visible=false reason=wrong_faction", entry.minionId());
                    continue;
                }
                if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
                    debug("collect_hunter_items_reject reason={}", entry.lifecycle().name().toLowerCase());
                    continue;
                }
                if (entry.entityUuid() == null) {
                    debug("collect_hunter_items_reject reason=not_loaded");
                    continue;
                }
                Entity loaded = findLoadedEntityByUuid(player, entry.entityUuid());
                if (!(loaded instanceof HunterMinionEntity hunterMinion) || !hunterMinion.isOwnedBy(player)) {
                    debug("collect_hunter_items_reject reason=not_owner_or_not_hunter");
                    continue;
                }
                debug("collect_hunter_items_option_visible minion={} visible=true reason=available", hunterMinion.getUUID());
                if (hunterMinion.isTaskLocked()) {
                    debug("collect_hunter_items_reject reason=locked");
                    continue;
                }
                if (releaseHunterMinionForCollecting(player, storage, hunterMinion, "packet_collect_hunter_items_global")) {
                    applied++;
                }
            }
        } else {
            Entity entity = findLoadedEntity(player, msg.minionId);
            if (entity instanceof HunterMinionEntity hunterMinion && hunterMinion.isOwnedBy(player)) {
                debug("collect_hunter_items_option_visible minion={} visible=true reason=available", hunterMinion.getUUID());
                if (releaseHunterMinionForCollecting(player, storage, hunterMinion, "packet_collect_hunter_items_single")) {
                    applied++;
                }
            } else if (entity instanceof VampireMinionEntity vampireMinion && vampireMinion.isOwnedBy(player)) {
                debug("collect_hunter_items_option_visible minion={} visible=false reason=not_hunter", vampireMinion.getUUID());
                debug("collect_hunter_items_reject reason=wrong_faction");
            } else {
                debug("collect_hunter_items_reject reason=not_loaded");
            }
        }

        if (applied == 0) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.no_loaded_minion"), true);
            debug("collect_hunter_items_reject reason=no_targets");
            return;
        }
        Component taskName = MinionTasks.COLLECT_HUNTER_ITEMS == null
                ? Component.translatable("minion_task.vampirism.collect_hunter_items")
                : MinionTasks.COLLECT_HUNTER_ITEMS.getName();
        player.displayClientMessage(Component.translatable("text.vampirism.minion.command.changed", taskName), true);
        player.displayClientMessage(Component.translatable("minion_task.vampirism.collect_hunter_items.start"), true);
    }

    private static boolean releaseMinionForCollecting(@NotNull ServerPlayer player,
                                                      @NotNull PlayerMinionStorage storage,
                                                      @NotNull VampireMinionEntity vampireMinion,
                                                      @NotNull String reason) {
        CompoundTag snapshot = vampireMinion.saveWithoutId(new CompoundTag());
        int cooldown = Math.max(0, de.teamlapen.vampirism.config.VampirismConfig.BALANCE.miResourceCooldown.get());
        debug("collect_blood_release_start player={} minion={} entity={}",
                player.getGameProfile().getName(), vampireMinion.getUUID(), vampireMinion.getUUID());
        debug("collect_blood_release_capture name={} skin={} stats={}/{}/{}/{} inventory={} equipment={} lock={}",
                vampireMinion.getMinionName(),
                vampireMinion.getMinionSkinType(),
                vampireMinion.getMinionLevel(),
                vampireMinion.getInventoryLevel(),
                vampireMinion.getHealthLevel(),
                vampireMinion.getStrengthLevel(),
                vampireMinion.getMinionInventory().getContainerSize(),
                vampireMinion.getArmorSlots(),
                vampireMinion.isTaskLocked());
        storage.getMinions().stream()
                .filter(entry -> vampireMinion.getUUID().equals(entry.entityUuid()))
                .findFirst()
                .ifPresent(entry -> debug("collect_blood_release_storage_before lifecycle={} task={} cooldown={}",
                        entry.lifecycle(), entry.activeTaskId(), entry.taskCooldown()));
        boolean stored = storage.markMinionCollectingByEntityUuid(vampireMinion.getUUID(), COLLECT_BLOOD, cooldown, snapshot, reason);
        if (!stored) {
            debug("collect_blood_release_failure_no_mutation reason=storage_update_failed");
            return false;
        }
        boolean aliveBefore = vampireMinion.isAlive();
        vampireMinion.discard();
        debug("collect_blood_release_discard entityAliveBefore={} entityAliveAfter={}", aliveBefore, vampireMinion.isAlive());
        debug("collect_blood_release_sync owner={}", player.getUUID());
        return true;
    }

    private static boolean releaseHunterMinionForCollecting(@NotNull ServerPlayer player,
                                                            @NotNull PlayerMinionStorage storage,
                                                            @NotNull HunterMinionEntity hunterMinion,
                                                            @NotNull String reason) {
        if (hunterMinion.isTaskLocked()) {
            debug("collect_hunter_items_reject reason=locked");
            return false;
        }
        CompoundTag snapshot = hunterMinion.saveWithoutId(new CompoundTag());
        int cooldown = getHunterResourceCooldown(hunterMinion);
        debug("collect_hunter_items_release_start player={} minion={} entity={}",
                player.getGameProfile().getName(), hunterMinion.getUUID(), hunterMinion.getUUID());
        debug("collect_hunter_items_release_capture name={} skin={} stats={}/{}/{}/{}/{} inventory={} equipment={} lock={}",
                hunterMinion.getMinionName(),
                hunterMinion.getMinionSkinType(),
                hunterMinion.getMinionLevel(),
                hunterMinion.getInventoryLevel(),
                hunterMinion.getHealthLevel(),
                hunterMinion.getStrengthLevel(),
                hunterMinion.getExtraStatLevel(),
                hunterMinion.getMinionInventory().getContainerSize(),
                hunterMinion.getArmorSlots(),
                hunterMinion.isTaskLocked());
        storage.getMinions().stream()
                .filter(entry -> hunterMinion.getUUID().equals(entry.entityUuid()))
                .findFirst()
                .ifPresent(entry -> debug("collect_hunter_items_release_storage_before lifecycle={} task={} cooldown={}",
                        entry.lifecycle(), entry.activeTaskId(), entry.taskCooldown()));
        boolean stored = storage.markMinionCollectingByEntityUuid(hunterMinion.getUUID(), COLLECT_HUNTER_ITEMS, cooldown, snapshot, reason);
        if (!stored) {
            debug("collect_hunter_items_reject reason=storage_update_failed");
            return false;
        }
        debug("collect_hunter_items_release_storage_after lifecycle=collecting task={} cooldown={}", COLLECT_HUNTER_ITEMS, cooldown);
        boolean aliveBefore = hunterMinion.isAlive();
        hunterMinion.discard();
        debug("collect_hunter_items_release_discard entityAliveBefore={} entityAliveAfter={}", aliveBefore, hunterMinion.isAlive());
        debug("collect_hunter_items_release_sync owner={}", player.getUUID());
        return true;
    }

    private static int getHunterResourceCooldown(@NotNull HunterMinionEntity hunterMinion) {
        int base = Math.max(0, de.teamlapen.vampirism.config.VampirismConfig.BALANCE.miResourceCooldown.get());
        int resourceLevel = Math.max(0, Math.min(2, hunterMinion.getExtraStatLevel()));
        return Math.max(0, (int) (base * (1.0F - resourceLevel / 2.0F * 0.4F)));
    }

    private static boolean applyTask(@NotNull ServerPlayer player, @NotNull Entity entity, @NotNull MinionCommandState state) {
        if (entity instanceof VampireMinionEntity vampireMinion && vampireMinion.isOwnedBy(player)) {
            vampireMinion.setCommandState(state, "packet_select_task");
            return true;
        }
        if (entity instanceof HunterMinionEntity hunterMinion && hunterMinion.isOwnedBy(player)) {
            hunterMinion.setCommandState(state, "packet_select_task");
            return true;
        }
        return false;
    }

    private static boolean isTaskLocked(@NotNull Entity entity) {
        if (entity instanceof VampireMinionEntity vampireMinion) {
            return vampireMinion.isTaskLocked();
        }
        if (entity instanceof HunterMinionEntity hunterMinion) {
            return hunterMinion.isTaskLocked();
        }
        return false;
    }

    private static boolean isTaskAvailable(@NotNull FactionPlayerHandler handler, @NotNull ResourceLocation taskId) {
        IMinionTask<?, ?> task = RegUtil.getMinionTask(taskId);
        if (task == null) {
            return false;
        }
        return handler.getCurrentFactionPlayer()
                .map(factionPlayer -> {
                    IPlayableFaction<?> faction = factionPlayer.getFaction();
                    return task.isAvailable(faction, handler);
                })
                .orElse(false);
    }

    private static Entity findLoadedEntity(@NotNull ServerPlayer player, int entityId) {
        for (net.minecraft.server.level.ServerLevel level : player.server.getAllLevels()) {
            Entity entity = level.getEntity(entityId);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static @NotNull List<Entity> getLoadedOwnedMinions(@NotNull ServerPlayer player) {
        List<Entity> entities = new ArrayList<>();
        for (net.minecraft.server.level.ServerLevel level : player.server.getAllLevels()) {
            entities.addAll(level.getEntities(EntityTypeTest.forClass(VampireMinionEntity.class), minion -> minion.isOwnedBy(player)));
            entities.addAll(level.getEntities(EntityTypeTest.forClass(HunterMinionEntity.class), minion -> minion.isOwnedBy(player)));
        }
        return entities;
    }

    public static int recallAllLoadedMinionsForCommand(@NotNull ServerPlayer player) {
        return recallMinions(player, -1).count();
    }

    public static int respawnDeadReadyMinionsForCommand(@NotNull ServerPlayer player) {
        return respawnDeadReadyMinions(player).respawned();
    }

    private static RecallResult recallMinions(@NotNull ServerPlayer player, int minionId) {
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            return new RecallResult(0, true, false);
        }
        if (minionId >= 0) {
            Entity entity = findLoadedEntity(player, minionId);
            PlayerMinionStorage.MinionEntry entry = entity == null ? null
                    : storage.getMinionByEntityUuid(entity.getUUID()).orElse(null);
            if (entry == null || entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
                return new RecallResult(0, false, false);
            }
            boolean recalled = MinionRecallService.recallLoadedEntity(player, storage, entry, entity, true, "packet_recall_single");
            return new RecallResult(recalled ? 1 : 0, false, false);
        }
        int count = 0;
        boolean unavailable = false;
        boolean lockedSkipped = false;
        for (PlayerMinionStorage.MinionEntry entry : new ArrayList<>(storage.getMinions())) {
            if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
                continue;
            }
            if (entry.taskLocked()) {
                debug("call_all_apply minion={} locked=true action=skip", entry.minionId());
                lockedSkipped = true;
                continue;
            }
            if (entry.entityUuid() == null) {
                unavailable = true;
                continue;
            }
            Entity entity = findLoadedEntityByUuid(player, entry.entityUuid());
            if (entity != null) {
                if (isTaskLocked(entity)) {
                    debug("call_all_apply minion={} locked=true action=skip", entry.minionId());
                    lockedSkipped = true;
                    continue;
                }
                boolean recalled = MinionRecallService.recallLoadedEntity(player, storage, entry, entity, false, "packet_recall_all");
                if (recalled) {
                    count++;
                } else {
                    unavailable = true;
                }
                continue;
            }
            RequestResult request = MinionRecallService.request(player, entry, false, "packet_recall_all");
            if (request == RequestResult.QUEUED || request == RequestResult.ALREADY_PENDING) {
                count++;
            } else {
                unavailable = true;
            }
        }
        if (minionId < 0) {
            for (PlayerMinionStorage.MinionEntry entry : storage.getMinions()) {
                if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.COLLECTING) {
                    continue;
                }
                debug("collect_blood_recall_candidate entry={} lifecycle=collecting callable={}", entry.minionId(), !entry.taskLocked());
                if (COLLECT_HUNTER_ITEMS.equals(entry.activeTaskId())) {
                    debug("collect_hunter_items_recall_candidate entry={} lifecycle=collecting callable={}", entry.minionId(), !entry.taskLocked());
                }
                if (entry.taskLocked()) {
                    debug("call_all_apply minion={} locked=true action=skip_collecting", entry.minionId());
                    lockedSkipped = true;
                    continue;
                }
                if (recallCollectingEntry(player, storage, entry, "packet_recall_all_collecting")) {
                    count++;
                }
            }
        }
        return new RecallResult(count, unavailable, lockedSkipped);
    }

    private record RecallResult(int count, boolean unavailable, boolean lockedSkipped) {
    }

    static boolean recallCollectingEntry(@NotNull ServerPlayer player,
                                         @NotNull PlayerMinionStorage storage,
                                         @NotNull PlayerMinionStorage.MinionEntry entry,
                                         @NotNull String reason) {
        if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.COLLECTING) {
            debug("collect_blood_recall_reject reason=not_collecting");
            return false;
        }
        debug("collect_blood_recall_spawn_attempt entry={}", entry.minionId());
        if (COLLECT_HUNTER_ITEMS.equals(entry.activeTaskId())) {
            debug("collect_hunter_items_recall_spawn_attempt entry={}", entry.minionId());
        }
        Entity minion = createRespawnEntity(player, entry);
        if (minion == null) {
            debug("collect_blood_recall_reject reason=spawn_prepare_failed");
            return false;
        }
        if (!player.serverLevel().addFreshEntity(minion)) {
            debug("collect_blood_recall_reject reason=spawn_failed");
            return false;
        }
        if (!storage.markMinionRecalledFromCollecting(entry.minionId(), minion.getUUID(), reason)) {
            minion.discard();
            debug("collect_blood_recall_reject reason=storage_update_failed");
            return false;
        }
        if (minion instanceof VampireMinionEntity vampireMinion) {
            vampireMinion.setTaskLocked(entry.taskLocked(), "packet_collect_recall_restore");
        } else if (minion instanceof HunterMinionEntity hunterMinion) {
            hunterMinion.setTaskLocked(entry.taskLocked(), "packet_collect_recall_restore");
        }
        debug("collect_blood_recall_restore entry={} newEntity={} task={}", entry.minionId(), minion.getUUID(), entry.activeTaskId());
        if (COLLECT_HUNTER_ITEMS.equals(entry.activeTaskId())) {
            debug("collect_hunter_items_recall_restore entry={} newEntity={}", entry.minionId(), minion.getUUID());
            debug("collect_hunter_items_recall_storage_update entry={} lifecycle=active", entry.minionId());
        }
        return true;
    }

    private static @NotNull RespawnResult respawnDeadReadyMinions(@NotNull ServerPlayer player) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
            if (storage == null) {
                return RespawnResult.EMPTY;
            }

            List<PlayerMinionStorage.MinionEntry> entries = new ArrayList<>(storage.getMinions());
            int deadReady = 0;
            int recovering = 0;
            int respawned = 0;
            int failures = 0;

            for (PlayerMinionStorage.MinionEntry entry : entries) {
                if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.RECOVERING) {
                    recovering++;
                    continue;
                }
                if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.DEAD_READY) {
                    continue;
                }

                deadReady++;
                FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
                boolean factionMatches = handler != null && handler.getCurrentFaction() != null
                        && entry.faction().equals(handler.getCurrentFaction().getID());
                if (!player.getUUID().equals(entry.owner()) || !factionMatches
                        || storage.getMinions().size() > storage.getMaxMinions()) {
                    failures++;
                    debug("minion_respawn_reject player={} minion={} reason={} factionMatches={} stored={} max={}",
                            player.getGameProfile().getName(), entry.minionId(),
                            !player.getUUID().equals(entry.owner()) ? "wrong_owner" : !factionMatches ? "wrong_faction" : "over_capacity",
                            factionMatches, storage.getMinions().size(), storage.getMaxMinions());
                    continue;
                }
                debug("respawn_start player={} entry={}", player.getGameProfile().getName(), entry.minionId());
                debug("minion_respawn_attempt player={} minion={} type={} faction={} state={} reason=command_respawn",
                        player.getGameProfile().getName(), entry.minionId(), entry.entityType(), entry.faction(), entry.lifecycle());

                Entity minion = createRespawnEntity(player, entry);
                if (minion == null) {
                    failures++;
                    debug("respawn_failed_keep_dead_ready entry={}", entry.minionId());
                    continue;
                }
                if (!player.serverLevel().addFreshEntity(minion)) {
                    failures++;
                    debug("minion_respawn_reject player={} minion={} reason=spawn_failed",
                            player.getGameProfile().getName(), entry.minionId());
                    debug("respawn_reject reason=spawn_failed entry={} entity={}", entry.minionId(), minion.getUUID());
                    debug("respawn_failed_keep_dead_ready entry={}", entry.minionId());
                    continue;
                }
                if (!isAliveAfterRespawnSpawn(minion)) {
                    failures++;
                    debug("respawn_reject reason=died_immediately entry={} entity={}", entry.minionId(), minion.getUUID());
                    debug("respawn_failed_keep_dead_ready entry={}", entry.minionId());
                    minion.discard();
                    continue;
                }
                if (!storage.markMinionRespawned(entry.minionId(), minion.getUUID(), "packet_respawn_success")) {
                    failures++;
                    minion.discard();
                    debug("minion_respawn_reject player={} minion={} reason=storage_update_failed entity={}",
                            player.getGameProfile().getName(), entry.minionId(), minion.getUUID());
                    debug("respawn_reject reason=spawn_failed entry={} entity={}", entry.minionId(), minion.getUUID());
                    debug("respawn_failed_keep_dead_ready entry={}", entry.minionId());
                    continue;
                }
                debug("respawn_storage_promote_active old={} newEntity={}", entry.entityUuid(), minion.getUUID());

                if (minion instanceof VampireMinionEntity vampireMinion) {
                    vampireMinion.setTaskLocked(entry.taskLocked(), "packet_respawn_restore");
                } else if (minion instanceof HunterMinionEntity hunterMinion) {
                    hunterMinion.setTaskLocked(entry.taskLocked(), "packet_respawn_restore");
                }

                respawned++;
                debug("minion_respawn_success player={} minion={} spawned_entity={} restored_state={} lock={}",
                        player.getGameProfile().getName(), entry.minionId(), minion.getUUID(), entry.commandState(), entry.taskLocked());
            }

            printRecoveringMinions(player);
            return new RespawnResult(respawned, deadReady, recovering, failures);
        }

    private static @Nullable Entity createRespawnEntity(@NotNull ServerPlayer player, @NotNull PlayerMinionStorage.MinionEntry entry) {
            if (entry.entityUuid() != null && findLoadedEntityByUuid(player, entry.entityUuid()) != null) {
                debug("minion_respawn_reject player={} minion={} reason=duplicate_loaded_entity old_entity={}",
                        player.getGameProfile().getName(), entry.minionId(), entry.entityUuid());
                debug("respawn_reject reason=duplicate_alive entry={} entity={}", entry.minionId(), entry.entityUuid());
                return null;
            }
            EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.get(entry.entityType());
            if (entityType == null) {
                debug("minion_respawn_reject player={} minion={} reason=entity_type_missing type={}",
                        player.getGameProfile().getName(), entry.minionId(), entry.entityType());
                debug("respawn_reject reason=invalid_snapshot entry={} type={}", entry.minionId(), entry.entityType());
                return null;
            }

            Entity entity = entityType.create(player.serverLevel());
            if (!(entity instanceof VampireMinionEntity) && !(entity instanceof HunterMinionEntity)) {
                debug("minion_respawn_reject player={} minion={} reason=unsupported_type type={}",
                        player.getGameProfile().getName(), entry.minionId(), entry.entityType());
                debug("respawn_reject reason=invalid_snapshot entry={} type={}", entry.minionId(), entry.entityType());
                return null;
            }
            MinionInventoryAccess minionAccess = (MinionInventoryAccess) entity;
            if (!entry.faction().equals(minionAccess.getMinionFaction().getID())) {
                debug("minion_respawn_reject player={} minion={} reason=entity_faction_mismatch type={} faction={}",
                        player.getGameProfile().getName(), entry.minionId(), entry.entityType(), entry.faction());
                return null;
            }

            CompoundTag snapshot = createRespawnSnapshot(entry, player);
            Set<String> removed = sanitizeRespawnSnapshot(snapshot);
            debug("respawn_snapshot_sanitize removed={}", removed);
            entity.load(snapshot);
            entity.setUUID(UUID.randomUUID());
            Vec3 spawnPos = findSafeRespawnPosition(player, entity);
            entity.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), player.getXRot());
            entity.setDeltaMovement(Vec3.ZERO);
            entity.fallDistance = 0.0F;
            entity.setRemainingFireTicks(0);

            if (entity instanceof VampireMinionEntity vampireMinion) {
                vampireMinion.setOwnerUUID(player.getUUID());
                vampireMinion.setCommandState(entry.commandState(), "packet_respawn_restore", false);
                vampireMinion.updateMinionAttributes(false);
                debug("respawn_restore_order owner=true attributes=true equipment=true inventory=true health=pending");
                restoreRespawnHealth(vampireMinion);
            } else if (entity instanceof HunterMinionEntity hunterMinion) {
                hunterMinion.setOwnerUUID(player.getUUID());
                hunterMinion.setCommandState(entry.commandState(), "packet_respawn_restore", false);
                hunterMinion.updateMinionAttributes(false);
                debug("respawn_restore_order owner=true attributes=true equipment=true inventory=true health=pending");
                restoreRespawnHealth(hunterMinion);
            }

            return entity;
        }

    private static @NotNull CompoundTag createRespawnSnapshot(@NotNull PlayerMinionStorage.MinionEntry entry, @NotNull ServerPlayer player) {
            CompoundTag snapshot = entry.respawnSnapshot() == null ? new CompoundTag() : entry.respawnSnapshot().copy();
            PlayerMinionStorage.projectCanonicalNameToSnapshot(entry, snapshot);
            debug("respawn_snapshot_keys entry={} keys={}", entry.minionId(), new java.util.TreeSet<>(snapshot.getAllKeys()));
            snapshot.putUUID("lord", player.getUUID());
            snapshot.putInt("command_state", entry.commandState().ordinal());
            snapshot.putBoolean("locked", entry.taskLocked());
            snapshot.putInt("minion_level", Math.max(0, entry.minionLevel()));
            return snapshot;
        }

    private static @NotNull Set<String> sanitizeRespawnSnapshot(@NotNull CompoundTag snapshot) {
            Set<String> removed = new LinkedHashSet<>();
            for (String key : RESPAWN_UNSAFE_SNAPSHOT_KEYS) {
                if (snapshot.contains(key)) {
                    snapshot.remove(key);
                    removed.add(key);
                }
            }
            if (snapshot.contains("health") && snapshot.getFloat("health") <= 0.0F) {
                snapshot.remove("health");
                removed.add("health");
            }
            return removed;
        }

    private static void restoreRespawnHealth(@NotNull LivingEntity entity) {
            debug("respawn_health_before entity={} health={} max={}", entity.getUUID(), entity.getHealth(), entity.getMaxHealth());
            entity.setHealth(Math.max(1.0F, entity.getMaxHealth()));
            entity.deathTime = 0;
            entity.hurtTime = 0;
            entity.hurtDuration = 0;
            entity.invulnerableTime = 20;
            entity.setAirSupply(entity.getMaxAirSupply());
            debug("respawn_health_after entity={} health={} max={}", entity.getUUID(), entity.getHealth(), entity.getMaxHealth());
        }

    private static @NotNull Vec3 findSafeRespawnPosition(@NotNull ServerPlayer player, @NotNull Entity entity) {
            Vec3 ownerPos = player.position();
            Level level = player.level();
            BlockPos ownerBlock = player.blockPosition();
            for (int radius = 0; radius <= 4; radius++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                            continue;
                        }
                        for (int dy = 1; dy >= -2; dy--) {
                            BlockPos candidate = ownerBlock.offset(dx, dy, dz);
                            Vec3 pos = Vec3.atBottomCenterOf(candidate);
                            AABB box = entity.getType().getDimensions().makeBoundingBox(pos.x, pos.y, pos.z);
                            if (level.noCollision(entity, box)) {
                                debug("respawn_safe_position owner={} chosen={} reason=no_collision", ownerPos, pos);
                                return pos;
                            }
                        }
                    }
                }
            }
            debug("respawn_safe_position owner={} chosen={} reason=fallback_owner", ownerPos, ownerPos);
            return ownerPos;
        }

    private static boolean isAliveAfterRespawnSpawn(@NotNull Entity entity) {
            if (entity instanceof LivingEntity living) {
                boolean alive = living.isAlive() && living.getHealth() > 0.0F && living.deathTime == 0 && !living.isRemoved();
                debug("respawn_alive_check_after_spawn entity={} alive={} health={} deathTime={}",
                        living.getUUID(), alive, living.getHealth(), living.deathTime);
                return alive;
            }
            debug("respawn_alive_check_after_spawn entity={} alive=false health=0 deathTime=-1", entity.getUUID());
            return false;
        }

    private static @Nullable Entity findLoadedEntityByUuid(@NotNull ServerPlayer player, @NotNull UUID entityUuid) {
            for (net.minecraft.server.level.ServerLevel level : player.server.getAllLevels()) {
                Entity entity = level.getEntity(entityUuid);
                if (entity != null) {
                    return entity;
                }
            }
            return null;
    }

    private static boolean printRecoveringMinions(@NotNull ServerPlayer player) {
        List<Component> recovering = PlayerMinionStorage.getOpt(player)
                .map(PlayerMinionStorage::getRecoveringMinionNames)
                .orElse(List.of());
        if (recovering.size() == 1) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion_is_still_recovering", recovering.get(0)), true);
            return true;
        }
        if (recovering.size() > 1) {
            player.displayClientMessage(Component.translatable("text.vampirism.n_minions_are_still_recovering", recovering.size()), true);
            return true;
        }
        return false;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundSelectMinionTaskPacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private record RespawnResult(int respawned, int deadReady, int recovering, int failures) {
        private static final RespawnResult EMPTY = new RespawnResult(0, 0, 0, 0);
    }
}
