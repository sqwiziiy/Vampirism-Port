package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.util.ArmorDamageHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
public abstract class PlayerArmorDamageMixin {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float vampirism$modifyArmorDamage(float amount, DamageSource source) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide) {
            return amount;
        }
        return ArmorDamageHandler.modifyPlayerDamage(player, source, amount);
    }
}
