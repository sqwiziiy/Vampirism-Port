package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Freeze action - applies FREEZE effect and temporarily halts hostile mobs.
 * Fabric port of Forge FreezeVampireAction.
 */
public class FreezeVampireAction extends DefaultVampireAction {
    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaFreezeEnabled.get();
    }

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaFreezeCooldown.get() * 20;
    }

    @Override
    protected boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        Player player = vampire.getRepresentingPlayer();
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        List<LivingEntity> entities = level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(10, 5, 10),
                vampire.getNonFriendlySelector(true, false)
        );
        for (LivingEntity entity : entities) {
            if (player.equals(entity)) {
                continue;
            }
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    ModSounds.FREEZE, SoundSource.PLAYERS, 1.0F, 1.0F);
            ModParticles.spawnParticlesServer(level, ParticleTypes.SNOWFLAKE, entity.getX(), entity.getY(), entity.getZ(), 20, 1, 1, 1, 0);
            if (!entity.canFreeze()) {
                continue;
            }
            int duration = getFreezeDuration(vampire);
            entity.addEffect(new MobEffectInstance(ModEffects.FREEZE.get(), duration));
            entity.setSharedFlagOnFire(false);
        }
        return !entities.isEmpty();
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    public FreezeVampireAction() {
        super();
    }

    private int getFreezeDuration(IVampirePlayer player) {
        int duration = Math.max(1, VampirismConfig.BALANCE.vaFreezeDuration.get() * 20);
        if (player.getSkillHandler().isRefinementEquipped(ModRefinements.FREEZE_DURATION.get())) {
            duration *= VampirismConfig.BALANCE.vrFreezeDurationMod.get();
        }
        return Math.max(1, duration);
    }
}
