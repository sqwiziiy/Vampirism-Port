package de.teamlapen.vampirism.entity.player;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

/** Versioned envelope for player-component network snapshots. Persistence NBT stays unwrapped. */
public final class PlayerComponentSyncPayload {
    public static final String SCHEMA_KEY = "vampirism_sync_schema";
    public static final String KIND_KEY = "vampirism_sync_kind";
    public static final String DATA_KEY = "vampirism_sync_data";
    public static final int SCHEMA = 1;

    private PlayerComponentSyncPayload() {
    }

    public static CompoundTag envelope(String kind, CompoundTag data) {
        CompoundTag packet = new CompoundTag();
        packet.putInt(SCHEMA_KEY, SCHEMA);
        packet.putString(KIND_KEY, kind);
        packet.put(DATA_KEY, data.copy());
        return packet;
    }

    public static void write(FriendlyByteBuf buffer, String kind, CompoundTag data) {
        buffer.writeNbt(envelope(kind, data));
    }

    @Nullable
    public static CompoundTag read(FriendlyByteBuf buffer, String expectedKind) {
        CompoundTag packet = buffer.readNbt();
        if (packet == null || packet.getInt(SCHEMA_KEY) != SCHEMA || !expectedKind.equals(packet.getString(KIND_KEY))) {
            return null;
        }
        return packet.contains(DATA_KEY, 10) ? packet.getCompound(DATA_KEY) : null;
    }

    @Nullable
    public static Decoded readAny(FriendlyByteBuf buffer) {
        CompoundTag packet = buffer.readNbt();
        if (packet == null || packet.getInt(SCHEMA_KEY) != SCHEMA || !packet.contains(DATA_KEY, 10)) {
            return null;
        }
        return new Decoded(packet.getString(KIND_KEY), packet.getCompound(DATA_KEY));
    }

    public record Decoded(String kind, CompoundTag data) {
    }
}
