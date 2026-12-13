package de.teamlapen.vampirism.effects;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Base class for Vampirism's custom MobEffects.
 * Fabric port of Forge VampirismEffect.
 *
 * <p>The ARMOR_REGENERATION tick behavior (VampirePlayer.requestNaturalArmorUpdate)
 * is deferred: VampirePlayer.getOpt() is not yet available in the Fabric port.
 * The effect itself is fully registered and its category/color/attributes are preserved.
 */
public class VampirismEffect extends MobEffect {

    public VampirismEffect(@NotNull MobEffectCategory effectType, int potionColor) {
        super(effectType, potionColor);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        // Subclasses override. Default is no-op (matches vanilla MobEffect base).
        // ARMOR_REGENERATION tick: TODO Phase 7+ — needs VampirePlayer.getOpt().
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return false;
    }
}
