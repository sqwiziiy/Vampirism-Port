package de.teamlapen.vampirism.entity.converted;

import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Dynamic;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.player.vampire.IDrinkBloodContext;
import de.teamlapen.vampirism.api.event.BloodDrinkEvent;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModAi;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModVillage;
import de.teamlapen.vampirism.entity.VampirismVillagerEntity;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.util.VampirismEventFactory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.entity.schedule.ScheduleBuilder;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

public class ConvertedVillagerEntity extends VampirismVillagerEntity implements CurableConvertedCreature<Villager, ConvertedVillagerEntity> {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean CONVERTED_DEBUG = Boolean.getBoolean("vampirism.convertedDebug");
    private static final boolean VILLAGER_DEBUG = Boolean.getBoolean("vampirism.villagerDebug");
    private static final double FORGE_CONVERTED_VILLAGER_MAX_HEALTH = 30.0D;
    private static final float FORGE_CONVERTED_VILLAGER_CONVERSION_HEALTH = 20.0F;
    private static final Schedule CONVERTED_DEFAULT_SCHEDULE = new ScheduleBuilder(new Schedule())
            .changeActivityAt(12000, Activity.IDLE)
            .changeActivityAt(10, Activity.REST)
            .changeActivityAt(14000, Activity.WORK)
            .changeActivityAt(21000, Activity.MEET)
            .changeActivityAt(23000, Activity.IDLE)
            .build();

    private static final ImmutableList<SensorType<? extends Sensor<? super Villager>>> SENSOR_TYPES =
            buildSensorTypes();

    private static final EntityDataAccessor<Boolean> CONVERTING =
            SynchedEntityData.defineId(ConvertedVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> OVERLAY_TEXTURE =
            SynchedEntityData.defineId(ConvertedVillagerEntity.class, EntityDataSerializers.STRING);

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return VampirismVillagerEntity.getAttributeBuilder()
                .add(ModAttributes.SUNDAMAGE);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return createAttributes();
    }

    private final Data<Villager> convertedData = new Data<>();
    private @NotNull EnumStrength garlicCache = EnumStrength.NONE;
    private boolean sundamageCache;
    private int bloodTimer = 0;
    private boolean repairedForgeHealth;

    public ConvertedVillagerEntity(EntityType<? extends ConvertedVillagerEntity> type, Level world) {
        super(type, world);
    }

    @Override
    public Data<Villager> data() {
        return this.convertedData;
    }

    @Override
    public boolean doesResistGarlic(EnumStrength strength) {
        return false;
    }

    @Override
    public @NotNull Villager cureEntity(@NotNull ServerLevel world, @NotNull PathfinderMob entity,
                                        @NotNull EntityType<Villager> newType) {
        Villager villager = CurableConvertedCreature.super.cureEntity(world, entity, newType);
        if (this.data().conversationStarter != null) {
            Player conversationStarter = world.getPlayerByUUID(this.data().conversationStarter);
            if (conversationStarter instanceof ServerPlayer serverPlayer) {
                ModAdvancements.TRIGGER_CURED_VAMPIRE_VILLAGER.trigger(serverPlayer, this, villager);
                world.onReputationEvent(ReputationEventType.ZOMBIE_VILLAGER_CURED, conversationStarter, villager);
            }
        }
        return villager;
    }

    @Override
    public @NotNull EntityDataAccessor<Boolean> getConvertingDataParam() {
        return CONVERTING;
    }

    @Override
    public @NotNull EntityDataAccessor<String> getSourceEntityDataParam() {
        return OVERLAY_TEXTURE;
    }

    @Override
    public void drinkBlood(int amt, float saturationMod, boolean useRemaining, IDrinkBloodContext drinkContext) {
        BloodDrinkEvent.@NotNull EntityDrinkBloodEvent event = VampirismEventFactory.fireVampireDrinkBlood(this, amt, saturationMod, useRemaining, drinkContext);
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, event.getAmount() * 20));
        bloodTimer = -1200 - random.nextInt(1200);
    }

    @Override
    public void handleEntityEventSuper(byte id) {
        super.handleEntityEvent(id);
    }

    @Override
    public InteractionResult mobInteractSuper(@NotNull Player player, @NotNull InteractionHand hand) {
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurtSuper(DamageSource damageSource, float amount) {
        return super.hurt(damageSource, amount);
    }

    @Override
    public boolean hurt(@NotNull DamageSource src, float amount) {
        return this.hurtC(src, amount);
    }

    @Override
    protected @NotNull Component getTypeName() {
        ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(this.getVillagerData().getProfession());
        if (professionId == null) {
            return this.getType().getDescription();
        }
        String professionName = "minecraft".equals(professionId.getNamespace())
                ? professionId.getPath()
                : professionId.getNamespace() + '.' + professionId.getPath();
        return Component.translatable(EntityType.VILLAGER.getDescriptionId() + '.' + professionName);
    }

    @Override
    protected void updateTrades() {
        super.updateTrades();
        if (!this.getOffers().isEmpty() && this.getRandom().nextInt(3) == 0) {
            this.addOffersFromItemListings(this.getOffers(), ModVillage.CONVERTED_TRADES, 1);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!handleSound(id, this)) {
            super.handleEntityEvent(id);
        }
    }

    @NotNull
    @Override
    public EnumStrength isGettingGarlicDamage(LevelAccessor world, boolean forceRefresh) {
        if (forceRefresh) {
            garlicCache = Helper.getGarlicStrength(this, world);
        }
        return garlicCache;
    }

    @Override
    public boolean isGettingSundamage(LevelAccessor world, boolean forceRefresh) {
        if (!forceRefresh) return sundamageCache;
        return (sundamageCache = Helper.gettingSundamge(this, world, this.level().getProfiler()));
    }

    @Override
    public boolean isIgnoringSundamage() {
        return false;
    }

    @NotNull
    @Override
    public InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        return this.mobInteractC(player, hand);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        this.addAdditionalSaveDataC(compound);
    }

    @Override
    public void aiStep() {
        aiStepC(EntityType.VILLAGER);
        bloodTimer++;
        super.aiStep();
        repairForgeConvertedVillagerHealth();
        enforceConvertedSleepSchedule();
        debugVillagerSchedule("aiStep");
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.readAdditionalSaveDataC(compound);
    }

    @Override
    public boolean wantsBlood() {
        return bloodTimer > 0;
    }

    @Override
    public boolean useBlood(int amt, boolean allowPartial) {
        this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, amt * 20));
        bloodTimer = 0;
        return true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.registerConvertingData(this);
    }

    @NotNull
    @Override
    protected Brain.Provider<Villager> brainProvider() {
        return Brain.provider(Villager.MEMORY_TYPES, SENSOR_TYPES);
    }

    @NotNull
    @Override
    protected Brain<?> makeBrain(@NotNull Dynamic<?> dynamic) {
        @SuppressWarnings("unchecked")
        Brain<Villager> brain = (Brain<Villager>) super.makeBrain(dynamic);
        this.applyConvertedSchedule(brain, "makeBrain");
        return brain;
    }

    @Override
    public void refreshBrain(@NotNull ServerLevel level) {
        super.refreshBrain(level);
        this.applyConvertedSchedule(this.getBrain(), "refreshBrain");
    }

    /*
     * The Brain provider above supplies this sensor list to the existing vanilla makeBrain
     * implementation, which still registers every normal villager behavior and activity.
     */
    private static ImmutableList<SensorType<? extends Sensor<? super Villager>>> buildSensorTypes() {
        ImmutableList.Builder<SensorType<? extends Sensor<? super Villager>>> sensorTypes = ImmutableList.builder();
        for (SensorType<? extends Sensor<? super Villager>> sensorType : Villager.SENSOR_TYPES) {
            if (sensorType != SensorType.VILLAGER_HOSTILES) {
                sensorTypes.add(sensorType);
            }
        }
        sensorTypes.add(ModAi.VAMPIRE_VILLAGER_HOSTILES);
        return sensorTypes.build();
    }

    @Override
    public @NotNull MobType getMobType() {
        return VReference.VAMPIRE_CREATURE_ATTRIBUTE;
    }

    @Override
    public void die(@NotNull DamageSource pCause) {
        super.die(pCause);
        this.dieC(pCause);
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        this.tickDeathC();
    }

    @Override
    public void tick() {
        super.tick();
        this.tickC();
    }

    private void repairForgeConvertedVillagerHealth() {
        if (this.level().isClientSide || repairedForgeHealth) {
            return;
        }
        repairedForgeHealth = true;
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        double beforeMax = maxHealth.getBaseValue();
        float beforeHealth = this.getHealth();
        if (beforeMax > FORGE_CONVERTED_VILLAGER_MAX_HEALTH) {
            maxHealth.setBaseValue(FORGE_CONVERTED_VILLAGER_MAX_HEALTH);
            if (this.getHealth() > FORGE_CONVERTED_VILLAGER_CONVERSION_HEALTH) {
                this.setHealth(FORGE_CONVERTED_VILLAGER_CONVERSION_HEALTH);
            }
            if (CONVERTED_DEBUG) {
                LOGGER.info("[VAMPIRISM CONVERTED DEBUG] converted health repair entity={} type={} maxHealthBefore={} currentHealthBefore={} maxHealthAfter={} currentHealthAfter={} specialVillager=true",
                        this.getUUID(), this.getType(), beforeMax, beforeHealth, this.getMaxHealth(), this.getHealth());
            }
        }
    }

    private void debugVillagerSchedule(@NotNull String source) {
        if (!VILLAGER_DEBUG || this.level().isClientSide || this.tickCount % 200 != 0) {
            return;
        }
        long dayTime = this.level().getDayTime() % 24000L;
        LOGGER.info("[VAMPIRISM VILLAGER DEBUG] converted villager {} entity={} dayTime={} isDay={} sleeping={} source={}",
                this.getType(), this.getUUID(), dayTime, this.level().isDay(), this.isSleeping(), source);
    }

    private void enforceConvertedSleepSchedule() {
        if (this.level().isClientSide || this.isBaby() || !this.isSleeping()) {
            return;
        }
        long dayTime = this.level().getDayTime() % 24000L;
        boolean convertedRestTime = dayTime >= 10L && dayTime < 12000L;
        if (!convertedRestTime) {
            this.stopSleeping();
            if (VILLAGER_DEBUG) {
                LOGGER.info("[VAMPIRISM VILLAGER DEBUG] converted villager woke entity={} dayTime={} reason=converted_schedule_non_rest",
                        this.getUUID(), dayTime);
            }
        }
    }

    private void applyConvertedSchedule(@NotNull Brain<Villager> brain, @NotNull String source) {
        if (this.isBaby()) {
            return;
        }
        brain.setSchedule(CONVERTED_DEFAULT_SCHEDULE);
        brain.updateActivityFromSchedule(this.level().getDayTime(), this.level().getGameTime());
        if (VILLAGER_DEBUG) {
            LOGGER.info("[VAMPIRISM VILLAGER DEBUG] converted villager schedule applied entity={} dayTime={} gameTime={} sleeping={} source={}",
                    this.getUUID(), this.level().getDayTime() % 24000L, this.level().getGameTime(), this.isSleeping(), source);
        }
    }

}
