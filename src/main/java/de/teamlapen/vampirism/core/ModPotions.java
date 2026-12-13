package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.items.ExtendedPotionMix;
import de.teamlapen.vampirism.effects.VampirismPotion;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.function.Supplier;

/**
 * Registers the narrow custom potion set that is source-proven safe on Fabric.
 *
 * <p>Registers the Forge-matched Hunter potion family and the executable Potion Table mix
 * definitions. The custom table mixes are intentionally separate from vanilla brewing.
 */
public final class ModPotions {

    public static Supplier<Potion> GARLIC;
    public static Supplier<VampirismPotion.HunterPotion> LONG_LUCK;
    public static Supplier<VampirismPotion.HunterPotion> VERY_LONG_WEAKNESS;
    public static Supplier<VampirismPotion> VAMPIRE_FIRE_RESISTANCE;
    public static Supplier<VampirismPotion> LONG_VAMPIRE_FIRE_RESISTANCE;

    private ModPotions() {
    }

    public static void register() {
        Potion garlic = Registry.register(
                BuiltInRegistries.POTION,
                new ResourceLocation("vampirism", "garlic"),
                new Potion(new MobEffectInstance(ModEffects.GARLIC.get(), 1200))
        );
        GARLIC = () -> garlic;

        VampirismPotion.HunterPotion longLuck = Registry.register(
                BuiltInRegistries.POTION,
                new ResourceLocation("vampirism", "long_luck"),
                new VampirismPotion.HunterPotion("luck", new MobEffectInstance(MobEffects.LUCK, 60000))
        );
        LONG_LUCK = () -> longLuck;

        VampirismPotion.HunterPotion veryLongWeakness = Registry.register(
                BuiltInRegistries.POTION,
                new ResourceLocation("vampirism", "very_long_weakness"),
                new VampirismPotion.HunterPotion("weakness", new MobEffectInstance(MobEffects.WEAKNESS, 48000))
        );
        VERY_LONG_WEAKNESS = () -> veryLongWeakness;

        VampirismPotion vampireFireResistance = Registry.register(
                BuiltInRegistries.POTION,
                new ResourceLocation("vampirism", "vampire_fire_resistance"),
                new VampirismPotion(null, new MobEffectInstance(ModEffects.FIRE_PROTECTION.get(), 3600, 5))
        );
        VAMPIRE_FIRE_RESISTANCE = () -> vampireFireResistance;

        VampirismPotion longVampireFireResistance = Registry.register(
                BuiltInRegistries.POTION,
                new ResourceLocation("vampirism", "long_vampire_fire_resistance"),
                new VampirismPotion("vampire_fire_resistance", new MobEffectInstance(ModEffects.FIRE_PROTECTION.get(), 9600, 5))
        );
        LONG_VAMPIRE_FIRE_RESISTANCE = () -> longVampireFireResistance;

        // Forge-matched Hunter potion families used by the Potion Table mix definitions below.
        registerHunterPotion("very_long_slow_falling", "slow_falling", MobEffects.SLOW_FALLING, 48000);
        registerHunterPotion("very_strong_strength", "strength", MobEffects.DAMAGE_BOOST, 600, 2);
        registerHunterPotion("very_long_strength", "strength", MobEffects.DAMAGE_BOOST, 96000);
        registerHunterPotion("long_strong_strength", "strength", MobEffects.DAMAGE_BOOST, 4800, 1);
        registerHunterPotion("very_strong_regeneration", "regeneration", MobEffects.REGENERATION, 450, 2);
        registerHunterPotion("very_long_regeneration", "regeneration", MobEffects.REGENERATION, 18000);
        registerHunterPotion("long_strong_regeneration", "regeneration", MobEffects.REGENERATION, 1200, 1);
        registerHunterPotion("very_strong_poison", "poison", MobEffects.POISON, 432, 2);
        registerHunterPotion("long_strong_poison", "poison", MobEffects.POISON, 1200, 1);
        registerHunterPotion("very_long_poison", "poison", MobEffects.POISON, 18000);
        registerHunterPotion("very_strong_healing", "healing", MobEffects.HEAL, 1, 2);
        registerHunterPotion("very_long_water_breathing", "water_breathing", MobEffects.WATER_BREATHING, 96000);
        registerHunterPotion("very_strong_slowness", "slowness", MobEffects.MOVEMENT_SLOWDOWN, 400, 5);
        registerHunterPotion("very_long_slowness", "slowness", MobEffects.MOVEMENT_SLOWDOWN, 48000);
        registerHunterPotion("long_strong_slowness", "slowness", MobEffects.MOVEMENT_SLOWDOWN, 4800, 3);
        registerHunterPotion("very_strong_swiftness", "swiftness", MobEffects.MOVEMENT_SPEED, 1200, 2);
        registerHunterPotion("very_long_swiftness", "swiftness", MobEffects.MOVEMENT_SPEED, 48000);
        registerHunterPotion("long_strong_swiftness", "swiftness", MobEffects.MOVEMENT_SPEED, 4800, 1);
        registerHunterPotion("very_long_fire_resistance", "fire_resistance", MobEffects.FIRE_RESISTANCE, 96000);
        registerHunterPotion("very_strong_leaping", "leaping", MobEffects.JUMP, 1800, 2);
        registerHunterPotion("very_long_leaping", "leaping", MobEffects.JUMP, 96000);
        registerHunterPotion("long_strong_leaping", "leaping", MobEffects.JUMP, 9600, 1);
        registerHunterPotion("very_long_invisibility", "invisibility", MobEffects.INVISIBILITY, 96000);
        registerHunterPotion("very_long_night_vision", "night_vision", MobEffects.NIGHT_VISION, 96000);
        registerHunterPotion("nausea", null, MobEffects.CONFUSION, 1200);
        registerHunterPotion("long_nausea", "nausea", MobEffects.CONFUSION, 2400);
        registerHunterPotion("very_long_nausea", "nausea", MobEffects.CONFUSION, 24000);
        registerHunterPotion("blindness", null, MobEffects.BLINDNESS, 1200);
        registerHunterPotion("long_blindness", "blindness", MobEffects.BLINDNESS, 4800);
        registerHunterPotion("very_long_blindness", "blindness", MobEffects.BLINDNESS, 24000);
        registerHunterPotion("health_boost", null, MobEffects.HEALTH_BOOST, 1200);
        registerHunterPotion("long_health_boost", "health_boost", MobEffects.HEALTH_BOOST, 4800);
        registerHunterPotion("strong_health_boost", "health_boost", MobEffects.HEALTH_BOOST, 400, 1);
        registerHunterPotion("very_long_health_boost", "health_boost", MobEffects.HEALTH_BOOST, 48000);
        registerHunterPotion("very_strong_health_boost", "health_boost", MobEffects.HEALTH_BOOST, 400, 2);
        registerHunterPotion("long_strong_health_boost", "health_boost", MobEffects.HEALTH_BOOST, 1200, 1);

        registerPotionMixes();
    }

    private static void registerHunterPotion(String id, String baseName, MobEffect effect, int duration) {
        registerHunterPotion(id, new VampirismPotion.HunterPotion(baseName, new MobEffectInstance(effect, duration)));
    }

    private static void registerHunterPotion(String id, String baseName, MobEffect effect, int duration, int amplifier) {
        registerHunterPotion(id, new VampirismPotion.HunterPotion(baseName, new MobEffectInstance(effect, duration, amplifier)));
    }

    private static void registerHunterPotion(String id, VampirismPotion.HunterPotion potion) {
        Registry.register(BuiltInRegistries.POTION, new ResourceLocation("vampirism", id), potion);
    }

    /** Forge 1.20.1 Potion Table definitions; each helper preserves its blood and skill gate. */
    private static void registerPotionMixes() {
        veryDurable(() -> Potions.LUCK, potion("long_luck"));
        veryDurable(() -> Potions.LONG_SLOW_FALLING, potion("very_long_slow_falling"));
        veryDurable(() -> Potions.LONG_WEAKNESS, potion("very_long_weakness"));
        veryStrong(() -> Potions.STRONG_STRENGTH, potion("very_strong_strength"));
        veryDurable(() -> Potions.LONG_STRENGTH, potion("very_long_strength"));
        veryDurable(potion("very_strong_strength"), potion("long_strong_strength"));
        veryStrong(potion("very_long_strength"), potion("long_strong_strength"));
        veryDurable(() -> Potions.LONG_REGENERATION, potion("very_long_regeneration"));
        veryStrong(() -> Potions.STRONG_REGENERATION, potion("very_strong_regeneration"));
        veryDurable(potion("very_strong_regeneration"), potion("long_strong_regeneration"));
        veryStrong(potion("very_long_regeneration"), potion("long_strong_regeneration"));
        veryDurable(() -> Potions.LONG_POISON, potion("very_long_poison"));
        veryStrong(() -> Potions.STRONG_POISON, potion("very_strong_poison"));
        veryDurable(potion("very_strong_poison"), potion("long_strong_poison"));
        veryStrong(potion("very_long_poison"), potion("long_strong_poison"));
        veryStrong(() -> Potions.STRONG_HEALING, potion("very_strong_healing"));
        veryDurable(() -> Potions.LONG_WATER_BREATHING, potion("very_long_water_breathing"));
        veryDurable(() -> Potions.LONG_SLOWNESS, potion("very_long_slowness"));
        veryStrong(() -> Potions.STRONG_SLOWNESS, potion("very_strong_slowness"));
        veryDurable(potion("very_strong_slowness"), potion("long_strong_slowness"));
        veryStrong(potion("very_long_slowness"), potion("long_strong_slowness"));
        veryDurable(() -> Potions.LONG_SWIFTNESS, potion("very_long_swiftness"));
        veryStrong(() -> Potions.STRONG_SWIFTNESS, potion("very_strong_swiftness"));
        veryDurable(potion("very_strong_swiftness"), potion("long_strong_swiftness"));
        veryStrong(potion("very_long_swiftness"), potion("long_strong_swiftness"));
        veryDurable(() -> Potions.LONG_FIRE_RESISTANCE, potion("very_long_fire_resistance"));
        veryStrong(() -> Potions.STRONG_LEAPING, potion("very_strong_leaping"));
        veryDurable(() -> Potions.LONG_LEAPING, potion("very_long_leaping"));
        veryDurable(potion("very_strong_leaping"), potion("long_strong_leaping"));
        veryStrong(potion("very_long_leaping"), potion("long_strong_leaping"));
        veryDurable(() -> Potions.LONG_INVISIBILITY, potion("very_long_invisibility"));
        veryDurable(() -> Potions.LONG_NIGHT_VISION, potion("very_long_night_vision"));
        master(potion("nausea"), Ingredient.of(TagKey.create(Registries.ITEM,
                new ResourceLocation("forge", "mushrooms"))), 32, 16);
        durable(potion("nausea"), potion("long_nausea"));
        veryDurable(potion("long_nausea"), potion("very_long_nausea"));
        master(potion("blindness"), Ingredient.of(Items.INK_SAC), 64, 32);
        durable(potion("blindness"), potion("long_blindness"));
        veryDurable(potion("long_blindness"), potion("very_long_blindness"));
        master(potion("health_boost"), Ingredient.of(Items.APPLE), 64, 32);
        durable(potion("health_boost"), potion("long_health_boost"));
        strong(potion("health_boost"), potion("strong_health_boost"));
        veryDurable(potion("long_health_boost"), potion("very_long_health_boost"));
        veryStrong(potion("strong_health_boost"), potion("very_strong_health_boost"));
        veryDurable(potion("very_strong_health_boost"), potion("long_strong_health_boost"));
        veryStrong(potion("very_long_health_boost"), potion("long_strong_health_boost"));
    }

    private static Supplier<Potion> potion(String id) {
        return () -> BuiltInRegistries.POTION.get(new ResourceLocation("vampirism", id));
    }

    private static void durable(Supplier<? extends Potion> input, Supplier<? extends Potion> output) {
        addMix(new ExtendedPotionMix.Builder(input, output)
                .ingredient(() -> Ingredient.of(Items.REDSTONE), 1).blood().build());
    }

    private static void strong(Supplier<? extends Potion> input, Supplier<? extends Potion> output) {
        addMix(new ExtendedPotionMix.Builder(input, output)
                .ingredient(() -> Ingredient.of(Items.GLOWSTONE_DUST), 1).blood().build());
    }

    private static void veryDurable(Supplier<? extends Potion> input, Supplier<? extends Potion> output) {
        addMix(new ExtendedPotionMix.Builder(input, output)
                .ingredient(() -> Ingredient.of(Items.REDSTONE_BLOCK), 32, 16).blood().durable().build());
    }

    private static void veryStrong(Supplier<? extends Potion> input, Supplier<? extends Potion> output) {
        addMix(new ExtendedPotionMix.Builder(input, output)
                .ingredient(() -> Ingredient.of(Items.GLOWSTONE), 64, 32).blood().concentrated().build());
    }

    private static void master(Supplier<? extends Potion> output, Ingredient ingredient, int count, int reducedCount) {
        addMix(new ExtendedPotionMix.Builder(() -> Potions.AWKWARD, output).master()
                .ingredient(() -> ingredient, count, reducedCount).blood().build());
    }

    private static void addMix(ExtendedPotionMix[] mixes) {
        VampirismAPI.extendedBrewingRecipeRegistry().addMix(mixes);
    }
}
