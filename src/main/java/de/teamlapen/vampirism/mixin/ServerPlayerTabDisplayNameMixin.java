package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.player.FactionDisplayFormatter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTabDisplayNameMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void vampirism$formatTabDisplayName(CallbackInfoReturnable<Component> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        Component formatted = FactionDisplayFormatter.formatTabName(player, cir.getReturnValue());
        if (formatted != null) {
            cir.setReturnValue(formatted);
        }
    }
}
