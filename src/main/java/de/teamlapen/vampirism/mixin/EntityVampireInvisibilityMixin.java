package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A player action is an independent source of invisibility, not a potion or a shared flag writer. */
@Mixin(Entity.class)
public abstract class EntityVampireInvisibilityMixin {
    @Inject(method = "isInvisible()Z", at = @At("RETURN"), cancellable = true)
    private void vampirism$includeActiveCloak(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof Player player
                && PlayerStealthHelper.isVampireInvisible(player)) {
            cir.setReturnValue(true);
        }
    }
}
