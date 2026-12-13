package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.network.ClientboundPresentationConfigPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodVisionDistanceConfigTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void resetSettings() {
        VampirismConfig.resetServerSettings();
    }

    @Test
    void serverConfigLoadsForgeDefaultAndCustomValuesAndResets() throws IOException {
        VampirismConfig.loadServerSettings(tempDir);
        assertEquals(1600, VampirismConfig.BALANCE.vsBloodVisionDistanceSq.get());
        assertTrue(Files.readString(configPath()).contains("balance.vsBloodVisionDistanceSq=1600"));
        assertEquals(new ClientboundPresentationConfigPacket(1600, 25),
                ClientboundPresentationConfigPacket.fromServerConfig());

        Files.writeString(configPath(), "balance.vsBloodVisionDistanceSq=900\nbalance.vsSwordFinisherMaxHealth=0.4\n");
        VampirismConfig.loadServerSettings(tempDir);
        assertEquals(900, VampirismConfig.BALANCE.vsBloodVisionDistanceSq.get());
        assertEquals(0.4, VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get());
        assertEquals(new ClientboundPresentationConfigPacket(900, 40),
                ClientboundPresentationConfigPacket.fromServerConfig());

        VampirismConfig.resetServerSettings();
        assertEquals(1600, VampirismConfig.BALANCE.vsBloodVisionDistanceSq.get());
        assertEquals(0.25, VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get());
    }

    @Test
    void invalidBloodVisionValuesUseForgeDefault() throws IOException {
        Files.createDirectories(configPath().getParent());
        for (String value : new String[]{"4", "-1", "2147483648", "not-a-number"}) {
            Files.writeString(configPath(), "balance.vsBloodVisionDistanceSq=" + value + "\n");
            VampirismConfig.loadServerSettings(tempDir);
            assertEquals(1600, VampirismConfig.BALANCE.vsBloodVisionDistanceSq.get(), value);
        }
    }

    private Path configPath() {
        return tempDir.resolve("serverconfig").resolve("vampirism-server.properties");
    }
}
