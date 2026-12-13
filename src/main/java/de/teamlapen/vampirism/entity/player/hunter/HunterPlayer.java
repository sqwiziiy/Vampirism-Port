package de.teamlapen.vampirism.entity.player.hunter;

import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.task.ITaskManager;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.TaskManager;
import de.teamlapen.vampirism.entity.player.PlayerComponentSyncPayload;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.entity.player.tasks.UnavailableTaskManager;
import de.teamlapen.vampirism.entity.minion.MinionStatsPolicy;
import de.teamlapen.vampirism.items.HunterCoatItem;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.util.OilUtils;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Fabric CCA component for hunter player data.
 *
 * Replaces Forge capability HUNTER_PLAYER / REFERENCE.HUNTER_PLAYER_KEY.
 *
 * NBT: inherited from FactionBasePlayer skill/action/task data.
 *
 * Remaining gameplay work: task manager, disguise, minions, and hunter attribute effects.
 */
public class HunterPlayer implements IHunterPlayer, AutoSyncedComponent {
    private static final String KEY_DISGUISED = "disguised";

    private final Player player;
    private final ActionHandler<IHunterPlayer> actionHandler;
    private final SkillHandler<IHunterPlayer> skillHandler;
    private final @Nullable TaskManager taskManager;
    
    /** Special attributes activated by skills/actions */
    private final HunterPlayerSpecialAttribute specialAttributes = new HunterPlayerSpecialAttribute();

    public HunterPlayer(Player player) {
        this.player = player;
        this.actionHandler = new ActionHandler<>(this);
        this.skillHandler = new SkillHandler<>(this, VReference.HUNTER_FACTION);
        this.taskManager = player instanceof ServerPlayer serverPlayer
                ? new TaskManager(serverPlayer, this, VReference.HUNTER_FACTION)
                : null;
    }
    
    /**
     * Gets special attributes that can be activated by skills or actions.
     */
    @NotNull
    public HunterPlayerSpecialAttribute getSpecialAttributes() {
        return specialAttributes;
    }

    // ─── IFactionEntity ──────────────────────────────────────────────────────────
    // IHunter.getFaction() returns IFaction<?> as a default method.
    // IHunterPlayer.getFaction() has a more specific default returning IPlayableFaction<IHunterPlayer>.
    // We only override the more specific version; IFaction<?> version is inherited from IHunter.

    // ─── IFactionPlayer ─────────────────────────────────────────────────────────

    @Override
    public boolean canLeaveFaction() { return true; }

    @Override
    public @Nullable IFaction<?> getDisguisedAs() {
        return ModEffects.DISGUISE_AS_VAMPIRE != null && player.hasEffect(ModEffects.DISGUISE_AS_VAMPIRE.get())
                ? VReference.VAMPIRE_FACTION
                : getFaction();
    }

    @Override
    public @NotNull IPlayableFaction<IHunterPlayer> getFaction() {
        return VReference.HUNTER_FACTION;
    }

    @Override
    public int getLevel() {
        return VampirismAPI.getFactionPlayerHandler(player)
                .map(h -> h.getCurrentLevel(VReference.HUNTER_FACTION))
                .orElse(0);
    }

    @Override
    public int getMaxLevel() {
        return VReference.HUNTER_FACTION.getHighestReachableLevel();
    }

    @Override
    public Predicate<LivingEntity> getNonFriendlySelector(boolean otherFactionPlayers, boolean ignoreDisguise) {
        if (otherFactionPlayers) return e -> true;
        return VampirismAPI.factionRegistry() != null
                ? VampirismAPI.factionRegistry().getPredicate(getFaction(), ignoreDisguise)
                : e -> true;
    }

    @Override
    public Player getRepresentingPlayer() { return player; }

    @Override
    public @NotNull net.minecraft.world.entity.LivingEntity getRepresentingEntity() { return player; }

    @Override
    public @NotNull ITaskManager getTaskManager() {
        if (taskManager == null) {
            return new UnavailableTaskManager(player, "hunter");
        }
        return taskManager;
    }

    @Override
    public boolean isDisguised() {
        return ModEffects.DISGUISE_AS_VAMPIRE != null && player.hasEffect(ModEffects.DISGUISE_AS_VAMPIRE.get());
    }

    @Override
    public boolean isRemote() {
        return player.level() == null || player.level().isClientSide();
    }

    @Override
    public void onLevelChanged(int newLevel, int oldLevel) {
        if (!isRemote()) {
            if (newLevel > 0) {
                int pointsToAdd = de.teamlapen.vampirism.entity.player.FactionProgressionPointPolicy.calculateSkillPointDelta(
                        oldLevel, newLevel, de.teamlapen.vampirism.config.VampirismConfig.BALANCE.skillPointsPerLevel.get());
                
                if (pointsToAdd != 0) {
                    skillHandler.addSkillPoints(pointsToAdd);
                }
                skillHandler.enableRootSkills();
            } else {
                skillHandler.reset();
                actionHandler.resetTimers();
            }
            if (newLevel > 0) {
                syncOwnerState();
            } else {
                syncToClients();
            }
        }
    }

    @Override
    public @NotNull ISkillHandler<IHunterPlayer> getSkillHandler() {
        return skillHandler;
    }

    @Override
    public IActionHandler<IHunterPlayer> getActionHandler() {
        return actionHandler;
    }

    // ─── IHunterPlayer specific ──────────────────────────────────────────────────

    @Override
    public void breakDisguise() {
        if (HunterActions.DISGUISE_HUNTER != null && actionHandler.isActionActive(HunterActions.DISGUISE_HUNTER)) {
            actionHandler.deactivateAction(HunterActions.DISGUISE_HUNTER);
        } else if (specialAttributes.isDisguised()) {
            specialAttributes.resetDisguise();
            syncToClients();
        }
    }

    @Override
    public void updateMinionAttributes(boolean increasedStats) {
        if (player instanceof ServerPlayer serverPlayer) {
            MinionStatsPolicy.updateOwnedMinions(serverPlayer, increasedStats);
        }
    }

    // ─── CCA Component / NBT ─────────────────────────────────────────────────────

    @Override
    public void readFromNbt(@NotNull CompoundTag tag) {
        if (isRemote()) {
            actionHandler.readUpdateFromServer(tag);
        } else {
            actionHandler.loadFromNbt(tag);
        }
        skillHandler.loadFromNbt(tag);
        if (taskManager != null) {
            taskManager.readNBT(tag);
        }
        if (tag.getBoolean(KEY_DISGUISED)) {
            specialAttributes.activateDisguise();
        } else {
            specialAttributes.resetDisguise();
        }
    }

    @Override
    public void writeSyncPacket(@NotNull FriendlyByteBuf buf, @NotNull ServerPlayer recipient) {
        CompoundTag data = new CompoundTag();
        if (player.getUUID().equals(recipient.getUUID())) {
            writeToNbt(data);
            PlayerComponentSyncPayload.write(buf, "owner", data);
        } else {
            actionHandler.writePublicUpdate(data);
            data.putBoolean(KEY_DISGUISED, specialAttributes.isDisguised());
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
            actionHandler.readPublicUpdate(decoded.data());
            if (decoded.data().getBoolean(KEY_DISGUISED)) {
                specialAttributes.activateDisguise();
            } else {
                specialAttributes.resetDisguise();
            }
        }
    }

    public void syncOwnerState() {
        if (!isRemote()) {
            VampirismComponentKeys.HUNTER_PLAYER.sync(player, this,
                    recipient -> player.getUUID().equals(recipient.getUUID()));
        }
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag) {
        actionHandler.saveToNbt(tag);
        skillHandler.saveToNbt(tag);
        if (taskManager != null) {
            taskManager.writeNBT(tag);
        }
        tag.putBoolean(KEY_DISGUISED, specialAttributes.isDisguised());
    }

    public void copyFrom(@NotNull HunterPlayer old) {
        CompoundTag nbt = new CompoundTag();
        old.writeToNbt(nbt);
        this.readFromNbt(nbt);
    }

    /**
     * Called on player login. Reactivates any actions that were active before the player logged out.
     * Called exactly once per login by VampirismPlayerLifecycleCoordinator.
     * Guarded against dead-screen rejoin by the coordinator.
     */
    public void onPlayerLoggedIn() {
        if (isRemote() || !player.isAlive() || player.getHealth() <= 0.0F || player.deathTime > 0) {
            return;
        }
        actionHandler.reactivateActiveActions();
    }

    /**
     * Called on player disconnect. Cleans up action state.
     * Called exactly once per logout by VampirismPlayerLifecycleCoordinator.
     */
    public void onPlayerLoggedOut() {
        // No feeding sound for hunters; action cleanup handled by component persistence
    }

    /**
     * Applies the server-side Hunter death effects once from the AFTER_DEATH lifecycle hook.
     * The component exists for every player, matching Forge capability attachment semantics.
     */
    public void onDeath(@NotNull DamageSource source) {
        if (!(player instanceof ServerPlayer)) {
            return;
        }

        skillHandler.damageRefinements();
        actionHandler.deactivateAllActions();

        if (source.getEntity() instanceof ServerPlayer attacker
                && Helper.isVampire(attacker)
                && player.getEffect(ModEffects.FREEZE.get()) != null) {
            ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                    attacker, VampireActionCriterionTrigger.Action.KILL_FROZEN_HUNTER);
        }
    }

    public void onServerTick() {
        int level = getLevel();
        getSpecialAttributes().fullHunterCoat = level > 0 ? HunterCoatItem.isFullyEquipped(player) : null;
        if (taskManager != null) {
            taskManager.tick();
        }
        if (level <= 0) {
            if (player.level().getGameTime() % 100 == 16 && !OilUtils.getEquippedArmorOils(player).isEmpty()) {
                player.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 120, 0, false, false));
            }
            return;
        }
        boolean actionSync = actionHandler.updateActions();
        boolean skillSync = skillHandler.isDirty();
        if (skillSync) {
            skillHandler.writeUpdateForClient(new CompoundTag());
        }
        if (actionSync) {
            syncToClients();
        } else if (skillSync) {
            syncOwnerState();
        }
    }

    public void onClientTick() {
        if (isRemote() && getLevel() > 0) {
            if (getSpecialAttributes().blessingSoundReference != null && !player.isUsingItem()) {
                getSpecialAttributes().blessingSoundReference.stopPlaying();
                getSpecialAttributes().blessingSoundReference = null;
            }
            actionHandler.updateActions();
        }
    }

    private void syncToClients() {
        if (!isRemote()) {
            VampirismComponentKeys.HUNTER_PLAYER.sync(player);
        }
    }
}
