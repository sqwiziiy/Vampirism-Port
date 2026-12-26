package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IVillageCaptureEntity;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireCrowdControlHandler;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Local, temporary group defense after an ordinary faction combat NPC is hurt.
 * No disguise, faction, vanilla hurt-memory or persistent entity state is changed.
 */
public final class FactionAllyAssistGoal extends TargetGoal {
    private static final double MAX_ALERT_RANGE = 16.0;
    private static final int ALERT_INTERVAL = 20;
    private static final int PENDING_TICKS = 20;
    private static final int ASSIST_TICKS = 300;
    private static final int UNSEEN_TICKS = 60;

    private final VampirismEntity mob;
    private long nextAlertTick;
    private @Nullable UUID pendingAttacker;
    private long pendingUntil;
    private @Nullable LivingEntity activeAttacker;
    private long activeUntil;
    private long lastSeenTick;

    FactionAllyAssistGoal(VampirismEntity mob) {
        super(mob, true);
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    /** Registered entity types, not instanceof checks that also include minions/training dummies. */
    static boolean isCombatNpc(VampirismEntity mob) {
        EntityType<?> type = mob.getType();
        return type == ModEntities.HUNTER || type == ModEntities.HUNTER_IMOB
                || type == ModEntities.ADVANCED_HUNTER || type == ModEntities.ADVANCED_HUNTER_IMOB
                || type == ModEntities.VAMPIRE || type == ModEntities.VAMPIRE_IMOB
                || type == ModEntities.ADVANCED_VAMPIRE || type == ModEntities.ADVANCED_VAMPIRE_IMOB;
    }

    void alertNearby(LivingEntity attacker) {
        if (!VampirismConfig.SERVER.factionAllyAssist.get()
                || !(mob.level() instanceof ServerLevel world)
                || !isHostileProvocation(mob, attacker)
                || world.getEntity(attacker.getUUID()) != attacker) {
            return;
        }
        // An assisting NPC does not relay its own defensive counterattack into
        // another wave of alarms. Actual new independent attacks can still alert.
        if (attacker instanceof VampirismEntity factionMob) {
            FactionAllyAssistGoal sourceAssist = factionMob.getFactionAllyAssistGoal();
            if (sourceAssist != null && sourceAssist.activeAttacker == mob
                    && factionMob.getTarget() == mob) {
                return;
            }
        }
        long now = world.getGameTime();
        if (now < nextAlertTick) {
            return;
        }
        nextAlertTick = now + ALERT_INTERVAL;
        double radius = range(mob);
        IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(mob);
        if (radius <= 0 || faction == null) {
            return;
        }
        // Entity storage queries only loaded entities. No chunk tickets are created.
        for (VampirismEntity witness : world.getEntitiesOfClass(VampirismEntity.class,
                mob.getBoundingBox().inflate(radius), other -> other != mob
                        && other.getFactionAllyAssistGoal() != null
                        && other.distanceToSqr(mob) <= radius * radius
                        && faction == VampirismAPI.factionRegistry().getFaction(other))) {
            FactionAllyAssistGoal goal = witness.getFactionAllyAssistGoal();
            if (goal != null) {
                goal.offer(mob, attacker, now);
            }
        }
    }

    private void offer(VampirismEntity victim, LivingEntity attacker, long now) {
        if (activeAttacker != null || (pendingAttacker != null && now < pendingUntil)
                || !isIdleHelper() || mob.distanceToSqr(victim) > range(mob) * range(mob)
                || !loadedSightCorridor(mob, victim) || !mob.hasLineOfSight(victim)
                || !canPursue(attacker) || !mob.hasLineOfSight(attacker)) {
            return;
        }
        pendingAttacker = attacker.getUUID();
        pendingUntil = now + PENDING_TICKS;
    }

    @Override
    public boolean canUse() {
        if (pendingAttacker == null) {
            return false;
        }
        LivingEntity attacker = resolvePending();
        if (!isIdleHelper() || attacker == null || !canPursue(attacker) || !mob.hasLineOfSight(attacker)) {
            pendingAttacker = null;
            return false;
        }
        return true;
    }

    @Override
    public void start() {
        LivingEntity attacker = resolvePending();
        pendingAttacker = null;
        if (attacker != null && isIdleHelper() && canPursue(attacker) && mob.hasLineOfSight(attacker)) {
            activeAttacker = attacker;
            lastSeenTick = mob.level().getGameTime();
            activeUntil = lastSeenTick + ASSIST_TICKS;
            mob.setTarget(attacker);
        }
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity attacker = activeAttacker;
        long now = mob.level().getGameTime();
        if (attacker == null || mob.getTarget() != attacker || now >= activeUntil
                || !eligibleHelper() || !canPursue(attacker)) {
            return false;
        }
        if (mob.hasLineOfSight(attacker)) {
            lastSeenTick = now;
        }
        return now - lastSeenTick < UNSEEN_TICKS;
    }

    @Override
    public void stop() {
        // Do not clear any replacement target installed by normal retaliation,
        // another goal, or external code while this assist was running.
        if (activeAttacker != null && mob.getTarget() == activeAttacker) {
            mob.setTarget(null);
        }
        activeAttacker = null;
        pendingAttacker = null;
    }

    @Nullable
    private LivingEntity resolvePending() {
        if (pendingAttacker == null || !(mob.level() instanceof ServerLevel world)
                || world.getGameTime() >= pendingUntil) {
            return null;
        }
        return world.getEntity(pendingAttacker) instanceof LivingEntity attacker ? attacker : null;
    }

    private boolean isIdleHelper() {
        return eligibleHelper() && mob.getTarget() == null;
    }

    private boolean eligibleHelper() {
        return VampirismConfig.SERVER.factionAllyAssist.get()
                && mob.isAlive() && !mob.isNoAi()
                && !(mob instanceof IEntityFollower follower && follower.isFollowing())
                && !(mob instanceof IVillageCaptureEntity raid && (raid.isAttackingVillage() || raid.isDefendingVillage()));
    }

    private boolean canPursue(LivingEntity attacker) {
        double radius = range(mob);
        return radius > 0 && mob.distanceToSqr(attacker) <= radius * radius
                && isHostileProvocation(mob, attacker)
                && !VampireCrowdControlHandler.isFearedOf(mob, attacker)
                && mob.isWithinRestriction(attacker.blockPosition())
                && loadedSightCorridor(mob, attacker)
                // Like vanilla direct retaliation, an observed actual hit is not
                // subject to stealth visibility-distance attenuation. Geometric
                // follow range, loaded corridor and explicit LOS still apply.
                && TargetingConditions.forCombat().range(radius).ignoreLineOfSight()
                .ignoreInvisibilityTesting().test(mob, attacker);
    }

    private static boolean isHostileProvocation(VampirismEntity defender, LivingEntity attacker) {
        if (defender == attacker || defender.level() != attacker.level() || !attacker.isAlive()
                || (attacker instanceof Player player && (player.isCreative() || player.isSpectator()))
                || isFriendly(defender, attacker)
                || VillageFactionRelations.shouldPreventFactionVillageCombat(defender, attacker)) {
            return false;
        }
        LivingEntity owner = null;
        if (attacker instanceof OwnableEntity ownable) {
            owner = ownable.getOwner();
        } else if (attacker instanceof MinionInventoryAccess minion && attacker.level() instanceof ServerLevel world) {
            owner = minion.getOwnerUUID().map(world::getPlayerByUUID).orElse(null);
        }
        return owner == null || !isFriendly(defender, owner);
    }

    private static boolean isFriendly(VampirismEntity defender, LivingEntity other) {
        IFaction<?> defenderFaction = VampirismAPI.factionRegistry().getFaction(defender);
        // Actual faction intentionally ignores disguise only for this response to
        // an admitted hit. Neutral attackers remain eligible only through this path.
        return defender == other || defender.isAlliedTo(other) || other.isAlliedTo(defender)
                || (defenderFaction != null && defenderFaction == VampirismAPI.factionRegistry().getFaction(other));
    }

    private static double range(VampirismEntity mob) {
        return Math.min(MAX_ALERT_RANGE, mob.getAttributeValue(Attributes.FOLLOW_RANGE));
    }

    private static boolean loadedSightCorridor(LivingEntity from, LivingEntity to) {
        if (from.level() != to.level()) return false;
        BlockPos first = BlockPos.containing(from.getX(), from.getEyeY(), from.getZ());
        BlockPos second = BlockPos.containing(to.getX(), to.getEyeY(), to.getZ());
        // LevelReader.hasChunksAt expects ordered bounds; reversed X/Z would
        // otherwise iterate no chunks and incorrectly declare the corridor loaded.
        return from.level().hasChunksAt(
                Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ()),
                Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()), Math.max(first.getZ(), second.getZ()));
    }
}
