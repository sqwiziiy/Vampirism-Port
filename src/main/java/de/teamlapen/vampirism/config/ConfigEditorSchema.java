package de.teamlapen.vampirism.config;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static de.teamlapen.vampirism.config.VampirismConfig.BALANCE;
import static de.teamlapen.vampirism.config.VampirismConfig.CLIENT;
import static de.teamlapen.vampirism.config.VampirismConfig.SERVER;

/**
 * The public editor view of the existing properties-file parsers, not of all runtime holders.
 * Some historical Fabric keys are parsed manually in VampirismConfig: their original names,
 * defaults and bounds are included here. In particular use the persisted Seconds/Squared
 * names, rather than similarly named Java fields. Transient SYNC values and constants
 * without a properties parser are deliberately not exposed.
 */
public final class ConfigEditorSchema {
    private static final String WORLD_RESTART = "per-world server config; restart required";
    private static final String CLIENT_RESTART = "client config; restart required";
    private static final String LEGACY = "legacy Fabric key";

    private ConfigEditorSchema() {}

    // Build lists lazily: loading the editor schema must not affect configuration initialization order.
    private static class Settings {
        private static final List<ConfigSetting<?>> CLIENT_SETTINGS = combine(VampirismConfigSettings.client(), List.of(
                ConfigSetting.bool("renderAdvancedMobPlayerFaces", "appearance", LEGACY,
                        "Render advanced-mob faces based on player skins", CLIENT_RESTART, CLIENT.renderAdvancedMobPlayerFaces),
                ConfigSetting.bool("disableBloodVisionRendering", "appearance", LEGACY,
                        "Disable local Blood Vision rendering without disabling the server-authoritative action",
                        CLIENT_RESTART, CLIENT.disableBloodVisionRendering)));
        private static final List<ConfigSetting<?>> COMMON_SETTINGS = combine(VampirismConfigSettings.common());
        private static final List<ConfigSetting<?>> SERVER_SETTINGS = combine(VampirismConfigSettings.server(),
                VampirismConfigSettings.serverBalanceFileBacked(), legacyServerSettings(), legacyBalanceSettings());
    }

    public static List<ConfigSetting<?>> client() { return Settings.CLIENT_SETTINGS; }
    public static List<ConfigSetting<?>> common() { return Settings.COMMON_SETTINGS; }
    public static List<ConfigSetting<?>> server() { return Settings.SERVER_SETTINGS; }

    @SafeVarargs
    private static List<ConfigSetting<?>> combine(List<ConfigSetting<?>>... groups) {
        List<ConfigSetting<?>> result = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (List<ConfigSetting<?>> group : groups) {
            for (ConfigSetting<?> setting : group) {
                if (!names.add(setting.key())) throw new IllegalStateException("Duplicate editor config key " + setting.key());
                result.add(setting);
            }
        }
        result.sort(Comparator.comparing((ConfigSetting<?> setting) -> setting.group()).thenComparing(ConfigSetting::key));
        return List.copyOf(result);
    }

    private static List<ConfigSetting<?>> legacyServerSettings() {
        return List.of(
                worldBool("pvpOnlyBetweenFactions", "combat",
                        "Restrict PvP to opposing factions; vanilla PvP must also be enabled", SERVER.pvpOnlyBetweenFactions),
                worldBool("pvpOnlyBetweenFactionsIncludeHumans", "combat",
                        "Include humans in the faction-based PvP restriction", SERVER.pvpOnlyBetweenFactionsIncludeHumans),
                worldBool("usePermissions", "blood",
                        "Use permission-provider checks for vampire feeding", SERVER.usePermissions),
                worldBool("disableMobBiteInfection", "infection",
                        "Prevent vampire mobs from infecting players when attacking", SERVER.disableMobBiteInfection),
                worldBool("zombieIgnoreVampire", "combat",
                        "Let zombies ignore vampire players", SERVER.zombieIgnoreVampire),
                worldBool("skeletonIgnoreVampire", "combat",
                        "Let skeletons ignore vampire players", SERVER.skeletonIgnoreVampire),
                worldBool("creeperIgnoreVampire", "combat",
                        "Let creepers ignore vampire players", SERVER.creeperIgnoreVampire),
                ConfigSetting.enumeration("entitiesIMob", "combat", LEGACY,
                        "Control the vanilla Enemy marker for Vampirism faction mobs",
                        "ALWAYS_IMOB, NEVER_IMOB, SMART", WORLD_RESTART, SERVER.entityIMob, VampirismConfig.Server.IMobOptions.class),
                worldBool("golemAttackNonVillageFaction", "combat",
                        "Let iron golems use the nearest captured village faction for target selection", SERVER.golemAttackNonVillageFaction),
                worldBool("allSkillsAtMaxLevel", "general",
                        "Allow all skills after reaching the faction and Lord level caps", SERVER.unlockAllSkills),
                worldBool("enableHunterTentGeneration", "village",
                        "Enable natural Hunter Camp and tent generation in eligible new chunks", SERVER.enableHunterTentGeneration),
                worldBool("useVanillaCampfire", "village",
                        "Use vanilla campfires in newly generated Hunter Camps", SERVER.useVanillaCampfire),
                worldBool("sunscreenBeaconMineable", "blocks",
                        "Whether the Sunscreen Beacon can be mined in survival", SERVER.sunscreenBeaconMineable),
                // enforceRenderForestFog and allowFactionResetWithoutDeath already have typed entries.
                ConfigSetting.decimalWithDefault("fireVulnerabilityMod", "vampirePlayer", LEGACY,
                        "Vampire fire-damage multiplier; the default is reduced with Ice and Fire",
                        "inclusive [0.1, Double.MAX_VALUE]", WORLD_RESTART, SERVER.vpFireVulnerabilityMod,
                        0.1, Double.MAX_VALUE, VampirismConfig::defaultFireVulnerabilityMod),
                ConfigSetting.integer("dbnoDurationSeconds", "vampirePlayer", LEGACY,
                        "Base downed-before-resurrection time in seconds", "inclusive [1, 1000] seconds",
                        WORLD_RESTART, SERVER.vpDbnoDurationSeconds, 1, 1000),
                ConfigSetting.damageMessageIdList("immortalFromDamageSources", "vampirePlayer", LEGACY,
                        "Damage message IDs that down vampires instead of immediately killing them",
                        WORLD_RESTART, SERVER.immortalFromDamageSources));
    }

    private static List<ConfigSetting<?>> legacyBalanceSettings() {
        // These are exactly the keys/ranges read by loadServerSettings, including legacy names
        // that differ from the Java ConfigValue holder. Keep the two readers in parity.
        return List.of(
                worldDecimal("balance.hsSmallAttackSpeedModifier", "hunterSkills",
                        "Small hunter attack-speed boost, added as a fraction of the existing speed", BALANCE.hsSmallAttackSpeedModifier, 0, 3),
                worldDecimal("balance.hsMajorAttackSpeedModifier", "hunterSkills",
                        "Major hunter attack-speed boost, added as a fraction of the existing speed", BALANCE.hsMajorAttackSpeedModifier, 0, 3),
                worldDecimal("balance.vsSmallAttackSpeedModifier", "vampireSkills",
                        "Vampire attack-speed boost, added as a fraction of the existing speed", BALANCE.vsSmallAttackSpeedModifier, 0, 3),
                ConfigSetting.fractionalSeconds("balance.vaDarkBloodProjectileCooldownSeconds", "vampireActions", LEGACY,
                        "Player vampire Dark Blood Projectile base cooldown in decimal seconds (0.05 minimum, rounds up to game ticks); the area-effect refinement multiplies this cooldown",
                        "inclusive [0.05, 1000] seconds", WORLD_RESTART, BALANCE.vaDarkBloodProjectileCooldown, 0.05, 1000),
                worldInteger("balance.vaHissingCooldownSeconds", "vampireActions",
                        "Hissing cooldown in seconds", BALANCE.vaHissingCooldown, 0, 10000),
                worldInteger("balance.vaJumpBoostCooldownSeconds", "vampireActions",
                        "Jump Boost cooldown in seconds", BALANCE.vaJumpBoostCooldown, 0, 10000),
                worldInteger("balance.vaJumpBoostDurationSeconds", "vampireActions",
                        "Jump Boost duration in seconds (maximum represents an effectively unlimited duration)",
                        BALANCE.vaJumpBoostDuration, 10, Integer.MAX_VALUE),
                worldInteger("balance.vsJumpBoost", "vampireSkills",
                        "Jump Boost potion amplifier; -1 is normal", BALANCE.vsJumpBoost, -1, 5),
                worldDecimal("balance.vsBloodThirstReduction1", "vampireSkills",
                        "Blood-thirst multiplier is 1 + this fraction", BALANCE.vsBloodThirstReduction1, -1, 0),
                worldDecimal("balance.vsSwordFinisherMaxHealth", "vampireSkills",
                        "Relative maximum target health for the Sword Finisher", BALANCE.vsSwordFinisherMaxHealth, 0, 1),
                worldInteger("balance.vsBloodVisionDistanceSq", "vampireSkills",
                        "Blood Vision range, in blocks squared", BALANCE.vsBloodVisionDistanceSq, 5, Integer.MAX_VALUE),
                worldBool("balance.hsInstantKill1FromBehind", "hunterSkills",
                        "Require an attack from behind for the first stake instant-kill skill", BALANCE.hsInstantKill1FromBehind),
                worldDecimal("balance.hsInstantKill1MaxHealth", "hunterSkills",
                        "Relative maximum target health for the first stake instant-kill skill", BALANCE.hsInstantKill1MaxHealth, 0, 1),
                worldInteger("balance.hsInstantKill2MaxHealth", "hunterSkills",
                        "Maximum health strictly below which the second stake instant-kill skill takes effect", BALANCE.hsInstantKill2MaxHealth, 0, Integer.MAX_VALUE),
                worldBool("balance.hsInstantKill2OnlyNPC", "hunterSkills",
                        "Restrict the second stake instant-kill skill to non-player targets", BALANCE.hsInstantKill2OnlyNPC),
                worldInteger("balance.vaFreezeCooldownSeconds", "vampireActions",
                        "Freeze cooldown in seconds", BALANCE.vaFreezeCooldown, 1, Integer.MAX_VALUE),
                worldInteger("balance.vaFreezeDurationSeconds", "vampireActions",
                        "Freeze duration in seconds", BALANCE.vaFreezeDuration, 1, 30),
                worldDecimal("balance.vrFreezeDurationMod", "vampire_refinements",
                        "Freeze refinement duration multiplier", BALANCE.vrFreezeDurationMod, 1, Integer.MAX_VALUE),
                worldDecimal("balance.vrDarkBloodProjectileDamageMod", "vampire_refinements",
                        "Multiplier for the player vampire Dark Blood Projectile damage refinement, applied to direct and indirect damage", BALANCE.vrDarkBloodProjectileDamageMod, 1, Integer.MAX_VALUE),
                worldDecimal("balance.vrDarkBloodProjectileAOECooldownMod", "vampire_refinements",
                        "Multiplier applied to the player vampire base cooldown when the area-effect refinement is equipped", BALANCE.vrDarkBloodProjectileAOECooldownMod, 1, Integer.MAX_VALUE),
                worldInteger("balance.vrDarkBloodProjectileAOERangeSquared", "vampire_refinements",
                        "Player vampire Dark Blood Projectile area-effect refinement range in blocks squared", BALANCE.vrDarkBloodProjectileAOERange, 0, Integer.MAX_VALUE),
                worldDecimal("balance.vrTeleportDistanceMod", "vampire_refinements",
                        "Teleport refinement distance multiplier", BALANCE.vrTeleportDistanceMod, 1, Double.MAX_VALUE),
                worldDecimal("balance.vrSwordFinisherThresholdMod", "vampire_refinements",
                        "Sword Finisher refinement threshold multiplier", BALANCE.vrSwordFinisherThresholdMod, 1, Double.MAX_VALUE));
    }

    private static ConfigSetting<Boolean> worldBool(String key, String group, String description,
                                                    VampirismConfig.ConfigValue<Boolean> value) {
        return ConfigSetting.bool(key, group, LEGACY, description, WORLD_RESTART, value);
    }

    private static ConfigSetting<Integer> worldInteger(String key, String group, String description,
                                                       VampirismConfig.ConfigValue<Integer> value, int min, int max) {
        return ConfigSetting.integer(key, group, LEGACY, description,
                "inclusive [" + min + ", " + max + "]", WORLD_RESTART, value, min, max);
    }

    private static ConfigSetting<Double> worldDecimal(String key, String group, String description,
                                                      VampirismConfig.ConfigValue<Double> value, double min, double max) {
        return ConfigSetting.decimal(key, group, LEGACY, description,
                "inclusive [" + min + ", " + max + "]", WORLD_RESTART, value, min, max);
    }
}
