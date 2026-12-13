package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerDisplayNameMixin {
    @Unique
    private static final Logger LOGGER = LogManager.getLogger(PlayerDisplayNameMixin.class);
    @Unique
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void vampirism$formatDisplayName(CallbackInfoReturnable<Component> cir) {
        if (!VampirismConfig.SERVER.factionColorInChat.get()) {
            return;
        }
        Player player = (Player) (Object) this;
        FactionPlayerHandler.getOpt(player).ifPresent(handler ->
                handler.getCurrentFactionPlayer().ifPresent(factionPlayer -> {
                    IFaction<?> disguisedAs = factionPlayer.getDisguisedAs();
                    if (disguisedAs == null) {
                        return;
                    }
                    MutableComponent displayName;
                    if (handler.getLordLevel() > 0 && VampirismConfig.SERVER.lordPrefixInChat.get() && handler.getLordTitle() != null) {
                        displayName = Component.literal("[").append(handler.getLordTitle().copy()).append("] ").append(cir.getReturnValue().copy());
                    } else {
                        displayName = cir.getReturnValue().copy();
                    }
                    if (LORD_DEBUG) {
                        LOGGER.info("[VAMPIRISM LORD DEBUG] name format player={} faction={} lordLevel={} title={} result={}",
                                player.getGameProfile().getName(),
                                disguisedAs.getID(),
                                handler.getLordLevel(),
                                handler.getLordTitle() != null ? handler.getLordTitle().getString() : "none",
                                displayName.getString());
                    }
                    cir.setReturnValue(displayName.withStyle(style -> style.withColor(disguisedAs.getChatColor())));
                }));
    }
}
