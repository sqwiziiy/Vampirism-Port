package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.client.audio.MotherBossMusicClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.sounds.Music;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;

@Mixin(Minecraft.class)
public abstract class MotherBossMusicMixin {
    @Shadow @Final public Gui gui;

    @Inject(
            method = "getSituationalMusic()Lnet/minecraft/sounds/Music;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"),
            cancellable = true
    )
    private void vampirism$selectMotherBossMusic(CallbackInfoReturnable<Music> cir) {
        Map<UUID, LerpingBossEvent> events = ((BossHealthOverlayAccessor) gui.getBossOverlay()).vampirism$getEvents();
        Music music = MotherBossMusicClient.selectActiveMusic(events);
        if (music != null) {
            cir.setReturnValue(music);
        }
    }
}
