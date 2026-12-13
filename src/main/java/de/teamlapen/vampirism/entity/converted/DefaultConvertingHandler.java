package de.teamlapen.vampirism.entity.converted;

import com.mojang.datafixers.util.Pair;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

public class DefaultConvertingHandler<T extends PathfinderMob> implements IConvertingHandler<T> {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean CONVERTED_DEBUG = Boolean.getBoolean("vampirism.convertedDebug");

    protected final @NotNull IDefaultHelper helper;
    protected final @Nullable ResourceLocation overlayTexture;

    private static final IDefaultHelper DEFAULT_HELPER = new IDefaultHelper() {
        @Override
        public Map<Attribute, Pair<FloatProvider, Double>> getAttributeModifier() {
            return Map.of(
                    Attributes.ATTACK_DAMAGE, Pair.of(ConstantFloat.of(1.3F), BalanceMobProps.mobProps.CONVERTED_MOB_DEFAULT_DMG),
                    Attributes.KNOCKBACK_RESISTANCE, Pair.of(ConstantFloat.of(1.3F), BalanceMobProps.mobProps.CONVERTED_MOB_DEFAULT_KNOCKBACK_RESISTANCE),
                    Attributes.MAX_HEALTH, Pair.of(ConstantFloat.of(1.5F), BalanceMobProps.mobProps.CONVERTED_MOB_DEFAULT_HEALTH),
                    Attributes.MOVEMENT_SPEED, Pair.of(ConstantFloat.of(1.2F), BalanceMobProps.mobProps.CONVERTED_MOB_DEFAULT_SPEED)
            );
        }
    };

    public DefaultConvertingHandler(@Nullable IDefaultHelper helper, @Nullable ResourceLocation overlayTexture) {
        this.helper = Objects.requireNonNullElse(helper, DEFAULT_HELPER);
        this.overlayTexture = overlayTexture;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public IConvertedCreature<T> createFrom(@NotNull T entity) {
        return Helper.createEntity((EntityType<ConvertedCreatureEntity<T>>) (Object) ModEntities.CONVERTED_CREATURE, entity.level()).map(convertedCreature -> {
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

    public @NotNull IDefaultHelper getHelper() {
        return helper;
    }

    protected void copyImportantStuff(@NotNull ConvertedCreatureEntity<T> converted, @NotNull T entity) {
        if (CONVERTED_DEBUG) {
            LOGGER.info("[VAMPIRISM CONVERTED DEBUG] conversion start handler=default sourceType={} sourceHealth={} sourceMaxHealth={} convertedType={} convertedHealthBefore={} convertedMaxHealthBefore={}",
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    entity.getHealth(),
                    entity.getMaxHealth(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(converted.getType()),
                    converted.getHealth(),
                    converted.getMaxHealth());
        }
        converted.copyPosition(entity);
        converted.setEntityCreature(entity);
        updateEntityAttributes(converted);
        float convertedMaxHealth = converted.getMaxHealth();
        float convertedHealth = Mth.clamp(convertedMaxHealth * (2.0F / 3.0F), 1.0F, Math.max(1.0F, convertedMaxHealth));
        converted.setHealth(convertedHealth);
        converted.yBodyRot = entity.yBodyRot;
        converted.yHeadRot = entity.yHeadRot;
        if (CONVERTED_DEBUG) {
            LOGGER.info("[VAMPIRISM CONVERTED DEBUG] conversion end handler=default sourceType={} convertedType={} convertedHealthAfter={} convertedMaxHealthAfter={} oldCreatureType={} generic=true",
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    BuiltInRegistries.ENTITY_TYPE.getKey(converted.getType()),
                    converted.getHealth(),
                    converted.getMaxHealth(),
                    converted.getOldCreature().map(old -> BuiltInRegistries.ENTITY_TYPE.getKey(old.getType()).toString()).orElse("null"));
        }
    }

    @SuppressWarnings({"unchecked", "DataFlowIssue", "removal"})
    @Override
    public void updateEntityAttributes(PathfinderMob creature) {
        try {
            creature.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(helper.getConvertedDMG((EntityType<? extends PathfinderMob>) creature.getType()));
            creature.getAttribute(Attributes.MAX_HEALTH).setBaseValue(helper.getConvertedMaxHealth((EntityType<? extends PathfinderMob>) creature.getType()));
            creature.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(helper.getConvertedKnockbackResistance((EntityType<? extends PathfinderMob>) creature.getType()));
            creature.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(helper.getConvertedSpeed((EntityType<? extends PathfinderMob>) creature.getType()));

            helper.getAttributeModifier().forEach(((attribute, valueProvider) -> {
                AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends PathfinderMob>) creature.getType());
                double baseValue = valueProvider.getSecond();
                if (supplier.hasAttribute(attribute)) {
                    baseValue = supplier.getBaseValue(attribute);
                }
                if (creature.getAttribute(attribute) != null) {
                    creature.getAttribute(attribute).setBaseValue(baseValue * valueProvider.getFirst().sample(creature.getRandom()));
                }
            }));
        } catch (NullPointerException ex) {
            LOGGER.error("Failed to update entity attributes for {} {}", creature, ex);
        }
    }
}
