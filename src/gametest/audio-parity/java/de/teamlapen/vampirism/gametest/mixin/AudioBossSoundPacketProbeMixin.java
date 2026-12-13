package de.teamlapen.vampirism.gametest.mixin;

import de.teamlapen.vampirism.gametest.AudioSoundDispatchProbe;
import de.teamlapen.vampirism.network.ClientboundBossEventSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Observes the production targeted packet helper without changing its dispatch. */
@Mixin(value = ClientboundBossEventSoundPacket.class, remap = false)
public abstract class AudioBossSoundPacketProbeMixin {
    @Inject(
            method = "send(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;Lnet/minecraft/resources/ResourceLocation;)V",
            at = @At("HEAD"), remap = false
    )
    private static void vampirism$recordBossSoundPacket(ServerPlayer player, UUID bossEventId,
                                                        ResourceLocation soundId, CallbackInfo ci) {
        AudioSoundDispatchProbe.bossSoundPacket(player, bossEventId, soundId);
    }
}
