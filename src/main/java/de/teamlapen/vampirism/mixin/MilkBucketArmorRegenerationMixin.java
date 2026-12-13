package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.MilkBucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;

@Mixin(MilkBucketItem.class)
public abstract class MilkBucketArmorRegenerationMixin {

    @Redirect(
            method = "finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;removeAllEffects()Z")
    )
    private boolean vampirism$removeMilkCurableEffects(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return false;
        }

        MobEffect armorRegeneration = ModEffects.ARMOR_REGENERATION.get();
        MobEffect neonatal = ModEffects.NEONATAL.get();
        MobEffect disguiseAsVampire = ModEffects.DISGUISE_AS_VAMPIRE.get();
        boolean removedAny = false;
        List<MobEffectInstance> activeEffects = new ArrayList<>(entity.getActiveEffects());
        for (MobEffectInstance instance : activeEffects) {
            MobEffect effect = instance.getEffect();
            boolean sanguinareBlocked = effect == ModEffects.SANGUINARE.get()
                    && !VampirismConfig.BALANCE.canCancelSanguinare.get();
            if (effect != armorRegeneration && effect != neonatal && effect != disguiseAsVampire
                    && !sanguinareBlocked && entity.getEffect(effect) == instance) {
                removedAny |= entity.removeEffect(effect);
            }
        }
        return removedAny;
    }
}
