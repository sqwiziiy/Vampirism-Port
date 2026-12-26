package de.teamlapen.vampirism.config;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import de.teamlapen.vampirism.core.VampirismRecipeConditions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Configuration values for the Fabric port.
 * The Forge common-server umbrella option is instance-global; faction PvP options remain per server world.
 */
@ApiStatus.Internal
public class VampirismConfig {

    private static final Logger LOGGER = LogManager.getLogger(VampirismConfig.class);
    static final String SERVER_CONFIG_FILE = "vampirism-server.properties";
    static final String CLIENT_CONFIG_FILE = "vampirism-client.properties";
    static final String COMMON_CONFIG_FILE = "vampirism-common.properties";
    private static final String DEFAULT_COMMON_CONFIG = "# Vampirism common options. Edit while Minecraft is stopped; changes load on next restart.\n"
            + "# Adds the craftable umbrella recipe; existing umbrellas remain usable when disabled.\n"
            + "# Forge key: common-server.umbrella; boolean; restart and recipe resource reload required.\n"
            + "umbrella=false\n"
            + "# Automatically convert empty glass bottles to blood bottles and back where supported.\n"
            + "# Disabling this also enables the explicit blood bottle recipe.\n"
            + "# Forge key: common-server.autoConvertGlassBottles; boolean; restart and recipe resource reload required.\n"
            + "autoConvertGlassBottles=true\n";
    static final List<String> DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES = List.of(
            "player", "mob", "drown", "lightningBolt", "onFire", "cramming", "fall", "flyIntoWall",
            "magic", "wither", "anvil", "fallingBlock", "dragonBreath", "sweetBerryBush", "trident",
            "arrow", "fireworks", "fireball", "witherSkull", "explosion", "explosion.player", "thrown",
            "indirectMagic", "vampire_on_fire", "sting", "fallingStalactite", "stalagmite", "freeze");
    private static final String DEFAULT_SERVER_CONFIG = "# Vampirism server options. Edit while the server is stopped; changes load on next start.\n"
            + "# Vanilla server PvP must also be enabled for player-vs-player damage.\n"
            + "# Teammate protection is not guaranteed in every attack scenario.\n"
            + "pvpOnlyBetweenFactions=false\n"
            + "pvpOnlyBetweenFactionsIncludeHumans=false\n"
            + "# Use permission-provider checks for vampire feeding (disabled by default).\n"
            + "usePermissions=false\n"
            + "# Prevent vampire mobs from infecting players when attacking.\n"
            + "disableMobBiteInfection=false\n"
            + "# Whether vanilla undead mobs ignore vampire players.\n"
            + "zombieIgnoreVampire=true\n"
            + "skeletonIgnoreVampire=true\n"
            + "creeperIgnoreVampire=true\n"
            + "# Controls conversion of Vampirism faction mobs to the vanilla Enemy marker.\n"
            + "entitiesIMob=SMART\n"
            + "# Let iron golems use the nearest captured village faction for faction target selection.\n"
            + "golemAttackNonVillageFaction=true\n"
            + "# Allow all skills only after reaching the faction and Lord level caps.\n"
            + "allSkillsAtMaxLevel=false\n"
            + "# Multiply vampire fire damage; minimum 0.1.\n"
            + "fireVulnerabilityMod=" + defaultFireVulnerabilityMod() + "\n"
            + "# Base downed-before-resurrection time in seconds (1..1000).\n"
            + "dbnoDurationSeconds=60\n"
            + "# Damage message IDs that down vampires instead of immediately killing them.\n"
            + "immortalFromDamageSources=" + String.join(",", DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES) + "\n"
            + "# Enable natural Hunter Camp and tent spawning in eligible biomes.\n"
            + "enableHunterTentGeneration=true\n"
            + "# Use vanilla campfires in naturally generated Hunter Camps.\n"
            + "useVanillaCampfire=false\n"
            + "# Whether the sunscreen beacon can be mined in survival.\n"
            + "sunscreenBeaconMineable=false\n"
            + "# Allow leaving a faction through its ritual without dying (port-specific; Hardcore remains safe).\n"
            + "allowFactionResetWithoutDeath=false\n"
                + "# Prevent clients from disabling fog in Vampire Forest biomes.\n"
                + "enforceRenderForestFog=true\n"
            + "# Selected Forge-equivalent balance settings; edit while the server is stopped.\n"
            + "# Attack-speed values are fractions applied with MULTIPLY_TOTAL.\n"
            + "balance.hsSmallAttackSpeedModifier=0.2\n"
            + "balance.hsMajorAttackSpeedModifier=0.4\n"
            + "balance.vsSmallAttackSpeedModifier=0.15\n"
            + "# Action cooldowns/durations are seconds.\n"
            + "# Player Dark Blood Projectile cooldown accepts decimal seconds (minimum 0.05, one tick).\n"
            + "balance.vaDarkBloodProjectileCooldownSeconds=4\n"
            + "balance.vaHissingCooldownSeconds=60\n"
            + "balance.vaJumpBoostCooldownSeconds=0\n"
            + "balance.vaJumpBoostDurationSeconds=" + Integer.MAX_VALUE + "\n"
            + "balance.vaFreezeCooldownSeconds=60\n"
            + "balance.vaFreezeDurationSeconds=3\n"
            + "# Jump boost follows the Forge potion-amplifier scale: -1 is normal, range -1..5.\n"
            + "balance.vsJumpBoost=1\n"
            + "# Multiplicative or relative thresholds.\n"
            + "balance.vsBloodThirstReduction1=-0.4\n"
            + "balance.vsSwordFinisherMaxHealth=0.25\n"
            + "balance.vsBloodVisionDistanceSq=1600\n"
            + "balance.hsInstantKill1FromBehind=false\n"
            + "balance.hsInstantKill1MaxHealth=0.35\n"
            + "balance.hsInstantKill2MaxHealth=200\n"
            + "balance.hsInstantKill2OnlyNPC=true\n"
            + "balance.vrFreezeDurationMod=1.4\n"
            + "balance.vrDarkBloodProjectileDamageMod=1.5\n"
            + "balance.vrDarkBloodProjectileAOECooldownMod=2.0\n"
            + "balance.vrDarkBloodProjectileAOERangeSquared=16\n"
            + "balance.vrTeleportDistanceMod=1.5\n"
            + "balance.vrSwordFinisherThresholdMod=1.25\n";

    public static final Balance BALANCE = new Balance();
    public static final Server SERVER = new Server();
    public static final Client CLIENT = new Client();
    public static final Common COMMON = new Common();
    private static boolean serverLifecycleRegistered;
    private static volatile Path activeServerConfigPath;
    // Identity, not a save name: a stopped/replaced world cannot reuse an editor session.
    private static volatile MinecraftServer activeConfigServer;

    public static synchronized void init() {
        if (serverLifecycleRegistered) {
            return;
        }
        serverLifecycleRegistered = true;
        loadCommonSettings(FabricLoader.getInstance().getConfigDir());
        VampirismRecipeConditions.register();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            synchronized (VampirismConfig.class) {
                loadServerSettings(server.getWorldPath(LevelResource.ROOT));
                activeConfigServer = server;
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            synchronized (VampirismConfig.class) {
                if (activeConfigServer == server) activeConfigServer = null;
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> resetServerSettings());
    }

    public static void loadClientSettings() {
        loadClientSettings(FabricLoader.getInstance().getConfigDir());
    }

    static void loadClientSettings(Path configDir) {
        VampirismConfigSettings.client().forEach(ConfigSetting::reset);
        CLIENT.renderAdvancedMobPlayerFaces.set(true);
        Path configPath = configDir.resolve(CLIENT_CONFIG_FILE);
        try {
            Properties properties = ConfigPropertiesFile.load(configPath,
                    "# Client-side Vampirism options. Edit while Minecraft is stopped.\n"
                            + "renderAdvancedMobPlayerFaces=true\n"
                            + "disableBloodVisionRendering=false\n",
                    VampirismConfigSettings.client(), LOGGER);
            CLIENT.renderAdvancedMobPlayerFaces.set(readClientBoolean(
                    properties, "renderAdvancedMobPlayerFaces", configPath, true));
            CLIENT.disableBloodVisionRendering.set(readClientBoolean(
                    properties, "disableBloodVisionRendering", configPath, false));
            loadSettings(VampirismConfigSettings.client(), properties, configPath);
        } catch (IOException | IllegalArgumentException | SecurityException exception) {
            CLIENT.renderAdvancedMobPlayerFaces.set(true);
            CLIENT.disableBloodVisionRendering.set(false);
            VampirismConfigSettings.client().forEach(ConfigSetting::reset);
            LOGGER.warn("Could not load Vampirism client options from {}; using defaults", configPath, exception);
        }
    }

    static void loadCommonSettings(Path configDir) {
        COMMON.umbrella.reset();
        COMMON.autoConvertGlassBottles.reset();
        VampirismConfigSettings.common().forEach(ConfigSetting::reset);
        Path configPath = configDir.resolve(COMMON_CONFIG_FILE);
        try {
            Properties properties = ConfigPropertiesFile.load(configPath, DEFAULT_COMMON_CONFIG,
                    VampirismConfigSettings.common(), LOGGER);
            COMMON.umbrella.set(readCommonBoolean(properties, "umbrella", configPath, false));
            COMMON.autoConvertGlassBottles.set(readCommonBoolean(properties, "autoConvertGlassBottles", configPath, true));
            loadSettings(VampirismConfigSettings.common(), properties, configPath);
            LOGGER.info("Loaded Vampirism common options from {}", configPath);
        } catch (IOException | IllegalArgumentException | SecurityException exception) {
            COMMON.umbrella.reset();
            COMMON.autoConvertGlassBottles.reset();
            VampirismConfigSettings.common().forEach(ConfigSetting::reset);
            LOGGER.warn("Could not load Vampirism common options from {}; using defaults", configPath, exception);
        }
    }

    private static void loadSettings(List<ConfigSetting<?>> settings, Properties properties, Path path) {
        settings.forEach(setting -> setting.load(properties, path, LOGGER));
    }

    private static boolean readCommonBoolean(Properties properties, String key, Path configPath, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(value.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.trim())) {
            return false;
        }
        LOGGER.warn("Invalid boolean for {} in {}; using {}", key, configPath, fallback);
        return fallback;
    }

    static double defaultFireVulnerabilityMod() {
        return FabricLoader.getInstance().isModLoaded("iceandfire") ? 1.5D : 3.0D;
    }

    private static boolean readClientBoolean(Properties properties, String key, Path configPath, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(value.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.trim())) {
            return false;
        }
        LOGGER.warn("Invalid boolean for {} in {}; using {}", key, configPath, fallback);
        return fallback;
    }

    static void loadServerSettings(Path worldRoot) {
        resetServerSettings();
        Path configPath = worldRoot.resolve("serverconfig").resolve(SERVER_CONFIG_FILE);
        activeServerConfigPath = configPath;
        try {
            List<ConfigSetting<?>> persistedSettings = new java.util.ArrayList<>();
            persistedSettings.addAll(VampirismConfigSettings.serverBalanceFileBacked());
            persistedSettings.addAll(VampirismConfigSettings.server());
            Properties properties = ConfigPropertiesFile.load(configPath, DEFAULT_SERVER_CONFIG,
                    persistedSettings, LOGGER);

            boolean onlyBetweenFactions = readServerBoolean(properties, "pvpOnlyBetweenFactions", configPath);
            boolean includeHumans = readServerBoolean(properties, "pvpOnlyBetweenFactionsIncludeHumans", configPath);
            boolean usePermissions = readServerUsePermissions(properties, configPath);
            boolean disableMobBiteInfection = readServerBoolean(properties, "disableMobBiteInfection", configPath);
            boolean zombieIgnoreVampire = readServerBoolean(properties, "zombieIgnoreVampire", configPath, true);
            boolean skeletonIgnoreVampire = readServerBoolean(properties, "skeletonIgnoreVampire", configPath, true);
            boolean creeperIgnoreVampire = readServerBoolean(properties, "creeperIgnoreVampire", configPath, true);
            Server.IMobOptions entityIMob = readServerEntityIMob(properties, configPath);
            boolean golemAttackNonVillageFaction = readServerBoolean(properties, "golemAttackNonVillageFaction", configPath, true);
            boolean unlockAllSkills = readServerBoolean(properties, "allSkillsAtMaxLevel", configPath);
            boolean enableHunterTentGeneration = readServerBoolean(properties, "enableHunterTentGeneration", configPath, true);
            boolean useVanillaCampfire = readServerBoolean(properties, "useVanillaCampfire", configPath, false);
            boolean sunscreenBeaconMineable = readServerBoolean(properties, "sunscreenBeaconMineable", configPath, false);
            boolean enforceRenderForestFog = readServerBoolean(properties, "enforceRenderForestFog", configPath, true);
            double fireVulnerabilityMod = readServerDouble(properties, "fireVulnerabilityMod", configPath,
                    defaultFireVulnerabilityMod(), 0.1);
            int dbnoDurationSeconds = readServerInteger(properties, "dbnoDurationSeconds", configPath, 60, 1, 1000);
            List<String> dbnoImmortalDamageSources = readServerStringList(properties,
                    "immortalFromDamageSources", configPath, DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES);

            double hunterSmallAttackSpeed = readServerDouble(properties, "balance.hsSmallAttackSpeedModifier", configPath, 0.2, 0, 3);
            double hunterMajorAttackSpeed = readServerDouble(properties, "balance.hsMajorAttackSpeedModifier", configPath, 0.4, 0, 3);
            double vampireSmallAttackSpeed = readServerDouble(properties, "balance.vsSmallAttackSpeedModifier", configPath, 0.15, 0, 3);
            double darkBloodCooldown = readServerDouble(properties, "balance.vaDarkBloodProjectileCooldownSeconds", configPath, 4.0, 0.05, 1000);
            int hissingCooldown = readServerInteger(properties, "balance.vaHissingCooldownSeconds", configPath, 60, 0, 10000);
            int jumpCooldown = readServerInteger(properties, "balance.vaJumpBoostCooldownSeconds", configPath, 0, 0, 10000);
            int jumpDuration = readServerInteger(properties, "balance.vaJumpBoostDurationSeconds", configPath, Integer.MAX_VALUE, 10, Integer.MAX_VALUE);
            int jumpStrength = readServerInteger(properties, "balance.vsJumpBoost", configPath, 1, -1, 5);
            double bloodThirstReduction = readServerDouble(properties, "balance.vsBloodThirstReduction1", configPath, -0.4, -1, 0);
            double swordFinisherThreshold = readServerDouble(properties, "balance.vsSwordFinisherMaxHealth", configPath, 0.25, 0, 1);
            int bloodVisionDistanceSquared = readServerInteger(properties, "balance.vsBloodVisionDistanceSq", configPath, 1600, 5, Integer.MAX_VALUE);
            boolean stakeOneFromBehind = readServerBoolean(properties, "balance.hsInstantKill1FromBehind", configPath, false);
            double stakeOneThreshold = readServerDouble(properties, "balance.hsInstantKill1MaxHealth", configPath, 0.35, 0, 1);
            int stakeTwoMaxHealth = readServerInteger(properties, "balance.hsInstantKill2MaxHealth", configPath, 200, 0, Integer.MAX_VALUE);
            boolean stakeTwoOnlyNpc = readServerBoolean(properties, "balance.hsInstantKill2OnlyNPC", configPath, true);
            int freezeCooldown = readServerInteger(properties, "balance.vaFreezeCooldownSeconds", configPath, 60, 1, Integer.MAX_VALUE);
            int freezeDuration = readServerInteger(properties, "balance.vaFreezeDurationSeconds", configPath, 3, 1, 30);
            double freezeDurationMod = readServerDouble(properties, "balance.vrFreezeDurationMod", configPath, 1.4, 1, Integer.MAX_VALUE);
            double darkBloodDamageMod = readServerDouble(properties, "balance.vrDarkBloodProjectileDamageMod", configPath, 1.5, 1, Integer.MAX_VALUE);
            double darkBloodAoeCooldownMod = readServerDouble(properties, "balance.vrDarkBloodProjectileAOECooldownMod", configPath, 2, 1, Integer.MAX_VALUE);
            int darkBloodAoeRangeSquared = readServerInteger(properties, "balance.vrDarkBloodProjectileAOERangeSquared", configPath, 16, 0, Integer.MAX_VALUE);
            double teleportDistanceMod = readServerDouble(properties, "balance.vrTeleportDistanceMod", configPath, 1.5, 1, Double.MAX_VALUE);
            double swordFinisherMod = readServerDouble(properties, "balance.vrSwordFinisherThresholdMod", configPath, 1.25, 1, Double.MAX_VALUE);
            SERVER.pvpOnlyBetweenFactions.set(onlyBetweenFactions);
            SERVER.pvpOnlyBetweenFactionsIncludeHumans.set(includeHumans);
            SERVER.usePermissions.set(usePermissions);
            SERVER.disableMobBiteInfection.set(disableMobBiteInfection);
            SERVER.zombieIgnoreVampire.set(zombieIgnoreVampire);
            SERVER.skeletonIgnoreVampire.set(skeletonIgnoreVampire);
            SERVER.creeperIgnoreVampire.set(creeperIgnoreVampire);
            SERVER.entityIMob.set(entityIMob);
            SERVER.golemAttackNonVillageFaction.set(golemAttackNonVillageFaction);
            SERVER.unlockAllSkills.set(unlockAllSkills);
            SERVER.enableHunterTentGeneration.set(enableHunterTentGeneration);
            SERVER.useVanillaCampfire.set(useVanillaCampfire);
            SERVER.sunscreenBeaconMineable.set(sunscreenBeaconMineable);
            SERVER.enforceRenderForestFog.set(enforceRenderForestFog);
            SERVER.vpFireVulnerabilityMod.set(fireVulnerabilityMod);
            SERVER.vpDbnoDurationSeconds.set(dbnoDurationSeconds);
            SERVER.immortalFromDamageSources.set(dbnoImmortalDamageSources);
            BALANCE.hsSmallAttackSpeedModifier.set(hunterSmallAttackSpeed);
            BALANCE.hsMajorAttackSpeedModifier.set(hunterMajorAttackSpeed);
            BALANCE.vsSmallAttackSpeedModifier.set(vampireSmallAttackSpeed);
            BALANCE.vaDarkBloodProjectileCooldown.set(darkBloodCooldown);
            BALANCE.vaHissingCooldown.set(hissingCooldown);
            BALANCE.vaJumpBoostCooldown.set(jumpCooldown);
            BALANCE.vaJumpBoostDuration.set(jumpDuration);
            BALANCE.vsJumpBoost.set(jumpStrength);
            BALANCE.vsBloodThirstReduction1.set(bloodThirstReduction);
            BALANCE.vsSwordFinisherMaxHealth.set(swordFinisherThreshold);
            BALANCE.vsBloodVisionDistanceSq.set(bloodVisionDistanceSquared);
            BALANCE.hsInstantKill1FromBehind.set(stakeOneFromBehind);
            BALANCE.hsInstantKill1MaxHealth.set(stakeOneThreshold);
            BALANCE.hsInstantKill2MaxHealth.set(stakeTwoMaxHealth);
            BALANCE.hsInstantKill2OnlyNPC.set(stakeTwoOnlyNpc);
            BALANCE.vaFreezeCooldown.set(freezeCooldown);
            BALANCE.vaFreezeDuration.set(freezeDuration);
            BALANCE.vrFreezeDurationMod.set(freezeDurationMod);
            BALANCE.vrDarkBloodProjectileDamageMod.set(darkBloodDamageMod);
            BALANCE.vrDarkBloodProjectileAOECooldownMod.set(darkBloodAoeCooldownMod);
            BALANCE.vrDarkBloodProjectileAOERange.set(darkBloodAoeRangeSquared);
            BALANCE.vrTeleportDistanceMod.set(teleportDistanceMod);
            BALANCE.vrSwordFinisherThresholdMod.set(swordFinisherMod);
            loadSettings(VampirismConfigSettings.serverBalanceFileBacked(), properties, configPath);
            loadSettings(VampirismConfigSettings.server(), properties, configPath);
            LOGGER.info("Loaded Vampirism server options from {}", configPath);
        } catch (IOException | IllegalArgumentException | SecurityException exception) {
            resetServerSettings();
            LOGGER.warn("Could not load Vampirism server options from {}; using defaults", configPath, exception);
        }
    }

    /** Persist the one-time optional-library notice before sending it, preventing reconnect spam. */
    public static synchronized boolean consumeGuideApiNotice() {
        if (!SERVER.infoAboutGuideAPI.get() || activeServerConfigPath == null) return false;
        Path configPath = activeServerConfigPath;
        Path temporary = configPath.resolveSibling(configPath.getFileName() + ".tmp");
        try {
            List<String> lines = Files.readAllLines(configPath, StandardCharsets.UTF_8);
            boolean replaced = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).stripLeading().startsWith("infoAboutGuideAPI=")) {
                    lines.set(i, "infoAboutGuideAPI=false");
                    replaced = true;
                }
            }
            if (!replaced) lines.add("infoAboutGuideAPI=false");
            Files.write(temporary, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temporary, configPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, configPath, StandardCopyOption.REPLACE_EXISTING);
            }
            SERVER.infoAboutGuideAPI.set(false);
            return true;
        } catch (IOException | SecurityException exception) {
            LOGGER.warn("Could not persist the one-time Guide-API notice in {}; keeping it enabled", configPath, exception);
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            return false;
        }
    }

    private static boolean readServerBoolean(Properties properties, String key, Path configPath) {
        return readServerBoolean(properties, key, configPath, false);
    }

    static boolean readServerUsePermissions(Properties properties, Path configPath) {
        return readServerBoolean(properties, "usePermissions", configPath, false);
    }

    private static boolean readServerBoolean(Properties properties, String key, Path configPath, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(value.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.trim())) {
            return false;
        }
        LOGGER.warn("Invalid boolean for {} in {}; using {}", key, configPath, fallback);
        return fallback;
    }

    private static double readServerDouble(Properties properties, String key, Path configPath, double fallback, double minimum) {
        return readServerDouble(properties, key, configPath, fallback, minimum, Double.MAX_VALUE);
    }

    private static double readServerDouble(Properties properties, String key, Path configPath,
                                           double fallback, double minimum, double maximum) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        try {
            double parsed = Double.parseDouble(value.trim());
            if (Double.isFinite(parsed) && parsed >= minimum && parsed <= maximum) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Fall back to the Forge default for malformed values.
        }
        LOGGER.warn("Invalid number for {} in {}; using {}", key, configPath, fallback);
        return fallback;
    }

    private static int readServerInteger(Properties properties, String key, Path configPath, int fallback, int minimum, int maximum) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed >= minimum && parsed <= maximum) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Fall back to the Forge default for malformed values.
        }
        LOGGER.warn("Invalid integer for {} in {}; using {}", key, configPath, fallback);
        return fallback;
    }

    static Server.IMobOptions readServerEntityIMob(Properties properties, Path configPath) {
        String value = properties.getProperty("entitiesIMob");
        if (value == null) {
            return Server.IMobOptions.SMART;
        }
        try {
            return Server.IMobOptions.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Invalid entitiesIMob value in {}; using SMART", configPath);
            return Server.IMobOptions.SMART;
        }
    }

    private static List<String> readServerStringList(Properties properties, String key, Path configPath, List<String> fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        LinkedHashSet<String> parsed = new LinkedHashSet<>();
        boolean invalid = false;
        for (String entry : Arrays.asList(value.split(",", -1))) {
            String id = entry.trim();
            if (id.isEmpty() || !id.matches("[A-Za-z0-9_.-]+")) {
                invalid = true;
                break;
            }
            parsed.add(id);
        }
        if (!invalid && !parsed.isEmpty()) {
            return List.copyOf(parsed);
        }
        LOGGER.warn("Invalid list for {} in {}; using Forge defaults", key, configPath);
        return fallback;
    }

    static synchronized boolean isActiveConfigWorld(MinecraftServer server) {
        return server != null && activeConfigServer == server && activeServerConfigPath != null
                && activeServerConfigPath.toAbsolutePath().normalize().equals(server.getWorldPath(LevelResource.ROOT)
                .resolve("serverconfig").resolve(SERVER_CONFIG_FILE).toAbsolutePath().normalize());
    }

    static synchronized void resetServerSettings() {
        SERVER.resetServerSettings();
        BALANCE.resetServerBalanceSettings();
        VampirismConfigSettings.server().forEach(ConfigSetting::reset);
        VampirismConfigSettings.serverBalance().forEach(ConfigSetting::reset);
        activeServerConfigPath = null;
        activeConfigServer = null;
    }

    public static class Balance {
        // Vampire skill balance
        public final ConfigValue<Double> skillPointsPerLevel = new ConfigValue<>(2.0);
        public final ConfigValue<Double> skillPointsPerLordLevel = new ConfigValue<>(2.0);
        public final ConfigValue<Double> vsBloodThirstReduction1 = new ConfigValue<>(-0.4);
        public final ConfigValue<Double> vsSundamageReduction1 = new ConfigValue<>(-0.5);
        public final ConfigValue<Double> vsSpeedBoost = new ConfigValue<>(0.15);
        public final ConfigValue<Double> vsSmallAttackSpeedModifier = new ConfigValue<>(0.15);
        public final ConfigValue<Double> vsSmallAttackDamageModifier = new ConfigValue<>(1.0);
        public final ConfigValue<Double> vsSmallAttackDamageMultiplier = new ConfigValue<>(0.1);
        public final ConfigValue<Double> vsNeonatalReduction = new ConfigValue<>(0.5);
        public final ConfigValue<Double> vsDbnoReduction = new ConfigValue<>(0.5);
        public final ConfigValue<Double> vsSwordFinisherMaxHealth = new ConfigValue<>(0.25);
        /** Forge's server-synchronized maximum squared distance for Blood Vision. */
        public final ConfigValue<Integer> vsBloodVisionDistanceSq = new ConfigValue<>(1600);
        public final ConfigValue<Double> vampireSwordChargingFactor = new ConfigValue<>(0.05 / 100.0);
        public final ConfigValue<Double> vampireSwordBloodUsageFactor = new ConfigValue<>(0.5);
        public final ConfigValue<Integer> vsJumpBoost = new ConfigValue<>(1);
        // Item tag interpretation matches Forge's default blacklist semantics.
        public final ConfigValue<Boolean> itApplicableOilArmorReverse = new ConfigValue<>(false);
        public final ConfigValue<Boolean> itApplicableOilPickaxeReverse = new ConfigValue<>(false);
        public final ConfigValue<Boolean> itApplicableOilSwordReverse = new ConfigValue<>(false);

        // Hunter skill balance
        public final ConfigValue<Double> hsSmallAttackSpeedModifier = new ConfigValue<>(0.2);
        public final ConfigValue<Double> hsMajorAttackSpeedModifier = new ConfigValue<>(0.4);
        public final ConfigValue<Double> hsSmallAttackDamageModifier = new ConfigValue<>(1.0);
        public final ConfigValue<Double> hsInstantKill1MaxHealth = new ConfigValue<>(0.35);
        public final ConfigValue<Boolean> hsInstantKill1FromBehind = new ConfigValue<>(false);
        public final ConfigValue<Integer> hsInstantKill2MaxHealth = new ConfigValue<>(200);
        public final ConfigValue<Boolean> hsInstantKill2OnlyNPC = new ConfigValue<>(true);
        public final ConfigValue<Integer> hsGarlicDiffuserNormalDist = new ConfigValue<>(0);
        public final ConfigValue<Integer> hsGarlicDiffuserEnhancedDist = new ConfigValue<>(1);
        public final ConfigValue<Integer> hsGarlicDiffuserWeakDist = new ConfigValue<>(2);

        // Village-capture timings and geometry from the pinned Forge BalanceConfig.
        public final ConfigValue<Integer> viPhase1Duration = new ConfigValue<>(80);
        public final ConfigValue<Integer> viNotifyDistanceSQ = new ConfigValue<>(40000);
        public final ConfigValue<Integer> viForceTargetTime = new ConfigValue<>(80);
        public final ConfigValue<Integer> viMaxTotemRadius = new ConfigValue<>(100);

        // Vampire action balance
        public final ConfigValue<Integer> vaBatCooldown = new ConfigValue<>(0);
        public final ConfigValue<Integer> vaBatDuration = new ConfigValue<>(Integer.MAX_VALUE);
        public final ConfigValue<Boolean> vaBatEnabled = new ConfigValue<>(true);
        public final ConfigValue<Double> vaBatExhaustion = new ConfigValue<>(0.005);
        public final ConfigValue<Float> vaBatFlightSpeed = new ConfigValue<>(0.025f);
        public final ConfigValue<Boolean> vaBatAllowInteraction = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vaDisguiseEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaDisguiseCooldown = new ConfigValue<>(60);
        public final ConfigValue<Integer> vaDisguiseDuration = new ConfigValue<>(60);
        public final ConfigValue<Boolean> vaDisguiseInfinite = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vaDisguiseMobsTreatAsHuman = new ConfigValue<>(true);
        public final ConfigValue<Boolean> vaDisguiseSuppressMovementSpeed = new ConfigValue<>(true);
        public final ConfigValue<Boolean> vaDisguiseSuppressAttackDamage = new ConfigValue<>(true);
        public final ConfigValue<Boolean> vaDisguiseSuppressAttackSpeed = new ConfigValue<>(true);
        public final ConfigValue<Boolean> vaDisguiseSuppressNaturalArmor = new ConfigValue<>(true);
        
        public final ConfigValue<Boolean> vaHissingEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaHissingCooldown = new ConfigValue<>(60);
        
        public final ConfigValue<Boolean> vaJumpBoostEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaJumpBoostCooldown = new ConfigValue<>(0);
        public final ConfigValue<Integer> vaJumpBoostDuration = new ConfigValue<>(Integer.MAX_VALUE);
        
        public final ConfigValue<Boolean> vaInvisibilityEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaInvisibilityCooldown = new ConfigValue<>(25);
        public final ConfigValue<Integer> vaInvisibilityDuration = new ConfigValue<>(25);
        
        public final ConfigValue<Boolean> vaFreezeEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaFreezeCooldown = new ConfigValue<>(60);
        public final ConfigValue<Integer> vaFreezeDuration = new ConfigValue<>(3);
        
        public final ConfigValue<Boolean> vaSunscreenEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaSunscreenCooldown = new ConfigValue<>(500);
        public final ConfigValue<Integer> vaSunscreenDuration = new ConfigValue<>(40);
        
        public final ConfigValue<Boolean> vaRegenEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaRegenCooldown = new ConfigValue<>(60);
        public final ConfigValue<Integer> vaRegenDuration = new ConfigValue<>(20);
        
        public final ConfigValue<Boolean> vaDarkBloodProjectileEnabled = new ConfigValue<>(true);
        public final ConfigValue<Double> vaDarkBloodProjectileCooldown = new ConfigValue<>(4.0);
        public final ConfigValue<Double> vaDarkBloodProjectileDamage = new ConfigValue<>(6.0);
        
        public final ConfigValue<Boolean> vaSummonBatsEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaSummonBatsCooldown = new ConfigValue<>(300);
        public final ConfigValue<Integer> vaSummonBatsAmount = new ConfigValue<>(16);
        
        public final ConfigValue<Boolean> vaTeleportEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaTeleportCooldown = new ConfigValue<>(10);
        public final ConfigValue<Double> vaTeleportMaxDistance = new ConfigValue<>(50.0);
        
        public final ConfigValue<Boolean> vaRageEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaRageCooldown = new ConfigValue<>(20);
        public final ConfigValue<Integer> vaRageDuration = new ConfigValue<>(30);
        public final ConfigValue<Integer> vaRageMinDuration = new ConfigValue<>(13);
        public final ConfigValue<Integer> vaRageDurationIncrease = new ConfigValue<>(5);
        public final ConfigValue<Integer> vrRageFuryDurationBonus = new ConfigValue<>(5);
        
        public final ConfigValue<Boolean> vaHalfInvulnerableEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> vaHalfInvulnerableCooldown = new ConfigValue<>(60);
        public final ConfigValue<Integer> vaHalfInvulnerableDuration = new ConfigValue<>(30);
        public final ConfigValue<Double> vaHalfInvulnerableThreshold = new ConfigValue<>(0.4);
        public final ConfigValue<Integer> vaHalfInvulnerableBloodCost = new ConfigValue<>(4);
        
        // Refinement modifiers
        public final ConfigValue<Double> vrHalfInvulnerableThresholdMod = new ConfigValue<>(0.7);
        public final ConfigValue<Double> vrSwordTrainingSpeedMod = new ConfigValue<>(1.2);
        public final ConfigValue<Integer> vrBloodChargeSpeedMod = new ConfigValue<>(3);
        public final ConfigValue<Double> vrFreezeDurationMod = new ConfigValue<>(1.4);
        public final ConfigValue<Double> vrSunscreenDurationMod = new ConfigValue<>(1.5);
        // Forge-equivalent in-memory refinement defaults; persisted balance config remains unchanged.
        public final ConfigValue<Double> vrVistaMod = new ConfigValue<>(1.0);
        public final ConfigValue<Double> vrDarkBloodProjectileDamageMod = new ConfigValue<>(1.5);
        public final ConfigValue<Double> vrDarkBloodProjectileAOECooldownMod = new ConfigValue<>(2.0);
        public final ConfigValue<Integer> vrDarkBloodProjectileAOERange = new ConfigValue<>(16);
        public final ConfigValue<Double> vrTeleportDistanceMod = new ConfigValue<>(1.5);
        public final ConfigValue<Double> vrSwordFinisherThresholdMod = new ConfigValue<>(1.25);
        
        // Hunter action balance
        public final ConfigValue<Boolean> haAwarenessEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> haAwarenessCooldown = new ConfigValue<>(1);
        public final ConfigValue<Integer> haAwarenessDuration = new ConfigValue<>(Integer.MAX_VALUE);
        public final ConfigValue<Integer> haAwarenessRadius = new ConfigValue<>(25);
        public final ConfigValue<Boolean> haPotionResistanceEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> haPotionResistanceDuration = new ConfigValue<>(400);
        public final ConfigValue<Integer> haPotionResistanceCooldown = new ConfigValue<>(1200);
        public final ConfigValue<Boolean> haDisguiseEnabled = new ConfigValue<>(true);
        public final ConfigValue<Double> haDisguiseVisibilityMod = new ConfigValue<>(0.2);
        public final ConfigValue<Integer> haDisguiseInvisibleSQ = new ConfigValue<>(256);

        // Lord action balance. Defaults match Forge BalanceConfig exactly.
        public final ConfigValue<Boolean> laLordSpeedEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> laLordSpeedDuration = new ConfigValue<>(30);
        public final ConfigValue<Integer> laLordSpeedCooldown = new ConfigValue<>(120);
        public final ConfigValue<Boolean> laLordAttackSpeedEnabled = new ConfigValue<>(true);
        public final ConfigValue<Integer> laLordAttackSpeedDuration = new ConfigValue<>(30);
        public final ConfigValue<Integer> laLordAttackSpeedCooldown = new ConfigValue<>(120);

        // Entity action balance (Phase 6B5)
        // Defaults match Forge BalanceConfig exactly.
        public final ConfigValue<Double>  eaHealthThreshold             = new ConfigValue<>(0.3);
        public final ConfigValue<Integer> eaInvisibilityCooldown        = new ConfigValue<>(7);
        public final ConfigValue<Integer> eaInvisibilityDuration        = new ConfigValue<>(4);
        public final ConfigValue<Integer> eaHealCooldown                = new ConfigValue<>(7);
        public final ConfigValue<Integer> eaHealAmount                  = new ConfigValue<>(30);
        public final ConfigValue<Integer> eaRegenerationDuration        = new ConfigValue<>(5);
        public final ConfigValue<Integer> eaRegenerationCooldown        = new ConfigValue<>(8);
        public final ConfigValue<Integer> eaRegenerationAmount          = new ConfigValue<>(40);
        public final ConfigValue<Integer> eaSpeedDuration               = new ConfigValue<>(4);
        public final ConfigValue<Integer> eaSpeedCooldown               = new ConfigValue<>(6);
        public final ConfigValue<Double>  eaSpeedAmount                 = new ConfigValue<>(0.14);
        public final ConfigValue<Integer> eaBatspawnCooldown            = new ConfigValue<>(15);
        public final ConfigValue<Integer> eaBatspawnAmount              = new ConfigValue<>(4);
        public final ConfigValue<Integer> eaDarkProjectileCooldown      = new ConfigValue<>(10);
        public final ConfigValue<Double>  eaDarkProjectileDamage        = new ConfigValue<>(5.0);
        public final ConfigValue<Double>  eaDarkProjectileIndirectDamage = new ConfigValue<>(2.0);
        public final ConfigValue<Integer> eaSunscreenDuration           = new ConfigValue<>(9);
        public final ConfigValue<Integer> eaSunscreenCooldown           = new ConfigValue<>(10);
        public final ConfigValue<Integer> eaIgnoreSundamageDuration     = new ConfigValue<>(5);
        public final ConfigValue<Integer> eaIgnoreSundamageCooldown     = new ConfigValue<>(6);
        public final ConfigValue<Integer> eaGarlicDuration              = new ConfigValue<>(5);
        public final ConfigValue<Integer> eaGarlicCooldown              = new ConfigValue<>(5);

        // Holy water balance
        public final ConfigValue<Integer> holyWaterSplashDamage         = new ConfigValue<>(5);
        public final ConfigValue<Double>  holyWaterTierDamageInc        = new ConfigValue<>(2.0);
        public final ConfigValue<Integer> holyWaterNauseaDuration       = new ConfigValue<>(200);
        public final ConfigValue<Integer> holyWaterBlindnessDuration    = new ConfigValue<>(160);

        // Vampire sun/fire behavior used by future mob foundations
        public final ConfigValue<Integer> vpSundamageWaterblocks        = new ConfigValue<>(4);
        public final ConfigValue<Boolean> vpSundamageInstantDeath       = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vpFireResistanceReplace       = new ConfigValue<>(true);
        public final ConfigValue<Integer> vpSanguinareAverageDuration   = new ConfigValue<>(900);
        public final ConfigValue<Boolean> canCancelSanguinare           = new ConfigValue<>(true);
        // Vampire player sun damage balance (Phase 12B-HF)
        public final ConfigValue<Double>  vpSundamage                   = new ConfigValue<>(7.0);
        public final ConfigValue<Integer> vpSundamageMinLevel           = new ConfigValue<>(4);
        public final ConfigValue<Boolean> vpSundamageNausea             = new ConfigValue<>(true);
        public final ConfigValue<Integer> vpSundamageNauseaMinLevel     = new ConfigValue<>(3);
        public final ConfigValue<Integer> vpSundamageWeaknessMinLevel   = new ConfigValue<>(2);
        public final ConfigValue<Integer> vpMaxYellowBorderPercentage   = new ConfigValue<>(100);
        public final ConfigValue<Boolean> vpSunscreenBuff               = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vpBloodUsagePeaceful          = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vpNightVisionDisabled         = new ConfigValue<>(false);
        public final ConfigValue<Boolean> vpBloodVisionDisabled         = new ConfigValue<>(false);

        // Vampire player level scaling (Phase 13A7a)
        public final ConfigValue<Double>  vpHealthMaxMod                = new ConfigValue<>(16.0);
        public final ConfigValue<Double>  vpAttackSpeedMaxMod           = new ConfigValue<>(0.15);
        public final ConfigValue<Double>  vpSpeedMaxMod                 = new ConfigValue<>(0.5);
        public final ConfigValue<Double>  vpExhaustionMaxMod            = new ConfigValue<>(1.0);
        public final ConfigValue<Double>  vpBloodExhaustionFactor        = new ConfigValue<>(0.7);
        public final ConfigValue<Double>  vpPlayerBloodSaturation        = new ConfigValue<>(1.5);
        public final ConfigValue<Integer> vpNeonatalDuration             = new ConfigValue<>(120);

        // Vampire natural armor balance (Forge BalanceConfig defaults; source bounds shown here).
        public final ConfigValue<Integer> vpNaturalArmorRegenDuration = new ConfigValue<>(240); // 1..2400 seconds
        public final ConfigValue<Integer> vpNaturalArmorBaseValue = new ConfigValue<>(10); // 0..100
        public final ConfigValue<Integer> vpNaturalArmorIncrease = new ConfigValue<>(10); // 0..100
        public final ConfigValue<Integer> vpNaturalArmorToughnessIncrease = new ConfigValue<>(8); // 0..100
        public final ConfigValue<Boolean> vpArmorPenalty = new ConfigValue<>(true);

        // Crossbow arrow balance (Phase 10V)
        public final ConfigValue<Double>  crossbowDamageMult            = new ConfigValue<>(1.0);
        // Forge BalanceConfig defaults to 40; its eligibility check compares maximum health with `<`.
        public final ConfigValue<Integer> arrowVampireKillerMaxHealth   = new ConfigValue<>(40);
        public final ConfigValue<Boolean> allowInfiniteSpecialArrows    = new ConfigValue<>(false);
        public final ConfigValue<Integer> garlicDiffuserStartupTime     = new ConfigValue<>(5 * 20);
        
        // Forge BalanceConfig defaults; TaskManager interprets both values as minutes.
        public final ConfigValue<Integer> taskDurationDedicatedServer   = new ConfigValue<>(1440);
        public final ConfigValue<Integer> taskDurationSinglePlayer      = new ConfigValue<>(120);
        public final ConfigValue<Integer> taskMasterMaxTaskAmount       = new ConfigValue<>(3);

        // Minion base balance (Phase 59A)
        public final ConfigValue<Integer> miMinionPerLordLevel          = new ConfigValue<>(1);
        public final ConfigValue<Integer> miDeathRecoveryTime           = new ConfigValue<>(220);
        public final ConfigValue<Integer> miResourceCooldown            = new ConfigValue<>(1500);
        public final ConfigValue<Double> miResourceCooldownOfflineMult  = new ConfigValue<>(20D);
        public final ConfigValue<Integer> miEquipmentRepairAmount       = new ConfigValue<>(10);

        // Tent spawner balance (Phase 67C)
        public final ConfigValue<Integer> hunterTentMaxSpawn            = new ConfigValue<>(4);

        // Chance per eligible random raid check; Forge range is 0..1.
        public final ConfigValue<Double> viRandomRaidChance = new ConfigValue<>(0.000138888888889);
        // Forge default used by the village population cap that affects TaskMaster spawn cadence.
        public final ConfigValue<Integer> viMaxVillagerRespawn = new ConfigValue<>(30);

        private void resetServerBalanceSettings() {
            hsSmallAttackSpeedModifier.reset();
            hsMajorAttackSpeedModifier.reset();
            vaDarkBloodProjectileCooldown.reset();
            vaHissingCooldown.reset();
            vaJumpBoostCooldown.reset();
            vaJumpBoostDuration.reset();
            vsJumpBoost.reset();
            vsBloodThirstReduction1.reset();
            vsSwordFinisherMaxHealth.reset();
            vsBloodVisionDistanceSq.reset();
            vsSmallAttackSpeedModifier.reset();
            hsInstantKill1FromBehind.reset();
            hsInstantKill1MaxHealth.reset();
            hsInstantKill2MaxHealth.reset();
            hsInstantKill2OnlyNPC.reset();
            vaFreezeCooldown.reset();
            vaFreezeDuration.reset();
            vrFreezeDurationMod.reset();
            vrDarkBloodProjectileDamageMod.reset();
            vrDarkBloodProjectileAOECooldownMod.reset();
            vrDarkBloodProjectileAOERange.reset();
            vrTeleportDistanceMod.reset();
            vrSwordFinisherThresholdMod.reset();
        }
    }

    public static class Server {
        public enum FactionDisplayMode {
            /** Preserve the existing legacy boolean and display behavior. */
            LEGACY,
            ALWAYS,
            NEVER,
            HIDE_WHEN_DISGUISED
        }

        public enum IMobOptions {
            ALWAYS_IMOB,
            NEVER_IMOB,
            SMART
        }

        public final ConfigValue<java.util.List<String>> batDimensionBlacklist = new ConfigValue<>(java.util.Collections.singletonList("minecraft:the_end"));
        public final ConfigValue<IMobOptions> entityIMob = new ConfigValue<>(IMobOptions.SMART);
        public final ConfigValue<Boolean> disableFangInfection = new ConfigValue<>(false);
        public final ConfigValue<Boolean> autoCalculateEntityBlood = new ConfigValue<>(true);
        public final ConfigValue<List<String>> blacklistedBloodEntity = new ConfigValue<>(List.of());
        public final ConfigValue<Boolean> disableMobBiteInfection = new ConfigValue<>(false);
        public final ConfigValue<Boolean> zombieIgnoreVampire = new ConfigValue<>(true);
        public final ConfigValue<Boolean> skeletonIgnoreVampire = new ConfigValue<>(true);
        public final ConfigValue<Boolean> creeperIgnoreVampire = new ConfigValue<>(true);
        public final ConfigValue<Boolean> golemAttackNonVillageFaction = new ConfigValue<>(true);
        public final ConfigValue<Boolean> factionAllyAssist = new ConfigValue<>(true);
        public final ConfigValue<Boolean> experimentalWeakHumanHeartLoot = new ConfigValue<>(true);
        public final ConfigValue<Boolean> infoAboutGuideAPI = new ConfigValue<>(true);
        public final ConfigValue<Boolean> pvpOnlyBetweenFactions = new ConfigValue<>(false);
        public final ConfigValue<Boolean> pvpOnlyBetweenFactionsIncludeHumans = new ConfigValue<>(false);
        public final ConfigValue<Boolean> usePermissions = new ConfigValue<>(false);
        public final ConfigValue<Boolean> unlockAllSkills = new ConfigValue<>(false);
        public final ConfigValue<Boolean> enableHunterTentGeneration = new ConfigValue<>(true);
        public final ConfigValue<Boolean> useVanillaCampfire = new ConfigValue<>(false);
        public final ConfigValue<Boolean> sunscreenBeaconMineable = new ConfigValue<>(false);
        public final ConfigValue<Boolean> allowFactionResetWithoutDeath = new ConfigValue<>(false);
        public final ConfigValue<Boolean> enforceRenderForestFog = new ConfigValue<>(true);
        public final ConfigValue<Double> vpFireVulnerabilityMod = new ConfigValue<>(3.0);
        public final ConfigValue<Integer> vpDbnoDurationSeconds = new ConfigValue<>(60);
        public final ConfigValue<List<String>> immortalFromDamageSources = new ConfigValue<>(DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES);
        public final ConfigValue<Boolean> showFeedingTargetBloodAmount = new ConfigValue<>(true);
        public final ConfigValue<Boolean> factionColorInChat = new ConfigValue<>(true);
        public final ConfigValue<Boolean> lordPrefixInChat = new ConfigValue<>(true);
        public final ConfigValue<FactionDisplayMode> chatFactionColorMode = new ConfigValue<>(FactionDisplayMode.LEGACY);
        public final ConfigValue<FactionDisplayMode> chatFactionPrefixMode = new ConfigValue<>(FactionDisplayMode.NEVER);
        public final ConfigValue<FactionDisplayMode> chatLordPrefixMode = new ConfigValue<>(FactionDisplayMode.LEGACY);
        public final ConfigValue<FactionDisplayMode> tabFactionColorMode = new ConfigValue<>(FactionDisplayMode.NEVER);
        public final ConfigValue<FactionDisplayMode> tabFactionPrefixMode = new ConfigValue<>(FactionDisplayMode.NEVER);
        public final ConfigValue<FactionDisplayMode> tabLordPrefixMode = new ConfigValue<>(FactionDisplayMode.NEVER);
        public final ConfigValue<Integer> sunscreenBeaconDistance = new ConfigValue<>(32);

        private void resetServerSettings() {
            entityIMob.set(IMobOptions.SMART);
            disableMobBiteInfection.set(false);
            zombieIgnoreVampire.set(true);
            skeletonIgnoreVampire.set(true);
            creeperIgnoreVampire.set(true);
            golemAttackNonVillageFaction.set(true);
            infoAboutGuideAPI.set(true);
            pvpOnlyBetweenFactions.set(false);
            pvpOnlyBetweenFactionsIncludeHumans.set(false);
            usePermissions.set(false);
            unlockAllSkills.set(false);
            enableHunterTentGeneration.set(true);
            useVanillaCampfire.set(false);
            sunscreenBeaconMineable.set(false);
            enforceRenderForestFog.set(true);
            vpFireVulnerabilityMod.set(defaultFireVulnerabilityMod());
            vpDbnoDurationSeconds.set(60);
            immortalFromDamageSources.set(DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES);
            disableFangInfection.set(false);
            autoCalculateEntityBlood.set(true);
            blacklistedBloodEntity.set(List.of());
            factionColorInChat.set(true);
            lordPrefixInChat.set(true);
            sunscreenBeaconDistance.set(32);
            batDimensionBlacklist.set(java.util.Collections.singletonList("minecraft:the_end"));
        }
    }

    public static class Client {
        public final ConfigValue<Boolean> renderScreenOverlay = new ConfigValue<>(true);
        public final ConfigValue<Boolean> renderAdvancedMobPlayerFaces = new ConfigValue<>(true);
        /** Forge-equivalent local opt-out; does not change the server-authoritative vision action. */
        public final ConfigValue<Boolean> disableBloodVisionRendering = new ConfigValue<>(false);
        /** Server-synchronized, transient copy used only for client-side skill availability UI. */
        public final ConfigValue<Boolean> serverUnlockAllSkills = new ConfigValue<>(false);
        /** Transient display value from the active server; -1 means use the local configured fallback. */
        public final ConfigValue<Integer> serverSwordFinisherThresholdPercent = new ConfigValue<>(-1);
        public final ConfigValue<Integer> guiLevelOffsetX = new ConfigValue<>(0);
        public final ConfigValue<Integer> guiLevelOffsetY = new ConfigValue<>(47);
        public final ConfigValue<Boolean> guiSkillButton = new ConfigValue<>(true);
        public final ConfigValue<Integer> overrideGuiSkillButtonX = new ConfigValue<>(125);
        public final ConfigValue<Integer> overrideGuiSkillButtonY = new ConfigValue<>(-22);
        public final ConfigValue<Boolean> renderVampireEyes = new ConfigValue<>(true);
        public final ConfigValue<Boolean> renderVampireForestFog = new ConfigValue<>(true);
    }

    public static class Common {
        public final ConfigValue<Boolean> autoConvertGlassBottles = new ConfigValue<>(true);
        public final ConfigValue<Boolean> umbrella = new ConfigValue<>(false);
        public final ConfigValue<Integer> villageTotemWeight = new ConfigValue<>(20);
        public final ConfigValue<Double> villageTotemFactionChance = new ConfigValue<>(0.6);
        public final ConfigValue<Integer> villageHunterTrainerWeight = new ConfigValue<>(50);
        public final ConfigValue<Boolean> villageReplaceTemples = new ConfigValue<>(true);
    }

    /**
     * Simple config value holder that mimics ForgeConfigSpec value behavior.
     */
    public static class ConfigValue<T> {
        private final T defaultValue;
        private T value;

        public ConfigValue(T defaultValue) {
            this.defaultValue = defaultValue;
            this.value = defaultValue;
        }

        public T get() {
            return value;
        }

        public T defaultValue() {
            return defaultValue;
        }

        public void set(T value) {
            this.value = value;
        }

        public void reset() {
            this.value = defaultValue;
        }
    }
}
