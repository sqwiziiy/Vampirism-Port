package de.teamlapen.vampirism.mixin.client;

import de.teamlapen.vampirism.entity.player.PlayerStealthHelper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererDisguiseMixin {

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void vampirism$useDisguiseSkin(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
        if (PlayerStealthHelper.hasDisguiseVisual(player)) {
            cir.setReturnValue(DefaultPlayerSkin.getDefaultSkin(player.getUUID()));
        }
    }
}
