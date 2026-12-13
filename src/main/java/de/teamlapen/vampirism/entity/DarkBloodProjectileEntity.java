package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Minimal server-safe port of Forge DarkBloodProjectileEntity.
 *
 * <p>Preserves real gameplay behavior required by entity_dark_projectile:
 * direct hit damage, small AoE indirect damage, slowness/blindness debuffs,
 * finite lifetime, and impact particles/sound. Client renderer remains deferred.
 */
public class DarkBloodProjectileEntity extends AbstractHurtingProjectile {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean SOUND_DEBUG = Boolean.getBoolean("vampirism.soundDebug");

    protected float directDamage = 4.0F;
    protected float indirectDamage = 2.0F;
    private boolean initialNoClip;
    private float motionFactor = 0.97F;
    private boolean excludeShooter;
    private boolean gothrough;
    private int maxTicks = 40;

    public DarkBloodProjectileEntity(@NotNull EntityType<? extends DarkBloodProjectileEntity> type, @NotNull Level level) {
        super(type, level);
    }

    public DarkBloodProjectileEntity(@NotNull Level level, @NotNull LivingEntity shooter, double accelX, double accelY, double accelZ) {
        super(ModEntities.DARK_BLOOD_PROJECTILE, shooter, accelX, accelY, accelZ, level);
    }

    public DarkBloodProjectileEntity(@NotNull Level level, double x, double y, double z, double accelX, double accelY, double accelZ) {
        super(ModEntities.DARK_BLOOD_PROJECTILE, x, y, z, accelX, accelY, accelZ, level);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("direct_damage", directDamage);
        tag.putFloat("indirect_damage", indirectDamage);
        tag.putBoolean("gothrough", gothrough);
        tag.putInt("max_ticks", maxTicks);
        tag.putFloat("motion_factor", motionFactor);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        directDamage = tag.getFloat("direct_damage");
        indirectDamage = tag.getFloat("indirect_damage");
        gothrough = tag.getBoolean("gothrough");
        maxTicks = tag.getInt("max_ticks");
        motionFactor = tag.getFloat("motion_factor");
    }

    public void setDamage(float direct, float indirect) {
        directDamage = direct;
        indirectDamage = indirect;
    }

    public void setGothrough(boolean gothrough) {
        this.gothrough = gothrough;
    }

    public void setInitialNoClip() {
        this.initialNoClip = true;
    }

    public void excludeShooter() {
        this.excludeShooter = true;
    }

    public void setMaxTicks(int maxTicks) {
        this.maxTicks = maxTicks;
    }

    public void setMotionFactor(float factor) {
        this.motionFactor = factor;
    }

    public void explode(int distanceSq, @Nullable Entity excludeEntity) {
        Entity shooter = getOwner();
        List<Entity> entities = this.level().getEntities(this, this.getBoundingBox().inflate(distanceSq / 2D),
                EntitySelector.ENTITY_STILL_ALIVE.and(EntitySelector.NO_SPECTATORS)
                        .and(entity -> !(entity instanceof DarkBloodProjectileEntity.Ignore)));
        for (Entity entity : entities) {
            if ((excludeShooter && entity == shooter) || entity == excludeEntity) {
                continue;
            }
            if (entity instanceof LivingEntity living && entity.distanceToSqr(this) < distanceSq) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
                living.hurt(this.damageSources().indirectMagic(this, shooter), indirectDamage);
            }
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            ModParticles.spawnParticlesServer(serverLevel,
                    new GenericParticleOptions(new ResourceLocation("minecraft", "spell_1"), 7, 0xA01010, 0.2F),
                    this.getX(), this.getY(), this.getZ(), 40, 1, 1, 1, 0.0D);
            ModParticles.spawnParticlesServer(serverLevel,
                    new GenericParticleOptions(new ResourceLocation("minecraft", "spell_6"), 10, 0x700505),
                    this.getX(), this.getY(), this.getZ(), 15, 1, 1, 1, 0.0D);
            if (SOUND_DEBUG) {
                LOGGER.info("[VAMPIRISM SOUND DEBUG] sound_play_check id=vampirism:fx.blood_projectile_hit result=ok reason=server_playSound");
            }
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BLOOD_PROJECTILE_HIT(), SoundSource.PLAYERS, 1F, 1F);
        }
        this.discard();
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            Vec3 center = this.position();
            ModParticles.spawnParticlesClient(this.level(),
                    new GenericParticleOptions(new ResourceLocation("minecraft", "spell_4"), 4, 0xA01010, 0.0F),
                    center.x, center.y, center.z, 5, getPickRadius(), this.random);
            if (this.tickCount % 3 == 0) {
                ModParticles.spawnParticleClient(this.level(),
                        new GenericParticleOptions(new ResourceLocation("minecraft", "effect_4"), 12, 0xC01010, 0.4F),
                        center.x, center.y, center.z);
            }
            return;
        }

        if (this.tickCount > this.maxTicks) {
            explode(4, null);
        }
    }

    @Override
    protected float getInertia() {
        return motionFactor;
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    @Override
    protected @NotNull ParticleOptions getTrailParticle() {
        return ParticleTypes.SMOKE;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    public float getPickRadius() {
        return 0.5F;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void onHit(@NotNull HitResult result) {
        if (!this.level().isClientSide) {
            if (initialNoClip && this.tickCount <= 20 && result.getType() == HitResult.Type.BLOCK) {
                return;
            }

            Entity hitEntity = null;
            if (result.getType() == HitResult.Type.ENTITY) {
                hitEntity = ((EntityHitResult) result).getEntity();
                if (hitEntity instanceof DarkBloodProjectileEntity) {
                    return;
                }
                applyDirectHit(hitEntity);
            }

            if (!gothrough) {
                explode(4, hitEntity);
            }
        }
    }

    /**
     * Phase 21U + Phase 23A: Override to prevent projectile from hitting its owner.
     * This fixes the "inverted targeting" bug where projectiles hit the shooter.
     *
     * Phase 23A: Added tick-based grace period for foolproof self-hit prevention
     * on high-latency servers.
     */
    @Override
    protected boolean canHitEntity(@NotNull Entity entity) {
        if (!super.canHitEntity(entity)) {
            return false;
        }
        
        // Phase 23A: Grace period - cannot hit owner during first 2 ticks
        // This prevents self-hits even on high-velocity projectiles or laggy servers
        Entity owner = this.getOwner();
        if (owner != null && this.tickCount < 2 && entity.getUUID().equals(owner.getUUID())) {
            return false;
        }
        
        // Never hit the owner (shooter) - UUID check
        if (owner != null && entity.getUUID().equals(owner.getUUID())) {
            return false;
        }
        
        // Don't hit other projectiles
        if (entity instanceof DarkBloodProjectileEntity) {
            return false;
        }
        
        return true;
    }

    private void applyDirectHit(@NotNull Entity entity) {
        entity.hurt(this.damageSources().indirectMagic(this, getOwner()), directDamage);
        if (entity instanceof LivingEntity living && this.random.nextInt(3) == 0) {
            living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
            living.knockback(1.0F, -this.getDeltaMovement().x, -this.getDeltaMovement().z);
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        }
    }

    public interface Ignore {
    }
}
