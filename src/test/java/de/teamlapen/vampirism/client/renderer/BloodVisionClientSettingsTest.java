package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.network.ClientboundPresentationConfigPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodVisionClientSettingsTest {
    @AfterEach
    void resetConnectionValues() {
        BloodVisionClientSettings.reset();
    }

    @Test
    void serverSnapshotAppliesAndConnectionResetPreventsCrossServerLeak() {
        BloodVisionClientSettings.reset();
        assertEquals(1600, BloodVisionClientSettings.bloodVisionDistanceSquared());
        assertEquals(-1, VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get());

        BloodVisionClientSettings.apply(new ClientboundPresentationConfigPacket(900, 40));
        assertEquals(900, BloodVisionClientSettings.bloodVisionDistanceSquared());
        assertEquals(40, VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get());

        BloodVisionClientSettings.reset();
        assertEquals(1600, BloodVisionClientSettings.bloodVisionDistanceSquared());
        assertEquals(-1, VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get());
        BloodVisionClientSettings.apply(new ClientboundPresentationConfigPacket(625, 30));
        assertEquals(625, BloodVisionClientSettings.bloodVisionDistanceSquared());
        assertEquals(30, VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get());
    }

    @Test
    void invalidSnapshotDoesNotReplaceCurrentConnectionSettings() {
        BloodVisionClientSettings.apply(new ClientboundPresentationConfigPacket(900, 40));
        BloodVisionClientSettings.apply(new ClientboundPresentationConfigPacket(-1, 25));
        assertEquals(900, BloodVisionClientSettings.bloodVisionDistanceSquared());
        assertEquals(40, VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.get());
        assertTrue(BloodVisionRenderRules.isWithinRange(900, BloodVisionClientSettings.bloodVisionDistanceSquared()));
        assertFalse(BloodVisionRenderRules.isWithinRange(900.01, BloodVisionClientSettings.bloodVisionDistanceSquared()));
    }
}
