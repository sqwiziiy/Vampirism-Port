package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.player.skills.SkillNode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Phase 21V: Packet to synchronize skill tree structure from server to client.
 * Sent when player logs in or when skill tree is reloaded.
 */
public record ClientboundSkillTreePacket(Map<ResourceLocation, SkillNode.Builder> nodes,
                                         boolean unlockAllSkillsAtMaxLevel) implements IMessage.IClientBoundMessage {
    
    /** Set by client init to avoid direct Minecraft.getInstance() reference in common code. */
    public static java.util.function.Consumer<ClientboundSkillTreePacket> clientHandler;
    
    static void encode(@NotNull ClientboundSkillTreePacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.nodes.size());
        for (Map.Entry<ResourceLocation, SkillNode.Builder> e : msg.nodes.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            e.getValue().writeTo(buf);
        }
        buf.writeBoolean(msg.unlockAllSkillsAtMaxLevel);
    }

    static @NotNull ClientboundSkillTreePacket decode(@NotNull FriendlyByteBuf buf) {
        HashMap<ResourceLocation, SkillNode.Builder> nodes = new HashMap<>();
        int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            nodes.put(buf.readResourceLocation(), SkillNode.Builder.readFrom(buf));
        }
        return new ClientboundSkillTreePacket(nodes, buf.readBoolean());
    }

    static void handle(@NotNull ClientboundSkillTreePacket msg) {
        // Phase 21V: Delegate to client-side handler set by VampirismModFabricClient
        if (clientHandler != null) {
            clientHandler.accept(msg);
        }
    }
}
