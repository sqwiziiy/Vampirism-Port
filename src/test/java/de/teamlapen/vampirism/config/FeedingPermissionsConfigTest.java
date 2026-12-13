package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeedingPermissionsConfigTest {

    @Test
    void usePermissionsDefaultsOffAndParsesWithoutChangingLegacyConfig() {
        Properties properties = new Properties();
        assertFalse(VampirismConfig.SERVER.usePermissions.get());
        assertFalse(VampirismConfig.readServerUsePermissions(properties, Path.of("test")),
                "an older config without usePermissions keeps Forge's disabled default");

        properties.setProperty("usePermissions", "true");
        assertTrue(VampirismConfig.readServerUsePermissions(properties, Path.of("test")));
        properties.setProperty("usePermissions", "false");
        assertFalse(VampirismConfig.readServerUsePermissions(properties, Path.of("test")));
        properties.setProperty("usePermissions", "invalid");
        assertFalse(VampirismConfig.readServerUsePermissions(properties, Path.of("test")),
                "invalid values fall back to the Forge default");
        assertTrue(properties.containsKey("usePermissions"), "parsing must not rewrite the caller's config");
    }
}
