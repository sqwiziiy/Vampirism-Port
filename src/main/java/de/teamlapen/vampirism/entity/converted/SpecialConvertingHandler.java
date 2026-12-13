package de.teamlapen.vampirism.entity.converted;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.convertible.ICurableConvertedCreature;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class SpecialConvertingHandler<T extends PathfinderMob, Z extends PathfinderMob & ICurableConvertedCreature<T>>
        extends DefaultConvertingHandler<T> {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean CONVERTED_DEBUG = Boolean.getBoolean("vampirism.convertedDebug");

    private final Supplier<EntityType<Z>> convertedType;

    public SpecialConvertingHandler(Supplier<EntityType<Z>> convertedType, ResourceLocation overlayTexture) {
        super(null, overlayTexture);
        this.convertedType = convertedType;
    }

    public SpecialConvertingHandler(Supplier<EntityType<Z>> convertedType, ResourceLocation overlayTexture, IDefaultHelper attributeHelper) {
        super(attributeHelper, overlayTexture);
        this.convertedType = convertedType;
    }

    public EntityType<Z> getConvertedType() {
        return this.convertedType.get();
    }

    @Nullable
    @Override
    public IConvertedCreature<T> createFrom(@NotNull T entity) {
        return Helper.createEntity(this.convertedType.get(), entity.level()).map(convertedCreature -> {
            copyImportantStuff(convertedCreature, entity);
            convertedCreature.setUUID(Mth.createInsecureUUID(convertedCreature.getRandom()));
            VampirismAPI.getExtendedCreatureVampirism(convertedCreature)
                    .ifPresent(creatureData -> creatureData.setBlood(creatureData.getMaxBlood()));
            convertedCreature.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 2));
            convertedCreature.getSourceEntityDataParamOpt()
                    .ifPresent(s -> convertedCreature.getRepresentingEntity().getEntityData()
                            .set(s, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()));
            return convertedCreature;
        }).orElse(null);
    }

    protected void copyImportantStuff(@NotNull Z converted, @NotNull T entity) {
        if (CONVERTED_DEBUG) {
            LOGGER.info("[VAMPIRISM CONVERTED DEBUG] conversion start handler=special sourceType={} sourceHealth={} sourceMaxHealth={} convertedType={} convertedHealthBefore={} convertedMaxHealthBefore={}",
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    entity.getHealth(),
                    entity.getMaxHealth(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(converted.getType()),
                    converted.getHealth(),
                    converted.getMaxHealth());
        }
        CompoundTag nbt = new CompoundTag();
        entity.saveWithoutId(nbt);
        converted.yBodyRot = entity.yBodyRot;
        converted.yHeadRot = entity.yHeadRot;
        converted.load(nbt);
        updateEntityAttributes(converted);
        float convertedMaxHealth = converted.getMaxHealth();
        float convertedHealth = Mth.clamp(convertedMaxHealth * (2.0F / 3.0F), 1.0F, Math.max(1.0F, convertedMaxHealth));
        converted.setHealth(convertedHealth);
        if (CONVERTED_DEBUG) {
            LOGGER.info("[VAMPIRISM CONVERTED DEBUG] conversion end handler=special sourceType={} convertedType={} convertedHealthAfter={} convertedMaxHealthAfter={} oldCreatureType={} generic=false",
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    BuiltInRegistries.ENTITY_TYPE.getKey(converted.getType()),
                    converted.getHealth(),
                    converted.getMaxHealth(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        }
    }
}
