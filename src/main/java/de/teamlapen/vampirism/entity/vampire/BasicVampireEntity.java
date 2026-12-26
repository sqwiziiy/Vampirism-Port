package de.teamlapen.vampirism.entity.vampire;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.IEntityLeader;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IActionHandlerEntity;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.vampire.IDrinkBloodContext;
import de.teamlapen.vampirism.api.entity.vampire.IBasicVampire;
import de.teamlapen.vampirism.api.event.BloodDrinkEvent;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.effects.BadOmenEffect;
import de.teamlapen.vampirism.entity.IEntityFollower;
import de.teamlapen.vampirism.entity.ai.goals.AttackVillageGoal;
import de.teamlapen.vampirism.entity.action.ActionHandlerEntity;
import de.teamlapen.vampirism.entity.ai.goals.AttackMeleeNoSunGoal;
import de.teamlapen.vampirism.entity.ai.goals.BiteNearbyEntityVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendLeaderGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.FleeSunVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.LookAtClosestVisibleGoal;
import de.teamlapen.vampirism.entity.ai.goals.MoveToBiteableVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.RestrictSunVampireGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.util.VampireVillage;
import de.teamlapen.vampirism.util.VampirismEventFactory;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Unregistered Basic vampire foundation.
 *
 * <p>This class intentionally excludes systems that are still deferred: concrete
 * entity registration, imob conversion, full village runtime, renderers, and
 * converted creatures.
 */
public class BasicVampireEntity extends VampireBaseEntity implements IBasicVampire, IEntityActionUser, IEntityFollower {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");

    private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(BasicVampireEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TYPE = SynchedEntityData.defineId(BasicVampireEntity.class, EntityDataSerializers.INT);
    private static final int MAX_LEVEL = 2;
    private static final int ANGRY_TICKS_PER_ATTACK = 120;

    private final @NotNull ActionHandlerEntity<BasicVampireEntity> entityActionHandler;
    private final @NotNull EntityClassType entityClass;
    private final @NotNull EntityActionTier entityTier;
    private @Nullable IEntityLeader advancedLeader;
    private @Nullable ICaptureAttributes villageAttributes;
    private @Nullable AvoidEntityGoal<PathfinderMob> tasksAvoidHunter;
    private int bloodTimer = 100;
    private int angryTimer;
    private boolean attack;

    public BasicVampireEntity(@NotNull EntityType<? extends BasicVampireEntity> type, @NotNull Level world) {
        super(type, world, true);
        this.canSuckBloodFromPlayer = true;
        this.hasArms = true;
        this.setSpawnRestriction(SpawnRestriction.SPECIAL);
        this.entityTier = EntityActionTier.Medium;
        this.entityClass = EntityClassType.getRandomClass(this.getRandom());
        IEntityActionUser.applyAttributes(this);
        this.entityActionHandler = new ActionHandlerEntity<>(this);
        this.enableImobConversion();
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return VampireBaseEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, 1)
                .add(Attributes.ATTACK_DAMAGE, BalanceMobProps.mobProps.VAMPIRE_ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, BalanceMobProps.mobProps.VAMPIRE_SPEED);
    }

    @Override
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return iMob ? ModEntities.VAMPIRE_IMOB : ModEntities.VAMPIRE;
    }

    public static class IMob extends BasicVampireEntity implements net.minecraft.world.entity.monster.Enemy {
        public IMob(EntityType<? extends BasicVampireEntity> type, Level level) {
            super(type, level);
        }
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("level", getEntityLevel());
        tag.putInt("type", getEntityTextureType());
        tag.putBoolean("attack", this.attack);
        tag.putInt("entityclasstype", EntityClassType.getID(this.entityClass));
        this.entityActionHandler.write(tag);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.bloodTimer > 0) {
            this.bloodTimer--;
        }
        if (this.angryTimer > 0) {
            this.angryTimer--;
        }
        if (this.tickCount % 9 == 3 && VampirismConfig.BALANCE.vpFireResistanceReplace.get() && this.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            MobEffectInstance fireResistance = this.removeEffectNoUpdate(MobEffects.FIRE_RESISTANCE);
            if (fireResistance != null) {
                onEffectRemoved(fireResistance);
                this.addEffect(new MobEffectInstance(ModEffects.FIRE_PROTECTION.get(), fireResistance.getDuration(), fireResistance.getAmplifier()));
            }
        }
        this.entityActionHandler.handle();
    }

    @Override
    public void attackVillage(@NotNull ICaptureAttributes totem) {
        if (tasksAvoidHunter != null) {
            this.goalSelector.removeGoal(tasksAvoidHunter);
        }
        this.villageAttributes = totem;
        this.attack = true;
    }

    @Override
    public void defendVillage(@NotNull ICaptureAttributes totem) {
        if (tasksAvoidHunter != null) {
            this.goalSelector.removeGoal(tasksAvoidHunter);
        }
        this.villageAttributes = totem;
        this.attack = false;
    }

    @Override
    public void drinkBlood(int amount, float saturationMod, boolean useRemaining, IDrinkBloodContext drinkContext) {
        BloodDrinkEvent.EntityDrinkBloodEvent event = VampirismEventFactory.fireVampireDrinkBlood(this, amount, saturationMod, useRemaining, drinkContext);
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, event.getAmount() * 20));
        boolean dedicated = this.level().getServer() != null && this.level().getServer().isDedicatedServer();
        this.bloodTimer += event.getAmount() * 40 + this.getRandom().nextInt(1000) * (dedicated ? 2 : 1);
    }

    @Override
    public IActionHandlerEntity getActionHandler() {
        return entityActionHandler;
    }

    @Nullable
    public IEntityLeader getAdvancedLeader() {
        return advancedLeader;
    }

    public void setAdvancedLeader(@Nullable IEntityLeader advancedLeader) {
        this.advancedLeader = advancedLeader;
    }

    @Nullable
    @Override
    public ICaptureAttributes getCaptureInfo() {
        return villageAttributes;
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        if (this.villageAttributes == null) {
            BadOmenEffect.handlePotentialBannerKill(cause.getEntity(), this);
        }
        super.die(cause);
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
    public int getEntityTextureType() {
        int type = getEntityData().get(TYPE);
        return Math.max(type, 0);
    }

    @Override
    public @NotNull EntityActionTier getEntityTier() {
        return entityTier;
    }

    @Override
    public int getExperienceReward() {
        return 6 + Math.max(getEntityLevel(), 0);
    }

    @Override
    protected @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        if (this.isAlive() && !player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
            if (!level().isClientSide()) {
                int vampireLevel = FactionPlayerHandler.getOpt(player)
                        .map(fph -> fph.getCurrentLevel(VReference.VAMPIRE_FACTION))
                        .orElse(0);
                if (vampireLevel > 0) {
                    return FactionPlayerHandler.getOpt(player).map(fph -> {
                        if (fph.getMaxMinions() <= 0) {
                            return InteractionResult.PASS;
                        }

                        ItemStack heldItem = player.getItemInHand(hand);
                        PlayerMinionStorage minionStorage = PlayerMinionStorage.getOrCreate(player);
                        boolean freeSlot = minionStorage.getMinions().size() < minionStorage.getMaxMinions();
                        player.displayClientMessage(Component.translatable("text.vampirism.basic_vampire.minion.available"), true);
                        if (heldItem.getItem() == ModItems.VAMPIRE_MINION_BINDING) {
                            if (!freeSlot) {
                                player.displayClientMessage(Component.translatable("text.vampirism.basic_vampire.minion.no_free_slot"), true);
                            } else if (this.convertToMinion(player)) {
                                String key = switch (this.getRandom().nextInt(3)) {
                                    case 0 -> "text.vampirism.basic_vampire.minion.start_serving1";
                                    case 1 -> "text.vampirism.basic_vampire.minion.start_serving2";
                                    default -> "text.vampirism.basic_vampire.minion.start_serving3";
                                };
                                player.displayClientMessage(Component.translatable(key), false);
                                if (!player.getAbilities().instabuild) {
                                    heldItem.shrink(1);
                                }
                            } else {
                                logMinionDebug("binding rejected player={} target={} reason=minion_spawn_failed",
                                        player.getGameProfile().getName(),
                                        BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()));
                                return InteractionResult.FAIL;
                            }
                        } else if (freeSlot) {
                            player.displayClientMessage(Component.translatable(
                                    "text.vampirism.basic_vampire.minion.require_binding",
                                    ModItems.VAMPIRE_MINION_BINDING.getDescription()), true);
                        }
                        return InteractionResult.SUCCESS;
                    }).orElse(InteractionResult.PASS);
                }
            }
            return InteractionResult.PASS;
        }
        return super.mobInteract(player, hand);
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private boolean convertToMinion(@NotNull Player lord) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        VampireMinionEntity minion = new VampireMinionEntity(ModEntities.VAMPIRE_MINION, serverLevel);
        minion.copyPosition(this);
        minion.setDeltaMovement(this.getDeltaMovement());
        minion.setOwnerUUID(lord.getUUID());
        CompoundTag tag = new CompoundTag();
        tag.putInt("level", Math.max(this.getEntityLevel(), 0));
        tag.putInt("type", Math.max(this.getEntityTextureType(), 0));
        minion.readAdditionalSaveData(tag);
        minion.setHealth(Math.min(this.getHealth(), minion.getMaxHealth()));
        if (!serverLevel.addFreshEntity(minion)) {
            logMinionDebug("binding rejected player={} target={} reason=spawn_add_failed",
                    lord.getGameProfile().getName(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()));
            return false;
        }
        minion.setCommandState(MinionCommandState.STAY, "binding_default", false);
        if (!PlayerMinionStorage.getOrCreate(lord).addMinion(
                VReference.VAMPIRE_FACTION.getID(),
                BuiltInRegistries.ENTITY_TYPE.getKey(minion.getType()),
                minion.getUUID(),
                Math.max(this.getEntityLevel(), 0),
                minion.getCommandState(),
                "basic_vampire_binding")) {
            minion.discard();
            logMinionDebug("binding rejected player={} target={} reason=storage_add_failed",
                    lord.getGameProfile().getName(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()));
            return false;
        }
        this.discard();
        logMinionDebug("binding succeeded player={} source={} minion={} owner={}",
                lord.getGameProfile().getName(),
                BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()),
                BuiltInRegistries.ENTITY_TYPE.getKey(minion.getType()),
                lord.getUUID());
        return true;
    }

    @Override
    public <T extends LivingEntity & IEntityLeader> T getLeader() {
        @SuppressWarnings("unchecked")
        T leader = (T) this.advancedLeader;
        return leader;
    }

    @Override
    public int getMaxEntityLevel() {
        return MAX_LEVEL;
    }

    @Nullable
    @Override
    public AABB getTargetVillageArea() {
        return villageAttributes == null ? null : villageAttributes.getVillageArea();
    }

    @Override
    public boolean hurt(@NotNull DamageSource damageSource, float amount) {
        boolean hurt = super.hurt(damageSource, amount);
        if (hurt) {
            this.angryTimer += ANGRY_TICKS_PER_ATTACK;
        }
        return hurt;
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
    public boolean isFollowing() {
        return this.advancedLeader != null;
    }

    @Override
    public boolean isIgnoringSundamage() {
        float health = this.getHealth() / this.getMaxHealth();
        return super.isIgnoringSundamage() || this.angryTimer > 0 && health < 0.7f || health < 0.3f;
    }

    @Override
    public boolean wantsBlood() {
        return bloodTimer == 0;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("level")) {
            setEntityLevel(tag.getInt("level"));
            // If no Health tag was provided (e.g. /summon {level:N} without Health),
            // reset health to max after setEntityLevel updates MAX_HEALTH from the
            // placeholder value of 1.  On world reload, LivingEntity.readAdditionalSaveData
            // (called via super above) already restored the saved current health from
            // the persisted Health tag — we must not overwrite it.
            if (!tag.contains("Health")) {
                this.setHealth(this.getMaxHealth());
            }
        }
        if (tag.contains("attack")) {
            this.attack = tag.getBoolean("attack");
        }
        if (tag.contains("type")) {
            int type = tag.getInt("type");
            getEntityData().set(TYPE, type < TYPES && type >= 0 ? type : -1);
        }
        this.entityActionHandler.read(tag);
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        super.remove(reason);
        if (advancedLeader != null) {
            advancedLeader.decreaseFollowerCount();
        }
    }

    @Override
    public <T extends LivingEntity & IEntityLeader> void setLeader(T leader) {
        this.advancedLeader = leader;
    }

    @Override
    public void setEntityLevel(int level) {
        if (level >= 0) {
            getEntityData().set(LEVEL, level);
            this.updateEntityAttributes();
            if (level == 2) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000000, 1, false, false));
            }
            if (level == 1) {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            } else {
                this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void stopVillageAttackDefense() {
        this.setCustomName(null);
        this.villageAttributes = null;
    }

    @Override
    public int suggestEntityLevel(@NotNull Difficulty difficulty) {
        return switch (this.random.nextInt(5)) {
            case 0 -> (int) (difficulty.minPercLevel / 100F * MAX_LEVEL);
            case 1 -> (int) (difficulty.avgPercLevel / 100F * MAX_LEVEL);
            case 2 -> (int) (difficulty.maxPercLevel / 100F * MAX_LEVEL);
            default -> this.random.nextInt(MAX_LEVEL + 1);
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (advancedLeader != null && !advancedLeader.getRepresentingEntity().isAlive()) {
            advancedLeader = null;
        }
    }

    @Override
    protected float calculateFireDamage(float amount) {
        float protectionMod = 1F;
        MobEffectInstance protection = this.getEffect(ModEffects.FIRE_PROTECTION.get());
        if (protection != null) {
            protectionMod = 1F / (2F + protection.getAmplifier());
        }
        return (float) (amount * protectionMod * BalanceMobProps.mobProps.VAMPIRE_FIRE_VULNERABILITY) * (getEntityLevel() * 0.5F + 1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        getEntityData().define(LEVEL, -1);
        getEntityData().define(TYPE, -1);
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.ENTITY_VAMPIRE_SCREAM().get();
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor world, @NotNull DifficultyInstance difficulty,
                                        @NotNull MobSpawnType spawnReason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        if ((spawnReason == MobSpawnType.NATURAL || spawnReason == MobSpawnType.STRUCTURE) && this.getRandom().nextInt(50) == 0) {
            this.setItemSlot(EquipmentSlot.HEAD, VampireVillage.createBanner());
        }
        getEntityData().set(TYPE, this.getRandom().nextInt(TYPES));
        return super.finalizeSpawn(world, difficulty, spawnReason, spawnData, dataTag);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new BreakDoorGoal(this, difficulty -> difficulty == net.minecraft.world.Difficulty.HARD));
        this.tasksAvoidHunter = new AvoidEntityGoal<>(this, PathfinderMob.class, 10, 1.0, 1.1,
                VampirismAPI.factionRegistry().getPredicate(getFaction(), false, true, false, false, VReference.HUNTER_FACTION));
        this.goalSelector.addGoal(2, tasksAvoidHunter);
        this.goalSelector.addGoal(2, new RestrictSunVampireGoal<>(this));
        this.goalSelector.addGoal(3, new FleeSunVampireGoal<>(this, 0.9, false));
        this.goalSelector.addGoal(4, new AttackMeleeNoSunGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new BiteNearbyEntityVampireGoal<>(this));
        this.goalSelector.addGoal(7, new MoveToBiteableVampireGoal<>(this, 0.75));
        this.goalSelector.addGoal(9, new RandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(10, new LookAtClosestVisibleGoal(this, Player.class, 20F, 0.6F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(4, new AttackVillageGoal<>(this));
        this.targetSelector.addGoal(4, new DefendVillageGoal<>(this));
        this.registerFactionAllyAssistGoal(5);
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                VampirismAPI.factionRegistry().getPredicate(getFaction(), true, false, true, false, null)));
        Predicate<LivingEntity> mobPredicate = VampirismAPI.factionRegistry()
                .getPredicate(getFaction(), false, true, false, false, null);
        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                target -> this.logVampireFactionTarget(target, mobPredicate.test(target) && !VillageFactionRelations.shouldPreventFactionVillageCombat(this, target))));
        this.targetSelector.addGoal(8, new DefendLeaderGoal<>(this));
    }

    private boolean logVampireFactionTarget(@NotNull LivingEntity target, boolean result) {
        if (TARGET_DEBUG) {
            IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(target);
            boolean aquatic = target instanceof WaterAnimal || target.isInWaterOrBubble();
            String reason = result ? "enemy_faction" : aquatic && targetFaction == null ? "aquatic_excluded" : targetFaction == getFaction() ? "same_faction" : targetFaction == null ? "not_faction_entity" : "wrong_faction";
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_audit entity={} class={} faction={} target={} targetClass={} targetFaction={}",
                    this.getUUID(),
                    this.getClass().getSimpleName(),
                    getFaction().getID(),
                    target.getUUID(),
                    target.getClass().getSimpleName(),
                    targetFaction == null ? "null" : targetFaction.getID());
            LOGGER.info("[VAMPIRISM TARGET DEBUG] vampire_target_hunter_minion_check result={} reason={}",
                    result, reason);
            if (aquatic) {
                LOGGER.info("[VAMPIRISM TARGET DEBUG] vampire_aquatic_target_check vampire={} target={} targetClass={} inWater={} result={} reason={}",
                        this.getUUID(),
                        target.getUUID(),
                        target.getClass().getSimpleName(),
                        target.isInWaterOrBubble(),
                        result ? "attack" : "ignore",
                        reason);
                LOGGER.info("[VAMPIRISM TARGET DEBUG] vampire_water_path_guard vampire={} target={} result={} reason={}",
                        this.getUUID(),
                        target.getUUID(),
                        result ? "allow" : "deny",
                        reason);
            }
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_regression_guard case=vampire_vs_hunter_minion_or_aquatic result={}",
                    result || aquatic ? "pass" : "fail_or_not_candidate");
        }
        return result;
    }

    protected void updateEntityAttributes() {
        int level = Math.max(getEntityLevel(), 0);
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(BalanceMobProps.mobProps.VAMPIRE_MAX_HEALTH + BalanceMobProps.mobProps.VAMPIRE_MAX_HEALTH_PL * level);
        }
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(BalanceMobProps.mobProps.VAMPIRE_ATTACK_DAMAGE + BalanceMobProps.mobProps.VAMPIRE_ATTACK_DAMAGE_PL * level);
        }
    }
}
