package de.teamlapen.vampirism.gametest.mixin;

import de.teamlapen.vampirism.gametest.AudioSoundDispatchProbe;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only observation of the mapped 1.20.1 Level.playSound dispatch. */
@Mixin(value = Level.class, remap = false)
public abstract class AudioLevelSoundProbeMixin {
    @Inject(method = "playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
            at = @At("HEAD"), remap = false)
    private void vampirism$observeSound(Player player, double x, double y, double z, SoundEvent sound,
                                        SoundSource source, float volume, float pitch, CallbackInfo ci) {
        if ((Object) this instanceof net.minecraft.server.level.ServerLevel) {
            AudioSoundDispatchProbe.sound(x, y, z, sound, source, volume, pitch);
        }
    }
}
