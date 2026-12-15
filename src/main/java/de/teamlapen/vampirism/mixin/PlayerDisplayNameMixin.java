package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.FactionDisplayFormatter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerDisplayNameMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void vampirism$formatDisplayName(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(FactionDisplayFormatter.formatChatName((Player) (Object) this, cir.getReturnValue()));
    }
}
