package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IEntityLeader;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.ai.goals.DefendLeaderGoal;
import de.teamlapen.vampirism.entity.ai.goals.FindLeaderGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class GhostEntity extends VampirismEntity implements IRemainsEntity, IEntityFollower {

    private static final UUID SPEED_MODIFIER = UUID.fromString("e8c3b0b0-3d6c-11eb-b378-0242ac130002");
    @Nullable
    private IEntityLeader leader;

    public GhostEntity(@NotNull EntityType<? extends GhostEntity> type, @NotNull Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ARMOR, 15.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 5.0D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FLYING_SPEED, 0.3D);
    }

    @Override
    protected @NotNull PathNavigation createNavigation(@NotNull Level level) {
        GhostPathNavigation navigation = new GhostPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    @Override
    public boolean isInvulnerableTo(@NotNull DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(ModTags.DamageTypes.MOTHER_RESISTANT_TO) && super.isInvulnerableTo(source);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new GhostMeleeAttackGoal(1.0D, true));
        this.goalSelector.addGoal(3, new FindLeaderGoal<>(this, entity -> entity instanceof VulnerableRemainsDummyEntity));
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 0.9F));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 16.0F));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 0, false, false,
                VampirismAPI.factionRegistry().getPredicate(VReference.VAMPIRE_FACTION, true, false, true, true, null)));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<PathfinderMob>(this, PathfinderMob.class, 5, false, false,
                VampirismAPI.factionRegistry().getPredicate(VReference.VAMPIRE_FACTION, false, true, false, true, null)) {
            @Override
            protected double getFollowDistance() {
                return super.getFollowDistance() / 2.0D;
            }
        });
        this.targetSelector.addGoal(8, new DefendLeaderGoal<>(this));
    }

    @Override
    public void tick() {
        this.setNoGravity(true);
        this.noPhysics = true;
        this.checkInsideBlocks();
        super.tick();
        this.noPhysics = false;
        this.setNoGravity(true);
    }

    @Override
    protected void onInsideBlock(BlockState state) {
        AttributeInstance flyingSpeed = this.getAttribute(Attributes.FLYING_SPEED);
        if (flyingSpeed == null) {
            return;
        }
        if (state.isAir()) {
            if (flyingSpeed.getModifier(SPEED_MODIFIER) == null) {
                flyingSpeed.addTransientModifier(new AttributeModifier(SPEED_MODIFIER, "free movement", 0.2D,
                        AttributeModifier.Operation.ADDITION));
            }
        } else {
            flyingSpeed.removeModifier(SPEED_MODIFIER);
        }
    }

    @Override
    public boolean isFollowing() {
        return this.leader != null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends LivingEntity & IEntityLeader> T getLeader() {
        return (T) this.leader;
    }

    @Override
    public <T extends LivingEntity & IEntityLeader> void setLeader(@Nullable T leader) {
        this.leader = leader;
    }

    @Override
    public @Nullable BlockPos getOwnerLocation() {
        return null;
    }

    @Override
    public float getPathfindingMalus(@NotNull BlockPathTypes nodeType) {
        return 0.0F;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.GHOST_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.GHOST_DEATH;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(@NotNull DamageSource source) {
        return ModSounds.GHOST_HURT;
    }

    @Override
    public @NotNull SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    private class GhostMeleeAttackGoal extends MeleeAttackGoal {
        private GhostMeleeAttackGoal(double speedModifier, boolean followingTargetEvenIfNotSeen) {
            super(GhostEntity.this, speedModifier, followingTargetEvenIfNotSeen);
        }

        @Override
        protected double getAttackReachSqr(LivingEntity target) {
            return GhostEntity.this.getBbWidth() * 3.0F * GhostEntity.this.getBbWidth() * 3.0F
                    + target.getBbWidth();
        }
    }

    private static class GhostPathNavigation extends FlyingPathNavigation {
        private GhostPathNavigation(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        protected boolean canMoveDirectly(@NotNull Vec3 from, @NotNull Vec3 to) {
            return true;
        }
    }
}
