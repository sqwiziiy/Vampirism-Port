package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.entity.player.refinements.Refinement;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Fabric port of Forge ModRefinements.
 * Registers all refinements into the vampirism:refinement custom registry.
 *
 * <p>All registry IDs, UUIDs, base values, and modifier operations are preserved exactly from Forge.
 */
public class ModRefinements {

    // ── Armor refinements ─────────────────────────────────────────────────────
    public static Supplier<Refinement> ARMOR1;
    public static Supplier<Refinement> ARMOR2;
    public static Supplier<Refinement> ARMOR3;
    public static Supplier<Refinement> N_ARMOR1;
    public static Supplier<Refinement> N_ARMOR2;
    public static Supplier<Refinement> N_ARMOR3;

    // ── Speed refinements ─────────────────────────────────────────────────────
    public static Supplier<Refinement> SPEED1;
    public static Supplier<Refinement> SPEED2;
    public static Supplier<Refinement> SPEED3;
    public static Supplier<Refinement> N_SPEED1;
    public static Supplier<Refinement> N_SPEED2;
    public static Supplier<Refinement> N_SPEED3;

    // ── Health refinements ────────────────────────────────────────────────────
    public static Supplier<Refinement> HEALTH1;
    public static Supplier<Refinement> HEALTH2;
    public static Supplier<Refinement> HEALTH3;
    public static Supplier<Refinement> N_HEALTH1;
    public static Supplier<Refinement> N_HEALTH2;
    public static Supplier<Refinement> N_HEALTH3;

    // ── Damage refinements ────────────────────────────────────────────────────
    public static Supplier<Refinement> DAMAGE1;
    public static Supplier<Refinement> DAMAGE2;
    public static Supplier<Refinement> DAMAGE3;
    public static Supplier<Refinement> N_DAMAGE1;
    public static Supplier<Refinement> N_DAMAGE2;
    public static Supplier<Refinement> N_DAMAGE3;

    // ── Attack speed refinements ──────────────────────────────────────────────
    public static Supplier<Refinement> ATTACK_SPEED1;
    public static Supplier<Refinement> ATTACK_SPEED2;
    public static Supplier<Refinement> ATTACK_SPEED3;
    public static Supplier<Refinement> N_ATTACK_SPEED1;
    public static Supplier<Refinement> N_ATTACK_SPEED2;
    public static Supplier<Refinement> N_ATTACK_SPEED3;

    // ── Simple (no-attribute) refinements ─────────────────────────────────────
    public static Supplier<Refinement> HALF_INVULNERABLE;
    public static Supplier<Refinement> TELEPORT_DISTANCE;
    public static Supplier<Refinement> SWORD_FINISHER;
    public static Supplier<Refinement> SUMMON_BATS;
    public static Supplier<Refinement> RAGE_FURY;
    public static Supplier<Refinement> REGENERATION;
    public static Supplier<Refinement> SUN_SCREEN;
    public static Supplier<Refinement> DARK_BLOOD_PROJECTILE_PENETRATION;
    public static Supplier<Refinement> DARK_BLOOD_PROJECTILE_MULTI_SHOT;
    public static Supplier<Refinement> DARK_BLOOD_PROJECTILE_AOE;
    public static Supplier<Refinement> DARK_BLOOD_PROJECTILE_DAMAGE;
    public static Supplier<Refinement> DARK_BLOOD_PROJECTILE_SPEED;
    public static Supplier<Refinement> VISTA;
    public static Supplier<Refinement> FREEZE_DURATION;
    public static Supplier<Refinement> BLOOD_CHARGE_SPEED;
    public static Supplier<Refinement> SWORD_TRAINED_AMOUNT;
    public static Supplier<Refinement> CRUCIFIX_RESISTANT;

    /**
     * Registers all refinements into the vampirism:refinement registry.
     * Must be called after {@link ModRegistries#init()}.
     */
    public static void register() {
        Registry<IRefinement> registry = VampirismRegistries.REFINEMENTS.get();

        // ── Armor ────────────────────────────────────────────────────────────
        ARMOR1   = reg(registry, "armor1",   new Refinement(Attributes.ARMOR,          UUID.fromString("fe88a321-acba-4275-af04-e0e2a13bfeb0"), 0.3,  (u, v) -> new AttributeModifier(u, "refinement_armor", v, AttributeModifier.Operation.ADDITION)));
        ARMOR2   = reg(registry, "armor2",   new Refinement(Attributes.ARMOR,          UUID.fromString("e610297e-0159-4cb6-ae8c-7d039952f2b0"), 0.5,  (u, v) -> new AttributeModifier(u, "refinement_armor", v, AttributeModifier.Operation.ADDITION)));
        ARMOR3   = reg(registry, "armor3",   new Refinement(Attributes.ARMOR,          UUID.fromString("1b784e58-7769-4e37-a56c-78e94e3eb590"), 1,    (u, v) -> new AttributeModifier(u, "refinement_armor", v, AttributeModifier.Operation.ADDITION)));
        N_ARMOR1 = reg(registry, "n_armor1", new Refinement(Attributes.ARMOR,          UUID.fromString("a8f087e6-73c5-4014-9f9e-7aa7d467b361"), -1,   (u, v) -> new AttributeModifier(u, "refinement_armor_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_ARMOR2 = reg(registry, "n_armor2", new Refinement(Attributes.ARMOR,          UUID.fromString("af487a05-7821-4f24-992b-f3d0db440758"), -2,   (u, v) -> new AttributeModifier(u, "refinement_armor_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_ARMOR3 = reg(registry, "n_armor3", new Refinement(Attributes.ARMOR,          UUID.fromString("b6286930-a32f-4a85-a73e-3ee4624de9c5"), -3,   (u, v) -> new AttributeModifier(u, "refinement_armor_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());

        // ── Speed ────────────────────────────────────────────────────────────
        SPEED1   = reg(registry, "speed1",   new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("7181faa0-7267-4497-baab-98e57ec5d8db"), 0.025,  (u, v) -> new AttributeModifier(u, "refinement_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        SPEED2   = reg(registry, "speed2",   new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("e924ca0b-d55f-421d-b153-3f7907a855b4"), 0.05,   (u, v) -> new AttributeModifier(u, "refinement_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        SPEED3   = reg(registry, "speed3",   new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("e81e7082-4673-4a65-8178-8a70279dfb5e"), 0.075,  (u, v) -> new AttributeModifier(u, "refinement_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        N_SPEED1 = reg(registry, "n_speed1", new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("aa945420-8f38-4b43-a5c0-9cc2ee2aaad6"), -0.025, (u, v) -> new AttributeModifier(u, "refinement_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());
        N_SPEED2 = reg(registry, "n_speed2", new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("f0ab98ed-5839-4ef4-9868-9516cd9b58f3"), -0.05,  (u, v) -> new AttributeModifier(u, "refinement_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());
        N_SPEED3 = reg(registry, "n_speed3", new Refinement(Attributes.MOVEMENT_SPEED, UUID.fromString("2c20aa81-f7fe-40af-9220-0e435e7cef17"), -0.075, (u, v) -> new AttributeModifier(u, "refinement_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());

        // ── Health ───────────────────────────────────────────────────────────
        HEALTH1   = reg(registry, "health1",   new Refinement(Attributes.MAX_HEALTH, UUID.fromString("a1dd8cca-9283-461a-a33c-59dcee1967eb"), 0.5,  (u, v) -> new AttributeModifier(u, "refinement_health", v, AttributeModifier.Operation.ADDITION)));
        HEALTH2   = reg(registry, "health2",   new Refinement(Attributes.MAX_HEALTH, UUID.fromString("61dc9903-8f5c-4ca1-8ff4-fc546427f57e"), 1,    (u, v) -> new AttributeModifier(u, "refinement_health", v, AttributeModifier.Operation.ADDITION)));
        HEALTH3   = reg(registry, "health3",   new Refinement(Attributes.MAX_HEALTH, UUID.fromString("fdc8e172-404a-4910-bd1c-526bb17bd393"), 1.5,  (u, v) -> new AttributeModifier(u, "refinement_health", v, AttributeModifier.Operation.ADDITION)));
        N_HEALTH1 = reg(registry, "n_health1", new Refinement(Attributes.MAX_HEALTH, UUID.fromString("e8275eaf-87ed-4898-b7ea-622006318d58"), -1,   (u, v) -> new AttributeModifier(u, "refinement_health_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_HEALTH2 = reg(registry, "n_health2", new Refinement(Attributes.MAX_HEALTH, UUID.fromString("ac88dfb6-68d7-4ac4-96bc-d1906c023378"), -2,   (u, v) -> new AttributeModifier(u, "refinement_health_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_HEALTH3 = reg(registry, "n_health3", new Refinement(Attributes.MAX_HEALTH, UUID.fromString("009ee5fa-e8a3-4d27-be6a-1d87ce43883a"), -3,   (u, v) -> new AttributeModifier(u, "refinement_health_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());

        // ── Damage ───────────────────────────────────────────────────────────
        DAMAGE1   = reg(registry, "damage1",   new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("708c05bb-a12c-4868-93c1-9f1cb3cd40c8"), 0.15,  (u, v) -> new AttributeModifier(u, "refinement_damage", v, AttributeModifier.Operation.ADDITION)));
        DAMAGE2   = reg(registry, "damage2",   new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("7fb3050d-364f-4ced-9587-9549ff90e9e4"), 0.3,   (u, v) -> new AttributeModifier(u, "refinement_damage", v, AttributeModifier.Operation.ADDITION)));
        DAMAGE3   = reg(registry, "damage3",   new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("e314753b-e77c-4cf5-bb9f-885049c060d0"), 0.5,   (u, v) -> new AttributeModifier(u, "refinement_damage", v, AttributeModifier.Operation.ADDITION)));
        N_DAMAGE1 = reg(registry, "n_damage1", new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("f44829f6-0321-4410-b750-745689172515"), -0.15, (u, v) -> new AttributeModifier(u, "refinement_damage_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_DAMAGE2 = reg(registry, "n_damage2", new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("f6fabcf6-2daa-43dd-8d93-e6580f88270f"), -0.3,  (u, v) -> new AttributeModifier(u, "refinement_damage_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());
        N_DAMAGE3 = reg(registry, "n_damage3", new Refinement(Attributes.ATTACK_DAMAGE, UUID.fromString("f936f64b-65f4-4ba0-b35b-2cb5b078cbf0"), -0.5,  (u, v) -> new AttributeModifier(u, "refinement_damage_debuff", v, AttributeModifier.Operation.ADDITION)).setDetrimental());

        // ── Attack speed ─────────────────────────────────────────────────────
        ATTACK_SPEED1   = reg(registry, "attack_speed1",   new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("b10e0279-f15d-40bc-9551-7faf0bb24265"), 0.03,  (u, v) -> new AttributeModifier(u, "refinement_attack_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        ATTACK_SPEED2   = reg(registry, "attack_speed2",   new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("f87cf0e5-8165-4baa-86f9-95ceb99a8e58"), 0.08,  (u, v) -> new AttributeModifier(u, "refinement_attack_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        ATTACK_SPEED3   = reg(registry, "attack_speed3",   new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("ae55073d-cf46-4185-ab09-4828c6ae3c1f"), 0.11,  (u, v) -> new AttributeModifier(u, "refinement_attack_speed", v, AttributeModifier.Operation.MULTIPLY_BASE)));
        N_ATTACK_SPEED1 = reg(registry, "n_attack_speed1", new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("04835850-7441-4ddb-871c-964023f6027b"), -0.05, (u, v) -> new AttributeModifier(u, "refinement_attack_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());
        N_ATTACK_SPEED2 = reg(registry, "n_attack_speed2", new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("813f4b7f-5aee-407e-a506-872989e7155b"), -0.1,  (u, v) -> new AttributeModifier(u, "refinement_attack_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());
        N_ATTACK_SPEED3 = reg(registry, "n_attack_speed3", new Refinement(Attributes.ATTACK_SPEED, UUID.fromString("0f9e6e75-8362-4863-978e-9adc337839d6"), -0.15, (u, v) -> new AttributeModifier(u, "refinement_attack_speed_debuff", v, AttributeModifier.Operation.MULTIPLY_BASE)).setDetrimental());

        // ── Simple (no attribute modifier) ───────────────────────────────────
        HALF_INVULNERABLE                   = reg(registry, "half_invulnerable",                   new Refinement());
        TELEPORT_DISTANCE                   = reg(registry, "teleport_distance",                   new Refinement());
        SWORD_FINISHER                      = reg(registry, "sword_finisher",                      new Refinement());
        SUMMON_BATS                         = reg(registry, "summon_bats",                         new Refinement());
        RAGE_FURY                           = reg(registry, "rage_fury",                           new Refinement());
        REGENERATION                        = reg(registry, "regeneration",                        new Refinement());
        SUN_SCREEN                          = reg(registry, "sun_screen",                          new Refinement());
        DARK_BLOOD_PROJECTILE_PENETRATION   = reg(registry, "dark_blood_projectile_penetration",   new Refinement());
        DARK_BLOOD_PROJECTILE_MULTI_SHOT    = reg(registry, "dark_blood_projectile_multi_shot",    new Refinement());
        DARK_BLOOD_PROJECTILE_AOE           = reg(registry, "dark_blood_projectile_aoe",           new Refinement());
        DARK_BLOOD_PROJECTILE_DAMAGE        = reg(registry, "dark_blood_projectile_damage",        new Refinement());
        DARK_BLOOD_PROJECTILE_SPEED         = reg(registry, "dark_blood_projectile_speed",         new Refinement());
        VISTA                               = reg(registry, "vista",                               new Refinement());
        FREEZE_DURATION                     = reg(registry, "freeze_duration",                     new Refinement());
        BLOOD_CHARGE_SPEED                  = reg(registry, "blood_charge_speed",                  new Refinement());
        SWORD_TRAINED_AMOUNT                = reg(registry, "sword_trained_amount",                new Refinement());
        CRUCIFIX_RESISTANT                  = reg(registry, "crucifix_resistant",                  new Refinement());
    }

    /**
     * Registers a single refinement and returns a supplier for use in ModRefinementSets.
     */
    private static Supplier<Refinement> reg(Registry<IRefinement> registry, String path, Refinement value) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
        Registry.register(registry, id, value);
        return () -> value;
    }
}
