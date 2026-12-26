package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.network.ClientboundVisualConfigPacket;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Connection-scoped server values required by client-side rendering. */
public final class ServerVisualConfig {
    private static final Logger LOGGER = LogManager.getLogger();
    private static volatile boolean receivedSnapshot;
    private static volatile int maxYellowBorderPercent = -1;
    private static volatile double vistaFogMultiplier = Double.NaN;
    private static volatile boolean enforceVampireForestFog;
    private static volatile boolean showFeedingTargetBloodAmount = true;

    private ServerVisualConfig() {}

    public static void apply(ClientboundVisualConfigPacket packet) {
        if (!packet.isValid()) {
            LOGGER.warn("Ignoring invalid visual config packet: maxYellowBorderPercent={}, vistaFogMultiplier={}",
                    packet.maxYellowBorderPercent(), packet.vistaFogMultiplier());
            return;
        }
        maxYellowBorderPercent = packet.maxYellowBorderPercent();
        vistaFogMultiplier = packet.vistaFogMultiplier();
        enforceVampireForestFog = packet.enforceVampireForestFog();
        showFeedingTargetBloodAmount = packet.showFeedingTargetBloodAmount();
        receivedSnapshot = true;
    }

    public static int maxYellowBorderPercent() {
        int configured = maxYellowBorderPercent;
        return configured >= 0 ? configured : VampirismConfig.BALANCE.vpMaxYellowBorderPercentage.get();
    }

    public static double vistaFogMultiplier() {
        double configured = vistaFogMultiplier;
        return Double.isFinite(configured) ? configured : VampirismConfig.BALANCE.vrVistaMod.get();
    }

    public static boolean enforceVampireForestFog() {
        return receivedSnapshot && enforceVampireForestFog;
    }

    public static boolean shouldRenderVampireForestFog(boolean localPreference) {
        return localPreference || enforceVampireForestFog();
    }

    public static boolean showFeedingTargetBloodAmount() {
        return showFeedingTargetBloodAmount;
    }

    public static void reset() {
        receivedSnapshot = false;
        maxYellowBorderPercent = -1;
        vistaFogMultiplier = Double.NaN;
        enforceVampireForestFog = false;
        showFeedingTargetBloodAmount = true;
    }
}
