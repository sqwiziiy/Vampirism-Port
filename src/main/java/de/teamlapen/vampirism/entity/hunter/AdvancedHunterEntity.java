package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.VampireBookLootProvider;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IActionHandlerEntity;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.hunter.IAdvancedHunter;
import de.teamlapen.vampirism.api.entity.hunter.IVampirismCrossbowUser;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.api.settings.Supporter;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.action.ActionHandlerEntity;
import de.teamlapen.vampirism.entity.ai.goals.AttackRangedCrossbowGoal;
import de.teamlapen.vampirism.entity.ai.goals.AttackVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendVillageGoal;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.util.SupporterManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Map;

/**
 * Fabric-safe Advanced Hunter entity.
 *
 * <p>Supporter equipment/skins, village capture goals, and IMob conversion remain deferred.
 * Core combat, crossbow use, faction targeting, level scaling, home behavior, and action handling
 * are implemented with the systems already present in the Fabric port.
 */
public class AdvancedHunterEntity extends HunterBaseEntity
        implements IAdvancedHunter, IEntityActionUser, VampireBookLootProvider, IVampirismCrossbowUser {

    private static final Logger LOGGER = LogManager.getLogger(AdvancedHunterEntity.class);
    private static final EntityDataAccessor<Integer> LEVEL =
            SynchedEntityData.defineId(AdvancedHunterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(AdvancedHunterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NAME =
            SynchedEntityData.defineId(AdvancedHunterEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TEXTURE =
            SynchedEntityData.defineId(AdvancedHunterEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> IS_CHARGING_CROSSBOW =
            SynchedEntityData.defineId(AdvancedHunterEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int MAX_LEVEL = 1;
    private static final double MAX_HEALTH = 40.0D;
    private static final double ATTACK_DAMAGE = 1.0D;
    private static final double ATTACK_DAMAGE_PER_LEVEL = 1.0D;
    private static final double MOVEMENT_SPEED = 0.285D;
    private static final double FOLLOW_RANGE = 32.0D;

    private final @NotNull ActionHandlerEntity<AdvancedHunterEntity> entityActionHandler;
    private final @NotNull EntityClassType entityClass;
    private final @NotNull EntityActionTier entityTier;
    @Nullable
    private ICaptureAttributes villageAttributes;
    @Nullable
    private String lootBookId;
    private boolean attack;

    public AdvancedHunterEntity(@NotNull EntityType<? extends AdvancedHunterEntity> type, @NotNull Level level) {
        super(type, level, true);
        this.saveHome = true;
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.setDontDropEquipment();
        this.entityTier = EntityActionTier.High;
        this.entityClass = EntityClassType.getRandomClass(this.getRandom());
        this.entityActionHandler = new ActionHandlerEntity<>(this);
        this.enableImobConversion();
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return HunterBaseEntity.createHunterAttributes(MAX_HEALTH, ATTACK_DAMAGE, MOVEMENT_SPEED, FOLLOW_RANGE);
    }

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return getAttributeBuilder();
    }

    @Override
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return iMob ? de.teamlapen.vampirism.core.ModEntities.ADVANCED_HUNTER_IMOB
                : de.teamlapen.vampirism.core.ModEntities.ADVANCED_HUNTER;
    }

    public static class IMob extends AdvancedHunterEntity implements net.minecraft.world.entity.monster.Enemy {
        public IMob(EntityType<? extends AdvancedHunterEntity> type, Level level) {
            super(type, level);
        }
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("level", getEntityLevel());
        tag.putInt("type", getHunterType());
        tag.putString("texture", getEntityData().get(TEXTURE));
        tag.putString("name", getEntityData().get(NAME));
        tag.putInt("entityclasstype", EntityClassType.getID(entityClass));
        tag.putBoolean("attack", attack);
        if (lootBookId != null) {
            tag.putString("lootBookId", lootBookId);
        }
        this.entityActionHandler.write(tag);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        ensurePositiveHealth();
        this.entityActionHandler.handle();
    }

    @Override
    public void attackVillage(@NotNull ICaptureAttributes attributes) {
        this.villageAttributes = attributes;
        this.attack = true;
    }

    @Override
    public void defendVillage(@NotNull ICaptureAttributes attributes) {
        this.villageAttributes = attributes;
        this.attack = false;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        getEntityData().define(LEVEL, -1);
        getEntityData().define(TYPE, 0);
        getEntityData().define(NAME, "none");
        getEntityData().define(TEXTURE, "none");
        getEntityData().define(IS_CHARGING_CROSSBOW, false);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        boolean hurt = super.doHurtTarget(entity);
        if (hurt && this.getMainHandItem().isEmpty()) {
            this.swing(InteractionHand.MAIN_HAND);
        }
        return hurt;
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor world, @NotNull DifficultyInstance difficulty,
                                        @NotNull MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        Supporter supporter = SupporterManager.getRandomHunter(random);
        getEntityData().set(TYPE, createCustomisationFlag(
                Boolean.parseBoolean(supporter.appearance().getOrDefault("hasCloak", "true")),
                parseAppearanceInt(supporter.appearance(), "body", 13)));
        getEntityData().set(NAME, supporter.name());
        getEntityData().set(TEXTURE, supporter.texture());
        this.lootBookId = supporter.bookId();
        applySupporterAppearance(supporter);
        SpawnGroupData result = super.finalizeSpawn(world, difficulty, reason, spawnData, dataTag);
        ensurePositiveHealth();
        this.setHealth(this.getMaxHealth());
        return result;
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
    public int getHunterType() {
        return getEntityData().get(TYPE);
    }

    @Override
    public int getMaxEntityLevel() {
        return MAX_LEVEL;
    }

    @NotNull
    @Override
    public Component getName() {
        String senderName = getEntityData().get(NAME);
        return "none".equals(senderName) ? super.getName() : Component.literal(senderName);
    }

    @Override
    public @NotNull ItemStack getProjectile(@NotNull ItemStack stack) {
        if (stack.getItem() instanceof IVampirismCrossbow) {
            return ModItems.CROSSBOW_ARROW_NORMAL.getDefaultInstance();
        }
        return super.getProjectile(stack);
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        super.die(cause);
        LOGGER.error("Hunter died instantly! Cause: {} | Max HP was: {}", cause.getMsgId(), this.getMaxHealth());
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
    public boolean isAttackingVillage() {
        return villageAttributes != null && attack;
    }

    @Override
    public boolean isChargingCrossbow() {
        return getEntityData().get(IS_CHARGING_CROSSBOW);
    }

    @Override
    public boolean isDefendingVillage() {
        return villageAttributes != null && !attack;
    }

    @Override
    public boolean isHoldingCrossbow() {
        return this.isHolding(stack -> stack.getItem() instanceof IVampirismCrossbow);
    }

    @Override
    public boolean isLookingForHome() {
        return getHome() == null;
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    @Override
    public void performRangedAttack(@NotNull LivingEntity target, float velocity) {
        this.performCrossbowAttack(this, 1.6F);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("level")) {
            setEntityLevel(tag.getInt("level"));
            if (!tag.contains("Health")) {
                this.setHealth(Math.max(1.0F, this.getMaxHealth()));
            }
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
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return super.removeWhenFarAway(distanceToClosestPlayer) && isLookingForHome();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(2, new AttackRangedCrossbowGoal<>(this, 0.8, 100));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7, 50));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 13F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, VampireBaseEntity.class, 17F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new AttackVillageGoal<>(this));
        this.targetSelector.addGoal(2, new DefendVillageGoal<>(this));
        this.registerFactionAllyAssistGoal(3);
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                vampireFactionTarget(true, false)));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                vampireFactionTarget(false, true)));
        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Zombie.class, true, true));
        this.targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, PatrollingMonster.class, 5, true, true,
                living -> UtilLib.isInsideStructure(living, StructureTags.VILLAGE)));
    }

    @Override
    public void setCampArea(@NotNull AABB box) {
        super.setHome(box);
        this.setMoveTowardsRestriction(MOVE_TO_RESTRICT_PRIO, true);
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        getEntityData().set(IS_CHARGING_CROSSBOW, charging);
    }

    @Override
    public void setEntityLevel(int level) {
        if (level >= 0) {
            getEntityData().set(LEVEL, Mth.clamp(level, 0, MAX_LEVEL));
            this.updateEntityAttributes();
            if (getEntityLevel() == 1) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000000, 1, false, false));
            }
        }
    }

    @Override
    public void shootCrossbowProjectile(@NotNull LivingEntity target, @NotNull ItemStack crossbow,
                                        @NotNull Projectile projectile, float angle) {
        this.shootCrossbowProjectile(this, target, projectile, angle, 1.6F);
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
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(ATTACK_DAMAGE + ATTACK_DAMAGE_PER_LEVEL * level);
        }
        ensurePositiveHealth();
    }

    private void ensurePositiveHealth() {
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && maxHealth.getBaseValue() < 1.0D) {
            maxHealth.setBaseValue(MAX_HEALTH);
        }
        if (this.getHealth() <= 0.0F && this.isAlive()) {
            this.setHealth(Math.max(1.0F, this.getMaxHealth()));
        }
    }

    private void randomEquipments() {
        EquipmentType equipment = switch (random.nextInt(4)) {
            case 1 -> EquipmentType.STAKE;
            case 2 -> EquipmentType.AXE;
            case 3 -> EquipmentType.CROSSBOW;
            default -> EquipmentType.NONE;
        };
        this.setLeftHanded(false);
        this.setItemSlot(EquipmentSlot.MAINHAND, equipment.getMainHand());
        this.setItemSlot(EquipmentSlot.OFFHAND, equipment.getOffHand());

        HatType[] hatTypes = HatType.values();
        HatType hat = hatTypes[this.getRandom().nextInt(hatTypes.length)];
        this.setItemSlot(EquipmentSlot.HEAD, hat.getHeadItem());
        this.setDontDropEquipment();
    }

    private void applySupporterAppearance(Supporter supporter) {
        Map<String, String> appearance = supporter.appearance();
        EquipmentType equipment = Optional.ofNullable(appearance.get("equipment"))
                .map(EquipmentType::get)
                .orElseGet(() -> {
                    EquipmentType[] types = EquipmentType.values();
                    return types[random.nextInt(types.length)];
                });
        this.setLeftHanded(false);
        this.setItemSlot(EquipmentSlot.MAINHAND, equipment.getMainHand());
        this.setItemSlot(EquipmentSlot.OFFHAND, equipment.getOffHand());

        HatType[] hats = HatType.values();
        HatType hat = Optional.ofNullable(appearance.get("hat"))
                .map(HatType::get)
                .orElseGet(() -> hats[this.getRandom().nextInt(hats.length)]);
        this.setItemSlot(EquipmentSlot.HEAD, hat.getHeadItem());
        this.setDontDropEquipment();
    }

    private static int parseAppearanceInt(Map<String, String> appearance, String key, int defaultValue) {
        try {
            return Integer.parseInt(appearance.getOrDefault(key, Integer.toString(defaultValue)));
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private static int createCustomisationFlag(boolean hasCloak, int body) {
        int type = 0;
        type |= (hasCloak ? 1 : 0) & 0b1;
        type |= (body & 0b11111111) << 1;
        return type;
    }
}
