package de.teamlapen.vampirism.entity.vampire;

import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.api.entity.vampire.IVampireBaron;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.ai.goals.AttackRangedDarkBloodGoal;
import de.teamlapen.vampirism.entity.ai.goals.FleeGarlicVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.LookAtClosestVisibleGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Elite vampire boss that drops Pure Blood by level.
 *
 * <p>Minion spawning and Vampire Lord progression remain deferred. This class preserves
 * Forge's level scaling, enraged state, melee/ranged combat switching, sunlight escape,
 * garlic avoidance, and player/baron targeting.
 */
public class VampireBaronEntity extends VampireBaseEntity implements IVampireBaron {

    public static final int MAX_LEVEL = 4;
    private static final int ENRAGED_TRANSITION_TIME = 15;
    private static final EntityDataAccessor<Integer> LEVEL =
            SynchedEntityData.defineId(VampireBaronEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED =
            SynchedEntityData.defineId(VampireBaronEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> LADY =
            SynchedEntityData.defineId(VampireBaronEntity.class, EntityDataSerializers.BOOLEAN);

    private int attackDecisionCounter;
    private boolean rangedAttack;
    private boolean prevAttacking;
    private int followingEntities;
    private int enragedTransitionTime;

    public VampireBaronEntity(@NotNull EntityType<? extends VampireBaronEntity> type, @NotNull Level level) {
        super(type, level, true);
        this.garlicResist = EnumStrength.MEDIUM;
        this.hasArms = true;
    }

    public static boolean spawnPredicateBaron(@NotNull EntityType<? extends VampireBaronEntity> entityType,
                                              @NotNull LevelAccessor world, @NotNull MobSpawnType spawnReason,
                                              @NotNull BlockPos pos, @NotNull RandomSource random) {
        return world.getBiome(pos).is(ModTags.Biomes.IS_VAMPIRE_BIOME)
                && world.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && Mob.checkMobSpawnRules(entityType, world, spawnReason, pos, random);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return VampireBaseEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, BalanceMobProps.mobProps.VAMPIRE_BARON_MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, BalanceMobProps.mobProps.VAMPIRE_BARON_ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, BalanceMobProps.mobProps.VAMPIRE_BARON_MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, 5);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("level", getEntityLevel());
        tag.putBoolean("lady", isLady());
    }

    @Override
    public void aiStep() {
        if (!prevAttacking && this.getTarget() != null) {
            prevAttacking = true;
            updateEntityAttributes(true);
        }
        if (prevAttacking && this.getTarget() == null) {
            prevAttacking = false;
            this.rangedAttack = false;
            this.attackDecisionCounter = 0;
            updateEntityAttributes(false);
        }
        if (!this.level().isClientSide && this.isGettingSundamage(level())) {
            this.teleportAway();
        }
        if (!this.level().isClientSide && this.getTarget() != null && this.tickCount % 128 == 0) {
            if (rangedAttack) {
                if (this.random.nextInt(2) == 0 && this.navigation.createPath(this.getTarget(), 0) != null) {
                    rangedAttack = false;
                }
            } else if (attackDecisionCounter > 4 || this.random.nextInt(6) == 0) {
                rangedAttack = true;
                attackDecisionCounter = 0;
            }
            if (getEntityLevel() > 3 && this.random.nextInt(9) == 0) {
                this.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60));
            }
        }
        if (this.level().isClientSide()) {
            if (isEnraged() && enragedTransitionTime < ENRAGED_TRANSITION_TIME) {
                enragedTransitionTime++;
            } else if (!isEnraged() && enragedTransitionTime > 0) {
                enragedTransitionTime--;
            }
        }
        super.aiStep();
    }

    @Override
    protected float calculateFireDamage(float amount) {
        return (float) (amount * BalanceMobProps.mobProps.VAMPIRE_BARON_FIRE_VULNERABILITY);
    }

    @Override
    public boolean checkSpawnRules(@NotNull LevelAccessor world, @NotNull MobSpawnType spawnReason) {
        if (Mth.floor(this.getBoundingBox().minY) < 60) {
            return false;
        }
        BlockPos pos = BlockPos.containing(this.getX(), this.getBoundingBox().minY, this.getZ());
        return world.getBlockState(pos.below()).is(ModTags.Blocks.CURSED_EARTH)
                && super.checkSpawnRules(world, spawnReason);
    }

    @Override
    public void decreaseFollowerCount() {
        followingEntities = Math.max(0, followingEntities - 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        getEntityData().define(LEVEL, -1);
        getEntityData().define(ENRAGED, false);
        getEntityData().define(LADY, false);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        boolean hurt = super.doHurtTarget(entity);
        if (hurt && entity instanceof LivingEntity living) {
            float timeMultiplier = 1F;
            int maxRandomAmplifier = 1;
            if (entity instanceof Player player) {
                int playerLevel = FactionPlayerHandler.getOpt(player)
                        .map(FactionPlayerHandler::getCurrentLevel)
                        .orElse(0);
                float levelDelta = (this.getEntityLevel() + 1) - playerLevel / 3F;
                timeMultiplier = levelDelta + 1;
                maxRandomAmplifier = levelDelta < 1.5F ? 1 : (levelDelta < 3 ? 2 : 3);
            }
            if (entity instanceof VampireBaronEntity) {
                living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 5));
            }
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) (200 * timeMultiplier),
                    random.nextInt(maxRandomAmplifier)));
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (100 * timeMultiplier),
                    random.nextInt(maxRandomAmplifier)));
            attackDecisionCounter = 0;
        }
        return hurt;
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor world, @NotNull DifficultyInstance difficulty,
                                        @NotNull MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        this.getEntityData().set(LADY, this.getRandom().nextBoolean());
        if (reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWN_EGG) {
            this.setEntityLevel(getRandom().nextInt(getMaxEntityLevel() + 1));
        }
        return super.finalizeSpawn(world, difficulty, reason, spawnData, dataTag);
    }

    public float getEnragedProgress() {
        return enragedTransitionTime / (float) ENRAGED_TRANSITION_TIME;
    }

    @Override
    public int getEntityLevel() {
        return getEntityData().get(LEVEL);
    }

    @Override
    public int getExperienceReward() {
        return 20 + 5 * Math.max(getEntityLevel(), 0);
    }

    @Override
    public int getFollowingCount() {
        return followingEntities;
    }

    @Override
    public int getMaxEntityLevel() {
        return MAX_LEVEL;
    }

    @Override
    public int getMaxFollowerCount() {
        return (int) (BalanceMobProps.mobProps.ADVANCED_VAMPIRE_MAX_FOLLOWER
                * Math.max(getEntityLevel(), 0) / (float) getMaxEntityLevel() * 2F);
    }

    @Override
    public int getMaxHeadXRot() {
        return 5;
    }

    @Override
    public int getMaxHeadYRot() {
        return 5;
    }

    @Override
    public @NotNull LivingEntity getRepresentingEntity() {
        return this;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        attackDecisionCounter++;
        return super.hurt(source, amount);
    }

    @Override
    public boolean increaseFollowerCount() {
        if (followingEntities < getMaxFollowerCount()) {
            followingEntities++;
            return true;
        }
        return false;
    }

    public boolean isEnraged() {
        return getEntityData().get(ENRAGED);
    }

    public boolean isLady() {
        return getEntityData().get(LADY);
    }

    public void setLady(boolean lady) {
        getEntityData().set(LADY, lady);
    }

    @Override
    public boolean killedEntity(@NotNull ServerLevel world, @NotNull LivingEntity entity) {
        boolean result = super.killedEntity(world, entity);
        if (entity instanceof VampireBaronEntity) {
            this.setHealth(this.getMaxHealth());
        }
        return result;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setEntityLevel(tag.contains("level") ? Mth.clamp(tag.getInt("level"), 0, MAX_LEVEL) : -1);
        this.getEntityData().set(LADY, tag.getBoolean("lady"));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(4, new FleeGarlicVampireGoal(this, 0.9F, false));
        this.goalSelector.addGoal(5, new BaronAIAttackMelee(this, 1.0F));
        this.goalSelector.addGoal(6, new BaronAIAttackRanged(this, 60, 64, 6, 4));
        this.goalSelector.addGoal(6, new AvoidEntityGoal<>(this, Player.class, 6.0F, 0.6, 0.7F,
                input -> input != null && !isLowerLevel(input)));
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 0.2));
        this.goalSelector.addGoal(9, new LookAtClosestVisibleGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isLowerLevel));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, VampireBaronEntity.class, true, false));
    }

    @Override
    public void setEntityLevel(int level) {
        if (level >= 0) {
            getEntityData().set(LEVEL, Mth.clamp(level, 0, MAX_LEVEL));
            this.updateEntityAttributes(false);
            float healthPercentage = this.getHealth() / this.getMaxHealth();
            this.setHealth(this.getMaxHealth() * healthPercentage);
            this.setCustomName(this.getType().getDescription().copy()
                    .append(Component.translatable("entity.vampirism.vampire_baron.level", getEntityLevel() + 1)));
        } else {
            this.setCustomName(null);
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        this.getEntityData().set(ENRAGED, target != null);
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public int suggestEntityLevel(@NotNull Difficulty difficulty) {
        int avg = Math.round(((difficulty.avgPercLevel / 100F - 5 / 14F) / (1F - 5 / 14F)) * MAX_LEVEL);
        int max = Math.round(((difficulty.maxPercLevel / 100F - 5 / 14F) / (1F - 5 / 14F)) * MAX_LEVEL);
        int min = Math.round(((difficulty.minPercLevel / 100F - 5 / 14F) / (1F - 5 / 14F)) * MAX_LEVEL);
        return switch (random.nextInt(7)) {
            case 0 -> min;
            case 1 -> max + 1;
            case 2 -> avg;
            case 3 -> avg + 1;
            case 4, 5 -> random.nextInt(MAX_LEVEL + 1);
            default -> random.nextInt(Math.max(2, max - min + 2)) + min;
        };
    }

    protected void updateEntityAttributes(boolean aggressive) {
        double improvement = BalanceMobProps.mobProps.VAMPIRE_BARON_IMPROVEMENT_PER_LEVEL;
        int level = Math.max(getEntityLevel(), 0);
        AttributeInstance followRange = this.getAttribute(Attributes.FOLLOW_RANGE);
        if (followRange != null) {
            followRange.setBaseValue(aggressive ? 20D : 5D);
        }
        AttributeInstance movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            double speed = aggressive
                    ? BalanceMobProps.mobProps.VAMPIRE_BARON_MOVEMENT_SPEED * Math.pow((improvement - 1) / 5 + 1, level)
                    : BalanceMobProps.mobProps.VAMPIRE_BARON_MOVEMENT_SPEED * Math.pow(improvement, level) / 3;
            movement.setBaseValue(speed);
        }
        float healthPercentage = getHealth() / getMaxHealth();
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(BalanceMobProps.mobProps.VAMPIRE_BARON_MAX_HEALTH * Math.pow(improvement, level));
        }
        setHealth(healthPercentage * getMaxHealth());
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(BalanceMobProps.mobProps.VAMPIRE_BARON_ATTACK_DAMAGE * Math.pow(improvement, level));
        }
    }

    private boolean isLowerLevel(@NotNull LivingEntity entity) {
        if (entity instanceof Player player) {
            int playerLevel = FactionPlayerHandler.getOpt(player)
                    .map(FactionPlayerHandler::getCurrentLevel)
                    .orElse(0);
            return (playerLevel - 8) / 2F - this.getEntityLevel() <= 0;
        }
        return false;
    }

    private void teleportAway() {
        this.setInvisible(true);
        if (this.level() instanceof ServerLevel serverLevel) {
            ModParticles.spawnParticlesServer(serverLevel,
                    new GenericParticleOptions(new ResourceLocation("minecraft", "effect_6"), 10, 0x0A0A0A, 0.6F),
                    this.getX(), this.getY(), this.getZ(), 20, 1, 1, 1, 0.0D);
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1F, 1F);
        this.discard();
    }

    private class BaronAIAttackMelee extends MeleeAttackGoal {
        BaronAIAttackMelee(@NotNull PathfinderMob creature, double speed) {
            super(creature, speed, false);
        }

        @Override
        public boolean canContinueToUse() {
            return !VampireBaronEntity.this.rangedAttack && super.canContinueToUse();
        }

        @Override
        public boolean canUse() {
            return !VampireBaronEntity.this.rangedAttack && super.canUse();
        }
    }

    private class BaronAIAttackRanged extends AttackRangedDarkBloodGoal {
        BaronAIAttackRanged(VampireBaronEntity entity, int cooldown, int maxDistance, float damage, float indirectDamage) {
            super(entity, cooldown, maxDistance, damage, indirectDamage);
        }

        @Override
        public boolean canUse() {
            return VampireBaronEntity.this.getTarget() != null
                    && (VampireBaronEntity.this.rangedAttack || VampireBaronEntity.this.getNavigation().isDone());
        }
    }
}
