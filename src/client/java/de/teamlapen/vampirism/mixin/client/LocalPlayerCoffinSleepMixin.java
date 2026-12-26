package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.client.renderer.LocalCoffinSleepAlignment;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerCoffinSleepMixin {
    /**
     * Restore the original Forge end-of-player-tick behavior on the owner client.
     * In 1.20.1 this point is after Player.updatePlayerPose() but before
     * LocalPlayer.sendPosition() can report an erroneously predicted position.
     */
    @Inject(method = "tick()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V",
            shift = At.Shift.AFTER))
    private void vampirism$restoreLocalCoffinSleep(CallbackInfo ci) {
        LocalCoffinSleepAlignment.restore((LocalPlayer) (Object) this);
    }
}
