package de.teamlapen.vampirism.entity.player.actions;

import com.google.common.collect.ImmutableList;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fabric action handler backed by {@link de.teamlapen.vampirism.api.VampirismRegistries#ACTIONS}.
 *
 * <p>This is intentionally smaller than the Forge handler because action events,
 * stats and permission integration are later gameplay phases, but the state model,
 * packet-facing validation and NBT/sync format match Forge's action timer keys.
 */
public class ActionHandler<T extends IFactionPlayer<T>> implements IActionHandler<T> {
    private static final Logger LOGGER = LogManager.getLogger(ActionHandler.class);
    private static final String KEY_SELECTED_ACTION = "selected_action";
    private static final String KEY_UNBOUNDED_ACTIONS = "actions_unbounded";
    public static final String ACTION_DEBUG_PREFIX = "[VAMPIRISM ACTION DEBUG]";
    private static final boolean ACTION_DEBUG = Boolean.getBoolean("vampirism.actionDebug");

    private final T player;
    private final List<IAction<T>> unlockedActions = new ArrayList<>();
    private final Map<ResourceLocation, Integer> cooldownTimers = new HashMap<>();
    private final Map<ResourceLocation, Integer> activeTimers = new HashMap<>();
    private final Map<ResourceLocation, Integer> expectedCooldownTimes = new HashMap<>();
    private final Map<ResourceLocation, Integer> expectedDurations = new HashMap<>();
    private final java.util.Set<ResourceLocation> unboundedActions = new java.util.HashSet<>();
    private @Nullable ResourceLocation selectedAction;
    private boolean dirty = false;

    public ActionHandler(@NotNull T player) {
        this.player = player;
    }

    @Override
    public void deactivateAllActions() {
        for (ResourceLocation id : new ArrayList<>(activeTimers.keySet())) {
            IAction<?> action = RegUtil.getAction(id);
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                deactivateAction(typed, false, true);
            }
        }
        activeTimers.clear();
        dirty = true;
    }

    @Override
    public void extendActionTimer(@NotNull ILastingAction<T> action, int duration) {
        ResourceLocation id = RegUtil.id(action);
        Integer active = activeTimers.get(id);
        if (active != null && active > 0) {
            activeTimers.put(id, active + duration);
            expectedDurations.put(id, expectedDurations.getOrDefault(id, active) + duration);
            dirty = true;
        }
    }

    @Override
    public @NotNull List<IAction<T>> getAvailableActions() {
        List<IAction<T>> actions = new ArrayList<>();
        for (IAction<T> action : unlockedActions) {
            if (action.canUse(player) == IAction.PERM.ALLOWED) {
                actions.add(action);
            }
        }
        return actions;
    }

    @Override
    public float getPercentageForAction(@NotNull IAction<T> action) {
        ResourceLocation id = RegUtil.id(action);
        Integer active = activeTimers.get(id);
        if (active != null) {
            int expected = Math.max(1, expectedDurations.getOrDefault(id, active));
            return active / (float) expected;
        }
        Integer cooldown = cooldownTimers.get(id);
        if (cooldown != null) {
            int expected = Math.max(1, expectedCooldownTimes.getOrDefault(id, cooldown));
            return -cooldown / (float) expected;
        }
        return 0F;
    }

    @Override
    public @NotNull ImmutableList<IAction<T>> getUnlockedActions() {
        return ImmutableList.copyOf(unlockedActions);
    }

    @Override
    public @Nullable IAction<T> getSelectedAction() {
        if (selectedAction == null) {
            return null;
        }
        IAction<?> action = RegUtil.getAction(selectedAction);
        if (action == null || !action.matchesFaction(player.getFaction())) {
            return null;
        }
        @SuppressWarnings("unchecked")
        IAction<T> typed = (IAction<T>) action;
        return isActionUnlocked(typed) ? typed : null;
    }

    @Override
    public void setSelectedAction(@Nullable IAction<T> action) {
        ResourceLocation id = null;
        if (action != null && action.matchesFaction(player.getFaction()) && isActionUnlocked(action)) {
            id = RegUtil.id(action);
        }
        if (!java.util.Objects.equals(selectedAction, id)) {
            selectedAction = id;
            dirty = true;
        }
    }

    @Override
    public boolean isActionActive(@NotNull ILastingAction<T> action) {
        return activeTimers.containsKey(RegUtil.id(action));
    }

    @Override
    public boolean isActionActive(ResourceLocation id) {
        return activeTimers.containsKey(id);
    }

    @Override
    public boolean isActionOnCooldown(IAction<T> action) {
        return cooldownTimers.containsKey(RegUtil.id(action));
    }

    @Override
    public boolean isActionUnlocked(IAction<T> action) {
        return unlockedActions.contains(action);
    }

    public void loadFromNbt(@NotNull CompoundTag nbt) {
        activeTimers.clear();
        cooldownTimers.clear();
        expectedCooldownTimes.clear();
        expectedDurations.clear();
        unboundedActions.clear();
        if (nbt.contains("actions_active")) loadTimerMapFromNBT(nbt.getCompound("actions_active"), activeTimers);
        if (nbt.contains(KEY_UNBOUNDED_ACTIONS)) loadActionSetFromNBT(nbt.getCompound(KEY_UNBOUNDED_ACTIONS), unboundedActions);
        unboundedActions.retainAll(activeTimers.keySet());
        if (nbt.contains("actions_cooldown")) loadTimerMapFromNBT(nbt.getCompound("actions_cooldown"), cooldownTimers);
        if (nbt.contains("actions_cooldown_expected")) loadTimerMapFromNBT(nbt.getCompound("actions_cooldown_expected"), expectedCooldownTimes);
        if (nbt.contains("actions_duration_expected")) loadTimerMapFromNBT(nbt.getCompound("actions_duration_expected"), expectedDurations);
        selectedAction = null;
        if (nbt.contains(KEY_SELECTED_ACTION)) {
            ResourceLocation id = ResourceLocation.tryParse(nbt.getString(KEY_SELECTED_ACTION));
            if (id != null && RegUtil.getAction(id) != null) {
                selectedAction = id;
            }
        }
    }

    public void readUpdateFromServer(@NotNull CompoundTag nbt) {
        String activeBefore = formatTimerMap(activeTimers);
        String cooldownBefore = formatTimerMap(cooldownTimers);
        String expectedDurationBefore = formatTimerMap(expectedDurations);
        String expectedCooldownBefore = formatTimerMap(expectedCooldownTimes);
        ResourceLocation selectedBefore = selectedAction;
        if (nbt.contains(KEY_UNBOUNDED_ACTIONS)) {
            unboundedActions.clear();
            loadActionSetFromNBT(nbt.getCompound(KEY_UNBOUNDED_ACTIONS), unboundedActions);
        } else {
            unboundedActions.clear();
        }
        if (ACTION_DEBUG) {
            LOGGER.info(
                    "{} side=CLIENT_SYNC event=read_start player={} keys={} actions_active={} actions_duration_expected={} actions_cooldown={} actions_cooldown_expected={} selected_before={} activeTimers_before={} expectedDurations_before={} cooldownTimers_before={} expectedCooldowns_before={}",
                    ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), nbt.getAllKeys(),
                    rawTag(nbt, "actions_active"), rawTag(nbt, "actions_duration_expected"), rawTag(nbt, "actions_cooldown"),
                    rawTag(nbt, "actions_cooldown_expected"), selectedBefore, activeBefore, expectedDurationBefore,
                    cooldownBefore, expectedCooldownBefore
            );
        }
        if (nbt.contains("actions_active")) {
            // Reconciliation removes already-present keys below. Never mutate the caller's
            // snapshot: reapplying a public sync must not toggle off an active action.
            CompoundTag active = nbt.getCompound("actions_active").copy();
            List<ResourceLocation> toRemove = new ArrayList<>();
            for (Map.Entry<ResourceLocation, Integer> clientActive : activeTimers.entrySet()) {
                String key = clientActive.getKey().toString();
                if (active.contains(key)) {
                    clientActive.setValue(active.getInt(key));
                    active.remove(key);
                } else {
                    toRemove.add(clientActive.getKey());
                }
            }
            for (ResourceLocation id : toRemove) {
                IAction<?> action = RegUtil.getAction(id);
                activeTimers.remove(id);
                expectedDurations.remove(id);
                if (action instanceof ILastingAction<?> lasting) {
                    @SuppressWarnings("unchecked")
                    ILastingAction<T> typed = (ILastingAction<T>) lasting;
                    typed.onDeactivated(player);
                    if (action instanceof BatVampireAction && player.getRepresentingPlayer().level().isClientSide()) {
                        BatVampireAction.scheduleDelayedClientRefresh(player.getRepresentingPlayer(), 2, "sync");
                    }
                }
                if (ACTION_DEBUG) {
                    LOGGER.info(
                            "{} side=CLIENT_SYNC event=server_removed_active player={} action_id={} activeTimers_after={} expectedDurations_after={}",
                            ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id,
                            formatTimerMap(activeTimers), formatTimerMap(expectedDurations)
                    );
                }
            }
            for (String key : active.getAllKeys()) {
                ResourceLocation id = new ResourceLocation(key);
                IAction<?> action = RegUtil.getAction(id);
                if (action instanceof ILastingAction<?> lasting) {
                    @SuppressWarnings("unchecked")
                    ILastingAction<T> typed = (ILastingAction<T>) lasting;
                    typed.onActivatedClient(player);
                    debugClientVisualHook(id, "onActivatedClient");
                    activeTimers.put(id, active.getInt(key));
                } else if (action == null) {
                    LOGGER.error("Action {} is not available client side", key);
                }
            }
        }
        if (nbt.contains("actions_cooldown")) {
            cooldownTimers.clear();
            loadTimerMapFromNBT(nbt.getCompound("actions_cooldown"), cooldownTimers);
        }
        if (nbt.contains("actions_cooldown_expected")) {
            expectedCooldownTimes.clear();
            loadTimerMapFromNBT(nbt.getCompound("actions_cooldown_expected"), expectedCooldownTimes);
        }
        if (nbt.contains("actions_duration_expected")) {
            expectedDurations.clear();
            loadTimerMapFromNBT(nbt.getCompound("actions_duration_expected"), expectedDurations);
        }
        unboundedActions.retainAll(activeTimers.keySet());
        if (nbt.contains(KEY_SELECTED_ACTION)) {
            ResourceLocation id = ResourceLocation.tryParse(nbt.getString(KEY_SELECTED_ACTION));
            selectedAction = id != null && RegUtil.getAction(id) != null ? id : null;
        }
        if (ACTION_DEBUG) {
            LOGGER.info(
                    "{} side=CLIENT_SYNC event=read_end player={} keys={} selected_before={} selected_after={} activeTimers_before={} activeTimers_after={} expectedDurations_before={} expectedDurations_after={} cooldownTimers_before={} cooldownTimers_after={} expectedCooldowns_before={} expectedCooldowns_after={}",
                    ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), nbt.getAllKeys(),
                    selectedBefore, selectedAction, activeBefore, formatTimerMap(activeTimers), expectedDurationBefore,
                    formatTimerMap(expectedDurations), cooldownBefore, formatTimerMap(cooldownTimers),
                    expectedCooldownBefore, formatTimerMap(expectedCooldownTimes)
            );
        }
    }

    public void reactivateActiveActions() {
        boolean migrated = false;
        for (ResourceLocation id : new ArrayList<>(activeTimers.keySet())) {
            IAction<?> action = RegUtil.getAction(id);
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                if (typed.hasInfiniteDuration(player)) {
                    migrated |= unboundedActions.add(id) || activeTimers.get(id) != 0 || expectedDurations.containsKey(id);
                    activeTimers.put(id, 0);
                    expectedDurations.remove(id);
                } else if (unboundedActions.remove(id)) {
                    int duration = Math.max(1, typed.getDuration(player));
                    activeTimers.put(id, duration);
                    expectedDurations.put(id, duration);
                    migrated = true;
                }
                typed.onReActivated(player);
            }
        }
        if (migrated) dirty = true;
    }

    @Override
    public void relockActions(@NotNull Collection<IAction<T>> actions) {
        unlockedActions.removeAll(actions);
        for (IAction<T> action : actions) {
            if (action instanceof ILastingAction<T> lasting) {
                deactivateAction(lasting);
            }
        }
        if (getSelectedAction() == null) {
            selectedAction = null;
        }
        dirty = true;
    }

    @Override
    public void resetTimers() {
        deactivateAllActions();
        unboundedActions.clear();
        cooldownTimers.clear();
        expectedCooldownTimes.clear();
        expectedDurations.clear();
        selectedAction = null;
        dirty = true;
    }

    @Override
    public void resetTimer(@NotNull IAction<T> action) {
        ResourceLocation id = RegUtil.id(action);
        if (action instanceof ILastingAction<T> lasting) {
            deactivateAction(lasting, true, false);
        }
        cooldownTimers.remove(id);
        expectedCooldownTimes.remove(id);
        dirty = true;
    }

    public void saveToNbt(@NotNull CompoundTag nbt) {
        nbt.put("actions_active", writeTimersToNBT(activeTimers));
        nbt.put("actions_cooldown", writeTimersToNBT(cooldownTimers));
        nbt.put("actions_cooldown_expected", writeTimersToNBT(expectedCooldownTimes));
        nbt.put("actions_duration_expected", writeTimersToNBT(expectedDurations));
        nbt.put(KEY_UNBOUNDED_ACTIONS, writeActionSetToNBT(unboundedActions));
        if (selectedAction != null) {
            nbt.putString(KEY_SELECTED_ACTION, selectedAction.toString());
        } else {
            nbt.remove(KEY_SELECTED_ACTION);
        }
        if (ACTION_DEBUG && !player.isRemote()) {
            LOGGER.info(
                    "{} side=SERVER_AUTH event=sync_write player={} keys={} actions_active={} actions_duration_expected={} actions_cooldown={} actions_cooldown_expected={} selected_action={}",
                    ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), nbt.getAllKeys(),
                    rawTag(nbt, "actions_active"), rawTag(nbt, "actions_duration_expected"), rawTag(nbt, "actions_cooldown"),
                    rawTag(nbt, "actions_cooldown_expected"), selectedAction
            );
        }
    }

    @Override
    public IAction.PERM toggleAction(@NotNull IAction<T> action, IAction.ActivationContext context) {
        ResourceLocation id = RegUtil.id(action);
        String activeBefore = formatTimerMap(activeTimers);
        String expectedDurationBefore = formatTimerMap(expectedDurations);
        String cooldownBefore = formatTimerMap(cooldownTimers);
        String expectedCooldownBefore = formatTimerMap(expectedCooldownTimes);
        boolean lastingAction = action instanceof ILastingAction<?>;
        if (!action.matchesFaction(player.getFaction())) {
            debugServerActivation(action, id, lastingAction, "FACTION_MISMATCH", activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
            return IAction.PERM.DISALLOWED;
        }
        if (activeTimers.containsKey(id)) {
            if (action instanceof ILastingAction<T> lasting) {
                deactivateAction(lasting);
                debugServerActivation(action, id, true, "ACTIVE_TOGGLE_DEACTIVATE", activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, cooldownTimers.containsKey(id));
                return IAction.PERM.ALLOWED;
            }
            debugServerActivation(action, id, lastingAction, "ACTIVE_NON_LASTING", activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
            return IAction.PERM.DISALLOWED;
        } else if (cooldownTimers.containsKey(id)) {
            debugServerActivation(action, id, lastingAction, IAction.PERM.COOLDOWN.name(), activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
            return IAction.PERM.COOLDOWN;
        } else {
            if (player.getRepresentingPlayer().isSpectator()) {
                debugServerActivation(action, id, lastingAction, "SPECTATOR", activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
                return IAction.PERM.DISALLOWED;
            }
            if (!isActionUnlocked(action)) {
                debugServerActivation(action, id, lastingAction, IAction.PERM.NOT_UNLOCKED.name(), activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
                return IAction.PERM.NOT_UNLOCKED;
            }

            IAction.PERM allowed = action.canUse(player);
            if (allowed != IAction.PERM.ALLOWED) {
                debugServerActivation(action, id, lastingAction, allowed.name(), activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
                return allowed;
            }
            boolean cooldownStartedImmediately = false;
            if (action.onActivated(player, context)) {
                int cooldown = normalizedCooldown(action);
                expectedCooldownTimes.put(id, cooldown);
                if (action instanceof ILastingAction<T> lasting) {
                    if (lasting.hasInfiniteDuration(player)) {
                        activeTimers.put(id, 0);
                        unboundedActions.add(id);
                        expectedDurations.remove(id);
                    } else {
                        int duration = Math.max(1, lasting.getDuration(player));
                        activeTimers.put(id, duration);
                        unboundedActions.remove(id);
                        expectedDurations.put(id, duration);
                    }
                } else {
                    cooldownTimers.put(id, cooldown);
                    cooldownStartedImmediately = true;
                }
                dirty = true;
                if (ACTION_DEBUG) {
                    LOGGER.info(
                            "{} side=SERVER_AUTH event=action_activated player={} action_id={} action_class={} is_lasting={} canUse={} activeTimers_before={} activeTimers_after={} expectedDurations_before={} expectedDurations_after={} cooldownTimers_before={} cooldownTimers_after={} expectedCooldowns_before={} expectedCooldowns_after={} cooldown_started_immediately={} thread={}",
                            ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id,
                            action.getClass().getName(), lastingAction, allowed, activeBefore, formatTimerMap(activeTimers),
                            expectedDurationBefore, formatTimerMap(expectedDurations), cooldownBefore, formatTimerMap(cooldownTimers),
                            expectedCooldownBefore, formatTimerMap(expectedCooldownTimes), cooldownStartedImmediately,
                            Thread.currentThread().getName()
                    );
                }
            } else {
                debugServerActivation(action, id, lastingAction, "ALLOWED_BUT_ACTIVATE_FALSE", activeBefore, expectedDurationBefore, cooldownBefore, expectedCooldownBefore, false);
            }
            return IAction.PERM.ALLOWED;
        }
    }

    @Override
    public void deactivateAction(@NotNull ILastingAction<T> action) {
        deactivateAction(action, false, false);
    }

    public void deactivateAction(@NotNull ILastingAction<T> action, boolean ignoreCooldown) {
        deactivateAction(action, ignoreCooldown, false);
    }

    public void deactivateAction(@NotNull ILastingAction<T> action, boolean ignoreCooldown, boolean fullCooldown) {
        if (player.isRemote()) {
            if (ACTION_DEBUG) {
                LOGGER.warn(
                        "{} side=CLIENT_VISUAL_HOOK event=blocked_authoritative_deactivate player={} action_id={} thread={} activeTimers={} cooldownTimers={}",
                        ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(action),
                        Thread.currentThread().getName(), formatTimerMap(activeTimers), formatTimerMap(cooldownTimers)
                );
            }
            return;
        }
        ResourceLocation id = RegUtil.id(action);
        if (!activeTimers.containsKey(id)) return;
        int cooldown = expectedCooldownTimes.getOrDefault(id, normalizedCooldown(action));
        int leftTime = activeTimers.getOrDefault(id, 0);
        int duration = Math.max(1, expectedDurations.getOrDefault(id, leftTime));
        if (!ignoreCooldown) {
            int appliedCooldown = fullCooldown ? cooldown
                    : cooldown - (int) (cooldown * (leftTime / (float) duration / 2F));
            if (appliedCooldown > 0) {
                cooldownTimers.put(id, appliedCooldown);
            } else {
                cooldownTimers.remove(id);
                expectedCooldownTimes.remove(id);
            }
            if (fullCooldown && cooldown > 0) {
                expectedCooldownTimes.put(id, cooldown);
            }
        }
        activeTimers.remove(id);
        unboundedActions.remove(id);
        expectedDurations.remove(id);
        action.onDeactivated(player);
        dirty = true;
        if (ACTION_DEBUG) {
            LOGGER.info(
                    "{} side=SERVER_AUTH event=deactivate player={} action_id={} activeTimers_after={} cooldownTimers_after={} expectedDurations_after={} expectedCooldowns_after={}",
                    ACTION_DEBUG_PREFIX,
                    player.getRepresentingPlayer().getGameProfile().getName(), id, formatTimerMap(activeTimers),
                    formatTimerMap(cooldownTimers), formatTimerMap(expectedDurations), formatTimerMap(expectedCooldownTimes)
            );
        }
    }

    @Override
    public void unlockActions(@NotNull Collection<IAction<T>> actions) {
        for (IAction<T> action : actions) {
            if (!RegUtil.has(action)) {
                throw new ActionNotRegisteredException(action);
            }
            if (action.matchesFaction(player.getFaction()) && !unlockedActions.contains(action)) {
                unlockedActions.add(action);
            }
        }
        dirty = true;
    }

    public boolean updateActions() {
        if (player.isRemote()) {
            updateActionsClient();
            return false;
        }
        return updateActionsServer();
    }

    public boolean updateActionsServer() {
        if (player.isRemote()) {
            tickClientDisplayTimers();
            return false;
        }
        tickCooldowns();
        List<ResourceLocation> toDeactivate = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> entry : activeTimers.entrySet()) {
            ResourceLocation id = entry.getKey();
            int activeBefore = entry.getValue();
            int newTimer = entry.getValue() - 1;
            boolean unbounded = unboundedActions.contains(id);
            boolean onUpdateResult = false;
            if (!unbounded && newTimer == 0) {
                toDeactivate.add(entry.getKey());
                debugActionTick(id, activeBefore, newTimer, onUpdateResult, true, false, 0);
                continue;
            }
            IAction<?> action = RegUtil.getAction(entry.getKey());
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                onUpdateResult = typed.onUpdate(player);
                if (onUpdateResult) {
                    entry.setValue(1);
                    if (unbounded) toDeactivate.add(id);
                } else if (!unbounded) {
                    entry.setValue(newTimer);
                }
                debugActionTick(id, activeBefore, entry.getValue(), onUpdateResult, false, false, 0);
            }
        }
        for (ResourceLocation id : toDeactivate) {
            IAction<?> action = RegUtil.getAction(id);
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                deactivateAction(typed, true);
                int cooldown = expectedCooldownTimes.getOrDefault(id, normalizedCooldown(typed));
                if (cooldown > 0) {
                    cooldownTimers.put(id, cooldown);
                } else {
                    cooldownTimers.remove(id);
                    expectedCooldownTimes.remove(id);
                }
                dirty = true;
                debugActionTick(id, 0, 0, false, true, true, cooldown);
            } else {
                activeTimers.remove(id);
                dirty = true;
            }
        }
        boolean wasDirty = dirty;
        dirty = false;
        return wasDirty;
    }

    public void tickClientDisplayTimers() {
        if (!player.isRemote()) {
            return;
        }
        String activeBefore = formatTimerMap(activeTimers);
        String cooldownBefore = formatTimerMap(cooldownTimers);
        boolean changed = tickDisplayMap(activeTimers) | tickDisplayMap(cooldownTimers);
        if (ACTION_DEBUG && changed) {
            LOGGER.info(
                    "{} side=CLIENT_DISPLAY_TICK player={} activeTimers_before={} activeTimers_after={} cooldownTimers_before={} cooldownTimers_after={} selected={}",
                    ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(),
                    activeBefore, formatTimerMap(activeTimers), cooldownBefore, formatTimerMap(cooldownTimers), selectedAction
            );
        }
    }

    public void writeUpdateForClient(@NotNull CompoundTag nbt) {
        saveToNbt(nbt);
    }

    /** Writes only the active-action presentation needed by tracking clients. */
    public void writePublicUpdate(@NotNull CompoundTag nbt) {
        nbt.put("actions_active", writeTimersToNBT(activeTimers));
        Map<ResourceLocation, Integer> publicDurations = new HashMap<>();
        for (ResourceLocation id : activeTimers.keySet()) {
            Integer duration = expectedDurations.get(id);
            if (duration != null) publicDurations.put(id, duration);
        }
        nbt.put("actions_duration_expected", writeTimersToNBT(publicDurations));
        java.util.Set<ResourceLocation> publicUnbounded = new java.util.HashSet<>(unboundedActions);
        publicUnbounded.retainAll(activeTimers.keySet());
        // Keep the established observer projection byte/schema-minimal for ordinary actions.
        // The extra marker is sent only while an actual public action needs unbounded presentation.
        if (!publicUnbounded.isEmpty()) {
            nbt.put(KEY_UNBOUNDED_ACTIONS, writeActionSetToNBT(publicUnbounded));
        }
    }

    /** Applies a complete public active-action snapshot and drops observer-side private timers. */
    public void readPublicUpdate(@NotNull CompoundTag nbt) {
        CompoundTag publicUpdate = new CompoundTag();
        publicUpdate.put("actions_active", nbt.getCompound("actions_active"));
        publicUpdate.put("actions_duration_expected", nbt.getCompound("actions_duration_expected"));
        publicUpdate.put(KEY_UNBOUNDED_ACTIONS, nbt.getCompound(KEY_UNBOUNDED_ACTIONS));
        publicUpdate.put("actions_cooldown", new CompoundTag());
        publicUpdate.put("actions_cooldown_expected", new CompoundTag());
        publicUpdate.putString(KEY_SELECTED_ACTION, "");
        readUpdateFromServer(publicUpdate);
        cooldownTimers.clear();
        expectedCooldownTimes.clear();
        selectedAction = null;
    }

    private void tickCooldowns() {
        Iterator<Map.Entry<ResourceLocation, Integer>> iterator = cooldownTimers.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<ResourceLocation, Integer> entry = iterator.next();
            int next = entry.getValue() - 1;
            if (next <= 0) {
                expectedCooldownTimes.remove(entry.getKey());
                iterator.remove();
                dirty = true;
            } else {
                entry.setValue(next);
            }
        }
    }

    private void updateActionsClient() {
        tickDisplayMap(cooldownTimers);
        List<ResourceLocation> toDeactivate = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> entry : activeTimers.entrySet()) {
            ResourceLocation id = entry.getKey();
            int activeBefore = entry.getValue();
            int newTimer = activeBefore - 1;
            boolean unbounded = unboundedActions.contains(id);
            IAction<?> action = RegUtil.getAction(id);
            boolean onUpdateResult = false;
            if (!unbounded && newTimer <= 0) {
                toDeactivate.add(id);
                continue;
            }
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                onUpdateResult = typed.onUpdate(player);
                if (onUpdateResult) {
                    entry.setValue(1);
                    if (unbounded) toDeactivate.add(id);
                } else if (!unbounded) {
                    entry.setValue(newTimer);
                }
            } else {
                entry.setValue(newTimer);
            }
            if (ACTION_DEBUG) {
                LOGGER.info(
                        "{} side=CLIENT_VISUAL_HOOK event=action_tick player={} action_id={} active_timer_before={} active_timer_after={} onUpdate_result={} thread={}",
                        ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id,
                        activeBefore, entry.getValue(), onUpdateResult, Thread.currentThread().getName()
                );
            }
        }
        for (ResourceLocation id : toDeactivate) {
            IAction<?> action = RegUtil.getAction(id);
            activeTimers.remove(id);
            expectedDurations.remove(id);
            unboundedActions.remove(id);
            if (action instanceof ILastingAction<?> lasting) {
                @SuppressWarnings("unchecked")
                ILastingAction<T> typed = (ILastingAction<T>) lasting;
                typed.onDeactivated(player);
            }
            if (ACTION_DEBUG) {
                LOGGER.info(
                        "{} side=CLIENT_VISUAL_HOOK event=action_deactivated player={} action_id={} activeTimers_after={} expectedDurations_after={}",
                        ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id,
                        formatTimerMap(activeTimers), formatTimerMap(expectedDurations)
                );
            }
        }
    }

    private boolean tickDisplayMap(@NotNull Map<ResourceLocation, Integer> map) {
        boolean changed = false;
        for (Map.Entry<ResourceLocation, Integer> entry : map.entrySet()) {
            int current = entry.getValue();
            if (current > 1) {
                entry.setValue(current - 1);
                changed = true;
            }
        }
        return changed;
    }

    private void loadTimerMapFromNBT(@NotNull CompoundTag nbt, @NotNull Map<ResourceLocation, Integer> map) {
        for (String key : nbt.getAllKeys()) {
            ResourceLocation id = new ResourceLocation(key);
            if (RegUtil.getAction(id) == null) {
                LOGGER.warn("Did not find action with key {}", key);
            } else {
                map.put(id, nbt.getInt(key));
            }
        }
    }

    private void loadActionSetFromNBT(@NotNull CompoundTag nbt, @NotNull java.util.Set<ResourceLocation> set) {
        for (String key : nbt.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && nbt.getBoolean(key) && RegUtil.getAction(id) instanceof ILastingAction<?>) {
                set.add(id);
            }
        }
    }

    private static CompoundTag writeActionSetToNBT(@NotNull java.util.Set<ResourceLocation> set) {
        CompoundTag nbt = new CompoundTag();
        for (ResourceLocation id : set) nbt.putBoolean(id.toString(), true);
        return nbt;
    }

    private int normalizedCooldown(IAction<T> action) {
        int cooldown = action.getCooldown(player);
        return cooldown <= 0 && action.permitsZeroCooldown(player) ? 0 : Math.max(1, cooldown);
    }

    private @NotNull CompoundTag writeTimersToNBT(@NotNull Map<ResourceLocation, Integer> map) {
        CompoundTag nbt = new CompoundTag();
        map.forEach((id, value) -> nbt.putInt(id.toString(), value));
        return nbt;
    }

    public static boolean isActionDebugEnabled() {
        return ACTION_DEBUG;
    }

    public static @NotNull String debugPrefix() {
        return ACTION_DEBUG_PREFIX;
    }

    private void debugServerActivation(@NotNull IAction<T> action, @NotNull ResourceLocation id, boolean lastingAction, @NotNull String canUseResult,
                                       @NotNull String activeBefore, @NotNull String expectedDurationBefore,
                                       @NotNull String cooldownBefore, @NotNull String expectedCooldownBefore,
                                       boolean cooldownStartedImmediately) {
        if (!ACTION_DEBUG || player.isRemote()) {
            return;
        }
        LOGGER.info(
                "{} side=SERVER_AUTH event=action_toggle player={} action_id={} action_class={} is_lasting={} canUse={} activeTimers_before={} activeTimers_after={} expectedDurations_before={} expectedDurations_after={} cooldownTimers_before={} cooldownTimers_after={} expectedCooldowns_before={} expectedCooldowns_after={} cooldown_started_immediately={} thread={}",
                ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id, action.getClass().getName(),
                lastingAction, canUseResult, activeBefore, formatTimerMap(activeTimers), expectedDurationBefore,
                formatTimerMap(expectedDurations), cooldownBefore, formatTimerMap(cooldownTimers), expectedCooldownBefore,
                formatTimerMap(expectedCooldownTimes), cooldownStartedImmediately, Thread.currentThread().getName()
        );
    }

    private void debugActionTick(@NotNull ResourceLocation id, int activeBefore, int activeAfter, boolean onUpdateResult,
                                 boolean ended, boolean cooldownStarted, int cooldownDuration) {
        if (!ACTION_DEBUG || player.isRemote()) {
            return;
        }
        LOGGER.info(
                "{} side=SERVER_AUTH event=action_tick player={} action_id={} active_timer_before={} active_timer_after={} onUpdate_result={} action_ended={} cooldown_started={} cooldown_duration_inserted={} thread={}",
                ACTION_DEBUG_PREFIX, player.getRepresentingPlayer().getGameProfile().getName(), id, activeBefore,
                activeAfter, onUpdateResult, ended, cooldownStarted, cooldownDuration, Thread.currentThread().getName()
        );
    }

    private void debugClientVisualHook(@NotNull ResourceLocation id, @NotNull String hook) {
        if (!ACTION_DEBUG || !player.isRemote()) {
            return;
        }
        LOGGER.info(
                "{} side=CLIENT_VISUAL_HOOK event={} player={} action_id={} thread={}",
                ACTION_DEBUG_PREFIX, hook, player.getRepresentingPlayer().getGameProfile().getName(), id,
                Thread.currentThread().getName()
        );
    }

    private static @NotNull String rawTag(@NotNull CompoundTag nbt, @NotNull String key) {
        return nbt.contains(key) ? nbt.getCompound(key).toString() : "<missing>";
    }

    private static String formatTimerMap(@NotNull Map<ResourceLocation, Integer> map) {
        if (map.isEmpty()) {
            return "{}";
        }
        StringBuilder builder = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<ResourceLocation, Integer> entry : map.entrySet()) {
            if (!first) {
                builder.append(", ");
            }
            builder.append(entry.getKey()).append("=").append(entry.getValue());
            first = false;
        }
        return builder.append("}").toString();
    }

    public static class ActionNotRegisteredException extends RuntimeException {
        public ActionNotRegisteredException(@NotNull IAction<?> action) {
            super("Action " + action + " is not registered. You cannot use it otherwise");
        }
    }

    public static class ActivationContext implements IAction.ActivationContext {
        private final @Nullable Entity entity;
        private final @Nullable BlockPos blockPos;

        public ActivationContext(@Nullable Entity entity) {
            this.entity = entity;
            this.blockPos = null;
        }

        public ActivationContext(@Nullable BlockPos blockPos) {
            this.entity = null;
            this.blockPos = blockPos;
        }

        public ActivationContext() {
            this.entity = null;
            this.blockPos = null;
        }

        @Override
        public @NotNull Optional<BlockPos> targetBlock() {
            return Optional.ofNullable(blockPos);
        }

        @Override
        public @NotNull Optional<Entity> targetEntity() {
            return Optional.ofNullable(entity);
        }
    }
}
