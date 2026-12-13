package de.teamlapen.vampirism.entity.converted;

import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.mixin.WalkAnimationStateAccessor;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public class ConvertedCreatureEntity<T extends PathfinderMob> extends VampireBaseEntity
        implements CurableConvertedCreature<T, ConvertedCreatureEntity<T>>, ISyncable {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean SOUND_DEBUG = Boolean.getBoolean("vampirism.soundDebug");
    private static final ResourceLocation COD_ENTITY = new ResourceLocation("minecraft", "cod");
    private static final ResourceLocation SALMON_ENTITY = new ResourceLocation("minecraft", "salmon");
    private static final EntityDataAccessor<Boolean> CONVERTING =
            SynchedEntityData.defineId(ConvertedCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> OVERLAY_TEXTURE =
            SynchedEntityData.defineId(ConvertedCreatureEntity.class, EntityDataSerializers.STRING);
    private static boolean loggedOldEntityStoreAudit = false;
    private static boolean loggedOldEntityLoadAudit = false;

    public static boolean spawnPredicate(EntityType<? extends ConvertedCreatureEntity<?>> entityType, @NotNull LevelAccessor iWorld,
                                         MobSpawnType spawnReason, @NotNull BlockPos blockPos, RandomSource random) {
        return (iWorld.getBlockState(blockPos.below()).getBlock() == Blocks.GRASS_BLOCK
                || iWorld.getBlockState(blockPos.below()).is(ModTags.Blocks.CURSED_EARTH))
                && iWorld.getRawBrightness(blockPos, 0) > 8;
    }

    private boolean entityChanged = false;
    public Optional<T> entityCreature = Optional.empty();
    private boolean canDespawn = false;
    private final Data<T> convertibleData = new Data<>();

    public ConvertedCreatureEntity(EntityType<? extends ConvertedCreatureEntity<?>> type, Level world) {
        super(type, world, false);
        this.enableImobConversion();
        this.xpReward = 2;
    }

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return de.teamlapen.vampirism.entity.vampire.BasicVampireEntity.getAttributeBuilder()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.ATTACK_DAMAGE, BalanceMobProps.mobProps.CONVERTED_MOB_DEFAULT_DMG);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return createAttributes();
    }

    @Override
    public Data<T> data() {
        return this.convertibleData;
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
    public void addAdditionalSaveData(@NotNull CompoundTag pCompound) {
        super.addAdditionalSaveData(pCompound);
        writeOldEntityToNBT(pCompound);
        pCompound.putBoolean("converter_canDespawn", this.canDespawn);
        this.addAdditionalSaveDataC(pCompound);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void aiStep() {
        this.entityCreature.ifPresent(creature -> aiStepC((EntityType<T>) creature.getType()));
        super.aiStep();
    }

    @Override
    public void die(@NotNull DamageSource pDamageSource) {
        super.die(pDamageSource);
        this.dieC(pDamageSource);
    }

    @Override
    public @NotNull Component getName() {
        return this.entityCreature.map(creature -> this.getNameC(creature.getType()::getDescription)).orElseGet(super::getName);
    }

    @Override
    public boolean hurt(@NotNull DamageSource pSource, float pAmount) {
        return this.hurtC(pSource, pAmount);
    }

    @Override
    public @NotNull InteractionResult mobInteract(@NotNull Player pPlayer, @NotNull InteractionHand pHand) {
        return mobInteractC(pPlayer, pHand);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.registerConvertingData(this);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.registerGoalsC(this.goalSelector);
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                VampirismAPI.factionRegistry().getPredicate(VReference.VAMPIRE_FACTION, true, false, true, false, null)));
        Predicate<LivingEntity> mobPredicate = VampirismAPI.factionRegistry()
                .getPredicate(VReference.VAMPIRE_FACTION, false, false, false, false, null);
        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                target -> mobPredicate.test(target) && !VillageFactionRelations.shouldPreventFactionVillageCombat(this, target)));
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        this.tickDeathC();
    }

    @Override
    public void tick() {
        if (!level().isClientSide && this.entityCreature.isEmpty()) {
            LOGGER.debug("Setting dead, since creature is null");
            this.discard();
        }
        super.tick();
        this.tickC();
    }

    @Override
    public T cureEntity(@NotNull ServerLevel world, @NotNull PathfinderMob entity, @NotNull EntityType<T> newType) {
        return this.entityCreature.orElseGet(() -> CurableConvertedCreature.super.cureEntity(world, entity, newType));
    }

    @Override
    public void baseTick() {
        super.baseTick();
        this.entityCreature.ifPresent(entityCreature -> {
            entityCreature.copyPosition(this);
            entityCreature.zo = this.zo;
            entityCreature.yo = this.yo;
            entityCreature.xo = this.xo;
            entityCreature.yHeadRot = this.yHeadRot;
            entityCreature.xRotO = this.xRotO;
            entityCreature.yRotO = this.yRotO;
            entityCreature.yHeadRotO = this.yHeadRotO;
            entityCreature.setDeltaMovement(this.getDeltaMovement());
            entityCreature.xOld = this.xOld;
            entityCreature.yOld = this.yOld;
            entityCreature.zOld = this.zOld;
            entityCreature.hurtTime = this.hurtTime;
            entityCreature.hurtDuration = this.hurtDuration;
            entityCreature.attackAnim = this.attackAnim;
            entityCreature.oAttackAnim = this.oAttackAnim;
            ((WalkAnimationStateAccessor) entityCreature.walkAnimation).setSpeed(((WalkAnimationStateAccessor) this.walkAnimation).getSpeed());
            ((WalkAnimationStateAccessor) entityCreature.walkAnimation).setSpeedOld(((WalkAnimationStateAccessor) this.walkAnimation).getSpeedOld());
            ((WalkAnimationStateAccessor) entityCreature.walkAnimation).setPosition(((WalkAnimationStateAccessor) this.walkAnimation).getPosition());
            entityCreature.yBodyRot = this.yBodyRot;
            entityCreature.yBodyRotO = this.yBodyRotO;
            entityCreature.deathTime = this.deathTime;
        });
        if (entityChanged) {
            this.updateEntityAttributes();
            entityChanged = false;
        }
    }

    @Override
    public @NotNull EntityDataAccessor<Boolean> getConvertingDataParam() {
        return CONVERTING;
    }

    @Override
    public EntityDataAccessor<String> getSourceEntityDataParam() {
        return OVERLAY_TEXTURE;
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> pKey) {
        if (this.level().isClientSide && this.getSourceEntityDataParamOpt().filter(pKey::equals).isPresent()) {
            String sourceEntity = this.getEntityData().get(this.getSourceEntityDataParam());
            if (this.entityCreature.isEmpty() || this.entityCreature.map(entity -> !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(sourceEntity)).orElse(true)) {
                BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(sourceEntity))
                        .ifPresent(type -> {
                            @SuppressWarnings("unchecked")
                            T oldEntity = (T) type.create(this.level());
                            this.setEntityCreature(oldEntity);
                        });
            }
        }
        super.onSyncedDataUpdated(pKey);
    }

    public Optional<T> getOldCreature() {
        return this.entityCreature;
    }

    @Override
    public void loadUpdateFromNBT(@NotNull CompoundTag nbt) {
        if (nbt.contains("entity_old")) {
            setEntityCreature(createOldEntityFromNBT(nbt));
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        this.readAdditionalSaveDataC(nbt);
        if (nbt.contains("entity_old")) {
            setEntityCreature(createOldEntityFromNBT(nbt));
            if (entityCreature.isEmpty()) {
                LOGGER.warn("Failed to create old entity {}. Maybe the entity does not exist anymore", nbt.getCompound("entity_old"));
            }
        } else {
            LOGGER.warn("Saved entity did not have an old entity");
        }
        if (nbt.contains("converted_canDespawn")) {
            canDespawn = nbt.getBoolean("converted_canDespawn");
        }
        if (!nbt.contains("source_entity")) {
            getSourceEntityDataParamOpt().ifPresent(p ->
                    getOldCreature().ifPresent(old ->
                            this.getRepresentingEntity().getEntityData().set(p, BuiltInRegistries.ENTITY_TYPE.getKey(old.getType()).toString())));
        }
    }

    @Override
    public void playAmbientSound() {
        this.entityCreature.ifPresent(creature -> {
            ResourceLocation sourceId = BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType());
            if (COD_ENTITY.equals(sourceId) || SALMON_ENTITY.equals(sourceId)) {
                debugSound("skipped", "playAmbientSound", creature, sourceId, "empty_fish_ambient");
                return;
            }
            debugSound("played", "playAmbientSound", creature, sourceId, null);
            creature.playAmbientSound();
        });
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return super.removeWhenFarAway(distanceToClosestPlayer) && canDespawn;
    }

    public void setCanDespawn() {
        canDespawn = true;
    }

    public void setEntityCreature(@Nullable T creature) {
        T old = this.entityCreature.orElse(null);
        if (!Objects.equals(old, creature)) {
            this.entityCreature = Optional.ofNullable(creature);
            this.entityChanged = true;
            this.refreshDimensions();
        }
        if (this.entityCreature.isPresent() && getConvertedHandler() == null) {
            LOGGER.warn("Cannot find converting handler for converted creature {} ({})", this, this.entityCreature);
            this.entityCreature = Optional.empty();
        }
    }

    @Override
    public @NotNull EntityDimensions getDimensions(@NotNull Pose pose) {
        return this.entityCreature.map(entity -> entity.getDimensions(pose)).orElseGet(() -> super.getDimensions(pose));
    }

    @Nullable
    @Override
    public ItemEntity spawnAtLocation(@NotNull ItemStack stack, float offsetY) {
        ItemStack actualDrop = stack;
        Item item = stack.getItem();
        if (item.isEdible() && item.getFoodProperties() != null && item.getFoodProperties().isMeat()) {
            actualDrop = new ItemStack(Items.ROTTEN_FLESH, stack.getCount());
        }
        return super.spawnAtLocation(actualDrop, offsetY);
    }

    @NotNull
    @Override
    public String toString() {
        return "[" + super.toString() + " representing " + this.entityCreature + "]";
    }

    @Override
    public void writeFullUpdateToNBT(@NotNull CompoundTag nbt) {
        writeOldEntityToNBT(nbt);
    }

    @Nullable
    protected IConvertingHandler<?> getConvertedHandler() {
        if (entityCreature.isEmpty()) return null;
        IConvertingHandler<?> handler = this.entityCreature
                .map(s -> VampirismAPI.entityRegistry().getEntry(s))
                .map(s -> s.convertingHandler)
                .orElse(null);
        if (handler == null) {
            LOGGER.warn("No converting handler found for {}", entityCreature.get());
        }
        return handler;
    }

    @NotNull
    @Override
    protected ResourceLocation getDefaultLootTable() {
        return this.entityCreature.map(Mob::getLootTable).orElseGet(super::getDefaultLootTable);
    }

    protected void updateEntityAttributes() {
        IConvertingHandler<?> convertedHandler = getConvertedHandler();
        if (convertedHandler != null) {
            convertedHandler.updateEntityAttributes(this);
        }
    }

    private void writeOldEntityToNBT(@NotNull CompoundTag nbt) {
        this.entityCreature.ifPresent(creature -> {
            try {
                CompoundTag entity = createOldEntityNBT(creature);
                if (!loggedOldEntityStoreAudit) {
                    loggedOldEntityStoreAudit = true;
                    LOGGER.debug("Converted creature source store: original={}, tag={}, has_id={}, source_entity={}",
                            BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType()), entity,
                            entity.contains("id", Tag.TAG_STRING), getSourceEntityId());
                }
                nbt.put("entity_old", entity);
            } catch (Exception e) {
                LOGGER.error(String.format("Failed to write old entity (%s) to NBT.", creature), e);
                this.setEntityCreature(null);
            }
        });
    }

    private @NotNull CompoundTag createOldEntityNBT(@NotNull T creature) {
        CompoundTag entity = new CompoundTag();
        creature.saveWithoutId(entity);
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType());
        if (typeId != null) {
            entity.putString("id", typeId.toString());
        }
        return entity;
    }

    @SuppressWarnings("unchecked")
    private @Nullable T createOldEntityFromNBT(@NotNull CompoundTag nbt) {
        CompoundTag oldEntityTag = nbt.getCompound("entity_old").copy();
        if (!oldEntityTag.contains("id", Tag.TAG_STRING)) {
            String sourceEntity = nbt.contains("source_entity", Tag.TAG_STRING) ? nbt.getString("source_entity") : getSourceEntityId();
            if (sourceEntity != null && !sourceEntity.isBlank()) {
                oldEntityTag.putString("id", sourceEntity);
            }
        }
        String id = oldEntityTag.getString("id");
        T oldEntity = (T) EntityType.create(oldEntityTag, level()).orElse(null);
        if (!loggedOldEntityLoadAudit) {
            loggedOldEntityLoadAudit = true;
            LOGGER.debug("Converted creature source load: tag={}, id={}, created={}", oldEntityTag, id, oldEntity != null);
        }
        return oldEntity;
    }

    @Override
    public boolean canBeLeashed(@NotNull Player player) {
        return true;
    }

    @Override
    public float calculateFireDamage(float amount) {
        return CurableConvertedCreature.super.calculateFireDamage(amount);
    }

    public static class IMob<T extends PathfinderMob> extends ConvertedCreatureEntity<T>
            implements net.minecraft.world.entity.monster.Enemy {

        public IMob(EntityType<? extends IMob<?>> type, Level world) {
            super(type, world);
        }
    }

    @Override
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return iMob ? ModEntities.CONVERTED_CREATURE_IMOB : ModEntities.CONVERTED_CREATURE;
    }

    private static void debugSound(@NotNull String played, @NotNull String source, @NotNull Mob creature,
                                   @NotNull ResourceLocation soundId, @Nullable String skipReason) {
        if (SOUND_DEBUG) {
            LOGGER.info("[VAMPIRISM SOUND DEBUG] action={} source={} entityType={} entityUuid={} requestedSoundEvent={} skipReason={}",
                    played,
                    source,
                    BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType()),
                    creature.getUUID(),
                    soundId,
                    skipReason);
        }
    }
}
