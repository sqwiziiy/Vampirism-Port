package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Optional server-owned visual values that clients need for consistent presentation. */
public record ClientboundVisualConfigPacket(int maxYellowBorderPercent, double vistaFogMultiplier,
                                            boolean enforceVampireForestFog)
        implements IMessage.IClientBoundMessage {
    public static final int SCHEMA_VERSION = 1;
    public static final int MIN_PERCENT = 0;
    public static final int MAX_PERCENT = 100;
    public static final double MIN_VISTA_MULTIPLIER = 0.0;
    public static final double MAX_VISTA_MULTIPLIER = 10.0;

    /** Installed by client initialization to keep client classes out of dedicated-server loading. */
    public static Consumer<ClientboundVisualConfigPacket> clientHandler;

    static void encode(@NotNull ClientboundVisualConfigPacket message, @NotNull FriendlyByteBuf buffer) {
        buffer.writeByte(SCHEMA_VERSION);
        buffer.writeVarInt(message.maxYellowBorderPercent());
        buffer.writeDouble(message.vistaFogMultiplier());
        buffer.writeBoolean(message.enforceVampireForestFog());
    }

    static @NotNull ClientboundVisualConfigPacket decode(@NotNull FriendlyByteBuf buffer) {
        int schemaVersion = buffer.readUnsignedByte();
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported visual config schema: " + schemaVersion);
        }
        return new ClientboundVisualConfigPacket(buffer.readVarInt(), buffer.readDouble(), buffer.readBoolean());
    }

    public boolean isValid() {
        return maxYellowBorderPercent >= MIN_PERCENT && maxYellowBorderPercent <= MAX_PERCENT
                && Double.isFinite(vistaFogMultiplier)
                && vistaFogMultiplier >= MIN_VISTA_MULTIPLIER && vistaFogMultiplier <= MAX_VISTA_MULTIPLIER;
    }

    public static ClientboundVisualConfigPacket fromServerConfig() {
        return new ClientboundVisualConfigPacket(VampirismConfig.BALANCE.vpMaxYellowBorderPercentage.get(),
                VampirismConfig.BALANCE.vrVistaMod.get(), VampirismConfig.SERVER.enforceRenderForestFog.get());
    }

    static void handle(@NotNull ClientboundVisualConfigPacket message) {
        Consumer<ClientboundVisualConfigPacket> handler = clientHandler;
        if (handler != null) handler.accept(message);
    }
}
