package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public class ModDamageTypes {

    public static final ResourceKey<DamageType> SUN_DAMAGE = createKey("sun_damage");
    public static final ResourceKey<DamageType> VAMPIRE_ON_FIRE = createKey("vampire_on_fire");
    public static final ResourceKey<DamageType> VAMPIRE_IN_FIRE = createKey("vampire_in_fire");
    public static final ResourceKey<DamageType> HOLY_WATER = createKey("holy_water");
    public static final ResourceKey<DamageType> NO_BLOOD = createKey("blood_loss");
    public static final ResourceKey<DamageType> MINION = createKey("minion");
    public static final ResourceKey<DamageType> DBNO = createKey("dbno");
    public static final ResourceKey<DamageType> MOTHER = createKey("mother");
    public static final ResourceKey<DamageType> STAKE = createKey("stake");
    public static final ResourceKey<DamageType> FACTION_REVERSION_VAMPIRE = createKey("faction_reversion_vampire");
    public static final ResourceKey<DamageType> FACTION_REVERSION_HUNTER = createKey("faction_reversion_hunter");

    private static ResourceKey<DamageType> createKey(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name));
    }
}
