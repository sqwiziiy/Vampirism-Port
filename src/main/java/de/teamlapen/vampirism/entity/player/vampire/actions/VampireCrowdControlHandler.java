package de.teamlapen.vampirism.entity.player.vampire.actions;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class VampireCrowdControlHandler {
    private static final Map<UUID, FrozenMob> FROZEN_MOBS = new HashMap<>();
    private static final Map<UUID, FearedMob> FEARED_MOBS = new HashMap<>();

    private VampireCrowdControlHandler() {
    }

    public static void freeze(@NotNull Mob mob, @NotNull LivingEntity source, int ticks) {
        UUID id = mob.getUUID();
        FrozenMob existing = FROZEN_MOBS.get(id);
        if (existing != null) {
            existing.ticks = Math.max(existing.ticks, ticks);
        } else {
            FROZEN_MOBS.put(id, new FrozenMob(mob.level().dimension(), source.getUUID(), mob.isNoAi(), ticks));
        }
        mob.setNoAi(true);
        mob.getNavigation().stop();
        mob.setTarget(null);
        mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
    }

    public static void unfreezeForCaster(@NotNull ServerLevel level, @NotNull UUID casterId) {
        Iterator<Map.Entry<UUID, FrozenMob>> iterator = FROZEN_MOBS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, FrozenMob> entry = iterator.next();
            FrozenMob state = entry.getValue();
            if (!state.dimension.equals(level.dimension()) || !state.source.equals(casterId)) {
                continue;
            }
            Entity entity = level.getEntity(entry.getKey());
            if (entity instanceof Mob mob && mob.isAlive()) {
                mob.setNoAi(state.wasNoAi);
            }
            iterator.remove();
        }
    }

    public static void fear(@NotNull Mob mob, @NotNull LivingEntity source, int ticks) {
        FEARED_MOBS.put(mob.getUUID(), new FearedMob(mob.level().dimension(), source.getUUID(), ticks));
        clearCombatIntent(mob);
        knockAway(mob, source, 1.5D);
    }

    /** New group-defense goals must not reacquire the source of active fear. */
    public static boolean isFearedOf(@NotNull Mob mob, @NotNull LivingEntity source) {
        FearedMob state = FEARED_MOBS.get(mob.getUUID());
        return state != null && state.dimension.equals(mob.level().dimension())
                && state.source.equals(source.getUUID());
    }

    public static void tick(@NotNull ServerLevel level) {
        tickFrozen(level);
        tickFeared(level);
    }

    private static void tickFrozen(@NotNull ServerLevel level) {
        Iterator<Map.Entry<UUID, FrozenMob>> iterator = FROZEN_MOBS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, FrozenMob> entry = iterator.next();
            FrozenMob state = entry.getValue();
            if (!state.dimension.equals(level.dimension())) {
                continue;
            }
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                iterator.remove();
                continue;
            }
            if (--state.ticks <= 0) {
                mob.setNoAi(state.wasNoAi);
                iterator.remove();
                continue;
            }
            mob.setNoAi(true);
            mob.getNavigation().stop();
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
        }
    }

    private static void tickFeared(@NotNull ServerLevel level) {
        Iterator<Map.Entry<UUID, FearedMob>> iterator = FEARED_MOBS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, FearedMob> entry = iterator.next();
            FearedMob state = entry.getValue();
            if (!state.dimension.equals(level.dimension())) {
                continue;
            }
            Entity entity = level.getEntity(entry.getKey());
            Entity source = level.getEntity(state.source);
            if (!(entity instanceof Mob mob) || !(source instanceof LivingEntity livingSource) || !mob.isAlive()) {
                iterator.remove();
                continue;
            }
            if (--state.ticks <= 0) {
                iterator.remove();
                continue;
            }
            if (mob.getTarget() == livingSource) {
                clearCombatIntent(mob);
            }
        }
    }

    private static void clearCombatIntent(@NotNull Mob mob) {
        mob.targetSelector.getRunningGoals()
                .filter(goal -> goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.target.TargetGoal)
                .forEach(net.minecraft.world.entity.ai.goal.WrappedGoal::stop);
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
        mob.setLastHurtMob(null);
        mob.getNavigation().stop();
    }

    private static void knockAway(@NotNull Mob mob, @NotNull LivingEntity source, double strength) {
        Vec3 delta = mob.position().subtract(source.position());
        if (delta.horizontalDistanceSqr() < 1.0E-6D) {
            delta = Vec3.directionFromRotation(0, source.getYRot());
        }
        mob.knockback(strength, -delta.x, -delta.z);
        mob.hurtMarked = true;
    }

    private static final class FrozenMob {
        private final ResourceKey<Level> dimension;
        private final UUID source;
        private final boolean wasNoAi;
        private int ticks;

        private FrozenMob(ResourceKey<Level> dimension, UUID source, boolean wasNoAi, int ticks) {
            this.dimension = dimension;
            this.source = source;
            this.wasNoAi = wasNoAi;
            this.ticks = ticks;
        }
    }

    private static final class FearedMob {
        private final ResourceKey<Level> dimension;
        private final UUID source;
        private int ticks;

        private FearedMob(ResourceKey<Level> dimension, UUID source, int ticks) {
            this.dimension = dimension;
            this.source = source;
            this.ticks = ticks;
        }
    }
}
