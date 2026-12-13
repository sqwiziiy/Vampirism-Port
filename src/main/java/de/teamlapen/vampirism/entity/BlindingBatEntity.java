package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Server-side port of Forge BlindingBatEntity.
 *
 * <p>The Vampire Forest biome declares the ambient spawn entry in its biome data. This class
 * supplies Forge's placement predicate and collision/liquid checks for that natural spawn path.
 */
public class BlindingBatEntity extends Bat {

    private static final int RESTRICTED_LIFESPAN_TICKS = 600;
    private static final int BLINDNESS_DURATION_TICKS = 80;

    private final TargetingConditions nonVampirePlayerPredicate = TargetingConditions.forCombat()
            .selector(entity -> EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)
                    && VampirismAPI.factionRegistry().getFaction(entity) != VReference.VAMPIRE_FACTION);
    private final TargetingConditions nonVampireMonsterPredicate = TargetingConditions.forCombat()
            .selector(entity -> !Helper.isVampire(entity));

    private boolean restrictLiveSpan;
    private boolean targeting;
    private boolean targetingMob;

    public static boolean spawnPredicate(@NotNull EntityType<? extends BlindingBatEntity> entityType,
                                         @NotNull LevelAccessor world,
                                         MobSpawnType spawnReason,
                                         @NotNull BlockPos pos,
                                         @NotNull RandomSource random) {
        if (world.getBiome(pos).is(ModTags.Biomes.IS_VAMPIRE_BIOME)) {
            return true;
        }
        if (pos.getY() >= world.getSeaLevel()) {
            return false;
        }
        int brightness = world.getMaxLocalRawBrightness(pos);
        if (random.nextBoolean()) {
            return false;
        }
        return brightness <= random.nextInt(4)
                && checkMobSpawnRules(entityType, world, spawnReason, pos, random);
    }

    public BlindingBatEntity(@NotNull EntityType<? extends BlindingBatEntity> type, @NotNull Level level) {
        super(type, level);
    }

    @Override
    public boolean checkSpawnRules(@NotNull LevelAccessor world, @NotNull MobSpawnType spawnReason) {
        return world.isUnobstructed(this, Shapes.create(this.getBoundingBox()))
                && world.isUnobstructed(this)
                && !world.containsAnyLiquid(this.getBoundingBox());
    }

    public void restrictLiveSpan() {
        this.restrictLiveSpan = true;
    }

    public void setTargeting() {
        this.targeting = true;
    }

    @Override
    public void tick() {
        super.tick();

        if (restrictLiveSpan && this.tickCount > RESTRICTED_LIFESPAN_TICKS) {
            DamageHandler.hurtVanilla(this, DamageSources::magic, 10.0F);
        }

        if (!this.level().isClientSide) {
            List<? extends LivingEntity> nearby = targetingMob
                    ? this.level().getEntitiesOfClass(Monster.class, this.getBoundingBox())
                    : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox());
            boolean hit = false;
            for (LivingEntity living : nearby) {
                if (living.isAlive() && !Helper.isVampire(living)) {
                    living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_DURATION_TICKS));
                    hit = true;
                }
            }
            if (targeting && hit) {
                DamageHandler.kill(this, 1000);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        boolean steering = false;
        if (targeting && this.tickCount > 40) {
            targetingMob = false;
            LivingEntity target = this.level().getNearestPlayer(nonVampirePlayerPredicate, this);
            if (target == null) {
                target = this.level().getNearestEntity(Monster.class, nonVampireMonsterPredicate, null,
                        this.getX(), this.getY(), this.getZ(), this.getBoundingBox().inflate(20));
                targetingMob = true;
            }
            if (target != null) {
                Vec3 diff = target.position().add(0, target.getEyeHeight(), 0).subtract(this.position());
                double distance = diff.length();
                if (distance < 20 && distance > 0.001D) {
                    Vec3 movement = diff.scale(0.15D / distance);
                    this.setDeltaMovement(movement);
                    float targetYaw = (float) (Mth.atan2(movement.z, movement.x) * (180F / Math.PI)) - 90.0F;
                    float wrapped = Mth.wrapDegrees(targetYaw - this.getYRot());
                    this.zza = 0.5F;
                    this.setYRot(this.getYRot() + wrapped);
                    steering = true;
                }
            }
        }

        if (!steering) {
            super.customServerAiStep();
        }
    }

    @Override
    public boolean canFreeze() {
        return false;
    }
}
