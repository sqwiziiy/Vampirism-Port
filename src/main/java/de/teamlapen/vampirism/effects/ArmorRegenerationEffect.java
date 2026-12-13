package de.teamlapen.vampirism.effects;

import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/** Refreshes the active vampire's natural armor while the recovery effect is present. */
public final class ArmorRegenerationEffect extends VampirismEffect {
    public ArmorRegenerationEffect() {
        super(MobEffectCategory.NEUTRAL, 0xD17642);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        VampirePlayer.getOpt(player)
                .filter(vampire -> vampire.getLevel() > 0)
                .ifPresent(VampirePlayer::requestNaturalArmorUpdate);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 100 == 1;
    }
}
