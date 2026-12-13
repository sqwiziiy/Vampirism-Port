package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.effects.VampirismPoisonEffect;
import de.teamlapen.vampirism.effects.VampirismPotion;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.ThreadLocal;

@Mixin(PotionItem.class)
public abstract class PotionItemHunterPotionMixin {

    @Unique
    private static final ThreadLocal<Boolean> vampirism$applyDeadlyPoisonAfterConsume =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(
            method = "finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD")
    )
    private void vampirism$captureDeadlyPoisonEligibility(ItemStack stack, Level level, LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        boolean shouldApplyDeadlyPoison = !level.isClientSide
                && !Helper.isHunter(entity)
                && VampirismPotion.isHunterPotion(stack, true)
                .filter(VampirismPotion::hasBeneficialEffect)
                .isPresent();
        vampirism$applyDeadlyPoisonAfterConsume.set(shouldApplyDeadlyPoison);
    }

    @Inject(
            method = "finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("TAIL")
    )
    private void vampirism$applyDeadlyPoisonToNonHunters(ItemStack stack, Level level, LivingEntity entity, CallbackInfoReturnable<ItemStack> cir) {
        boolean shouldApplyDeadlyPoison = vampirism$applyDeadlyPoisonAfterConsume.get();
        vampirism$applyDeadlyPoisonAfterConsume.remove();
        if (!shouldApplyDeadlyPoison) {
            return;
        }
        entity.addEffect(new MobEffectInstance(
                ModEffects.POISON.get(),
                Integer.MAX_VALUE,
                VampirismPoisonEffect.DEADLY_AMPLIFIER
        ));
    }
}
