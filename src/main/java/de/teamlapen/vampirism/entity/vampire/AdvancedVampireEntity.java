package de.teamlapen.vampirism.entity.vampire;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.IEntityLeader;
import de.teamlapen.vampirism.api.entity.VampireBookLootProvider;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IActionHandlerEntity;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.vampire.IAdvancedVampire;
import de.teamlapen.vampirism.api.settings.Supporter;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.action.ActionHandlerEntity;
import de.teamlapen.vampirism.entity.ai.goals.AttackMeleeNoSunGoal;
import de.teamlapen.vampirism.entity.ai.goals.AttackVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.FleeGarlicVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.FleeSunVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.LookAtClosestVisibleGoal;
import de.teamlapen.vampirism.entity.ai.goals.RestrictSunVampireGoal;
import de.teamlapen.vampirism.entity.hunter.HunterBaseEntity;
import de.teamlapen.vampirism.util.SupporterManager;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;
import java.util.Map;

/**
 * Fabric-safe Advanced Vampire entity.
 *
 * <p>Village capture, follower spawning, supporter skin downloads, and IMob conversion are
 * intentionally deferred. The real shared behavior kept here is faction identity, action
 * handling, level-scaled attributes, sun/garlic/fire handling, and basic combat targeting.
 */
public class AdvancedVampireEntity extends VampireBaseEntity
        implements IAdvancedVampire, IEntityActionUser, IEntityLeader, VampireBookLootProvider {

    private static final EntityDataAccessor<Integer> LEVEL =
            SynchedEntityData.defineId(AdvancedVampireEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(AdvancedVampireEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NAME =
            SynchedEntityData.defineId(AdvancedVampireEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TEXTURE =
            SynchedEntityData.defineId(AdvancedVampireEntity.class, EntityDataSerializers.STRING);

    private static final int MAX_LEVEL = 1;

    private final @NotNull ActionHandlerEntity<AdvancedVampireEntity> entityActionHandler;
    private final @NotNull EntityClassType entityClass;
    private final @NotNull EntityActionTier entityTier;
    private int followingEntities;
    @Nullable
    private ICaptureAttributes villageAttributes;
    @Nullable
    private String lootBookId;
    private boolean attack;

    public AdvancedVampireEntity(@NotNull EntityType<? extends AdvancedVampireEntity> type, @NotNull Level level) {
        super(type, level, true);
        this.canSuckBloodFromPlayer = true;
        this.hasArms = true;
        this.setSpawnRestriction(SpawnRestriction.SPECIAL);
        this.setDontDropEquipment();
        this.entityTier = EntityActionTier.High;
        this.entityClass = EntityClassType.getRandomClass(this.getRandom());
        IEntityActionUser.applyAttributes(this);
        this.entityActionHandler = new ActionHandlerEntity<>(this);
        this.enableImobConversion();
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return VampireBaseEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, BalanceMobProps.mobProps.ADVANCED_VAMPIRE_MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, BalanceMobProps.mobProps.ADVANCED_VAMPIRE_ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, BalanceMobProps.mobProps.ADVANCED_VAMPIRE_SPEED)
                .add(Attributes.FOLLOW_RANGE, 13);
    }

    @Override
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return iMob ? de.teamlapen.vampirism.core.ModEntities.ADVANCED_VAMPIRE_IMOB
                : de.teamlapen.vampirism.core.ModEntities.ADVANCED_VAMPIRE;
    }

    public static class IMob extends AdvancedVampireEntity implements net.minecraft.world.entity.monster.Enemy {
        public IMob(EntityType<? extends AdvancedVampireEntity> type, Level level) {
            super(type, level);
        }
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("level", getEntityLevel());
        tag.putInt("type", getVampireType());
        tag.putString("texture", getEntityData().get(TEXTURE));
        tag.putString("name", getEntityData().get(NAME));
        tag.putInt("entityclasstype", EntityClassType.getID(entityClass));
        tag.putBoolean("attack", this.attack);
        if (lootBookId != null) {
            tag.putString("lootBookId", lootBookId);
        }
        this.entityActionHandler.write(tag);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.entityActionHandler.handle();
    }

    @Override
    public void attackVillage(@NotNull ICaptureAttributes totem) {
        this.villageAttributes = totem;
        this.attack = true;
    }

    @Override
    protected float calculateFireDamage(float amount) {
        return (float) (amount * BalanceMobProps.mobProps.ADVANCED_VAMPIRE_FIRE_VULNERABILITY);
    }

    @Override
    public void decreaseFollowerCount() {
        this.followingEntities = Math.max(0, this.followingEntities - 1);
    }

    @Override
    public void defendVillage(@NotNull ICaptureAttributes totem) {
        this.villageAttributes = totem;
        this.attack = false;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        getEntityData().define(LEVEL, -1);
        getEntityData().define(TYPE, 0);
        getEntityData().define(NAME, "none");
        getEntityData().define(TEXTURE, "none");
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor world, @NotNull DifficultyInstance difficulty,
                                        @NotNull MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        Supporter supporter = SupporterManager.getRandomVampire(random);
        lootBookId = supporter.bookId();
        getEntityData().set(TYPE, createCustomisationFlag(
                parseAppearanceInt(supporter.appearance(), "eye", 0),
                parseAppearanceInt(supporter.appearance(), "fang", 6),
                parseAppearanceInt(supporter.appearance(), "body", 16)));
        getEntityData().set(NAME, supporter.name());
        getEntityData().set(TEXTURE, supporter.texture());
        return super.finalizeSpawn(world, difficulty, reason, spawnData, dataTag);
    }

    private static int parseAppearanceInt(Map<String, String> appearance, String key, int defaultValue) {
        try {
            return Integer.parseInt(appearance.getOrDefault(key, Integer.toString(defaultValue)));
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    @Override
    public @NotNull IActionHandlerEntity getActionHandler() {
        return entityActionHandler;
    }

    @Override
    public @NotNull Optional<String> getBookLootId() {
        return Optional.ofNullable(lootBookId);
    }

    @Nullable
    @Override
    public ICaptureAttributes getCaptureInfo() {
        return villageAttributes;
    }

    @Override
    public @NotNull EntityClassType getEntityClass() {
        return entityClass;
    }

    @Override
    public int getEntityLevel() {
        return getEntityData().get(LEVEL);
    }

    @Override
    public @NotNull EntityActionTier getEntityTier() {
        return entityTier;
    }

    @Override
    public int getExperienceReward() {
        return 10 * (1 + Math.max(getEntityLevel(), 0));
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
        return BalanceMobProps.mobProps.ADVANCED_VAMPIRE_MAX_FOLLOWER;
    }

    @NotNull
    @Override
    public Component getName() {
        String senderName = getEntityData().get(NAME);
        return "none".equals(senderName) ? super.getName() : Component.literal(senderName);
    }

    @Override
    public @NotNull LivingEntity getRepresentingEntity() {
        return this;
    }

    @Nullable
    @Override
    public AABB getTargetVillageArea() {
        return villageAttributes == null ? null : villageAttributes.getVillageArea();
    }

    @Nullable
    @Override
    public String getTextureName() {
        String texture = getEntityData().get(TEXTURE);
        return "none".equals(texture) ? null : texture;
    }

    @Override
    public int getVampireType() {
        return getEntityData().get(TYPE);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof Player && this.random.nextInt(4) == 0) {
            this.addEffect(new MobEffectInstance(ModEffects.SUNSCREEN.get(), 150, 2));
        }
        return hurt;
    }

    @Override
    public boolean increaseFollowerCount() {
        if (followingEntities < getMaxFollowerCount()) {
            followingEntities++;
            return true;
        }
        return false;
    }

    @Override
    public boolean isAttackingVillage() {
        return villageAttributes != null && attack;
    }

    @Override
    public boolean isDefendingVillage() {
        return villageAttributes != null && !attack;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("level")) {
            setEntityLevel(tag.getInt("level"));
        }
        if (tag.contains("type")) {
            getEntityData().set(TYPE, tag.getInt("type"));
            getEntityData().set(NAME, tag.getString("name"));
            getEntityData().set(TEXTURE, tag.getString("texture"));
        }
        if (tag.contains("attack")) {
            this.attack = tag.getBoolean("attack");
        }
        if (tag.contains("lootBookId")) {
            this.lootBookId = tag.getString("lootBookId");
        }
        this.entityActionHandler.read(tag);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new BreakDoorGoal(this, difficulty -> difficulty == net.minecraft.world.Difficulty.HARD));
        this.goalSelector.addGoal(2, new RestrictSunVampireGoal<>(this));
        this.goalSelector.addGoal(3, new FleeSunVampireGoal<>(this, 0.9, false));
        this.goalSelector.addGoal(3, new FleeGarlicVampireGoal(this, 0.9, false));
        this.goalSelector.addGoal(4, new AttackMeleeNoSunGoal(this, 1.0, false));
        this.goalSelector.addGoal(8, new RandomStrollGoal(this, 0.9, 25));
        this.goalSelector.addGoal(9, new LookAtClosestVisibleGoal(this, Player.class, 13F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, HunterBaseEntity.class, 17F));
        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new AttackVillageGoal<>(this));
        this.targetSelector.addGoal(2, new DefendVillageGoal<>(this));
        this.registerFactionAllyAssistGoal(3);
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                VampirismAPI.factionRegistry().getPredicate(getFaction(), true, false, true, false, null)));
        Predicate<LivingEntity> mobPredicate = VampirismAPI.factionRegistry()
                .getPredicate(getFaction(), false, true, false, false, null);
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                target -> mobPredicate.test(target) && !VillageFactionRelations.shouldPreventFactionVillageCombat(this, target)));
        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, PatrollingMonster.class, 5, true, true,
                living -> UtilLib.isInsideStructure(living, StructureTags.VILLAGE)));
    }

    @Override
    public void setEntityLevel(int level) {
        if (level >= 0) {
            getEntityData().set(LEVEL, Mth.clamp(level, 0, MAX_LEVEL));
            this.updateEntityAttributes();
            if (getEntityLevel() == 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000000, 0, false, false));
            }
        }
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public void stopVillageAttackDefense() {
        this.setCustomName(null);
        this.villageAttributes = null;
    }

    @Override
    public int suggestEntityLevel(@NotNull Difficulty difficulty) {
        if (random.nextBoolean()) {
            return (int) (difficulty.avgPercLevel * MAX_LEVEL / 100F);
        }
        return random.nextInt(MAX_LEVEL + 1);
    }

    protected void updateEntityAttributes() {
        int level = Math.max(getEntityLevel(), 0);
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(BalanceMobProps.mobProps.ADVANCED_VAMPIRE_MAX_HEALTH
                    + BalanceMobProps.mobProps.ADVANCED_VAMPIRE_MAX_HEALTH_PL * level);
        }
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(BalanceMobProps.mobProps.ADVANCED_VAMPIRE_ATTACK_DAMAGE
                    + BalanceMobProps.mobProps.ADVANCED_VAMPIRE_ATTACK_DAMAGE_PL * level);
        }
    }

    private static int createCustomisationFlag(int eye, int fang, int body) {
        int type = 0;
        type |= eye & 0b111111;
        type |= (fang & 0b111111) << 6;
        type |= (body & 0b11111111) << 12;
        return type;
    }
}
