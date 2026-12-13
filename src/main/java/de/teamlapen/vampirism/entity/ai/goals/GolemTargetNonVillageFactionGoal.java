package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Forge parity: retarget iron golems to attack non-village factions depending on the
 * owning faction of the nearby Vampirism village.
 */
public class GolemTargetNonVillageFactionGoal extends NearestAttackableTargetGoal<LivingEntity> {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");

    private final @NotNull IronGolem golem;
    private @Nullable IFaction<?> faction;
    private Predicate<LivingEntity> factionTargetPredicate = target -> false;

    public GolemTargetNonVillageFactionGoal(@NotNull IronGolem golem) {
        super(golem, LivingEntity.class, 4, false, false, null);
        this.golem = golem;
    }

    @Override
    public boolean canContinueToUse() {
        if (golem.tickCount % 16 == 0 && determineGolemFaction()) {
            return false;
        }
        return faction != null && super.canContinueToUse();
    }

    @Override
    public boolean canUse() {
        if (golem.tickCount < 20) {
            return false;
        }
        // NearestAttackableTargetGoal calls findTarget() from super.canUse().
        // That call initializes the village faction and selector, so gating on
        // faction first deadlocks initial target acquisition.
        return super.canUse();
    }

    @Override
    protected void findTarget() {
        determineGolemFaction();
        if (faction != null) {
            super.findTarget();
        }
    }

    private boolean determineGolemFaction() {
        IFaction<?> newFaction = VReference.HUNTER_FACTION;
        if (golem.level() instanceof ServerLevel serverLevel) {
            if (VampirismConfig.SERVER.golemAttackNonVillageFaction.get()) {
                newFaction = VillageFactionRelations.findVillageOwnerFaction(serverLevel, golem.position())
                        .orElse(VReference.HUNTER_FACTION);
            }
        }
        if (newFaction != this.faction) {
            IFaction<?> ownerFaction = newFaction;
            this.factionTargetPredicate = VampirismAPI.factionRegistry()
                    .getPredicate(ownerFaction, true, true, false, false, null);
            this.targetConditions.selector(entity -> shouldTarget(ownerFaction, entity));
            this.faction = newFaction;
            if (VILLAGE_DEBUG) {
                LOGGER.info("[VAMPIRISM VILLAGE DEBUG] source=target_goal action={} relation={} villageOwner={} attackerType={} attackerUuid={} attackerFaction={} targetType={} targetUuid={} targetFaction={}",
                        newFaction == null ? "allow_vanilla" : "update_target_selector",
                        newFaction == null ? VillageFactionRelations.Relation.NO_OWNER : VillageFactionRelations.Relation.ALLIED,
                        newFaction != null ? newFaction.getID() : null,
                        golem.getType(),
                        golem.getUUID(),
                        newFaction != null ? newFaction.getID() : null,
                        null,
                        null,
                        null);
            }
            return true;
        }
        return false;
    }

    private boolean shouldTarget(@NotNull IFaction<?> ownerFaction, @NotNull LivingEntity target) {
        if (!(golem.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        VillageFactionRelations.Relation relation = VillageFactionRelations.resolveRelation(serverLevel, golem.position(), target);
        boolean allow = factionTargetPredicate.test(target);
        if (VILLAGE_DEBUG && target != null) {
            String action;
            if (allow && relation == VillageFactionRelations.Relation.ENEMY) {
                action = "allow_enemy_target";
            } else if (allow) {
                action = "allow_faction_target";
            } else if (relation == VillageFactionRelations.Relation.ALLIED) {
                action = "reject_allied_target";
            } else if (relation == VillageFactionRelations.Relation.NEUTRAL) {
                action = "reject_neutral_target";
            } else {
                action = "allow_vanilla";
            }
            LOGGER.info("[VAMPIRISM VILLAGE DEBUG] source=target_goal action={} relation={} villageOwner={} attackerType={} attackerUuid={} attackerFaction={} targetType={} targetUuid={} targetFaction={}",
                    action,
                    relation,
                    ownerFaction.getID(),
                    golem.getType(),
                    golem.getUUID(),
                    ownerFaction.getID(),
                    target.getType(),
                    target.getUUID(),
                    VillageFactionRelations.getEntityFaction(target) != null ? VillageFactionRelations.getEntityFaction(target).getID() : null);
        }
        return allow;
    }
}
