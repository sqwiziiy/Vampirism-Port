package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.blocks.CoffinSleepPlacement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerCoffinTravelMixin {
    /**
     * Vanilla sleeping clears input but still applies gravity in travel. The
     * coffin's tick-end anchor correction then erases the displacement without
     * erasing the fictitious descent. Prevent that movement, not its sound.
     */
    @Inject(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void vampirism$suspendOccupiedCoffinTravel(Vec3 movement, CallbackInfo ci) {
        if (CoffinSleepPlacement.suspendOrdinaryTravel((Player) (Object) this)) ci.cancel();
    }
}
