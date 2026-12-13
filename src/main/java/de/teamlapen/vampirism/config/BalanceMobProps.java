package de.teamlapen.vampirism.config;

/**
 * Forge-default mob balance constants needed by future vampire mob classes.
 *
 * <p>Phase 9E keeps this to vampire mob attribute and damage values only. It
 * does not introduce converted creature, hunter, minion, or entity registration
 * runtime.
 */
public class BalanceMobProps {

    public static final BalanceMobProps mobProps = new BalanceMobProps();

    public final double ADVANCED_VAMPIRE_MAX_HEALTH = 60;
    public final double ADVANCED_VAMPIRE_MAX_HEALTH_PL = 40;
    public final double ADVANCED_VAMPIRE_ATTACK_DAMAGE = 7;
    public final double ADVANCED_VAMPIRE_ATTACK_DAMAGE_PL = 5;
    public final double ADVANCED_VAMPIRE_SPEED = 0.285;
    public final int ADVANCED_VAMPIRE_MAX_FOLLOWER = 5;
    public final double ADVANCED_VAMPIRE_FIRE_VULNERABILITY = 3;

    public final double VAMPIRE_MAX_HEALTH = 30;
    public final double VAMPIRE_MAX_HEALTH_PL = 3;
    public final double VAMPIRE_ATTACK_DAMAGE = 3;
    public final double VAMPIRE_ATTACK_DAMAGE_PL = 1;
    public final double VAMPIRE_SPEED = 0.3;
    public final double VAMPIRE_FIRE_VULNERABILITY = 2;

    public final double VAMPIRE_MOB_SUN_DAMAGE = 7;
    public final double CONVERTED_MOB_DEFAULT_DMG = 1;
    public final double CONVERTED_MOB_DEFAULT_SPEED = 1;
    public final double CONVERTED_MOB_DEFAULT_HEALTH = 1;
    public final double CONVERTED_MOB_DEFAULT_KNOCKBACK_RESISTANCE = 0;

    public final double VAMPIRE_BARON_MAX_HEALTH = 140;
    public final double VAMPIRE_BARON_ATTACK_DAMAGE = 6;
    public final double VAMPIRE_BARON_MOVEMENT_SPEED = 0.34;
    public final double VAMPIRE_BARON_IMPROVEMENT_PER_LEVEL = 1.2;
    public final double VAMPIRE_BARON_FIRE_VULNERABILITY = 3;
    public final int SANGUINARE_AVG_DURATION = 30;
    public final int BLOOD_REGEN_CHANCE = 20;

    // ─── Hunter Mob balance constants (Phase 10P) ────────────────────────────────
    public final double VAMPIRE_HUNTER_MAX_HEALTH = 20;
    public final double VAMPIRE_HUNTER_MAX_HEALTH_PL = 4;
    public final double VAMPIRE_HUNTER_ATTACK_DAMAGE = 4;
    public final double VAMPIRE_HUNTER_ATTACK_DAMAGE_PL = 1;
    public final double VAMPIRE_HUNTER_SPEED = 0.3;

    public final double ADVANCED_HUNTER_MAX_HEALTH = 60;
    public final double ADVANCED_HUNTER_MAX_HEALTH_PL = 30;
    public final double ADVANCED_HUNTER_ATTACK_DAMAGE = 1;
    public final double ADVANCED_HUNTER_ATTACK_DAMAGE_PL = 1;
    public final double ADVANCED_HUNTER_SPEED = 0.285;

    public final double MINION_MAX_HEALTH = 45;
    public final double MINION_MAX_HEALTH_PL = 5;
    public final double MINION_ATTACK_DAMAGE = 3;
    public final double MINION_ATTACK_DAMAGE_PL = 1;
}
