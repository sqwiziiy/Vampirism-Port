package de.teamlapen.vampirism.config;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Seeds a newly created local world's config exactly once; never an existing world migration. */
public final class WorldConfigTemplate {
    private WorldConfigTemplate() {}

    /**
     * Called only from the actual Minecraft new-world creation path, before saving level.dat.
     * Missing serverconfig on a reopened world does NOT constitute new creation.
     */
    public static void initializeNewWorld(Path worldRoot) throws IOException {
        initialize(worldRoot, FabricLoader.getInstance().getConfigDir(), true);
    }

    static boolean initialize(Path worldRoot, Path configDir, boolean explicitCreation) throws IOException {
        if (!explicitCreation) return false;
        synchronized (VampirismConfig.class) {
            Path root = worldRoot.toRealPath();
            Path template = configDir.toRealPath().resolve(ConfigEditSession.TEMPLATE_CONFIG_FILE);
            var snapshot = ConfigPropertiesFile.snapshot(template);
            if (!snapshot.exists()) return false;
            var properties = snapshot.properties();
            Map<String, String> changes = new LinkedHashMap<>();
            for (ConfigSetting<?> setting : ConfigEditorSchema.server()) {
                String raw = properties.getProperty(setting.key());
                if (raw != null) {
                    // Refuse the full template on validation failure; never quietly write a partial one.
                    try { changes.put(setting.key(), setting.normalize(raw)); }
                    catch (IllegalArgumentException invalid) {
                        throw new IOException("Invalid new-world template setting: " + setting.key(), invalid);
                    }
                }
            }
            if (changes.isEmpty()) return false;
            if (!isNewDirectory(root)) {
                throw new IOException("New-world template skipped: directory already contains world or other mod data");
            }
            Path target = ConfigEditSession.worldConfigPath(root);
            var expected = ConfigPropertiesFile.snapshot(target);
            if (expected.exists()) throw new IOException("World already has a Vampirism server config");
            ConfigPropertiesFile.replace(target, expected, changes, () -> {
                // Parent serverconfig was created by our transaction. No other world data
                // may have appeared while preparing the config.
                if (!isNewDirectory(root)) {
                    throw new IOException("World directory changed during new-world template initialization");
                }
            });
            return true;
        }
    }

    private static boolean isNewDirectory(Path root) throws IOException {
        // Vanilla holds the LevelStorageAccess lock; freshly selected directories may
        // contain datapacks and a serverconfig prepared by another mod. The actual
        // Vampirism target must still be absent and is published without replacing
        // any file. Refuse all world/save data (level.dat, region, playerdata, etc.)
        // and symlinks. No inference from a missing Vampirism file on ordinary load.
        Set<String> allowed = Set.of("session.lock", "datapacks", "serverconfig");
        try (var contents = Files.list(root)) {
            return contents.allMatch(path -> allowed.contains(path.getFileName().toString())
                    && !Files.isSymbolicLink(path));
        }
    }
}
