package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IEntityWithHome;
import de.teamlapen.vampirism.api.entity.IVampirismEntity;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Minimal Fabric base for real Vampirism mobs.
 *
 * <p>Phase 9F ports only Forge behavior that is self-contained without concrete
 * vampire mob registrations: home persistence, peaceful despawn, random tick
 * hooks, vanilla hostile sounds, low-light checks, and the vanilla move-to-home
 * goal. The registered Forge-compatible IMob pairs use a guarded 256-tick replacement path.
 */
public abstract class VampirismEntity extends PathfinderMob implements IEntityWithHome, IVampirismEntity {
    private static final Logger LOGGER = LogManager.getLogger();

    public static boolean spawnPredicateVampireFog(@NotNull LevelAccessor world, @NotNull BlockPos blockPos) {
        return world.getBiome(blockPos).is(ModTags.Biomes.IS_VAMPIRE_BIOME)
                || (world instanceof Level level && VampirismAPI.getVampirismWorld(level)
                        .map(vw -> vw.isInsideArtificialVampireFogArea(blockPos))
                        .orElse(false));
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return PathfinderMob.createLivingAttributes()
                .add(Attributes.ATTACK_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 16)
                .add(Attributes.ATTACK_KNOCKBACK);
    }

    private final @NotNull Goal moveTowardsRestriction;
    protected boolean hasArms = true;
    protected boolean peaceful = false;
    /**
     * Whether the home should be saved to NBT.
     */
    protected boolean saveHome = false;

    @Nullable
    private AABB home;
    private boolean moveTowardsRestrictionAdded = false;
    private int moveTowardsRestrictionPrio = -1;
    private boolean doImobConversion;
    // Mob invokes registerGoals from its constructor, so don't reset this field
    // with an explicit initializer after the subclass has installed the goal.
    @Nullable
    private FactionAllyAssistGoal factionAllyAssistGoal;

    /**
     * Counter which reaches zero every 70 to 120 ticks.
     */
    private int randomTickDivider;

    protected VampirismEntity(@NotNull EntityType<? extends VampirismEntity> type, @NotNull Level world) {
        super(type, world);
        this.moveTowardsRestriction = new MoveTowardsRestrictionGoal(this, 1.0F);
    }

    protected final void registerFactionAllyAssistGoal(int priority) {
        if (FactionAllyAssistGoal.isCombatNpc(this)) {
            this.factionAllyAssistGoal = new FactionAllyAssistGoal(this);
            this.targetSelector.addGoal(priority, this.factionAllyAssistGoal);
        }
    }

    @Nullable
    FactionAllyAssistGoal getFactionAllyAssistGoal() {
        return this.factionAllyAssistGoal;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        // Only the four ordinary combat-NPC families install this goal.
        boolean observe = amount > 0 && factionAllyAssistGoal != null
                && VampirismConfig.SERVER.factionAllyAssist.get()
                && this.level() instanceof ServerLevel
                && source.getEntity() instanceof LivingEntity;
        float healthBefore = observe ? this.getHealth() : 0;
        float absorptionBefore = observe ? this.getAbsorptionAmount() : 0;
        boolean hurt = super.hurt(source, amount);
        // React after successful vanilla/Fabric admission and actual loss
        // (including lethal hits and absorption), never a blocked/zero hit.
        if (observe && hurt && (this.getHealth() < healthBefore || this.getAbsorptionAmount() < absorptionBefore)
                && source.getEntity() instanceof LivingEntity attacker) {
            factionAllyAssistGoal.alertNearby(attacker);
        }
        return hurt;
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (saveHome && home != null) {
            int[] savedHome = {
                    (int) home.minX,
                    (int) home.minY,
                    (int) home.minZ,
                    (int) home.maxX,
                    (int) home.maxY,
                    (int) home.maxZ
            };
            tag.putIntArray("home", savedHome);
            if (moveTowardsRestrictionAdded && moveTowardsRestrictionPrio > -1) {
                tag.putInt("homeMovePrio", moveTowardsRestrictionPrio);
            }
        }
    }

    @Override
    public void aiStep() {
        if (hasArms) {
            this.updateSwingTime();
        }
        super.aiStep();
    }

    @Override
    public boolean checkSpawnRules(@NotNull LevelAccessor world, @NotNull MobSpawnType spawnReason) {
        return (peaceful || world.getDifficulty() != Difficulty.PEACEFUL)
                && super.checkSpawnRules(world, spawnReason);
    }

    @Nullable
    @Override
    public AABB getHome() {
        return home;
    }

    @Override
    public @NotNull BlockPos getHomePosition() {
        return getRestrictCenter();
    }

    @Override
    public boolean isWithinHomeDistance(double x, double y, double z) {
        return home == null || home.contains(new Vec3(x, y, z));
    }

    @Override
    public boolean isWithinRestriction() {
        return this.isWithinHomeDistance(getX(), getY(), getZ());
    }

    @Override
    public boolean isWithinRestriction(@NotNull BlockPos pos) {
        return this.isWithinHomeDistance(pos);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("home")) {
            saveHome = true;
            int[] savedHome = tag.getIntArray("home");
            if (savedHome.length >= 6) {
                this.setHome(new AABB(savedHome[0], savedHome[1], savedHome[2], savedHome[3], savedHome[4], savedHome[5]));
            }
            if (tag.contains("homeMovePrio")) {
                this.setMoveTowardsRestriction(tag.getInt("homeMovePrio"), true);
            }
        }
    }

    @Override
    public void restrictTo(@NotNull BlockPos pos, int distance) {
        this.setHomeArea(pos, distance);
    }

    @Override
    public void setHome(@Nullable AABB home) {
        this.home = home;
        if (home != null) {
            int x = (int) (home.minX + (home.maxX - home.minX) / 2);
            int y = (int) (home.minY + (home.maxY - home.minY) / 2);
            int z = (int) (home.minZ + (home.maxZ - home.minZ) / 2);
            super.restrictTo(new BlockPos(x, y, z), (int) home.getSize());
        } else {
            super.restrictTo(new BlockPos(0, 0, 0), -1);
        }
    }

    @Override
    public void setHomeArea(@NotNull BlockPos pos, int radius) {
        this.setHome(new AABB(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius)));
    }

    @Override
    public void tick() {
        super.tick();
        checkImobConversion();
        if (!this.level().isClientSide && !peaceful && this.level().getDifficulty() == Difficulty.PEACEFUL) {
            this.discard();
        }
    }

    protected void enableImobConversion() {
        if (!(this instanceof IFactionEntity)) {
            throw new IllegalStateException("Can only enable IMob conversion for faction entities");
        }
        this.doImobConversion = true;
    }

    protected void disableImobConversion() {
        this.doImobConversion = false;
    }

    /** Returns the paired registered entity type for the requested marker state. */
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return this.getType();
    }

    /** Narrow injection point for a failed-creation regression fixture. */
    @Nullable
    protected Entity createImobReplacement(@NotNull EntityType<?> type, @NotNull ServerLevel level) {
        return type.create(level);
    }

    /** Narrow insertion seam; the production implementation always delegates to the server level. */
    protected boolean addImobReplacement(@NotNull ServerLevel level, @NotNull Entity replacement) {
        return level.addFreshEntity(replacement);
    }

    private void checkImobConversion() {
        if (!doImobConversion || this.level().isClientSide || (this.tickCount & 255) != 0 || !this.isAlive()) {
            return;
        }
        if (!(this.level() instanceof ServerLevel serverLevel)
                || !(this instanceof IFactionEntity factionEntity)
                || serverLevel.getEntity(this.getUUID()) != this) {
            return;
        }

        boolean currentImob = this instanceof Enemy;
        Optional<Boolean> desiredImob = ImobConversionPolicy.resolve(
                serverLevel.getServer(), factionEntity.getFaction(), VampirismConfig.SERVER.entityIMob.get());
        if (desiredImob.isEmpty() || desiredImob.get() == currentImob) {
            return;
        }

        EntityType<?> replacementType = this.getIMobTypeOpt(desiredImob.get());
        if (replacementType == null || replacementType == this.getType()) {
            return;
        }
        replaceWithImob(serverLevel, replacementType, factionEntity.getFaction(), desiredImob.get());
    }

    private boolean replaceWithImob(@NotNull ServerLevel serverLevel, @NotNull EntityType<?> replacementType,
                                    @NotNull de.teamlapen.vampirism.api.entity.factions.IFaction<?> sourceFaction,
                                    boolean expectedEnemy) {
        // Entity NBT does not carry mount/passenger or leash-holder relationships. Wait until
        // vanilla has safely detached them instead of silently breaking those links.
        if (this.isPassenger() || !this.getPassengers().isEmpty() || this.isLeashed()) {
            return false;
        }

        Entity replacement = null;
        try {
            replacement = this.createImobReplacement(replacementType, serverLevel);
            if (!(replacement instanceof LivingEntity living)
                    || replacement.getType() != replacementType
                    || replacement.level() != serverLevel) {
                discardImobReplacement(replacement);
                return false;
            }

            CompoundTag entityState = new CompoundTag();
            this.saveWithoutId(entityState);
            living.load(entityState);
            if (!living.isAlive()
                    || (living instanceof Enemy) != expectedEnemy
                    || !(living instanceof IFactionEntity replacementFaction)
                    || !Objects.equals(sourceFaction.getID(), replacementFaction.getFaction().getID())) {
                discardImobReplacement(replacement);
                return false;
            }

            UUID replacementUuid = Mth.createInsecureUUID(this.random);
            if (serverLevel.getEntity(replacementUuid) != null) {
                discardImobReplacement(replacement);
                return false;
            }
            living.setUUID(replacementUuid);

            // Insert and read back the new incarnation before retiring the old one. A rejected
            // or partially completed insertion leaves the source alive and authoritative.
            if (!this.addImobReplacement(serverLevel, replacement)
                    || serverLevel.getEntity(replacementUuid) != replacement) {
                discardImobReplacement(replacement);
                return false;
            }

            this.remove(RemovalReason.DISCARDED);
            if (!this.isRemoved()) {
                discardImobReplacement(replacement);
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            discardImobReplacement(replacement);
            LOGGER.warn("Could not safely replace {} with {}; retaining the source entity",
                    this.getType(), replacementType, exception);
            return false;
        }
    }

    private static void discardImobReplacement(@Nullable Entity replacement) {
        if (replacement != null && !replacement.isRemoved()) {
            replacement.discard();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (--this.randomTickDivider <= 0) {
            this.randomTickDivider = 70 + random.nextInt(50);
            this.onRandomTick();
        }
    }

    /**
     * Removes the MoveTowardsRestriction goal.
     */
    protected void disableMoveTowardsRestriction() {
        if (moveTowardsRestrictionAdded) {
            this.goalSelector.removeGoal(moveTowardsRestriction);
            moveTowardsRestrictionAdded = false;
        }
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HOSTILE_DEATH;
    }

    @NotNull
    @Override
    public LivingEntity.Fallsounds getFallSounds() {
        return new LivingEntity.Fallsounds(SoundEvents.HOSTILE_SMALL_FALL, SoundEvents.HOSTILE_BIG_FALL);
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        return SoundEvents.HOSTILE_HURT;
    }

    @NotNull
    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.HOSTILE_SWIM;
    }

    @NotNull
    @Override
    protected SoundEvent getSwimSplashSound() {
        return SoundEvents.HOSTILE_SPLASH;
    }

    protected boolean isLowLightLevel(@NotNull LevelAccessor world) {
        BlockPos pos = new BlockPos((int) this.getX(), (int) this.getBoundingBox().minY, (int) this.getZ());
        if (world.getBrightness(LightLayer.SKY, pos) > this.random.nextInt(32)) {
            return false;
        }
        if (world.getBrightness(LightLayer.BLOCK, pos) > 0) {
            return false;
        }
        int brightness = world.getMaxLocalRawBrightness(pos);
        if (world instanceof Level level && level.isThundering()) {
            brightness = world.getMaxLocalRawBrightness(pos);
        }
        return brightness <= this.random.nextInt(8);
    }

    /**
     * Called every 70 to 120 ticks during {@link Mob#customServerAiStep()}.
     */
    protected void onRandomTick() {
    }

    protected void setDontDropEquipment() {
        Arrays.fill(this.armorDropChances, 0);
        Arrays.fill(this.handDropChances, 0);
    }

    /**
     * Add the MoveTowardsRestriction goal with the given priority.
     */
    protected void setMoveTowardsRestriction(int priority, boolean active) {
        if (moveTowardsRestrictionAdded) {
            if (active && moveTowardsRestrictionPrio == priority) {
                return;
            }
            this.goalSelector.removeGoal(moveTowardsRestriction);
            moveTowardsRestrictionAdded = false;
        }
        if (active) {
            goalSelector.addGoal(priority, moveTowardsRestriction);
            moveTowardsRestrictionAdded = true;
            moveTowardsRestrictionPrio = priority;
        }
    }

    @Override
    public boolean shouldDropExperience() {
        return true;
    }

    @Override
    public boolean canBeLeashed(@NotNull Player player) {
        return false;
    }
}
