package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VampirismConfigGuideNoticeTest {
    @TempDir
    Path worldRoot;

    @AfterEach
    void reset() {
        VampirismConfig.resetServerSettings();
    }

    @Test
    void noticeConsumptionPersistsAndDoesNotOverwriteOtherServerOptions() throws Exception {
        Path config = worldRoot.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(config.getParent());
        Files.writeString(config, "# owner settings\nusePermissions=true\ninfoAboutGuideAPI=true\n");

        VampirismConfig.loadServerSettings(worldRoot);
        assertTrue(VampirismConfig.SERVER.infoAboutGuideAPI.get());
        assertTrue(VampirismConfig.consumeGuideApiNotice());
        assertFalse(VampirismConfig.SERVER.infoAboutGuideAPI.get());
        assertFalse(VampirismConfig.consumeGuideApiNotice());

        String persisted = Files.readString(config);
        assertTrue(persisted.contains("# owner settings"));
        assertTrue(persisted.contains("usePermissions=true"));
        assertTrue(persisted.contains("infoAboutGuideAPI=false"));
    }
}
