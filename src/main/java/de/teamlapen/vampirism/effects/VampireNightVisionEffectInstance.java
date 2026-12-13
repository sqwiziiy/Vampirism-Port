package de.teamlapen.vampirism.effects;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.jetbrains.annotations.NotNull;

/**
 * Local, hidden night vision effect used by vampire vision.
 *
 * <p>Forge swaps vanilla night vision for a custom hidden instance. Fabric does
 * not need the global potion replacement for the vampire vision path, so this
 * bounded instance keeps the effect invisible and particle-free.
 */
public class VampireNightVisionEffectInstance extends MobEffectInstance {

    public VampireNightVisionEffectInstance() {
        super(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, false);
    }

    @Override
    public @NotNull String getDescriptionId() {
        return "effect.vampirism.night_vision";
    }
}
