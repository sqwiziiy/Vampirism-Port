package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ImobConfigModeTest {

    @Test
    void forgeConfigKeyAcceptsModesAndFallsBackSafely() {
        Properties properties = new Properties();
        assertEquals(VampirismConfig.Server.IMobOptions.SMART,
                VampirismConfig.readServerEntityIMob(properties, Path.of("test")));
        properties.setProperty("entitiesIMob", "always_imob");
        assertEquals(VampirismConfig.Server.IMobOptions.ALWAYS_IMOB,
                VampirismConfig.readServerEntityIMob(properties, Path.of("test")));
        properties.setProperty("entitiesIMob", "Never_Imob");
        assertEquals(VampirismConfig.Server.IMobOptions.NEVER_IMOB,
                VampirismConfig.readServerEntityIMob(properties, Path.of("test")));
        properties.setProperty("entitiesIMob", "unsupported");
        assertEquals(VampirismConfig.Server.IMobOptions.SMART,
                VampirismConfig.readServerEntityIMob(properties, Path.of("test")));
    }
}
