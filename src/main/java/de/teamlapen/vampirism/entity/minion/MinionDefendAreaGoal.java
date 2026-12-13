package de.teamlapen.vampirism.entity.minion;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class MinionDefendAreaGoal extends TargetGoal {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");

    private final @NotNull PathfinderMob mob;
    private final @NotNull Supplier<MinionCommandState> commandStateSupplier;
    private final @NotNull Supplier<Optional<UUID>> ownerSupplier;
    private final @NotNull TargetingConditions targeting;
    @Nullable
    private LivingEntity target;

    public MinionDefendAreaGoal(@NotNull PathfinderMob mob,
                                @NotNull Supplier<MinionCommandState> commandStateSupplier,
                                @NotNull Supplier<Optional<UUID>> ownerSupplier) {
        super(mob, false);
        this.mob = mob;
        this.commandStateSupplier = commandStateSupplier;
        this.ownerSupplier = ownerSupplier;
        this.targeting = TargetingConditions.forCombat().selector(this::isValidTarget).range(60.0D);
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (this.commandStateSupplier.get() != MinionCommandState.DEFEND_AREA) {
            return false;
        }
        BlockPos center = this.mob.getRestrictCenter();
        int radius = Math.max(1, this.commandStateSupplier.get().restrictionRadius());
        AABB box = new AABB(center).inflate(radius);
        this.target = this.mob.level().getNearestEntity(LivingEntity.class, this.targeting, this.mob, this.mob.getX(), this.mob.getY(), this.mob.getZ(), box);
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] minion_command_defend_area_target minion={} target={} distance={} accepted={} reason={}",
                    this.mob.getUUID(),
                    this.target == null ? null : this.target.getUUID(),
                    this.target == null ? -1 : this.mob.distanceTo(this.target),
                    this.target != null,
                    this.target == null ? "no_target_in_radius" : "ok");
        }
        return this.target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.commandStateSupplier.get() == MinionCommandState.DEFEND_AREA
                && this.target != null
                && this.target.isAlive()
                && this.mob.canAttack(this.target)
                && this.mob.isWithinRestriction(this.target.blockPosition());
    }

    @Override
    public void start() {
        super.start();
        if (this.target != null) {
            this.mob.setTarget(this.target);
        }
    }

    @Override
    public void tick() {
        if (this.commandStateSupplier.get() == MinionCommandState.DEFEND_AREA && this.mob.getTarget() == null) {
            BlockPos center = this.mob.getRestrictCenter();
            int radius = Math.max(1, this.commandStateSupplier.get().restrictionRadius());
            if (this.mob.blockPosition().distSqr(center) > (double) (radius * radius)) {
                this.mob.getNavigation().moveTo(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D, 1.0D);
                if (MINION_DEBUG) {
                    LOGGER.info("[VAMPIRISM MINION DEBUG] minion_command_defend_area_return minion={} anchor=<{},{},{}>",
                            this.mob.getUUID(), center.getX(), center.getY(), center.getZ());
                }
            }
        }
    }

    private boolean isValidTarget(@NotNull LivingEntity entity) {
        if (entity == this.mob) {
            logTargetDecision(entity, false, "self");
            return false;
        }
        Optional<UUID> ownerId = this.ownerSupplier.get();
        if (ownerId.isPresent() && entity instanceof Player player && ownerId.get().equals(player.getUUID())) {
            logOwnerGuard(entity, false);
            return false;
        }
        if (ownerId.isPresent() && entity instanceof MinionInventoryAccess access && access.getOwnerUUID().filter(ownerId.get()::equals).isPresent()) {
            logOwnerGuard(entity, false);
            return false;
        }
        if (!isHostileByFaction(entity)) {
            return false;
        }
        boolean result = this.mob.canAttack(entity);
        logTargetDecision(entity, result, result ? "enemy_faction" : "vanilla_can_attack_reject");
        return result;
    }

    private boolean isHostileByFaction(@NotNull LivingEntity entity) {
        IFaction<?> minionFaction = this.mob instanceof IFactionEntity factionEntity ? factionEntity.getFaction() : null;
        IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(entity);
        if (minionFaction != null && targetFaction != null) {
            boolean result = minionFaction != targetFaction;
            if (entity instanceof Player player && !result) {
                logSameFactionPlayerGuard(player);
            }
            logTargetDecision(entity, result, result ? "enemy_faction" : "same_faction");
            return result;
        }
        if (entity instanceof Player player) {
            logSameFactionPlayerGuard(player);
            logTargetDecision(entity, false, "neutral_player");
            return false;
        }
        boolean result = entity instanceof Enemy;
        logTargetDecision(entity, result, result ? "neutral_enemy" : "neutral");
        return result;
    }

    private void logSameFactionPlayerGuard(@NotNull Player player) {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_same_faction_player_guard minion={} player={} result=ignore reason=same_faction_or_neutral",
                    this.mob.getUUID(),
                    player.getGameProfile().getName());
        }
    }

    private void logOwnerGuard(@NotNull LivingEntity entity, boolean attack) {
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_owner_guard minion={} owner={} result={}",
                    this.mob.getUUID(),
                    entity.getUUID(),
                    attack ? "attack" : "ignore");
        }
    }

    private void logTargetDecision(@NotNull LivingEntity entity, boolean result, @NotNull String reason) {
        if (TARGET_DEBUG) {
            IFaction<?> minionFaction = this.mob instanceof IFactionEntity factionEntity ? factionEntity.getFaction() : null;
            IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(entity);
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_decision attacker={} target={} result={} reason={} attackerFaction={} targetFaction={}",
                    this.mob.getClass().getSimpleName(),
                    entity.getClass().getSimpleName(),
                    result ? "attack" : "ignore",
                    reason,
                    minionFaction == null ? "null" : minionFaction.getID(),
                    targetFaction == null ? "null" : targetFaction.getID());
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_regression_guard case=minion_defend_area result={}",
                    result || "same_faction".equals(reason) || "neutral_player".equals(reason) ? "pass" : "fail_or_not_candidate");
        }
    }
}
