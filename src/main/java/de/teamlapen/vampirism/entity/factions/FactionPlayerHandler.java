package de.teamlapen.vampirism.entity.factions;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.*;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.advancements.trigger.FactionCriterionTrigger;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.util.RegUtil;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.world.VillageCaptureLifecycle;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.player.PlayerComponentSyncPayload;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Fabric CCA component attached to all Player entities.
 *
 * Replaces Forge capability FACTION_HANDLER_PLAYER / REFERENCE.FACTION_PLAYER_HANDLER_KEY.
 *
 * NBT keys preserved from Forge:
 *   "faction"     — ResourceLocation string of current faction
 *   "level"       — int, current faction level
 *   "lord_level"  — int, current lord level
 *   "title_gender" — boolean, use female title
 *   "bound_actions" — compound, key-to-action bindings
 *
 * TODO Phase 5 full: implement all faction logic, sync, lord tasks.
 */
public class FactionPlayerHandler implements IFactionPlayerHandler, AutoSyncedComponent {

    private static final Logger LOGGER = LogManager.getLogger(FactionPlayerHandler.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final boolean RESPAWN_DEBUG = Boolean.getBoolean("vampirism.respawnDebug");
    private static final boolean PLAYERDATA_DEBUG = Boolean.getBoolean("vampirism.playerDataDebug")
            || Boolean.getBoolean("vampirism.playerdataHardeningDebug");

    private static final String KEY_FACTION = "faction";
    private static final String KEY_LEVEL = "level";
    private static final String KEY_LORD_LEVEL = "lord_level";
    private static final String KEY_TITLE_GENDER = "title_gender";
    private static final String KEY_BOUND_ACTIONS = "bound_actions";

    private final Player player;
    private final Map<Integer, IAction<?>> boundActions = new HashMap<>();

    @Nullable
    private IPlayableFaction<?> currentFaction = null;
    private int currentLevel = 0;
    private int currentLordLevel = 0;
    @Nullable
    private Boolean titleGender = null;

    public FactionPlayerHandler(Player player) {
        this.player = player;
    }

    public static @NotNull Optional<FactionPlayerHandler> getOpt(@NotNull Player player) {
        return VampirismComponentKeys.FACTION_HANDLER.maybeGet(player)
                .filter(FactionPlayerHandler.class::isInstance)
                .map(FactionPlayerHandler.class::cast);
    }

    public static @NotNull Optional<? extends IFactionPlayer<?>> getCurrentFactionPlayer(@NotNull Player player) {
        return getOpt(player).flatMap(FactionPlayerHandler::getCurrentFactionPlayer);
    }

    public static void syncFactionPlayerComponent(@NotNull IFactionPlayer<?> factionPlayer) {
        Player player = factionPlayer.getRepresentingPlayer();
        if (factionPlayer instanceof IVampirePlayer) {
            if (factionPlayer instanceof de.teamlapen.vampirism.entity.player.vampire.VampirePlayer vampirePlayer) {
                vampirePlayer.syncOwnerState();
            }
        } else if (factionPlayer instanceof IHunterPlayer) {
            if (factionPlayer instanceof de.teamlapen.vampirism.entity.player.hunter.HunterPlayer hunterPlayer) {
                hunterPlayer.syncOwnerState();
            }
        }
    }

    // ─── ILordPlayer ────────────────────────────────────────────────────────────

    @Override
    public @Nullable IPlayableFaction<?> getLordFaction() {
        return currentLordLevel > 0 ? currentFaction : null;
    }

    @Override
    public int getLordLevel() {
        return currentLordLevel;
    }

    @Override
    public @Nullable Component getLordTitle() {
        if (currentLordLevel == 0 || currentFaction == null) return null;
        return currentFaction.getLordTitle(currentLordLevel, Boolean.TRUE.equals(titleGender));
    }

    @Override
    public @NotNull Player getPlayer() {
        return player;
    }

    @Override
    public boolean useFemaleLordTitle() {
        return Boolean.TRUE.equals(titleGender);
    }

    public int getMaxMinions() {
        return Math.max(0, currentLordLevel * VampirismConfig.BALANCE.miMinionPerLordLevel.get());
    }

    /**
     * Sets the title gender for lord titles (Baron/Baroness).
     * @param female true for female title (Baroness), false for male title (Baron)
     * @return true if the value was changed
     */
    public boolean setTitleGender(boolean female) {
        if (titleGender == null || female != this.titleGender) {
            this.titleGender = female;
            if (!player.level().isClientSide()) {
                syncToClients();
            }
        }
        this.titleGender = female;
        return true;
    }

    // ─── IFactionPlayerHandler ───────────────────────────────────────────────────

    @Override
    public boolean canJoin(IPlayableFaction<?> faction) {
        return currentFaction == null;
    }

    @Override
    public boolean canLeaveFaction() {
        if (currentFaction == null) return true;
        return getCurrentFactionPlayer().map(IFactionPlayer::canLeaveFaction).orElse(true);
    }

    @Override
    public @Nullable IPlayableFaction<?> getCurrentFaction() {
        return currentFaction;
    }

    @Override
    public @NotNull Optional<? extends IFactionPlayer<?>> getCurrentFactionPlayer() {
        if (currentFaction == null) return Optional.empty();
        return currentFaction.getPlayerCapability(player);
    }

    @Override
    public int getCurrentLevel() {
        return currentLevel;
    }

    @Override
    public int getCurrentLevel(IPlayableFaction<?> f) {
        return f.equals(currentFaction) ? currentLevel : 0;
    }

    @Override
    public float getCurrentLevelRelative() {
        if (currentFaction == null || currentLevel == 0) return 0f;
        int max = currentFaction.getHighestReachableLevel();
        return max == 0 ? 0f : (float) currentLevel / max;
    }

    @Override
    public boolean isInFaction(IFaction<?> f) {
        return f.equals(currentFaction);
    }

    @Override
    public void joinFaction(@NotNull IPlayableFaction<?> faction) {
        if (!canJoin(faction)) return;
        setFactionAndLevel(faction, 1);
    }

    @Nullable
    public IAction<?> getBoundAction(int id) {
        return boundActions.get(id);
    }

    @Override
    public boolean onEntityAttacked(DamageSource src, float amt) {
        if (!VampirismConfig.SERVER.pvpOnlyBetweenFactions.get() || !(src.getEntity() instanceof Player attacker)) {
            return true;
        }

        IPlayableFaction<?> attackerFaction = getOpt(attacker)
                .map(FactionPlayerHandler::getCurrentFaction)
                .orElse(null);
        if (currentFaction == null || attackerFaction == null) {
            return VampirismConfig.SERVER.pvpOnlyBetweenFactionsIncludeHumans.get();
        }
        return !currentFaction.equals(attackerFaction);
    }

    @Override
    public boolean setFactionAndLevel(@Nullable IPlayableFaction<?> faction, int level) {
        IPlayableFaction<?> old = currentFaction;
        int oldLevel = currentLevel;
        int newLordLevel = currentLordLevel;
        if (currentFaction != null && (!currentFaction.equals(faction) || level == 0) && !canLeaveFaction()) {
            LOGGER.info("Cannot leave faction {}, it is prevented by the faction player", currentFaction.getID());
            return false;
        }
        if (faction != null && (level < 0 || level > faction.getHighestReachableLevel())) {
            LOGGER.warn("Level {} in faction {} cannot be reached", level, faction.getID());
            return false;
        }
        IPlayableFaction<?> targetFactionForCleanup = level == 0 ? null : faction;
        if (player instanceof ServerPlayer serverPlayer && (old != null || targetFactionForCleanup != null) && !Objects.equals(old, targetFactionForCleanup)) {
            VillageCaptureLifecycle.onFactionChange(serverPlayer, old, targetFactionForCleanup);
        }
        String taskAction = "none";
        if (!Objects.equals(old, faction)) {
            if (old != null) {
                old.getPlayerCapability(player).ifPresent(factionPlayer -> factionPlayer.getTaskManager().reset());
                taskAction = "reset";
            } else if (faction != null) {
                faction.getPlayerCapability(player).ifPresent(factionPlayer -> factionPlayer.getTaskManager().reset());
                taskAction = "init";
            }
        }
        if (level == 0) {
            faction = null;
        }
        currentFaction = faction;
        currentLevel = faction == null ? 0 : level;
        if (!Objects.equals(old, faction)) {
            reconcileMinionCapacity("faction_changed");
        }
        if (faction == null) {
            newLordLevel = 0;
        } else if (!faction.equals(old) || currentLevel != faction.getHighestReachableLevel()) {
            newLordLevel = 0;
        }
        if (currentLordLevel != newLordLevel) {
            setLordLevel(newLordLevel);
        }
        if (Boolean.getBoolean("vampirism.playerDataDebug") || Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
            LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_faction_transition_fix oldFaction={} newFaction={} oldLevel={} newLevel={} taskAction={} result={}",
                    old != null ? old.getID() : "null",
                    faction != null ? faction.getID() : "null",
                    oldLevel,
                    currentLevel,
                    taskAction,
                    "ok");
        }
        notifyFaction(old, oldLevel);
        if (!Objects.equals(old, currentFaction)) {
            syncToClients();
        } else {
            syncOwnerOnly();
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (!Objects.equals(old, currentFaction)) {
                ModAdvancements.TRIGGER_FACTION.revokeAll(serverPlayer);
                ModAdvancements.revoke(ModAdvancements.TRIGGER_MOTHER_WIN.getId(), serverPlayer);
            } else if (oldLevel > currentLevel) {
                ModAdvancements.TRIGGER_FACTION.revokeLevel(serverPlayer, currentFaction,
                        FactionCriterionTrigger.Type.LEVEL, currentLevel);
            }
            ModAdvancements.TRIGGER_FACTION.trigger(serverPlayer, currentFaction, currentLevel, currentLordLevel);
        }
        return true;
    }

    @Override
    public boolean setFactionLevel(@NotNull IPlayableFaction<?> faction, int level) {
        return faction.equals(currentFaction) && setFactionAndLevel(faction, level);
    }

    @Override
    public boolean setLordLevel(int level) {
        if (currentFaction == null) {
            if (level == 0) {
                int old = currentLordLevel;
                currentLordLevel = 0;
                reconcileMinionCapacity("lord_level_cleared_no_faction");
                syncOwnerOnly();
                if (player instanceof ServerPlayer serverPlayer) {
                    if (currentLordLevel < old) {
                        ModAdvancements.TRIGGER_FACTION.revokeLevel(serverPlayer, null,
                                FactionCriterionTrigger.Type.LORD, currentLordLevel);
                    }
                    ModAdvancements.TRIGGER_FACTION.trigger(serverPlayer, null, currentLevel, currentLordLevel);
                }
                lordDebug("setLordLevel cleared player={} old={} new=0 reason=no_faction", player.getGameProfile().getName(), old);
                return true;
            } else {
                lordDebug("setLordLevel rejected player={} target={} reason=no_faction", player.getGameProfile().getName(), level);
                return false;
            }
        }
        if (level > 0 && currentLevel < currentFaction.getHighestReachableLevel()) {
            lordDebug("setLordLevel rejected player={} faction={} factionLevel={} target={} reason=faction_level_too_low required={}",
                    player.getGameProfile().getName(), currentFaction.getID(), currentLevel, level, currentFaction.getHighestReachableLevel());
            return false;
        }
        if (level > currentFaction.getHighestLordLevel()) {
            lordDebug("setLordLevel rejected player={} faction={} target={} reason=lord_level_too_high max={}",
                    player.getGameProfile().getName(), currentFaction.getID(), level, currentFaction.getHighestLordLevel());
            return false;
        }
        int old = currentLordLevel;
        currentLordLevel = level;
        reconcileMinionCapacity("lord_level_changed");
        getCurrentFactionPlayer().ifPresent(factionPlayer -> {
            int pointsToAdd = (int) ((currentLordLevel - old) * VampirismConfig.BALANCE.skillPointsPerLordLevel.get());
            if (pointsToAdd != 0) {
                factionPlayer.getSkillHandler().addSkillPoints(pointsToAdd);
            }
            if (currentLordLevel > 0) {
                factionPlayer.getSkillHandler().enableRootSkills();
            }
            syncFactionPlayerComponent(factionPlayer);
            lordDebug("lord skill points updated player={} faction={} oldLord={} newLord={} added={} maxPoints={} leftPoints={}",
                    player.getGameProfile().getName(), currentFaction.getID(), old, currentLordLevel, pointsToAdd,
                    factionPlayer.getSkillHandler().getMaxSkillPoints(), factionPlayer.getSkillHandler().getLeftSkillPoints());
        });
        syncOwnerOnly();
        if (player instanceof ServerPlayer serverPlayer) {
            if (currentLordLevel < old) {
                ModAdvancements.TRIGGER_FACTION.revokeLevel(serverPlayer, currentFaction,
                        FactionCriterionTrigger.Type.LORD, currentLordLevel);
            }
            ModAdvancements.TRIGGER_FACTION.trigger(serverPlayer, currentFaction, currentLevel, currentLordLevel);
        }
        lordDebug("setLordLevel success player={} faction={} old={} new={} factionLevel={}",
                player.getGameProfile().getName(), currentFaction.getID(), old, currentLordLevel, currentLevel);
        return true;
    }

    private void reconcileMinionCapacity(@NotNull String reason) {
        if (player instanceof ServerPlayer) {
            PlayerMinionStorage.getOpt(player).ifPresent(storage ->
                    storage.reconcileCapacity(currentFaction, getMaxMinions(), reason));
        }
    }

    public void setBoundAction(int id, @Nullable IAction<?> boundAction, boolean sync, boolean notify) {
        if (boundAction == null) {
            boundActions.remove(id);
        } else {
            boundActions.put(id, boundAction);
        }
        if (notify) {
            player.displayClientMessage(Component.translatable("text.vampirism.actions.bind_action", boundAction != null ? boundAction.getName() : "none", id), true);
        }
        if (sync) {
            syncOwnerOnly();
        }
    }

    @Override
    public void leaveFaction(boolean die) {
        IPlayableFaction<?> old = currentFaction;
        if (old == null) return;
        if (setFactionAndLevel(null, 0)) {
            player.displayClientMessage(Component.translatable(
                    "command.vampirism.base.level.successful",
                    player.getName(),
                    old.getName(),
                    0), true);
            if (die) {
                DamageHandler.kill(player, 10000);
            }
        }
    }

    /**
     * Performs the validated Altar/Injection Chair reversion ritual. This is intentionally separate
     * from the public leaveFaction API used by commands and integrations.
     */
    public boolean leaveFactionFromRitual(boolean die, Runnable afterSuccessfulTransition) {
        IPlayableFaction<?> old = currentFaction;
        if (old == null || (!VReference.VAMPIRE_FACTION.equals(old) && !VReference.HUNTER_FACTION.equals(old))) {
            return false;
        }
        if (!setFactionAndLevel(null, 0)) {
            return false;
        }
        player.displayClientMessage(Component.translatable(
                "command.vampirism.base.level.successful", player.getName(), old.getName(), 0), true);
        afterSuccessfulTransition.run();
        if (die && player instanceof ServerPlayer serverPlayer
                && !serverPlayer.getAbilities().instabuild && !serverPlayer.isSpectator()) {
            DamageHandler.hurtModded(player,
                    sources -> VReference.VAMPIRE_FACTION.equals(old)
                            ? sources.factionReversionVampire()
                            : sources.factionReversionHunter(), 10000.0F);
        }
        return true;
    }

    // ─── CCA Component / NBT ─────────────────────────────────────────────────────

    @Override
    public void readFromNbt(@NotNull CompoundTag nbt) {
        try {
            if (nbt.contains(KEY_FACTION)) {
                ResourceLocation factionId = safeResourceLocation(nbt.getString(KEY_FACTION), KEY_FACTION);
                currentFaction = factionId == null ? null : getFactionFromKey(factionId);
                if (currentFaction != null) {
                    currentLevel = Math.min(nbt.getInt(KEY_LEVEL), currentFaction.getHighestReachableLevel());
                    currentLordLevel = Math.min(nbt.getInt(KEY_LORD_LEVEL), currentFaction.getHighestLordLevel());
                } else {
                    LOGGER.warn("[Vampirism] Unknown faction '{}' in player NBT — resetting.", factionId);
                    currentFaction = null;
                    currentLevel = 0;
                    currentLordLevel = 0;
                }
            } else {
                currentFaction = null;
                currentLevel = 0;
                currentLordLevel = 0;
            }
            if (nbt.contains(KEY_TITLE_GENDER)) {
                titleGender = nbt.getBoolean(KEY_TITLE_GENDER);
            }
            loadBoundActions(nbt);
            if (Boolean.getBoolean("vampirism.playerDataDebug") || Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
                LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_read_guard component={} result={}",
                        "faction_handler", "pass");
            }
        } catch (RuntimeException exception) {
            LOGGER.error("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_read_guard component={} result={}",
                    "faction_handler", "fail");
            LOGGER.error("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_crash_signature source={} stack={}",
                    "FactionPlayerHandler.readFromNbt", exception.toString());
            throw exception;
        }
        joinDebug("read player={} faction={} level={} lordLevel={} boundActions={}",
                player.getGameProfile().getName(), currentFaction == null ? null : currentFaction.getID(),
                currentLevel, currentLordLevel, boundActions.size());
    }

    @Override
    public void writeSyncPacket(@NotNull FriendlyByteBuf buf, @NotNull ServerPlayer recipient) {
        CompoundTag data = new CompoundTag();
        if (player.getUUID().equals(recipient.getUUID())) {
            writeToNbt(data);
            PlayerComponentSyncPayload.write(buf, "owner", data);
        } else {
            data.putString(KEY_FACTION, currentFaction == null ? "null" : currentFaction.getID().toString());
            if (currentFaction != null) {
                // Forge's public full update exposes the current faction level when it
                // broadcasts a faction transition/title update. Same-faction progression
                // remains owner-only, matching its sync(false) call sites.
                data.putInt(KEY_LEVEL, currentLevel);
            }
            data.putBoolean(KEY_TITLE_GENDER, Boolean.TRUE.equals(titleGender));
            PlayerComponentSyncPayload.write(buf, "public", data);
        }
    }

    @Override
    public void applySyncPacket(@NotNull FriendlyByteBuf buf) {
        PlayerComponentSyncPayload.Decoded decoded = PlayerComponentSyncPayload.readAny(buf);
        if (!player.level().isClientSide()) return;
        applySyncPayload(decoded);
    }

    /** Shared receiver logic; the CCA packet entry point above is client-side only. */
    void applySyncPayload(@Nullable PlayerComponentSyncPayload.Decoded decoded) {
        if (decoded == null) return;
        if ("owner".equals(decoded.kind())) {
            readFromNbt(decoded.data());
        } else if ("public".equals(decoded.kind())) {
            applyPublicSyncData(decoded.data());
        }
    }

    /** CCA 5.2.2 recipient-aware route for updates containing owner-only progression/bindings. */
    public void syncOwnerState() {
        if (!player.level().isClientSide()) {
            VampirismComponentKeys.FACTION_HANDLER.sync(player, this,
                    recipient -> player.getUUID().equals(recipient.getUUID()));
        }
    }

    private void syncOwnerOnly() {
        syncOwnerState();
    }

    private void applyPublicSyncData(@NotNull CompoundTag data) {
        String factionValue = data.getString(KEY_FACTION);
        if (factionValue.isEmpty() || "null".equals(factionValue)) {
            currentFaction = null;
        } else {
            ResourceLocation factionId = safeResourceLocation(factionValue, KEY_FACTION);
            currentFaction = factionId == null ? null : getFactionFromKey(factionId);
        }
        // Same-faction level changes are owner-only; a public faction transition carries
        // the level in Forge's full snapshot. Lord progression and bindings stay private.
        currentLevel = currentFaction == null ? 0
                : Math.max(0, Math.min(data.getInt(KEY_LEVEL), currentFaction.getHighestReachableLevel()));
        currentLordLevel = 0;
        boundActions.clear();
        titleGender = data.getBoolean(KEY_TITLE_GENDER);
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag nbt) {
        if (currentFaction != null) {
            nbt.putString(KEY_FACTION, currentFaction.getID().toString());
            nbt.putInt(KEY_LEVEL, currentLevel);
            nbt.putInt(KEY_LORD_LEVEL, currentLordLevel);
        }
        if (titleGender != null) {
            nbt.putBoolean(KEY_TITLE_GENDER, titleGender);
        }
        writeBoundActions(nbt);
    }

    // ─── Lifecycle helpers ────────────────────────────────────────────────────────

    /**
     * Copy faction state from another player (for respawn / clone events).
     * CCA ALWAYS_COPY strategy calls writeToNbt/readFromNbt automatically for basic data,
     * but we call this explicitly to also trigger faction notifications.
     */
    public void copyFrom(@NotNull Player oldPlayer) {
        copyFrom(oldPlayer, true);
    }

    public void copyFrom(@NotNull Player oldPlayer, boolean notify) {
        VampirismComponentKeys.FACTION_HANDLER.maybeGet(oldPlayer).ifPresent(old -> {
            if (old instanceof FactionPlayerHandler fph) {
                this.currentFaction   = fph.currentFaction;
                this.currentLevel     = fph.currentLevel;
                this.currentLordLevel = fph.currentLordLevel;
                this.titleGender      = fph.titleGender;
                this.boundActions.clear();
                this.boundActions.putAll(fph.boundActions);
                if (notify) {
                    notifyFaction(fph.currentFaction, fph.currentLevel);
                }
                respawnDebug("respawn_npe_guard source=FactionPlayerHandler.copyFrom nullObject=deferred_sync result=fixed");
                respawnDebug("respawn_null_object class=FactionPlayerHandler method=copyFrom object=oldFactionHandler result={}",
                        old == null ? "fail" : "fixed");
            }
        });
    }

    public void restoreAfterRespawnCopy() {
        notifyFaction(currentFaction, currentLevel);
        syncToClients();
        respawnDebug("player_respawn_faction_restore faction={} result=ok",
                currentFaction == null ? "null" : currentFaction.getID());
    }

    /**
     * Called on player login. Currently a hook for future extensions.
     */
    public void onPlayerLoggedIn() {
        if (!player.level().isClientSide() && (!player.isAlive() || player.getHealth() <= 0.0F || player.deathTime > 0)) {
            playerdataDebug("playerdata_login_dead_guard hook=onPlayerLoggedIn alive={} action=defer result=pass", player.isAlive());
            playerdataDebug("playerdata_faction_null_guard stage=login faction={} currentFactionPlayerPresent={} action=skip result=pass",
                    currentFaction == null ? "null:0" : currentFaction.getID() + ":" + currentLevel,
                    getCurrentFactionPlayer().isPresent());
            return;
        }
        repairLordSkillPoints();
        // Ensure client is up to date after login
        syncToClients();
        // TODO Phase 6+: re-apply level-based attribute modifiers
    }

    // ─── Private helpers ─────────────────────────────────────────────────────────

    /** Look up a playable faction by ResourceLocation from the faction registry. */
    @Nullable
    private IPlayableFaction<?> getFactionFromKey(@NotNull ResourceLocation id) {
        if (VampirismAPI.factionRegistry() == null) return null;
        for (IPlayableFaction<?> faction : VampirismAPI.factionRegistry().getPlayableFactions()) {
            if (id.equals(faction.getID())) return faction;
        }
        return null;
    }

    @Nullable
    private ResourceLocation safeResourceLocation(@NotNull String value, @NotNull String key) {
        try {
            return new ResourceLocation(value);
        } catch (RuntimeException exception) {
            LOGGER.warn("[Vampirism] Invalid faction handler {} id '{}' for player {}. Resetting that value.",
                    key, value, player.getGameProfile().getName());
            return null;
        }
    }

    private void loadBoundActions(@NotNull CompoundTag nbt) {
        boundActions.clear();
        CompoundTag bounds = nbt.getCompound(KEY_BOUND_ACTIONS);
        for (String key : bounds.getAllKeys()) {
            try {
                int bindingId = Integer.parseInt(key);
                ResourceLocation actionId = safeResourceLocation(bounds.getString(key), KEY_BOUND_ACTIONS + "." + key);
                if (actionId == null) {
                    continue;
                }
                IAction<?> action = RegUtil.getAction(actionId);
                if (action == null) {
                    LOGGER.warn("[Vampirism] Unknown bound action '{}'", bounds.getString(key));
                } else {
                    boundActions.put(bindingId, action);
                }
            } catch (NumberFormatException ex) {
                LOGGER.warn("[Vampirism] Invalid action binding key '{}'", key);
            }
        }
    }

    private void writeBoundActions(@NotNull CompoundTag nbt) {
        CompoundTag bounds = new CompoundTag();
        for (Map.Entry<Integer, IAction<?>> entry : boundActions.entrySet()) {
            bounds.putString(String.valueOf(entry.getKey()), RegUtil.id(entry.getValue()).toString());
        }
        nbt.put(KEY_BOUND_ACTIONS, bounds);
    }

    /**
     * Notify faction players of a level change (triggers IFactionPlayer.onLevelChanged).
     * oldFaction/oldLevel: the previous state before the change.
     */
    private void notifyFaction(@Nullable IPlayableFaction<?> oldFaction, int oldLevel) {
        if (player.level().isClientSide()) return;
        // If faction changed, also notify the old faction player with level 0
        if (oldFaction != null && !oldFaction.equals(currentFaction)) {
            oldFaction.getPlayerCapability(player).ifPresent(fp -> fp.onLevelChanged(0, oldLevel));
        }
        // Notify the current faction player of its new level
        getCurrentFactionPlayer().ifPresent(fp -> fp.onLevelChanged(currentLevel, oldFaction != null && oldFaction.equals(currentFaction) ? oldLevel : 0));
    }

    /** Trigger CCA sync to tracking clients. */
    private void syncToClients() {
        if (!player.level().isClientSide()) {
            VampirismComponentKeys.FACTION_HANDLER.sync(player);
        }
    }

    private void repairLordSkillPoints() {
        if (player.level().isClientSide() || currentFaction == null || currentLordLevel <= 0) return;
        getCurrentFactionPlayer().ifPresent(factionPlayer -> {
            int expectedMinimum = (int) (currentLevel * VampirismConfig.BALANCE.skillPointsPerLevel.get()
                    + currentLordLevel * VampirismConfig.BALANCE.skillPointsPerLordLevel.get());
            int currentMax = factionPlayer.getSkillHandler().getMaxSkillPoints();
            if (currentMax < expectedMinimum) {
                factionPlayer.getSkillHandler().addSkillPoints(expectedMinimum - currentMax);
                lordDebug("lord skill points repaired player={} faction={} level={} lordLevel={} oldMax={} newMax={} leftPoints={}",
                        player.getGameProfile().getName(), currentFaction.getID(), currentLevel, currentLordLevel,
                        currentMax, factionPlayer.getSkillHandler().getMaxSkillPoints(), factionPlayer.getSkillHandler().getLeftSkillPoints());
            }
            factionPlayer.getSkillHandler().enableRootSkills();
            syncFactionPlayerComponent(factionPlayer);
        });
    }

    private static void lordDebug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] faction " + message, args);
        }
    }

    private static void joinDebug(@NotNull String message, Object... args) {
        if (JOIN_DEBUG) {
            LOGGER.info("[VAMPIRISM JOIN DEBUG] faction " + message, args);
        }
    }

    private static void respawnDebug(@NotNull String message, Object... args) {
        if (RESPAWN_DEBUG) {
            LOGGER.info("[VAMPIRISM RESPAWN DEBUG] " + message, args);
        }
    }

    private static void playerdataDebug(@NotNull String message, Object... args) {
        if (PLAYERDATA_DEBUG) {
            LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] " + message, args);
        }
    }
}
