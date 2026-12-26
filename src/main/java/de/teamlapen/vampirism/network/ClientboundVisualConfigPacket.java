package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Optional server-owned visual values that clients need for consistent presentation. */
public record ClientboundVisualConfigPacket(int maxYellowBorderPercent, double vistaFogMultiplier,
                                            boolean enforceVampireForestFog, boolean showFeedingTargetBloodAmount)
        implements IMessage.IClientBoundMessage {
    public static final int SCHEMA_VERSION = 1;
    public static final int MIN_PERCENT = 0;
    public static final int MAX_PERCENT = 100;
    public static final double MIN_VISTA_MULTIPLIER = 0.0;
    public static final double MAX_VISTA_MULTIPLIER = 10.0;

    /** Preserve the original schema-1 constructor and the pre-option HUD default. */
    public ClientboundVisualConfigPacket(int percent, double multiplier, boolean enforceFog) {
        this(percent, multiplier, enforceFog, true);
    }

    /** Installed by client initialization to keep client classes out of dedicated-server loading. */
    public static Consumer<ClientboundVisualConfigPacket> clientHandler;

    static void encode(@NotNull ClientboundVisualConfigPacket message, @NotNull FriendlyByteBuf buffer) {
        buffer.writeByte(SCHEMA_VERSION);
        buffer.writeVarInt(message.maxYellowBorderPercent());
        buffer.writeDouble(message.vistaFogMultiplier());
        buffer.writeBoolean(message.enforceVampireForestFog());
        // Schema 1's fixed prefix stays byte-identical with defaults. Each payload has
        // its own buffer, and older clients ignore this optional trailing byte.
        if (!message.showFeedingTargetBloodAmount()) buffer.writeByte(0);
    }

    static @NotNull ClientboundVisualConfigPacket decode(@NotNull FriendlyByteBuf buffer) {
        int schemaVersion = buffer.readUnsignedByte();
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported visual config schema: " + schemaVersion);
        }
        int percent = buffer.readVarInt();
        double multiplier = buffer.readDouble();
        boolean enforceFog = buffer.readBoolean();
        boolean showAmount = true;
        if (buffer.isReadable()) {
            if (buffer.readableBytes() != 1) throw new IllegalArgumentException("Invalid visual config extension length");
            int value = buffer.readUnsignedByte();
            if (value > 1) throw new IllegalArgumentException("Invalid target blood HUD flag");
            showAmount = value != 0;
        }
        return new ClientboundVisualConfigPacket(percent, multiplier, enforceFog, showAmount);
    }

    public boolean isValid() {
        return maxYellowBorderPercent >= MIN_PERCENT && maxYellowBorderPercent <= MAX_PERCENT
                && Double.isFinite(vistaFogMultiplier)
                && vistaFogMultiplier >= MIN_VISTA_MULTIPLIER && vistaFogMultiplier <= MAX_VISTA_MULTIPLIER;
    }

    public static ClientboundVisualConfigPacket fromServerConfig() {
        return new ClientboundVisualConfigPacket(VampirismConfig.BALANCE.vpMaxYellowBorderPercentage.get(),
                VampirismConfig.BALANCE.vrVistaMod.get(), VampirismConfig.SERVER.enforceRenderForestFog.get(),
                VampirismConfig.SERVER.showFeedingTargetBloodAmount.get());
    }

    static void handle(@NotNull ClientboundVisualConfigPacket message) {
        Consumer<ClientboundVisualConfigPacket> handler = clientHandler;
        if (handler != null) handler.accept(message);
    }
}
