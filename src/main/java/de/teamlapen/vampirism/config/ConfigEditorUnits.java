package de.teamlapen.vampirism.config;

import java.util.Locale;
import java.util.Objects;

/**
 * Units of the existing persisted values, as consumed by the running game.
 * No value is converted, clamped, or reinterpreted here. Mapping by canonical
 * file key avoids confusing seconds and ticks by using suffix heuristics.
 * New numeric settings must explicitly declare a unit and have test coverage.
 */
public final class ConfigEditorUnits {
    public enum Unit {
        NONE,
        HEALTH_POINTS,
        DAMAGE_POINTS,
        HEALTH_BONUS,
        SECONDS,
        TICKS,
        COOLDOWN_EXTRA_TICKS,
        CAPTURE_SECONDS,
        MINUTES,
        SECONDS_PER_LEVEL,
        SECONDS_PER_KILL,
        PERCENT,
        FRACTION,
        FRACTION_CHANGE,
        MULTIPLIER,
        FIRE_MULTIPLIER_CAP,
        FOG_FACTOR_BONUS,
        CHARGE_FRACTION_PER_MB,
        COUNT_PER_DAY,
        COUNT,
        POINTS_PER_LEVEL,
        POINTS_PER_LORD_LEVEL,
        BLOCKS,
        BLOCKS_SQUARED,
        CHUNKS,
        PROBABILITY,
        RAID_PROBABILITY,
        SATURATION_FACTOR,
        VAMPIRE_LEVEL,
        ARMOR_POINTS,
        TOUGHNESS_POINTS,
        EXHAUSTION_PER_TICK,
        FLIGHT_SPEED,
        BLOOD_UNITS,
        BLOOD_PER_CHARGE,
        MINIONS_PER_LORD_LEVEL,
        DURABILITY_POINTS,
        AMPLIFIER,
        POOL_WEIGHT,
        GUI_PIXELS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private ConfigEditorUnits() {}

    public static Unit forSetting(ConfigSetting<?> setting) {
        Objects.requireNonNull(setting, "setting");
        if (setting.kind() != ConfigSetting.Kind.INTEGER && setting.kind() != ConfigSetting.Kind.DECIMAL) {
            return Unit.NONE;
        }
        return switch (setting.key()) {
            case "balance.arrowVampireKillerMaxHealth",
                 "balance.hsInstantKill2MaxHealth" -> Unit.HEALTH_POINTS;
            case "balance.holyWaterSplashDamage",
                 "balance.eaDarkProjectileDamage",
                 "balance.eaDarkProjectileIndirectDamage",
                 "balance.hsSmallAttackDamageModifier",
                 "balance.vsSmallAttackDamageModifier",
                 "balance.vpSundamage",
                 "balance.vaDarkBloodProjectileDamage" -> Unit.DAMAGE_POINTS;
            case "balance.vpHealthMaxMod" -> Unit.HEALTH_BONUS;
            case "balance.garlicDiffuserStartupTime",
                 "balance.eaInvisibilityCooldown",
                 "balance.eaInvisibilityDuration",
                 "balance.eaHealCooldown",
                 "balance.eaRegenerationDuration",
                 "balance.eaRegenerationCooldown",
                 "balance.eaSpeedDuration",
                 "balance.eaSpeedCooldown",
                 "balance.eaBatspawnCooldown",
                 "balance.eaDarkProjectileCooldown",
                 "balance.eaSunscreenDuration",
                 "balance.eaSunscreenCooldown",
                 "balance.eaIgnoreSundamageCooldown",
                 "balance.eaIgnoreSundamageDuration",
                 "balance.eaGarlicCooldown",
                 "balance.eaGarlicDuration",
                 "balance.vpNeonatalDuration",
                 "balance.vaRegenCooldown",
                 "balance.vaRegenDuration",
                 "balance.vpSanguinareAverageDuration",
                 "balance.vpNaturalArmorRegenDuration",
                 "balance.vaInvisibilityCooldown",
                 "balance.vaInvisibilityDuration",
                 "balance.vaTeleportCooldown",
                 "balance.vaRageCooldown",
                 "balance.vaRageMinDuration",
                 "balance.vaSunscreenCooldown",
                 "balance.vaSunscreenDuration",
                 "balance.vaBatCooldown",
                 "balance.vaBatDuration",
                 "balance.vaSummonBatsCooldown",
                 "balance.vaDisguiseCooldown",
                 "balance.vaDisguiseDuration",
                 "balance.vaHalfInvulnerableCooldown",
                 "balance.vaHalfInvulnerableDuration",
                 "balance.miDeathRecoveryTime",
                 "balance.laLordSpeedDuration",
                 "balance.laLordAttackSpeedDuration",
                 "dbnoDurationSeconds",
                 "balance.vaDarkBloodProjectileCooldownSeconds",
                 "balance.vaHissingCooldownSeconds",
                 "balance.vaJumpBoostCooldownSeconds",
                 "balance.vaJumpBoostDurationSeconds",
                 "balance.vaFreezeCooldownSeconds",
                 "balance.vaFreezeDurationSeconds" -> Unit.SECONDS;
            case "balance.holyWaterNauseaDuration",
                 "balance.holyWaterBlindnessDuration",
                 "balance.haAwarenessDuration",
                 "balance.haAwarenessCooldown",
                 "balance.haPotionResistanceDuration",
                 "balance.haPotionResistanceCooldown",
                 "balance.miResourceCooldown" -> Unit.TICKS;
            case "balance.laLordSpeedCooldown",
                 "balance.laLordAttackSpeedCooldown" -> Unit.COOLDOWN_EXTRA_TICKS;
            case "balance.viPhase1Duration",
                 "balance.viForceTargetTime" -> Unit.CAPTURE_SECONDS;
            case "balance.taskDurationSinglePlayer",
                 "balance.taskDurationDedicatedServer" -> Unit.MINUTES;
            case "balance.vaRageDurationIncrease" -> Unit.SECONDS_PER_LEVEL;
            case "balance.vrRageFuryDurationBonus" -> Unit.SECONDS_PER_KILL;
            case "balance.vampireSwordBloodUsageFactor",
                 "balance.eaHealAmount",
                 "balance.eaRegenerationAmount",
                 "balance.vpMaxYellowBorderPercentage" -> Unit.PERCENT;
            case "balance.eaHealthThreshold",
                 "balance.vaHalfInvulnerableThreshold",
                 "balance.vsSwordFinisherMaxHealth",
                 "balance.hsInstantKill1MaxHealth" -> Unit.FRACTION;
            case "balance.eaSpeedAmount",
                 "balance.vsSundamageReduction1",
                 "balance.vsSpeedBoost",
                 "balance.vsSmallAttackDamageMultiplier",
                 "balance.vpAttackSpeedMaxMod",
                 "balance.vpSpeedMaxMod",
                 "balance.vpExhaustionMaxMod",
                 "balance.hsSmallAttackSpeedModifier",
                 "balance.hsMajorAttackSpeedModifier",
                 "balance.vsSmallAttackSpeedModifier",
                 "balance.vsBloodThirstReduction1" -> Unit.FRACTION_CHANGE;
            case "balance.holyWaterTierDamageInc",
                 "balance.crossbowDamageMult",
                 "balance.haDisguiseVisibilityMod",
                 "balance.vpBloodExhaustionFactor",
                 "balance.vsNeonatalReduction",
                 "balance.miResourceCooldownOfflineMult",
                 "balance.vrSwordTrainingSpeedMod",
                 "balance.vrSunscreenDurationMod",
                 "balance.vrHalfInvulnerableThresholdMod",
                 "balance.vrFreezeDurationMod",
                 "balance.vrDarkBloodProjectileDamageMod",
                 "balance.vrDarkBloodProjectileAOECooldownMod",
                 "balance.vrTeleportDistanceMod",
                 "balance.vrSwordFinisherThresholdMod" -> Unit.MULTIPLIER;
            case "fireVulnerabilityMod" -> Unit.FIRE_MULTIPLIER_CAP;
            case "balance.vrVistaMod" -> Unit.FOG_FACTOR_BONUS;
            case "balance.vampireSwordChargingFactor" -> Unit.CHARGE_FRACTION_PER_MB;
            case "balance.hunterTentMaxSpawn" -> Unit.COUNT_PER_DAY;
            case "balance.taskMasterMaxTaskAmount",
                 "balance.eaBatspawnAmount",
                 "balance.viMaxVillagerRespawn",
                 "balance.vaSummonBatsAmount" -> Unit.COUNT;
            case "balance.skillPointsPerLevel" -> Unit.POINTS_PER_LEVEL;
            case "balance.skillPointsPerLordLevel" -> Unit.POINTS_PER_LORD_LEVEL;
            case "balance.haAwarenessRadius",
                 "balance.viMaxTotemRadius",
                 "balance.vpSundamageWaterblocks",
                 "balance.vaTeleportMaxDistance",
                 "sunscreenBeaconDistance" -> Unit.BLOCKS;
            case "balance.viNotifyDistanceSQ",
                 "balance.vsBloodVisionDistanceSq",
                 "balance.vrDarkBloodProjectileAOERangeSquared" -> Unit.BLOCKS_SQUARED;
            case "balance.hsGarlicDiffuserNormalDist",
                 "balance.hsGarlicDiffuserEnhancedDist",
                 "balance.hsGarlicDiffuserWeakDist" -> Unit.CHUNKS;
            case "villageTotemFactionChance" -> Unit.PROBABILITY;
            case "balance.viRandomRaidChance" -> Unit.RAID_PROBABILITY;
            case "balance.vpPlayerBloodSaturation" -> Unit.SATURATION_FACTOR;
            case "balance.vpSundamageMinLevel",
                 "balance.vpSundamageNauseaMinLevel",
                 "balance.vpSundamageWeaknessMinLevel" -> Unit.VAMPIRE_LEVEL;
            case "balance.vpNaturalArmorBaseValue",
                 "balance.vpNaturalArmorIncrease" -> Unit.ARMOR_POINTS;
            case "balance.vpNaturalArmorToughnessIncrease" -> Unit.TOUGHNESS_POINTS;
            case "balance.vaBatExhaustion" -> Unit.EXHAUSTION_PER_TICK;
            case "balance.vaBatFlightSpeed" -> Unit.FLIGHT_SPEED;
            case "balance.vaHalfInvulnerableBloodCost" -> Unit.BLOOD_UNITS;
            case "balance.vrBloodChargeSpeedMod" -> Unit.BLOOD_PER_CHARGE;
            case "balance.miMinionPerLordLevel" -> Unit.MINIONS_PER_LORD_LEVEL;
            case "balance.miEquipmentRepairAmount" -> Unit.DURABILITY_POINTS;
            case "balance.vsJumpBoost" -> Unit.AMPLIFIER;
            case "villageTotemWeight",
                 "villageHunterTrainerWeight" -> Unit.POOL_WEIGHT;
            case "guiLevelOffsetX",
                 "guiLevelOffsetY",
                 "overrideGuiSkillButtonX",
                 "overrideGuiSkillButtonY" -> Unit.GUI_PIXELS;
            default -> throw new IllegalArgumentException("Unclassified numeric config key: " + setting.key());
        };
    }
}
