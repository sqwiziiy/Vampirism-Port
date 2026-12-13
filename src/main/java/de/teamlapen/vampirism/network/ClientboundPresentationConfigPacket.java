package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Server-owned values needed to present selected abilities consistently on the client. */
public record ClientboundPresentationConfigPacket(int bloodVisionDistanceSquared, int swordFinisherThresholdPercent)
        implements IMessage.IClientBoundMessage {
    public static final int SCHEMA_VERSION = 1;
    public static final int BLOOD_VISION_DEFAULT_DISTANCE_SQUARED = 1600;
    public static final int BLOOD_VISION_MIN_DISTANCE_SQUARED = 5;

    /** Installed by client initialization to keep client classes out of dedicated-server loading. */
    public static Consumer<ClientboundPresentationConfigPacket> clientHandler;

    static void encode(@NotNull ClientboundPresentationConfigPacket message, @NotNull FriendlyByteBuf buffer) {
        buffer.writeByte(SCHEMA_VERSION);
        buffer.writeVarInt(message.bloodVisionDistanceSquared());
        buffer.writeVarInt(message.swordFinisherThresholdPercent());
    }

    static @NotNull ClientboundPresentationConfigPacket decode(@NotNull FriendlyByteBuf buffer) {
        int schemaVersion = buffer.readUnsignedByte();
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported presentation config schema: " + schemaVersion);
        }
        return new ClientboundPresentationConfigPacket(buffer.readVarInt(), buffer.readVarInt());
    }

    public boolean isValid() {
        return isValidBloodVisionDistance(bloodVisionDistanceSquared)
                && isValidFinisherPercent(swordFinisherThresholdPercent);
    }

    public static boolean isValidBloodVisionDistance(int distanceSquared) {
        return distanceSquared >= BLOOD_VISION_MIN_DISTANCE_SQUARED;
    }

    public static boolean isValidFinisherPercent(int percent) {
        return percent >= 0 && percent <= 100;
    }

    public static ClientboundPresentationConfigPacket fromServerConfig() {
        int thresholdPercent = (int) (VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get() * 100);
        return new ClientboundPresentationConfigPacket(
                VampirismConfig.BALANCE.vsBloodVisionDistanceSq.get(), thresholdPercent);
    }

    static void handle(@NotNull ClientboundPresentationConfigPacket message) {
        Consumer<ClientboundPresentationConfigPacket> handler = clientHandler;
        if (handler != null) {
            handler.accept(message);
        }
    }
}
