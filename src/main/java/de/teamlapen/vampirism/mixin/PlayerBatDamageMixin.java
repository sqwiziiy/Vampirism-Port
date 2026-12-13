package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

@Mixin(Player.class)
public abstract class PlayerBatDamageMixin {

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float vampirism$modifyBatDamage(float amount, DamageSource source) {
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable((Player) (Object) this);
        if (!(vampire instanceof VampirePlayer vampirePlayer)) {
            return amount;
        }

        if (!vampirePlayer.getSpecialAttributes().bat) {
            return amount;
        }

        if (source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return amount;
        }

        return amount * 2.0F;
    }
}
