package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet.Rarity;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.entity.player.refinements.RefinementSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Fabric port of Forge ModRefinementSets.
 * Registers all refinement sets into the vampirism:refinement_set custom registry.
 *
 * <p>All registry IDs, rarities, colors, slot restrictions, and refinement member sets
 * are preserved exactly from Forge. Must be called after {@link ModRefinements#register()}.
 */
public class ModRefinementSets {

    /**
     * Registers all refinement sets. Must be called after ModRefinements.register().
     */
    public static void register() {
        Registry<IRefinementSet> registry = VampirismRegistries.REFINEMENT_SETS.get();

        // ── Common refinement sets ───────────────────────────────────────────
        // attribute modifier
        reg(registry, "armor1",                         commonV(ModRefinements.ARMOR1));
        reg(registry, "health1",                        commonV(ModRefinements.HEALTH1));
        reg(registry, "speed1",                         commonV(ModRefinements.SPEED1));
        reg(registry, "attack_speed1",                  commonV(ModRefinements.ATTACK_SPEED1));
        reg(registry, "damage1",                        commonV(ModRefinements.DAMAGE1));
        reg(registry, "damage1_attack_speed1_n_armor2", commonV(ModRefinements.DAMAGE1, ModRefinements.ATTACK_SPEED1, ModRefinements.N_ARMOR2));
        reg(registry, "armor1_health1_n_attack_speed2", commonV(ModRefinements.ARMOR1, ModRefinements.HEALTH1, ModRefinements.N_ATTACK_SPEED2));

        // default skill upgrades
        reg(registry, "regeneration",         new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xedbf0b, ModRefinements.REGENERATION));
        reg(registry, "sword_trained_amount",  new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed3b0b, ModRefinements.SWORD_TRAINED_AMOUNT));
        reg(registry, "blood_charge_speed",    new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed250b, ModRefinements.BLOOD_CHARGE_SPEED));
        reg(registry, "freeze_duration",       new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0x0bdfed, ModRefinements.FREEZE_DURATION));
        reg(registry, "sword_finisher",        new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xd10106, ModRefinements.SWORD_FINISHER));

        // buffed skill upgrades
        reg(registry, "regeneration_buffed",         new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xedbf0b, ModRefinements.REGENERATION,       ModRefinements.SPEED1));
        reg(registry, "sword_trained_amount_buffed",  new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed3b0b, ModRefinements.SWORD_TRAINED_AMOUNT, ModRefinements.DAMAGE1));
        reg(registry, "blood_charge_speed_buffed",    new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed250b, ModRefinements.BLOOD_CHARGE_SPEED,   ModRefinements.ATTACK_SPEED1));
        reg(registry, "freeze_duration_buffed",       new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0x0bdfed, ModRefinements.FREEZE_DURATION,      ModRefinements.HEALTH1));
        reg(registry, "sword_finisher_buffed",        new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xd10106, ModRefinements.SWORD_FINISHER,       ModRefinements.ARMOR1));

        // de-buffed skill upgrades
        reg(registry, "regeneration_debuffed",         new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xedbf0b, ModRefinements.REGENERATION,       ModRefinements.N_SPEED1));
        reg(registry, "sword_trained_amount_debuffed",  new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed3b0b, ModRefinements.SWORD_TRAINED_AMOUNT, ModRefinements.N_DAMAGE1));
        reg(registry, "blood_charge_speed_debuffed",    new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xed250b, ModRefinements.BLOOD_CHARGE_SPEED,   ModRefinements.N_ATTACK_SPEED1));
        reg(registry, "freeze_duration_debuffed",       new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0x0bdfed, ModRefinements.FREEZE_DURATION,      ModRefinements.N_HEALTH1));
        reg(registry, "sword_finisher_debuffed",        new RefinementSet.VampireRefinementSet(Rarity.COMMON, 0xd10106, ModRefinements.SWORD_FINISHER,       ModRefinements.N_ARMOR1));

        // ── Uncommon refinement sets ─────────────────────────────────────────
        // attribute modifier
        reg(registry, "armor2_n_health2",         uncommonV(ModRefinements.ARMOR2,         ModRefinements.N_HEALTH2));
        reg(registry, "health2_n_damage1",         uncommonV(ModRefinements.HEALTH2,        ModRefinements.N_DAMAGE1));
        reg(registry, "attack_speed2_n_armor1",    uncommonV(ModRefinements.ATTACK_SPEED2,  ModRefinements.N_ARMOR1));
        reg(registry, "damage2_n_speed1",          uncommonV(ModRefinements.DAMAGE2,        ModRefinements.N_SPEED1));
        reg(registry, "speed2_n_damage1",          uncommonV(ModRefinements.SPEED2,         ModRefinements.N_DAMAGE1));

        // better attribute modifier with de-buffs
        reg(registry, "armor3_n_health3",          uncommonV(ModRefinements.ARMOR3,        ModRefinements.N_HEALTH3));
        reg(registry, "health3_n_damage2",         uncommonV(ModRefinements.HEALTH3,       ModRefinements.N_DAMAGE2));
        reg(registry, "attack_speed3_n_armor2",    uncommonV(ModRefinements.ATTACK_SPEED3, ModRefinements.N_ARMOR2));
        reg(registry, "damage3_n_speed2",          uncommonV(ModRefinements.DAMAGE3,       ModRefinements.N_SPEED3));
        reg(registry, "speed3_n_damage2",          uncommonV(ModRefinements.SPEED3,        ModRefinements.N_DAMAGE2));

        // default skill upgrades
        reg(registry, "vista",                               new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x0bafed, ModRefinements.VISTA));
        reg(registry, "teleport_distance",                   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x068755, ModRefinements.TELEPORT_DISTANCE));
        reg(registry, "dark_blood_projectile_damage",        new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_DAMAGE));
        reg(registry, "dark_blood_projectile_penetration",   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_PENETRATION).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "dark_blood_projectile_multi_shot",    new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_MULTI_SHOT).onlyFor(IRefinementItem.AccessorySlotType.RING));

        // buffed skill upgrades
        reg(registry, "vista_buffed",                               new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x0bafed, ModRefinements.VISTA,                             ModRefinements.SPEED1));
        reg(registry, "teleport_distance_buffed",                   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x068755, ModRefinements.TELEPORT_DISTANCE,                 ModRefinements.SPEED1));
        reg(registry, "dark_blood_projectile_damage_buffed",        new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_DAMAGE,       ModRefinements.DAMAGE1));
        reg(registry, "dark_blood_projectile_penetration_buffed",   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_PENETRATION, ModRefinements.ATTACK_SPEED1).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "dark_blood_projectile_multi_shot_buffed",    new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_MULTI_SHOT,  ModRefinements.ATTACK_SPEED1).onlyFor(IRefinementItem.AccessorySlotType.RING));

        // de-buffed skill upgrades
        reg(registry, "vista_debuffed",                               new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x0bafed, ModRefinements.VISTA,                             ModRefinements.N_SPEED1));
        reg(registry, "teleport_distance_debuffed",                   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x068755, ModRefinements.TELEPORT_DISTANCE,                 ModRefinements.N_SPEED1));
        reg(registry, "dark_blood_projectile_damage_debuffed",        new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_DAMAGE,       ModRefinements.N_DAMAGE1));
        reg(registry, "dark_blood_projectile_penetration_debuffed",   new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_PENETRATION, ModRefinements.N_ATTACK_SPEED1).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "dark_blood_projectile_multi_shot_debuffed",    new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_MULTI_SHOT,  ModRefinements.N_ATTACK_SPEED1).onlyFor(IRefinementItem.AccessorySlotType.RING));

        // ── Rare refinement sets ─────────────────────────────────────────────
        // attribute modifier
        reg(registry, "armor3_n_health2",       rareV(ModRefinements.ARMOR3,        ModRefinements.N_HEALTH2));
        reg(registry, "health3_n_armor1",        rareV(ModRefinements.HEALTH3,       ModRefinements.N_ARMOR1));
        reg(registry, "attack_speed3_n_speed1",  rareV(ModRefinements.ATTACK_SPEED3, ModRefinements.N_SPEED1));
        reg(registry, "speed1_armor1_health1",   rareV(ModRefinements.SPEED1,        ModRefinements.ARMOR1, ModRefinements.HEALTH1));
        reg(registry, "damage3_n_armor1",        rareV(ModRefinements.DAMAGE3,       ModRefinements.N_ARMOR2));
        reg(registry, "speed3_n_attack_speed1",  rareV(ModRefinements.SPEED3,        ModRefinements.N_ATTACK_SPEED1));
        reg(registry, "damage1_attack_speed1",   rareV(ModRefinements.DAMAGE1,       ModRefinements.ATTACK_SPEED1));

        // default skill upgrades
        reg(registry, "half_invulnerable",            new RefinementSet.VampireRefinementSet(Rarity.RARE, 0xa96db7, ModRefinements.HALF_INVULNERABLE));
        reg(registry, "summon_bats",                  new RefinementSet.VampireRefinementSet(Rarity.RARE, 0x8b8a91, ModRefinements.SUMMON_BATS));
        reg(registry, "sun_screen",                   new RefinementSet.VampireRefinementSet(Rarity.RARE, 0xedc20b, ModRefinements.SUN_SCREEN));
        reg(registry, "dark_blood_projectile_speed",  new RefinementSet.VampireRefinementSet(Rarity.RARE, 0xeeabcd, ModRefinements.DARK_BLOOD_PROJECTILE_SPEED));

        // de-buffed skill upgrades
        reg(registry, "half_invulnerable_debuffed",   new RefinementSet.VampireRefinementSet(Rarity.RARE, 0xa96db7, ModRefinements.HALF_INVULNERABLE, ModRefinements.N_ARMOR1));
        reg(registry, "summon_bats_debuffed",          new RefinementSet.VampireRefinementSet(Rarity.RARE, 0x8b8a91, ModRefinements.SUMMON_BATS,       ModRefinements.N_HEALTH1));
        reg(registry, "sun_screen_debuffed",           new RefinementSet.VampireRefinementSet(Rarity.RARE, 0xedc20b, ModRefinements.SUN_SCREEN,        ModRefinements.N_ARMOR1));

        // other
        reg(registry, "crucifix_resistant",  new RefinementSet.VampireRefinementSet(Rarity.UNCOMMON, 0x7DC2D1, ModRefinements.CRUCIFIX_RESISTANT));

        // ── Epic refinement sets ─────────────────────────────────────────────
        // combined skill upgrades
        reg(registry, "vampire_sword",            new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xed3b0b, ModRefinements.SWORD_TRAINED_AMOUNT,          ModRefinements.BLOOD_CHARGE_SPEED));
        reg(registry, "dark_blood_projectile",    new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_PENETRATION, ModRefinements.DARK_BLOOD_PROJECTILE_MULTI_SHOT).onlyFor(IRefinementItem.AccessorySlotType.RING));

        // skill upgrades
        reg(registry, "rage_fury",                        new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xc10202, ModRefinements.RAGE_FURY));
        reg(registry, "summon_bats_buffed",               new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0x8b8a91, ModRefinements.SUMMON_BATS,                      ModRefinements.HEALTH1));
        reg(registry, "dark_blood_projectile_aoe",        new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_AOE).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "half_invulnerable_buffed",         new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xa96db7, ModRefinements.HALF_INVULNERABLE,               ModRefinements.ARMOR1));
        reg(registry, "sun_screen_buffed",                new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xedc20b, ModRefinements.SUN_SCREEN,                      ModRefinements.ARMOR1));
        reg(registry, "dark_blood_projectile_speed_buffed", new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xeeab6d, ModRefinements.DARK_BLOOD_PROJECTILE_SPEED,   ModRefinements.SPEED1));

        // de-buffed skill upgrades
        reg(registry, "dark_blood_projectile_aoe_debuffed",  new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_AOE, ModRefinements.N_HEALTH1).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "rage_fury_debuffed",                   new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0xc10202, ModRefinements.RAGE_FURY,               ModRefinements.N_ARMOR1));

        // other
        reg(registry, "crucifix_resistant_speed",   new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0x7D55D1, ModRefinements.CRUCIFIX_RESISTANT, ModRefinements.ATTACK_SPEED1));
        reg(registry, "crucifix_resistant_health",  new RefinementSet.VampireRefinementSet(Rarity.EPIC, 0x7D55D1, ModRefinements.CRUCIFIX_RESISTANT, ModRefinements.HEALTH2));

        // ── Legendary refinement sets ────────────────────────────────────────
        reg(registry, "dark_blood_projectile_aoe_buffed",         new RefinementSet.VampireRefinementSet(Rarity.LEGENDARY, 0xe303ff, ModRefinements.DARK_BLOOD_PROJECTILE_AOE,   ModRefinements.HEALTH1).onlyFor(IRefinementItem.AccessorySlotType.RING));
        reg(registry, "rage_fury_buffed",                          new RefinementSet.VampireRefinementSet(Rarity.LEGENDARY, 0xc10202, ModRefinements.RAGE_FURY,                   ModRefinements.ARMOR1));
        reg(registry, "dark_blood_projectile_speed_double_buffed", new RefinementSet.VampireRefinementSet(Rarity.LEGENDARY, 0xee5acd, ModRefinements.DARK_BLOOD_PROJECTILE_SPEED, ModRefinements.SPEED3));
    }

    // ── Helper factories (mirror Forge helper pattern) ───────────────────────

    @SafeVarargs
    private static @NotNull RefinementSet commonV(Supplier<? extends IRefinement>... refinements) {
        return vampire(Rarity.COMMON, refinements);
    }

    @SafeVarargs
    private static @NotNull RefinementSet uncommonV(Supplier<? extends IRefinement>... refinements) {
        return vampire(Rarity.UNCOMMON, refinements);
    }

    @SafeVarargs
    private static @NotNull RefinementSet rareV(Supplier<? extends IRefinement>... refinements) {
        return vampire(Rarity.RARE, refinements);
    }

    @SafeVarargs
    private static @NotNull RefinementSet vampire(@NotNull Rarity rarity, Supplier<? extends IRefinement>... refinements) {
        int color = Objects.requireNonNullElse(rarity.color.getColor(), 0xFFFFFF);
        return new RefinementSet.VampireRefinementSet(rarity, color, refinements);
    }

    private static void reg(Registry<IRefinementSet> registry, String path, IRefinementSet value) {
        ResourceLocation id = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
        Registry.register(registry, id, value);
    }
}
