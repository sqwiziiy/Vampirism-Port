package de.teamlapen.vampirism.config;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Read-only snapshot + explicit changed-value transaction for the existing property files.
 * No server RPC, client override of a server's values, or live balance/recipe reload.
 */
public final class ConfigEditSession {
    public enum Scope { CLIENT, COMMON, TEMPLATE, WORLD }
    static final String TEMPLATE_CONFIG_FILE = "vampirism-server-template.properties";

    private final Scope scope;
    private final MinecraftServer server;
    private final Path path;
    private final Map<String, ConfigSetting<?>> settings;
    private ConfigPropertiesFile.Snapshot snapshot;
    private Map<String, String> values;
    private Map<String, String> invalidValues;

    private ConfigEditSession(Scope scope, MinecraftServer server, Path path,
                              List<ConfigSetting<?>> schema) throws IOException {
        this.scope = scope;
        this.server = server;
        this.path = path;
        Map<String, ConfigSetting<?>> entries = new LinkedHashMap<>();
        for (var setting : schema) {
            if (entries.putIfAbsent(setting.key(), setting) != null) {
                throw new IllegalStateException("Duplicate editor key: " + setting.key());
            }
        }
        settings = Collections.unmodifiableMap(entries);
        refresh(ConfigPropertiesFile.snapshot(path));
    }

    /**
     * Non-mutating UI guard; open/save additionally require the server's own thread.
     * No ability to open LAN-hosted, remote, stopped, or replaced world files.
     */
    public static boolean canEditWorld(MinecraftServer server) {
        return server != null && server.isSingleplayer() && server.isRunning() && !server.isStopped()
                && server.isReady() && !server.isPublished() && VampirismConfig.isActiveConfigWorld(server);
    }

    public static ConfigEditSession open(Scope scope, MinecraftServer server) throws IOException {
        synchronized (VampirismConfig.class) {
            if (scope == Scope.WORLD) {
                requireWorld(server);
                return new ConfigEditSession(scope, server, worldConfigPath(server.getWorldPath(LevelResource.ROOT)),
                        ConfigEditorSchema.server());
            }
            if (server != null) throw new IllegalArgumentException("Only WORLD takes a server context");
            return openGlobal(scope, FabricLoader.getInstance().getConfigDir());
        }
    }

    /** Test seam uses explicit temporary config root; never exposed through the UI. */
    static ConfigEditSession openGlobal(Scope scope, Path configDir) throws IOException {
        if (scope == Scope.WORLD) throw new IllegalArgumentException("World requires its running server");
        Path root = configDir.toRealPath();
        if (!Files.isDirectory(root)) throw new IOException("Missing config directory");
        return switch (scope) {
            case CLIENT -> new ConfigEditSession(scope, null, root.resolve(VampirismConfig.CLIENT_CONFIG_FILE),
                    ConfigEditorSchema.client());
            case COMMON -> new ConfigEditSession(scope, null, root.resolve(VampirismConfig.COMMON_CONFIG_FILE),
                    ConfigEditorSchema.common());
            case TEMPLATE -> new ConfigEditSession(scope, null, root.resolve(TEMPLATE_CONFIG_FILE),
                    ConfigEditorSchema.server());
            case WORLD -> throw new IllegalArgumentException("World requires its running server");
        };
    }

    static Path worldConfigPath(Path worldRoot) throws IOException {
        Path root = worldRoot.toRealPath();
        Path directory = root.resolve("serverconfig");
        if (!Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)
                && !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("World serverconfig is not an ordinary directory");
        }
        return directory.resolve(VampirismConfig.SERVER_CONFIG_FILE);
    }

    private static void requireWorld(MinecraftServer server) throws IOException {
        if (server == null || !server.isSameThread() || !canEditWorld(server)) {
            throw new IOException("Current private singleplayer world is no longer available for editing");
        }
    }

    private void refresh(ConfigPropertiesFile.Snapshot current) throws IOException {
        var properties = current.properties();
        Map<String, String> parsed = new LinkedHashMap<>(), invalid = new LinkedHashMap<>();
        for (ConfigSetting<?> setting : settings.values()) {
            String raw = properties.getProperty(setting.key());
            String value = setting.formatDefault();
            if (raw != null) {
                try { value = setting.normalize(raw); }
                catch (IllegalArgumentException malformed) { invalid.put(setting.key(), raw); }
            }
            parsed.put(setting.key(), value);
        }
        values = Collections.unmodifiableMap(parsed);
        invalidValues = Collections.unmodifiableMap(invalid);
        snapshot = current;
    }

    public Map<String, String> values() { return values; }
    public Map<String, String> invalidValues() { return invalidValues; }

    /** Caller passes only explicitly edited values, including explicit reset of a bad value if desired. */
    public void save(Map<String, String> changed) throws IOException {
        synchronized (VampirismConfig.class) {
            if (scope == Scope.WORLD) {
                requireWorld(server);
                if (!path.equals(worldConfigPath(server.getWorldPath(LevelResource.ROOT)))) {
                    throw new IOException("World config location changed");
                }
            }
            Map<String, String> normalized = new LinkedHashMap<>();
            for (var entry : changed.entrySet()) {
                ConfigSetting<?> setting = settings.get(entry.getKey());
                if (setting == null || entry.getValue() == null) {
                    throw new IllegalArgumentException("Unknown or missing setting: " + entry.getKey());
                }
                String value = setting.normalize(entry.getValue());
                if (!Objects.equals(value, values.get(setting.key())) || invalidValues.containsKey(setting.key())) {
                    normalized.put(setting.key(), value);
                }
            }
            if (normalized.isEmpty()) return;
            refresh(ConfigPropertiesFile.replace(path, snapshot, normalized, () -> {
                if (scope == Scope.WORLD) requireWorld(server);
            }));
        }
    }
}
