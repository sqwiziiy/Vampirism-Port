package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.effects.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.Supplier;

/**
 * Registers all Vampirism custom MobEffects into the vanilla BuiltInRegistries.MOB_EFFECT registry.
 * Fabric port of Forge ModEffects — no DeferredRegister, use direct Registry.register().
 *
 * <p>Night vision potion replacement (VampirismNightVisionPotion) is intentionally skipped:
 * it relied on Forge's ObfuscationReflectionHelper to replace vanilla instances and cannot
 * be cleanly ported to Fabric.
 *
 * <p>Effects with complex tick behavior are registered in bounded slices. Sanguinare
 * player conversion is active; converted-creature conversion, Oblivion skill removal,
 * and bad-omen raid capture remain deferred until their runtime systems are ported.
 */
public class ModEffects {

    private static final Logger LOGGER = LogManager.getLogger();

    // -------------------------------------------------------------------------
    // Registered effect suppliers
    // -------------------------------------------------------------------------

    /** Sanguinare Vampiris disease. Player conversion is active; mob conversion remains deferred. */
    public static Supplier<SanguinareEffect> SANGUINARE;

    /** Blood saturation bonus — BENEFICIAL, no attribute modifiers. */
    public static Supplier<VampirismEffect>  SATURATION;

    /**
     * Sunscreen — reduces sun damage by 50% (SUNDAMAGE MULTIPLY_TOTAL -0.5).
     * Used by SunscreenEntityAction and IgnoreSunDamageEntityAction.
     */
    public static Supplier<VampirismEffect>  SUNSCREEN;

    /** Disguise-as-vampire effect — NEUTRAL, no attribute modifiers. */
    public static Supplier<VampirismEffect>  DISGUISE_AS_VAMPIRE;

    /** Fire protection for hunters — BENEFICIAL, no attribute modifiers. */
    public static Supplier<VampirismEffect>  FIRE_PROTECTION;

    /**
     * Garlic debuff — HARMFUL, applied by GarlicAOFEntityAction.
     * Reduces ATTACK_DAMAGE and MOVEMENT_SPEED with amplifier-sensitive scaling.
     */
    public static Supplier<GarlicEffect>     GARLIC;

    /** Vampirism poison — tick behavior uses vanilla damageSources().magic(). */
    public static Supplier<VampirismPoisonEffect> POISON;

    /** Freeze: keeps entity frozen indefinitely. */
    public static Supplier<FreezeEffect>     FREEZE;

    /**
     * Neonatal: reduces ATTACK_DAMAGE and MOVEMENT_SPEED (–15% each).
     * No curative items (cannot be cured by milk).
     */
    public static Supplier<VampirismEffect>  NEONATAL;

    /** Oblivion: progressively removes skills. Tick behavior deferred (Phase 7+). */
    public static Supplier<OblivionEffect>   OBLIVION;

    /**
     * Armor regeneration — triggers VampirePlayer natural armor update each 100 ticks.
     * Tick behavior deferred (Phase 7+). No curative items.
     */
    public static Supplier<VampirismEffect>  ARMOR_REGENERATION;

    /** Hunter bad omen — faction raid trigger for HUNTER_FACTION. Tick deferred (Phase 7+). */
    public static Supplier<BadOmenEffect>    BAD_OMEN_HUNTER;

    /** Vampire bad omen — faction raid trigger for VAMPIRE_FACTION. Tick deferred (Phase 7+). */
    public static Supplier<BadOmenEffect>    BAD_OMEN_VAMPIRE;

    /** Lord speed: MOVEMENT_SPEED +7% MULTIPLY_TOTAL. */
    public static Supplier<VampirismEffect>  LORD_SPEED;

    /** Lord attack speed: ATTACK_SPEED +5% MULTIPLY_TOTAL. */
    public static Supplier<VampirismEffect>  LORD_ATTACK_SPEED;

    /**
     * No blood: heavy debuffs on MOVEMENT_SPEED, ATTACK_SPEED, SUNDAMAGE, ARMOR, ARMOR_TOUGHNESS.
     * Critical for blood-exhaustion gameplay.
     */
    public static Supplier<VampirismEffect>  NO_BLOOD;

    // -------------------------------------------------------------------------
    // Registration
    // -------------------------------------------------------------------------

    public static void register() {
        SANGUINARE = reg("sanguinare",
                new SanguinareEffect(MobEffectCategory.NEUTRAL, 0x6A0888));

        SATURATION = reg("saturation",
                new VampirismEffect(MobEffectCategory.BENEFICIAL, 0xDCFF00));

        SUNSCREEN = reg("sunscreen",
                (VampirismEffect) new VampirismEffect(MobEffectCategory.BENEFICIAL, 0xFFF100)
                        .addAttributeModifier(ModAttributes.SUNDAMAGE, "9dc9420c-3e5e-41c7-9ba4-ff70e9dc69fc",
                                -0.5, AttributeModifier.Operation.MULTIPLY_TOTAL));

        DISGUISE_AS_VAMPIRE = reg("disguise_as_vampire",
                new VampirismEffect(MobEffectCategory.NEUTRAL, 0x999900));

        FIRE_PROTECTION = reg("fire_protection",
                new VampirismEffect(MobEffectCategory.BENEFICIAL, 14981690));

        GARLIC = reg("garlic", new GarlicEffect());

        POISON = reg("poison", new VampirismPoisonEffect(0x4E9331));

        FREEZE = reg("freeze", new FreezeEffect());

        NEONATAL = reg("neonatal",
                (VampirismEffect) new VampirismEffect(MobEffectCategory.NEUTRAL, 0xFFBBBB)
                        .addAttributeModifier(Attributes.ATTACK_DAMAGE,
                                "377d132d-d091-43b2-8a8f-b940f9bc894c", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL)
                        .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                                "ad6d7def-46e2-485f-afba-39252767f114", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL));

        OBLIVION = reg("oblivion", new OblivionEffect());

        ARMOR_REGENERATION = reg("armor_regeneration",
                new ArmorRegenerationEffect());

        BAD_OMEN_HUNTER = reg("bad_omen_hunter", new BadOmenEffect() {
            @Override
            public IFaction<?> getFaction() {
                return VReference.HUNTER_FACTION;
            }
        });

        BAD_OMEN_VAMPIRE = reg("bad_omen_vampire", new BadOmenEffect() {
            @Override
            public IFaction<?> getFaction() {
                return VReference.VAMPIRE_FACTION;
            }
        });

        LORD_SPEED = reg("lord_speed",
                (VampirismEffect) new VampirismEffect(MobEffectCategory.BENEFICIAL, 0xffffff)
                        .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                                "efe607d8-db8a-4156-b9d0-6a0640593057", 0.07F, AttributeModifier.Operation.MULTIPLY_TOTAL));

        LORD_ATTACK_SPEED = reg("lord_attack_speed",
                (VampirismEffect) new VampirismEffect(MobEffectCategory.BENEFICIAL, 0xffffff)
                        .addAttributeModifier(Attributes.ATTACK_SPEED,
                                "a2ca9534-3baf-404f-b159-bc835bf963e6", 0.05F, AttributeModifier.Operation.MULTIPLY_TOTAL));

        NO_BLOOD = reg("no_blood",
                (VampirismEffect) new VampirismEffect(MobEffectCategory.HARMFUL, 0x191919)
                        .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                                "48bb1318-3d52-4030-a264-de52b59d03d0", -0.4F, AttributeModifier.Operation.MULTIPLY_TOTAL)
                        .addAttributeModifier(Attributes.ATTACK_SPEED,
                                "6d9474ab-6693-49f5-9357-ad4444a16bd4", -0.3F, AttributeModifier.Operation.MULTIPLY_TOTAL)
                        .addAttributeModifier(ModAttributes.SUNDAMAGE,
                                "45ebd53a-14fa-4ede-b4e7-412e075a8b5f", 0.2, AttributeModifier.Operation.MULTIPLY_TOTAL)
                        .addAttributeModifier(Attributes.ARMOR_TOUGHNESS,
                                "45ebd53a-14fa-4ede-b4e7-412e075a8b5f", -0.4, AttributeModifier.Operation.MULTIPLY_TOTAL)
                        .addAttributeModifier(Attributes.ARMOR,
                                "45ebd53a-14fa-4ede-b4e7-412e075a8b5f", -0.2, AttributeModifier.Operation.MULTIPLY_TOTAL));

        LOGGER.info("ModEffects: registered {} effects", 16);
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static <T extends MobEffect> Supplier<T> reg(String name, T effect) {
        Registry.register(BuiltInRegistries.MOB_EFFECT, new ResourceLocation("vampirism", name), effect);
        return () -> effect;
    }
}
