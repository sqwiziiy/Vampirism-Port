package de.teamlapen.vampirism.entity.minion;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class MinionProtectOwnerGoal extends TargetGoal {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");
    private static final int MAX_START_DIST_SQ = 200;
    private static final int MAX_STOP_DIST_SQ = 500;

    private final @NotNull Supplier<Optional<LivingEntity>> ownerSupplier;
    private final @NotNull BooleanSupplier activeSupplier;
    private final @NotNull TargetingConditions factionTargeting;
    private final @NotNull TargetingConditions retaliationTargeting;
    @Nullable
    private LivingEntity attacker;
    @Nullable
    private LivingEntity currentOwner;
    private int timestamp;

    public MinionProtectOwnerGoal(@NotNull PathfinderMob mob,
                                  @NotNull Supplier<Optional<LivingEntity>> ownerSupplier,
                                  @NotNull BooleanSupplier activeSupplier) {
        super(mob, false);
        this.ownerSupplier = ownerSupplier;
        this.activeSupplier = activeSupplier;
        this.factionTargeting = TargetingConditions.forCombat().selector(this::isHostileByFaction).range(60.0D);
        this.retaliationTargeting = TargetingConditions.forCombat().selector(this::passesOwnerRetaliationGuards).ignoreInvisibilityTesting().range(60.0D);
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        logHotfixStart();
        if (!this.activeSupplier.getAsBoolean()) {
            this.currentOwner = null;
            logTaskState(null, false, "task_inactive");
            return false;
        }
        LivingEntity owner = this.ownerSupplier.get().orElse(null);
        this.currentOwner = owner;
        if (owner == null) {
            logTaskState(null, true, "no_owner");
            return false;
        }
        logTaskState(owner, true, "active");
        LivingEntity ownerTarget = owner.getLastHurtMob();
        if (trySelectTarget(owner, ownerTarget, "owner_hurt_target", false)) {
            return true;
        }
        this.attacker = owner.getLastHurtByMob();
        int lastHurtTimestamp = owner.getLastHurtByMobTimestamp();
        logOwnerHurtProbe(owner, this.attacker, lastHurtTimestamp);
        if (lastHurtTimestamp == this.timestamp) {
            logProtectDecision(owner, this.attacker, false, "stale");
            return false;
        }
        return trySelectTarget(owner, this.attacker, "owner_attacked", true);
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.activeSupplier.getAsBoolean() || !super.canContinueToUse()) {
            return false;
        }
        LivingEntity owner = this.ownerSupplier.get().orElse(null);
        LivingEntity target = this.mob.getTarget();
        return owner != null && target != null && owner.distanceToSqr(target) < MAX_STOP_DIST_SQ;
    }

    @Override
    public void start() {
        this.mob.setTarget(this.attacker);
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_retaliation_target_set minion={} target={} result={}",
                    this.mob.getUUID(),
                    this.attacker == null ? "null" : this.attacker.getUUID(),
                    this.mob.getTarget() == this.attacker ? "ok" : "fail");
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_retaliation_target_clear_guard minion={} target={} cleared={} reason={}",
                    this.mob.getUUID(),
                    this.attacker == null ? "null" : this.attacker.getUUID(),
                    this.attacker != null && this.mob.getTarget() != this.attacker,
                    this.attacker == null ? "no_attacker" : this.mob.getTarget() == this.attacker ? "retained" : "target_rejected_or_replaced");
        }
        LivingEntity owner = this.ownerSupplier.get().orElse(null);
        if (owner != null) {
            this.timestamp = owner.getLastHurtByMobTimestamp();
        }
        super.start();
    }

    private boolean trySelectTarget(@NotNull LivingEntity owner, @Nullable LivingEntity candidate, @NotNull String source, boolean sameFactionRetaliationAllowed) {
        if (candidate == null) {
            logProtectDecision(owner, null, false, "no_attacker");
            return false;
        }
        if (TARGET_DEBUG) {
            IFaction<?> attackerFaction = VampirismAPI.factionRegistry().getFaction(candidate);
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_attacked owner={} attacker={} attackerClass={} attackerFaction={} source={}",
                    owner.getUUID(),
                    candidate.getUUID(),
                    candidate.getClass().getSimpleName(),
                    attackerFaction == null ? "null" : attackerFaction.getID(),
                    source);
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_retaliation_forge_audit sameFactionAllowed={} task={}",
                    sameFactionRetaliationAllowed,
                    currentTaskId());
        }
        String guardReason = sameFactionRetaliationAllowed ? getRetaliationRejectReason(owner, candidate) : getDefaultRejectReason(candidate);
        boolean canAttack = guardReason == null && this.canAttack(candidate, sameFactionRetaliationAllowed ? this.retaliationTargeting : this.factionTargeting);
        if (canAttack) {
            this.attacker = candidate;
        }
        if (canAttack) {
            logProtectDecision(owner, candidate, true, sameFactionRetaliationAllowed && isSameFaction(candidate) ? "same_faction_retaliation_allowed" : "owner_attacker");
            logRegressionGuard(sameFactionRetaliationAllowed ? "owner_retaliation" : "same_faction_default", true);
        } else {
            String reason = guardReason != null ? guardReason : sameFactionRetaliationAllowed ? "predicate_or_visibility_reject" : isSameFaction(candidate) ? "same_faction_default_guard" : "predicate_or_visibility_reject";
            logProtectDecision(owner, candidate, false, reason);
            if ("owner_guard".equals(reason)) {
                logRegressionGuard("owner_guard", true);
            }
            if (!sameFactionRetaliationAllowed && "same_faction_default_guard".equals(reason)) {
                logRegressionGuard("same_faction_default", true);
            }
        }
        return canAttack;
    }

    private boolean passesOwnerRetaliationGuards(@NotNull LivingEntity entity) {
        LivingEntity owner = this.currentOwner;
        return owner != null && getRetaliationRejectReason(owner, entity) == null;
    }

    private boolean isHostileByFaction(@NotNull LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (entity == this.mob) {
            return false;
        }
        IFaction<?> minionFaction = this.mob instanceof IFactionEntity factionEntity ? factionEntity.getFaction() : null;
        IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(entity);
        boolean result;
        String reason;
        if (minionFaction != null && targetFaction != null) {
            result = minionFaction != targetFaction;
            reason = result ? "retaliation" : "same_faction";
        } else if (entity instanceof Player) {
            result = false;
            reason = "neutral_player";
        } else {
            result = entity instanceof Enemy;
            reason = result ? "retaliation" : "neutral";
        }
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_decision attacker={} target={} result={} reason={} attackerFaction={} targetFaction={}",
                    this.mob.getClass().getSimpleName(),
                    entity.getClass().getSimpleName(),
                    result ? "attack" : "ignore",
                    reason,
                    minionFaction == null ? "null" : minionFaction.getID(),
                    targetFaction == null ? "null" : targetFaction.getID());
        }
        return result;
    }

    private @Nullable String getDefaultRejectReason(@NotNull LivingEntity candidate) {
        if (candidate == this.mob) {
            return "owner_guard";
        }
        if (candidate == this.currentOwner) {
            return "owner_guard";
        }
        if (!candidate.isAlive()) {
            return "dead";
        }
        return isSameFaction(candidate) ? "same_faction_default_guard" : null;
    }

    private @Nullable String getRetaliationRejectReason(@NotNull LivingEntity owner, @NotNull LivingEntity candidate) {
        if (candidate == this.mob || candidate == owner) {
            return "owner_guard";
        }
        if (!candidate.isAlive()) {
            return "dead";
        }
        if (owner.distanceToSqr(candidate) >= MAX_START_DIST_SQ) {
            return "out_of_range";
        }
        if (candidate instanceof Player playerCandidate && owner instanceof Player ownerPlayer && !ownerPlayer.canHarmPlayer(playerCandidate)) {
            return "owner_guard";
        }
        return null;
    }

    private boolean isSameFaction(@NotNull LivingEntity entity) {
        IFaction<?> minionFaction = this.mob instanceof IFactionEntity factionEntity ? factionEntity.getFaction() : null;
        IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(entity);
        return minionFaction != null && targetFaction != null && minionFaction == targetFaction;
    }

    private @NotNull String currentTaskId() {
        if (this.mob instanceof VampireMinionEntity vampireMinion) {
            return vampireMinion.getCommandState().taskId().toString();
        }
        if (this.mob instanceof HunterMinionEntity hunterMinion) {
            return hunterMinion.getCommandState().taskId().toString();
        }
        return "unknown";
    }

    private void logHotfixStart() {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_retaliation_start");
        }
    }

    private void logOwnerHurtProbe(@NotNull LivingEntity owner, @Nullable LivingEntity candidate, int timestamp) {
        if (TARGET_DEBUG) {
            int age = timestamp <= 0 ? -1 : Math.max(0, owner.tickCount - timestamp);
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_hurt_probe owner={} attacker={} attackerClass={} timestamp={} age={}",
                    owner.getUUID(),
                    candidate == null ? "null" : candidate.getUUID(),
                    candidate == null ? "null" : candidate.getClass().getSimpleName(),
                    timestamp,
                    age);
        }
    }

    private void logTaskState(@Nullable LivingEntity owner, boolean active, @NotNull String reason) {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_protect_task_check minion={} task={} protectActive={} reason={}",
                    this.mob.getUUID(),
                    currentTaskId(),
                    active,
                    reason);
        }
    }

    private void logProtectDecision(@Nullable LivingEntity owner, @Nullable LivingEntity candidate, boolean result, @NotNull String reason) {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_retaliation_decision minion={} owner={} attacker={} result={} reason={}",
                    this.mob.getUUID(),
                    owner == null ? "null" : owner.getUUID(),
                    candidate == null ? "null" : candidate.getUUID(),
                    result ? "attack" : "ignore",
                    reason);
        }
    }

    private void logRegressionGuard(@NotNull String testCase, boolean result) {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_regression_guard case={} result={}", testCase, result ? "pass" : "fail");
        }
    }
}
