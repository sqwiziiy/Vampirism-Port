package de.teamlapen.vampirism.entity.converted;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.api.entity.BiteableEntry;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.IVampirismEntityRegistry;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import de.teamlapen.vampirism.api.entity.hunter.IHunter;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Fabric implementation of the Vampirism entity registry with Forge-like blood eligibility.
 *
 * <p>Key parity points restored for biteable lookup:
 * <ul>
 *   <li>Non-animals and monsters are not auto-biteable (e.g. spider, zombie, skeleton).</li>
 *   <li>Vanilla blood values are loaded from the bundled Vampirism datapack JSON.</li>
 *   <li>Unknown eligible animals use Forge-style size-based fallback blood calculation.</li>
 * </ul>
 */
public class VampirismEntityRegistry implements IVampirismEntityRegistry {

    private static final String BUILTIN_VANILLA_BLOOD_VALUES_PATH =
            "/data/vampirism/vampirism/bloodvalues/entities/minecraft.json";
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean BLOOD_DEBUG = Boolean.getBoolean("vampirism.bloodDebug");

    private final Map<EntityType<? extends PathfinderMob>, IConvertingHandler<?>> convertibles = new ConcurrentHashMap<>();
    private final Map<EntityType<? extends PathfinderMob>, ResourceLocation> convertibleOverlay = new ConcurrentHashMap<>();
    private final Map<EntityType<? extends PathfinderMob>, BiteableEntry> biteableEntries = new ConcurrentHashMap<>();
    private final Map<EntityType<? extends PathfinderMob>, BiteableEntry> calculatedEntries = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, Integer> configuredBloodValues = new ConcurrentHashMap<>();
    private final Map<Class<? extends PathfinderMob>, Function<? extends PathfinderMob, IExtendedCreatureVampirism>> extendedCreatureConstructors =
            new ConcurrentHashMap<>();

    public VampirismEntityRegistry() {
        loadBundledVanillaBloodValues();
    }

    @Deprecated
    @Override
    public void addConvertible(EntityType<? extends PathfinderMob> type, ResourceLocation overlayLoc) {
        addConvertible(type, overlayLoc, (IConvertingHandler<?>) null);
    }

    @Deprecated
    @Override
    public void addConvertible(EntityType<? extends PathfinderMob> type, ResourceLocation overlayLoc,
                               IConvertingHandler.IDefaultHelper helper) {
        addConvertible(type, overlayLoc, (IConvertingHandler<?>) null);
    }

    @Deprecated
    @Override
    public void addConvertible(EntityType<? extends PathfinderMob> type, @Nullable ResourceLocation overlayLoc,
                               @Nullable IConvertingHandler<?> handler) {
        Integer blood = resolveConfiguredBlood(type).orElse(null);
        if (blood == null || blood <= 0) {
            return;
        }
        if (handler != null) {
            convertibles.put(type, handler);
            biteableEntries.put(type, new BiteableEntry(blood, handler));
        } else {
            biteableEntries.put(type, new BiteableEntry(blood));
        }
        if (overlayLoc != null) {
            convertibleOverlay.put(type, overlayLoc);
        }
    }

    @Override
    public <T extends PathfinderMob> void addCustomExtendedCreature(Class<? extends T> clazz,
                                                                    Function<T, IExtendedCreatureVampirism> constructor) {
        extendedCreatureConstructors.put(clazz, constructor);
    }

    @Override
    @SuppressWarnings("unchecked")
    public @Nullable IConvertedCreature<?> convert(PathfinderMob entity) {
        IConvertingHandler<?> handler = convertibles.get(pathfinderType(entity));
        return handler != null ? ((IConvertingHandler<PathfinderMob>) handler).createFrom(entity) : null;
    }

    public @NotNull Map<EntityType<? extends PathfinderMob>, IConvertingHandler<?>> getConvertibles() {
        return Collections.unmodifiableMap(convertibles);
    }

    @Override
    public @NotNull Map<EntityType<? extends PathfinderMob>, ResourceLocation> getConvertibleOverlay() {
        return Collections.unmodifiableMap(convertibleOverlay);
    }

    @Override
    public @Nullable ResourceLocation getConvertibleOverlay(String sourceEntity) {
        for (Map.Entry<EntityType<? extends PathfinderMob>, ResourceLocation> entry : convertibleOverlay.entrySet()) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey());
            if (id != null && id.toString().equals(sourceEntity)) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public @Nullable <T extends PathfinderMob> Function<T, IExtendedCreatureVampirism> getCustomExtendedCreatureConstructor(T entity) {
        return (Function<T, IExtendedCreatureVampirism>) extendedCreatureConstructors.get(entity.getClass());
    }

    @Override
    public @Nullable BiteableEntry getEntry(PathfinderMob creature) {
        EntityType<? extends PathfinderMob> type = pathfinderType(creature);
        BiteableEntry explicit = biteableEntries.get(type);
        if (explicit != null) {
            return explicit;
        }
        Integer configured = resolveConfiguredBlood(type).orElse(null);
        if (configured != null) {
            return configured > 0 ? calculatedEntries.computeIfAbsent(type, ignored -> new BiteableEntry(configured)) : null;
        }
        if (isAutomaticBloodCalculationBlocked(type)) return null;
        BiteableEntry calculated = calculatedEntries.get(type);
        if (calculated != null) {
            return calculated;
        }
        return resolveConfiguredBlood(type).filter(value -> value > 0).map(BiteableEntry::new).orElse(null);
    }

    @Override
    public @Nullable BiteableEntry getOrCreateEntry(PathfinderMob creature) {
        EntityType<? extends PathfinderMob> type = pathfinderType(creature);
        BiteableEntry explicit = biteableEntries.get(type);
        if (explicit != null) {
            return explicit;
        }
        Integer configured = resolveConfiguredBlood(type).orElse(null);
        if (configured != null) {
            if (configured <= 0) {
                return null;
            }
            BiteableEntry entry = new BiteableEntry(configured);
            calculatedEntries.put(type, entry);
            return entry;
        }
        if (isAutomaticBloodCalculationBlocked(type)) return null;
        BiteableEntry calculated = calculatedEntries.get(type);
        if (calculated != null) {
            return calculated;
        }
        if (isEntityBlacklisted(creature)) {
            return null;
        }
        int autoCalculated = calculateBloodValue(creature);
        if (autoCalculated <= 0) {
            return null;
        }
        BiteableEntry entry = new BiteableEntry(autoCalculated);
        calculatedEntries.put(type, entry);
        return entry;
    }

    private static boolean isAutomaticBloodCalculationBlocked(EntityType<?> type) {
        if (!VampirismConfig.SERVER.autoCalculateEntityBlood.get()) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id != null && VampirismConfig.SERVER.blacklistedBloodEntity.get().contains(id.toString());
    }

    @SuppressWarnings("unchecked")
    private static EntityType<? extends PathfinderMob> pathfinderType(PathfinderMob creature) {
        return (EntityType<? extends PathfinderMob>) creature.getType();
    }

    private static boolean isEntityBlacklisted(@NotNull PathfinderMob creature) {
        if (!(creature instanceof Animal)) return true;
        if (creature instanceof IVampire) return true;
        if (creature instanceof IHunter) return true;
        EntityType<?> type = creature.getType();
        if (type.getCategory() == MobCategory.MONSTER || type.getCategory() == MobCategory.WATER_CREATURE) {
            return true;
        }
        if (type.is(ModTags.Entities.VAMPIRE)) return true;
        return type.is(ModTags.Entities.HUNTER) || type.is(ModTags.Entities.ADVANCED_HUNTER);
    }

    private static int calculateBloodValue(@NotNull PathfinderMob creature) {
        AABB bb = creature.getBoundingBox();
        double volume = (bb.maxX - bb.minX) * (bb.maxY - bb.minY) * (bb.maxZ - bb.minZ);
        if (creature.isBaby()) {
            volume *= 8;
        }
        int blood = 0;
        if (volume >= 0.3D) {
            blood = Math.min(15, (int) (volume * 7D));
        }
        // CCA constructs entity components from Entity.initDataTracker, before LivingEntity's
        // instance AttributeMap is installed. Resolve the same registered type default here;
        // calling getMaxHealth() at this lifecycle point dereferences that not-yet-created map.
        if (DefaultAttributes.hasSupplier(creature.getType())) {
            EntityType<? extends LivingEntity> entityType = (EntityType<? extends LivingEntity>) creature.getType();
            var defaultAttributes = DefaultAttributes.getSupplier(entityType);
            if (defaultAttributes.hasAttribute(Attributes.MAX_HEALTH)
                    && defaultAttributes.getValue(Attributes.MAX_HEALTH) > 50.0D) {
                blood = 0;
            }
        }
        return blood;
    }

    private @NotNull Optional<Integer> resolveConfiguredBlood(EntityType<? extends PathfinderMob> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(configuredBloodValues.get(id));
    }

    private void loadBundledVanillaBloodValues() {
        try (InputStream stream = VampirismEntityRegistry.class.getResourceAsStream(BUILTIN_VANILLA_BLOOD_VALUES_PATH)) {
            if (stream == null) {
                LOGGER.warn("Bundled blood values resource {} not found", BUILTIN_VANILLA_BLOOD_VALUES_PATH);
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray values = root.getAsJsonArray("values");
            if (values == null) {
                return;
            }
            values.forEach(element -> {
                if (!element.isJsonObject()) {
                    return;
                }
                JsonObject entry = element.getAsJsonObject();
                if (!entry.has("id") || !entry.has("value")) {
                    return;
                }
                ResourceLocation id = ResourceLocation.tryParse(entry.get("id").getAsString());
                if (id == null) {
                    return;
                }
                int value = Math.round(entry.get("value").getAsFloat());
                configuredBloodValues.put(id, value);
                if (BLOOD_DEBUG && "minecraft:sheep".equals(id.toString())) {
                    LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_forge_audit entity={} forgeMax={} forgeDrainPerTick={} forgePlayerGain={} conversion={}",
                            id, value, Math.max(1, value / 6), Math.max(1, value / 6), 1);
                }
            });
        } catch (Exception e) {
            LOGGER.error("Failed loading bundled blood values from {}", BUILTIN_VANILLA_BLOOD_VALUES_PATH, e);
        }
    }
}
