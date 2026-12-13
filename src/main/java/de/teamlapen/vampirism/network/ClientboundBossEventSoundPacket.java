package de.teamlapen.vampirism.network;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Sends the custom soundtrack key associated with one boss-bar instance to one participant. */
public final class ClientboundBossEventSoundPacket {
    public static final ResourceLocation ID = VampirismPacketIds.BOSS_EVENT_SOUND;

    private ClientboundBossEventSoundPacket() {}

    public static void send(ServerPlayer player, UUID bossEventId, ResourceLocation soundId) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUUID(bossEventId);
        buf.writeResourceLocation(soundId);
        ServerPlayNetworking.send(player, ID, buf);
    }
}
