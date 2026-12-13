package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.items.oil.EffectWeaponOil;
import de.teamlapen.vampirism.items.oil.EvasionOil;
import de.teamlapen.vampirism.items.oil.Oil;
import de.teamlapen.vampirism.items.oil.SmeltingOil;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;

import java.util.function.Supplier;

/**
 * Fabric port of Forge ModOils.
 * Registers all oils into the vampirism:oil custom registry.
 *
 * <p>All registry IDs, colors, effect types, effect durations, and max durations
 * are preserved exactly from Forge. Must be called after {@link ModRegistries#init()}.
 */
public class ModOils {

    // ── Simple base oils (no duration, no weapon effect) ─────────────────────
    public static Supplier<Oil> EMPTY;
    public static Supplier<Oil> PLANT;
    public static Supplier<Oil> VAMPIRE_BLOOD;

    // ── Effect weapon oils ────────────────────────────────────────────────────
    public static Supplier<EffectWeaponOil> POISON;
    public static Supplier<EffectWeaponOil> WEAKNESS;
    public static Supplier<EffectWeaponOil> SLOWNESS;
    public static Supplier<EffectWeaponOil> HEALING;
    public static Supplier<EffectWeaponOil> FIRE_RESISTANCE;
    public static Supplier<EffectWeaponOil> SWIFTNESS;
    public static Supplier<EffectWeaponOil> REGENERATION;
    public static Supplier<EffectWeaponOil> NIGHT_VISION;
    public static Supplier<EffectWeaponOil> STRENGTH;
    public static Supplier<EffectWeaponOil> JUMP;
    public static Supplier<EffectWeaponOil> WATER_BREATHING;
    public static Supplier<EffectWeaponOil> INVISIBILITY;
    public static Supplier<EffectWeaponOil> SLOW_FALLING;
    public static Supplier<EffectWeaponOil> LUCK;
    public static Supplier<EffectWeaponOil> HARM;

    // ── Specialty oils ────────────────────────────────────────────────────────
    public static Supplier<SmeltingOil> SMELT;
    public static Supplier<Oil> TELEPORT;
    public static Supplier<EvasionOil> EVASION;

    /**
     * Registers all oils. Must be called after {@link ModRegistries#init()}.
     */
    public static void register() {
        Registry<IOil> registry = VampirismRegistries.OILS.get();

        // simple base oils
        EMPTY        = reg(registry, "empty",        new Oil(16253176));
        PLANT        = reg(registry, "plant",        new Oil(0x7e6d27));
        VAMPIRE_BLOOD = reg(registry, "vampire_blood", new Oil(0x922847));

        // effect weapon oils (effectDuration ticks, maxDuration uses)
        POISON         = reg(registry, "poison",         new EffectWeaponOil(MobEffects.POISON,           50,  15));
        WEAKNESS       = reg(registry, "weakness",       new EffectWeaponOil(MobEffects.WEAKNESS,         50,  15));
        SLOWNESS       = reg(registry, "slowness",       new EffectWeaponOil(MobEffects.MOVEMENT_SLOWDOWN, 100, 15));
        HEALING        = reg(registry, "healing",        new EffectWeaponOil(MobEffects.HEAL,              1,   5));
        FIRE_RESISTANCE = reg(registry, "fire_resistance", new EffectWeaponOil(MobEffects.FIRE_RESISTANCE, 200, 20));
        SWIFTNESS      = reg(registry, "swiftness",      new EffectWeaponOil(MobEffects.MOVEMENT_SPEED,   200, 15));
        REGENERATION   = reg(registry, "regeneration",   new EffectWeaponOil(MobEffects.REGENERATION,     100, 10));
        NIGHT_VISION   = reg(registry, "night_vision",   new EffectWeaponOil(MobEffects.NIGHT_VISION,     100, 15));
        STRENGTH       = reg(registry, "strength",       new EffectWeaponOil(MobEffects.DAMAGE_BOOST,     100, 10));
        JUMP           = reg(registry, "jump",           new EffectWeaponOil(MobEffects.JUMP,             100, 20));
        WATER_BREATHING = reg(registry, "water_breathing", new EffectWeaponOil(MobEffects.WATER_BREATHING, 200, 15));
        INVISIBILITY   = reg(registry, "invisibility",   new EffectWeaponOil(MobEffects.INVISIBILITY,     100, 15));
        SLOW_FALLING   = reg(registry, "slow_falling",   new EffectWeaponOil(MobEffects.SLOW_FALLING,     200, 20));
        LUCK           = reg(registry, "luck",           new EffectWeaponOil(MobEffects.LUCK,             200, 20));
        HARM           = reg(registry, "harm",           new EffectWeaponOil(MobEffects.HARM,               1,  5));

        // specialty oils
        SMELT   = reg(registry, "smelt",   new SmeltingOil(0x123456, 30));
        TELEPORT = reg(registry, "teleport", new Oil(0x0b4d42));
        EVASION = reg(registry, "evasion", new EvasionOil(0x888800, 60));
    }

    @SuppressWarnings("unchecked")
    private static <T extends IOil> Supplier<T> reg(Registry<IOil> registry, String path, T value) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
        Registry.register(registry, id, value);
        return () -> value;
    }
}
