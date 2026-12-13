package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.ApiStatus;

/**
 * Registers custom Vampirism attributes for Fabric.
 * Mirrors Forge ModAttributes registration.
 */
@ApiStatus.Internal
public class ModAttributes {

    public static Attribute SUNDAMAGE;
    public static Attribute BLOOD_EXHAUSTION;
    public static Attribute NEONATAL_DURATION;
    public static Attribute DBNO_DURATION;

    /**
     * Registers all custom attributes into the Fabric registry.
     * Must be called during mod initialization.
     */
    public static void register() {
        SUNDAMAGE = register("sundamage",
                new RangedAttribute("vampirism.sundamage", 0.0D, 0.0D, 1000D));

        BLOOD_EXHAUSTION = register("blood_exhaustion",
                (RangedAttribute) new RangedAttribute("vampirism.blood_exhaustion", 1.0, 0.0, 10).setSyncable(true));

        NEONATAL_DURATION = register("neonatal_duration",
                (RangedAttribute) new RangedAttribute("vampirism.neonatal_duration", 1.0, 0.0, Integer.MAX_VALUE).setSyncable(true));

        DBNO_DURATION = register("dbno_duration",
                (RangedAttribute) new RangedAttribute("vampirism.dbno_duration", 1.0, 0.0, Integer.MAX_VALUE).setSyncable(true));
    }

    public static void registerPlayerAttributes() {
        FabricDefaultAttributeRegistry.register(EntityType.PLAYER, Player.createAttributes()
                .add(SUNDAMAGE)
                .add(BLOOD_EXHAUSTION)
                .add(NEONATAL_DURATION)
                .add(DBNO_DURATION));
    }

    private static Attribute register(String name, Attribute attribute) {
        return Registry.register(BuiltInRegistries.ATTRIBUTE,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name),
                attribute);
    }

    /**
     * Wrapper to match Forge RegistryObject.get() pattern.
     */
    public static class AttributeHolder {
        private final Attribute attribute;

        public AttributeHolder(Attribute attribute) {
            this.attribute = attribute;
        }

        public Attribute get() {
            return attribute;
        }
    }

    // Create holders for compatibility with Forge code patterns
    private static AttributeHolder sundamageHolder;
    private static AttributeHolder bloodExhaustionHolder;
    private static AttributeHolder neonatalDurationHolder;
    private static AttributeHolder dbnoDurationHolder;

    public static void initHolders() {
        sundamageHolder = new AttributeHolder(SUNDAMAGE);
        bloodExhaustionHolder = new AttributeHolder(BLOOD_EXHAUSTION);
        neonatalDurationHolder = new AttributeHolder(NEONATAL_DURATION);
        dbnoDurationHolder = new AttributeHolder(DBNO_DURATION);
    }

    // Compatibility methods for Forge-style access
    public static AttributeHolder SUNDAMAGE() {
        return sundamageHolder;
    }

    public static AttributeHolder BLOOD_EXHAUSTION() {
        return bloodExhaustionHolder;
    }

    public static AttributeHolder NEONATAL_DURATION() {
        return neonatalDurationHolder;
    }

    public static AttributeHolder DBNO_DURATION() {
        return dbnoDurationHolder;
    }
}
