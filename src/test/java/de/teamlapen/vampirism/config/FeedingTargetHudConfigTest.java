package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.network.ClientboundVisualConfigPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FeedingTargetHudConfigTest {
    @TempDir Path temp;
    private static final String KEY = "showFeedingTargetBloodAmount";

    @AfterEach void reset() { VampirismConfig.resetServerSettings(); }

    @Test void newWorldGetsEnabledOptionAndExistingPropertiesArePreserved() throws IOException {
        Path config = temp.resolve("serverconfig/vampirism-server.properties");
        VampirismConfig.loadServerSettings(temp);
        assertTrue(Files.readAllLines(config).contains(KEY + "=true"));
        assertTrue(ClientboundVisualConfigPacket.fromServerConfig().showFeedingTargetBloodAmount());

        String original = "# owner note\ncustomKey=customValue\n";
        Files.writeString(config, original);
        VampirismConfig.loadServerSettings(temp);
        assertTrue(Files.readString(config).startsWith(original));
        assertEquals(1, Files.readAllLines(config).stream().filter((KEY + "=true")::equals).count());
        String migrated = Files.readString(config);
        VampirismConfig.loadServerSettings(temp);
        assertEquals(migrated, Files.readString(config));
    }

    @Test void serverValueFlowsIntoClientSnapshotAndDoesNotLeakAcrossWorlds() throws IOException {
        Path config = temp.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(config.getParent());
        Files.writeString(config, KEY + "=false\n");
        VampirismConfig.loadServerSettings(temp);
        assertFalse(ClientboundVisualConfigPacket.fromServerConfig().showFeedingTargetBloodAmount());
        assertTrue(Files.readAllLines(config).contains(KEY + "=false"));

        VampirismConfig.loadServerSettings(temp.resolve("other-world"));
        assertTrue(ClientboundVisualConfigPacket.fromServerConfig().showFeedingTargetBloodAmount());

        Files.writeString(config, KEY + "=invalid\n");
        VampirismConfig.loadServerSettings(temp);
        assertTrue(ClientboundVisualConfigPacket.fromServerConfig().showFeedingTargetBloodAmount());
    }
}
