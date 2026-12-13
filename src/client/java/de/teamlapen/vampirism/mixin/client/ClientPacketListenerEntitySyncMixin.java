package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.lib.network.ClientboundUpdateEntityPacketHandler;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies a start-tracking sync that arrived before vanilla inserted the paired entity. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerEntitySyncMixin {
    @Inject(method = "handleAddEntity(Lnet/minecraft/network/protocol/game/ClientboundAddEntityPacket;)V", at = @At("TAIL"))
    private void vampirism$applyDeferredEntitySync(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        ClientboundUpdateEntityPacketHandler.onEntityAdded(packet.getId());
    }
}
