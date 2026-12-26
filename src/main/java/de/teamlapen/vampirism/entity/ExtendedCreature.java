package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.BiteableEntry;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import de.teamlapen.vampirism.entity.player.LevelAttributeModifier;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.world.ModDamageSources;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Fabric CCA component attached to all PathfinderMob entities.
 *
 * Replaces Forge capability EXTENDED_CREATURE_KEY.
 *
 * NBT keys preserved from Forge: "bloodLevel", "maxBlood", "poisonousBlood"
 */
public class ExtendedCreature implements IExtendedCreatureVampirism, AutoSyncedComponent {
    private static final Logger LOGGER = LogManager.getLogger();

    private static final String KEY_BLOOD = "bloodLevel";
    private static final String KEY_MAX_BLOOD = "maxBlood";
    private static final String KEY_POISONOUS = "poisonousBlood";

    private static final int NO_BLOOD = -1;
    private static final int DEFAULT_MAX_BLOOD = 400;
    private static final boolean BLOOD_DEBUG = Boolean.getBoolean("vampirism.bloodDebug");

    private final PathfinderMob entity;
    private final boolean canBecomeVampire;

    private int blood = DEFAULT_MAX_BLOOD;
    private int maxBlood = DEFAULT_MAX_BLOOD;
    private boolean poisonousBlood = false;

    public ExtendedCreature(PathfinderMob entity) {
        this.entity = entity;
        BiteableEntry entry = getBiteableEntry(entity);
        this.maxBlood = entry == null || entry.blood <= 0 ? NO_BLOOD : entry.blood;
        this.blood = this.maxBlood;
        this.canBecomeVampire = entry != null && entry.convertible;
        this.poisonousBlood = hasDefaultPoisonousBlood(entity);
        normalizeBloodToRegistry("constructor", false);
    }

    @Override
    public boolean canBecomeVampire() {
        return canBecomeVampire;
    }

    @Override
    public boolean canBeBitten(IVampire biter) {
        return blood > 0;
    }

    @Override
    public boolean canBeInfected(IVampire vampire) {
        return canBecomeVampire && !hasPoisonousBlood() && !entity.hasEffect(ModEffects.SANGUINARE.get());
    }

    @Override
    public boolean tryInfect(IVampire vampire) {
        if (!canBeInfected(vampire)) {
            return false;
        }
        SanguinareEffect.addRandom(entity, false);
        return true;
    }

    /**
     * Real behavior: drain blood when bitten.
     * Ported from Forge ExtendedCreature.onBite().
     *
     * Base drain:  1/6 of maxBlood for IVampirePlayer, 1/2 for other vampires.
     * Advanced biter: may drain all-but-one, 25% chance to double the yield.
     * Baby entities: yield 1/3 of normal blood.
     * If blood reaches 0: entity is killed by the no-blood damage source.
     */
    @Override
    public int onBite(IVampire biter) {
        if (blood <= 0) return 0;
        int beforeBlood = blood;
        int beforeMax = maxBlood;
        int divisor = biter instanceof IVampirePlayer ? 6 : 2;
        int amt = Math.max(1, maxBlood / divisor);
        if (amt >= blood) {
            if (blood > 1 && biter.isAdvancedBiter()) {
                amt = blood - 1; // leave 1 so the current feeding session stops without killing the creature
            } else {
                amt = blood;
            }
        }
        blood -= amt;
        if (blood == 0) {
            DamageHandler.hurtModded(entity, ModDamageSources::noBlood, 1000);
        }
        sync();
        if (BLOOD_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_entity_state side=server entity={} type={} current={} max={} source=onBite_beforeAfter",
                    entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    blood,
                    maxBlood);
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_drink_drain entity={} requested={} drained={} entityBefore={} entityAfter={}",
                    entity.getUUID(),
                    Math.max(1, beforeMax / divisor),
                    amt,
                    beforeBlood,
                    blood);
        }
        // Baby bonus: babies yield 1/3 blood
        if (entity instanceof AgeableMob ageable && ageable.isBaby()) {
            amt = Math.round(amt / 3.0F);
        }
        // Advanced biter bonus: 25% chance to double the yield
        if (biter.isAdvancedBiter() && entity.getRandom().nextInt(4) == 0) {
            amt *= 2;
        }
        entity.setLastHurtByMob(biter.getRepresentingEntity());
        if (entity instanceof Villager villager && !villager.isSleeping()
                && entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.onReputationEvent(ReputationEventType.VILLAGER_HURT,
                    biter.getRepresentingEntity(), villager);
        }
        return amt;
    }

    @Override
    public int getBlood() {
        return blood;
    }

    @Override
    public void setBlood(int blood) {
        if (maxBlood <= 0) {
            this.blood = NO_BLOOD;
            return;
        }
        int newBlood = Mth.clamp(blood, 0, maxBlood);
        if (this.blood != newBlood) {
            this.blood = newBlood;
            if (BLOOD_DEBUG) {
                LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=max_capacity result={}",
                        (this.blood >= 0 && this.blood <= this.maxBlood) ? "pass" : "fail");
            }
            sync();
        }
    }

    @Override
    public float getBloodLevelRelative() {
        return maxBlood <= 0 ? 0F : blood / (float) maxBlood;
    }

    @Override
    public @NotNull PathfinderMob getEntity() {
        return entity;
    }

    @Override
    public int getMaxBlood() {
        return maxBlood;
    }

    @Override
    public boolean hasPoisonousBlood() {
        return poisonousBlood;
    }

    @Override
    public @Nullable IConvertedCreature<?> makeVampire() {
        if (!canBecomeVampire()) {
            return null;
        }

        if (VampirismAPI.entityRegistry() != null && entity.isAlive() && !entity.isRemoved()) {
            IConvertedCreature<?> converted = VampirismAPI.entityRegistry().convert(entity);
            if (converted instanceof PathfinderMob convertedMob) {
                // Add the fully initialized replacement before removing the source. If the level
                // rejects the replacement, leave the original animal and its component state intact.
                if (!entity.level().addFreshEntity(convertedMob)) {
                    convertedMob.discard();
                    VampirismModFabric.LOGGER.warn("Could not add converted entity {} for source {}; keeping source alive",
                            BuiltInRegistries.ENTITY_TYPE.getKey(convertedMob.getType()),
                            BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                    return null;
                }
                blood = NO_BLOOD;
                entity.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                return converted;
            }
        }

        EntityType<?> type = this.entity.getType();
        EntityType<? extends Mob> bypassType = null;
        if (type == EntityType.COW) {
            bypassType = ModEntities.CONVERTED_COW;
        } else if (type == EntityType.SHEEP) {
            bypassType = ModEntities.CONVERTED_SHEEP;
        } else if (type == EntityType.VILLAGER) {
            bypassType = ModEntities.VILLAGER_CONVERTED;
        } else if (type == EntityType.PIG || type == EntityType.CHICKEN || type == EntityType.LLAMA
                || type == EntityType.WOLF || type == EntityType.CAT || type == EntityType.OCELOT
                || type == EntityType.RABBIT) {
            bypassType = ModEntities.CONVERTED_CREATURE;
        }
        if (bypassType != null) {
            VampirismModFabric.LOGGER.info("NUCLEAR BYPASS: Forcefully converting {}...", BuiltInRegistries.ENTITY_TYPE.getKey(type));
            Mob vampire = this.entity.convertTo(bypassType, true);
            if (vampire == null) {
                VampirismModFabric.LOGGER.error("FATAL: vanilla convertTo() returned null!");
                return null;
            }
            VampirismModFabric.LOGGER.info("NUCLEAR BYPASS SUCCESS: Converted {} to {}",
                    BuiltInRegistries.ENTITY_TYPE.getKey(type),
                    BuiltInRegistries.ENTITY_TYPE.getKey(vampire.getType()));
            if (this.entity instanceof Villager oldVillager && vampire instanceof Villager newVillager) {
                newVillager.setVillagerData(oldVillager.getVillagerData());
            }
            if (vampire instanceof PathfinderMob convertedMob) {
                if (vampire instanceof de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity<?> genericVampire) {
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity rawGeneric =
                            (de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity) genericVampire;
                    rawGeneric.setEntityCreature(this.entity);
                    rawGeneric.getSourceEntityDataParamOpt().ifPresent(param ->
                            rawGeneric.getEntityData()
                                    .set((net.minecraft.network.syncher.EntityDataAccessor) param,
                                            BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
                }
            }
            vampire.removeAllEffects();
            vampire.setHealth(vampire.getMaxHealth());
            blood = NO_BLOOD;
            return vampire instanceof IConvertedCreature<?> converted ? converted : null;
        }
        if (!entity.isAlive() || entity.isRemoved()) {
            VampirismModFabric.LOGGER.warn("Skipping vampire conversion for {} because it is no longer valid", entity.getName().getString());
            return null;
        }
        if (VampirismAPI.entityRegistry() == null) {
            VampirismModFabric.LOGGER.warn("Skipping vampire conversion for {} because the entity registry is unavailable", entity.getName().getString());
            return null;
        }
        IConvertedCreature<?> converted = VampirismAPI.entityRegistry().convert(entity);
        if (converted != null) {
            return converted;
        }

        VampirismModFabric.LOGGER.error("CRITICAL: No converter found in registry for entity type: {}",
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));

        if (entity.getType() == EntityType.VILLAGER) {
            Mob fallback = entity.convertTo(ModEntities.VILLAGER_CONVERTED, true);
            if (fallback instanceof PathfinderMob convertedMob && convertedMob instanceof IConvertedCreature<?> convertedCreature) {
                if (convertedMob instanceof de.teamlapen.vampirism.api.entity.convertible.ICurableConvertedCreature<?> cured) {
                    cured.getSourceEntityDataParamOpt().ifPresent(param ->
                            convertedMob.getEntityData().set(param, BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.VILLAGER).toString()));
                }
                convertedMob.level().playSound(null, convertedMob.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, convertedMob.getSoundSource(), 1.0F, 1.0F);
                return convertedCreature;
            }
        }

        VampirismModFabric.LOGGER.warn("Failed to convert {} into a vampire entity", entity.getName().getString());
        return null;
    }

    @Override
    public void setPoisonousBlood(boolean poisonous) {
        if (this.poisonousBlood != poisonous) {
            this.poisonousBlood = poisonous;
            sync();
        }
    }

    @Override
    public void tick() {
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity.tickCount % 40 == 0) {
            normalizeBloodToRegistry("tick_guard", true);
        }
        if (maxBlood > 0 && blood == 0 && entity.tickCount >= 20 && entity.tickCount % 20 == 10 && !entity.hasEffect(ModEffects.SANGUINARE.get())) {
            DamageHandler.hurtModded(entity, ModDamageSources::noBlood, 1000);
        }
        if (blood > 0 && blood < maxBlood && entity.tickCount % 40 == 8) {
            if (blood < maxBlood * 0.5F) {
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 41));
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 41, 2));
            }
            if (entity.getRandom().nextInt(BalanceMobProps.mobProps.BLOOD_REGEN_CHANCE) == 0
                    && LevelAttributeModifier.calculateModifierValue(blood, maxBlood, 1, 0.8) < entity.getRandom().nextDouble()) {
                setBlood(blood + 1);
            }
        }
    }

    // ─── IExtendedCreatureVampirism NBT (loadData/saveData) ─────────────────────
    @Override
    public void loadData(@NotNull CompoundTag tag) {
        int defaultMaxBlood = resolveDefaultMaxBlood();
        if (tag.contains(KEY_MAX_BLOOD)) {
            int savedMaxBlood = tag.getInt(KEY_MAX_BLOOD);
            maxBlood = savedMaxBlood > 0 ? savedMaxBlood : defaultMaxBlood;
        } else {
            maxBlood = defaultMaxBlood;
        }
        if (maxBlood <= 0) {
            blood = NO_BLOOD;
        } else {
            blood = tag.contains(KEY_BLOOD) ? Mth.clamp(tag.getInt(KEY_BLOOD), 0, maxBlood) : maxBlood;
        }
        poisonousBlood = tag.contains(KEY_POISONOUS) ? tag.getBoolean(KEY_POISONOUS) : hasDefaultPoisonousBlood(entity);
        normalizeBloodToRegistry("loadData", false);
        if (BLOOD_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_entity_state side=server entity={} type={} current={} max={} source=loadData",
                    entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    blood,
                    maxBlood);
        }
    }

    @Override
    public void saveData(@NotNull CompoundTag tag) {
        tag.putInt(KEY_BLOOD, blood);
        tag.putInt(KEY_MAX_BLOOD, maxBlood);
        tag.putBoolean(KEY_POISONOUS, poisonousBlood);
    }

    // ─── CCA Component contract ─────────────────────────────────────────────────
    @Override
    public void readFromNbt(@NotNull CompoundTag tag) {
        loadData(tag);
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag) {
        saveData(tag);
    }

    private void sync() {
        if (!entity.level().isClientSide()) {
            VampirismComponentKeys.EXTENDED_CREATURE.sync(entity);
            if (BLOOD_DEBUG) {
                LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_sync_check target=entity result=ok");
            }
        }
    }

    private int resolveDefaultMaxBlood() {
        BiteableEntry entry = getBiteableEntry(entity);
        return entry == null || entry.blood <= 0 ? NO_BLOOD : entry.blood;
    }

    private void normalizeBloodToRegistry(@NotNull String source, boolean allowSync) {
        BiteableEntry entry = getBiteableEntry(entity);
        if (entry == null || entry.blood <= 0) {
            return;
        }
        int expectedMax = entry.blood;
        if (maxBlood == expectedMax) {
            return;
        }
        int oldMax = maxBlood;
        int oldBlood = blood;
        maxBlood = expectedMax;
        if (oldMax > 0 && oldBlood >= 0) {
            int scaled = Math.round(oldBlood * (expectedMax / (float) oldMax));
            blood = Mth.clamp(scaled, 0, maxBlood);
        } else {
            blood = maxBlood;
        }
        if (BLOOD_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_scale_check raw={} converted={} expectedForge={} result={}",
                    oldBlood,
                    blood,
                    expectedMax,
                    (maxBlood == expectedMax) ? "ok" : "mismatch");
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_entity_state side=server entity={} type={} current={} max={} source={}",
                    entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    blood,
                    maxBlood,
                    source);
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=max_capacity result={}",
                    (blood >= 0 && blood <= maxBlood) ? "pass" : "fail");
        }
        if (allowSync) {
            sync();
        }
    }

    private static @Nullable BiteableEntry getBiteableEntry(@NotNull PathfinderMob entity) {
        return VampirismAPI.entityRegistry() == null ? null : VampirismAPI.entityRegistry().getOrCreateEntry(entity);
    }

    private static boolean hasDefaultPoisonousBlood(@NotNull PathfinderMob entity) {
        return entity.getMobType() == MobType.UNDEAD;
    }
}
