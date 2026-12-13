package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.network.ClientboundPresentationConfigPacket;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Connection-scoped server values consumed by client presentation code. */
public final class BloodVisionClientSettings {
    private static final Logger LOGGER = LogManager.getLogger();
    private static volatile int bloodVisionDistanceSquared = ClientboundPresentationConfigPacket.BLOOD_VISION_DEFAULT_DISTANCE_SQUARED;

    private BloodVisionClientSettings() {}

    public static int bloodVisionDistanceSquared() {
        return bloodVisionDistanceSquared;
    }

    public static void apply(ClientboundPresentationConfigPacket packet) {
        if (!packet.isValid()) {
            LOGGER.warn("Ignoring invalid server presentation config: bloodVisionDistanceSquared={}, swordFinisherThresholdPercent={}",
                    packet.bloodVisionDistanceSquared(), packet.swordFinisherThresholdPercent());
            return;
        }
        bloodVisionDistanceSquared = packet.bloodVisionDistanceSquared();
        VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.set(packet.swordFinisherThresholdPercent());
    }

    public static void reset() {
        bloodVisionDistanceSquared = ClientboundPresentationConfigPacket.BLOOD_VISION_DEFAULT_DISTANCE_SQUARED;
        VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.reset();
    }
}
