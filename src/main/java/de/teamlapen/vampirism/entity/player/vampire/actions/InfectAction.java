package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.entity.IBiteableEntity;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class InfectAction extends DefaultVampireAction {
    private static final Logger LOGGER = LogManager.getLogger(InfectAction.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    private static final double INFECT_REACH = 4.0D;
    private static final double REAR_ARC_DOT_THRESHOLD = -0.5D;


    @Override
    public boolean canBeUsedBy(@NotNull IVampirePlayer vampire) {
        Player player = vampire.getRepresentingPlayer();
        if (VampirismConfig.SERVER.disableFangInfection.get()) {
            return false;
        }
        LivingEntity target = raycastTarget(player).orElse(null);
        if (target == null) {
            return false;
        }
        if (!isBehindTarget(target, player)) {
            return false;
        }
        if (target instanceof Player targetPlayer) {
            return vampire.getLevel() >= 4
                    && de.teamlapen.vampirism.util.Helper.canBecomeVampire(targetPlayer)
                    && !UtilLib.canReallySee(target, player, false);
        }
        if (target.getType() == EntityType.IRON_GOLEM || UtilLib.canReallySee(target, player, false)) {
            return false;
        }
        IBiteableEntity biteable = resolveBiteable(target);
        return biteable == null ? target instanceof PathfinderMob : biteable.canBeInfected(vampire);
    }

    @Override
    protected boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        Player player = vampire.getRepresentingPlayer();
        LivingEntity target = context.targetEntity()
                .filter(LivingEntity.class::isInstance)
                .map(LivingEntity.class::cast)
                .orElseGet(() -> raycastTarget(player).orElse(null));
        if (target == null) {
            return false;
        }
        IBiteableEntity biteable = resolveBiteable(target);
        if (!canInfect(vampire, biteable, target, player)) {
            return false;
        }
        boolean applied = biteable != null && biteable.tryInfect(vampire);
        if (!applied || !target.hasEffect(ModEffects.SANGUINARE.get())) {
            SanguinareEffect.addRandom(target, target instanceof Player);
            if (!target.hasEffect(ModEffects.SANGUINARE.get())) {
                // Hard fallback to guarantee gameplay loop even if conversion wrapper fails.
                target.addEffect(new MobEffectInstance(ModEffects.SANGUINARE.get(), 20 * 900, 0, false, true));
            }
        }
        player.awardStat(ModStats.infected_creatures);
        if (LORD_DEBUG && player instanceof ServerPlayer serverPlayer) {
            int newValue = serverPlayer.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(ModStats.infected_creatures));
            LOGGER.info("[VAMPIRISM LORD DEBUG] infection stat awarded player={} entity={} stat={} newValue={}",
                    player.getGameProfile().getName(),
                    target.getType().builtInRegistryHolder().key().location(),
                    ModStats.infected_creatures,
                    newValue);
        }
        if (ModSounds.VAMPIRE_BITE != null) {
            target.level().playSound(
                    null,
                    target.getX(),
                    target.getY() + target.getEyeHeight() * 0.5D,
                    target.getZ(),
                    ModSounds.VAMPIRE_BITE,
                    SoundSource.HOSTILE,
                    1.25F,
                    1.0F
            );
        }
        return true;
    }

    private static boolean canInfect(@NotNull IVampirePlayer vampire, @org.jetbrains.annotations.Nullable IBiteableEntity biteable, @NotNull LivingEntity target, @NotNull Player player) {
        if (!isBehindTarget(target, player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.action.infect_from_behind"), true);
            return false;
        }
        if (target instanceof Player targetPlayer) {
            if (vampire.isRemote() || vampire.getLevel() < 4 || !de.teamlapen.vampirism.util.Helper.canBecomeVampire(targetPlayer)) {
                return false;
            }
            return !UtilLib.canReallySee(target, player, false);
        }
        if (!vampire.isRemote() && target.getType() == EntityType.IRON_GOLEM) {
            return false;
        }
        if (biteable != null && !biteable.canBeInfected(vampire)) {
            return false;
        }
        if (biteable == null && !(target instanceof PathfinderMob)) {
            return false;
        }
        return !UtilLib.canReallySee(target, player, false);
    }

    private static IBiteableEntity resolveBiteable(@NotNull LivingEntity target) {
        if (target instanceof IBiteableEntity biteable) {
            return biteable;
        }
        if (target instanceof PathfinderMob mob) {
            return VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
        }
        return null;
    }

    private static boolean isBehindTarget(@NotNull LivingEntity target, @NotNull Player attacker) {
        double dx = attacker.getX() - target.getX();
        double dz = attacker.getZ() - target.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4D) {
            return false;
        }
        dx /= len;
        dz /= len;
        return target.getLookAngle().x * dx + target.getLookAngle().z * dz < REAR_ARC_DOT_THRESHOLD;
    }

    private static @NotNull Optional<LivingEntity> raycastTarget(@NotNull Player player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 reach = eye.add(look.scale(INFECT_REACH));

        HitResult blockHit = player.level().clip(new ClipContext(eye, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDistSqr = blockHit.getType() == HitResult.Type.MISS
                ? INFECT_REACH * INFECT_REACH
                : eye.distanceToSqr(blockHit.getLocation());

        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(INFECT_REACH)).inflate(1.0D);
        Entity bestEntity = null;
        double bestDistSqr = maxDistSqr;

        for (Entity entity : player.level().getEntities(player, searchBox, e -> e instanceof LivingEntity && e.isPickable() && e.isAlive() && !e.isSpectator())) {
            AABB box = entity.getBoundingBox().inflate(entity.getPickRadius());
            Optional<Vec3> intercept = box.clip(eye, reach);
            if (box.contains(eye)) {
                if (0.0D <= bestDistSqr) {
                    bestEntity = entity;
                    bestDistSqr = 0.0D;
                }
            } else if (intercept.isPresent()) {
                double distSqr = eye.distanceToSqr(intercept.get());
                if (distSqr < bestDistSqr) {
                    bestEntity = entity;
                    bestDistSqr = distSqr;
                }
            }
        }

        if (bestEntity instanceof LivingEntity living) {
            return Optional.of(living);
        }
        return Optional.empty();
    }

    @Override
    public int getCooldown(@NotNull IVampirePlayer player) {
        return 40;
    }

    @Override
    public boolean isEnabled() {
        return !VampirismConfig.SERVER.disableFangInfection.get();
    }
}
