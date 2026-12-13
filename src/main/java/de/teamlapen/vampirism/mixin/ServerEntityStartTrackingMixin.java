package de.teamlapen.vampirism.mixin;

import de.teamlapen.lib.entity.EntityEventHandler;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Restores Forge's full sync for custom entities when a server player starts tracking them. */
@Mixin(ServerEntity.class)
public abstract class ServerEntityStartTrackingMixin {
    @Shadow @Final private Entity entity;

    @Inject(method = "sendPairingData(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V", at = @At("TAIL"))
    private void vampirism$sendFullEntitySync(ServerPlayer player, Consumer<Packet<?>> packetConsumer, CallbackInfo ci) {
        // Player components use CCA's recipient-aware owner/public projections.
        // The legacy helper serializes full player components and must not be used here.
        if (!(this.entity instanceof Player)) {
            EntityEventHandler.onStartTracking(player, this.entity);
        }
    }
}
