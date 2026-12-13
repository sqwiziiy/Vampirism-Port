package de.teamlapen.vampirism.effects;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sanguinare Vampiris disease effect — infects non-vampires over time.
 * Fabric port of Forge SanguinareEffect.
 *
 */
public class SanguinareEffect extends VampirismEffect {
    private static final boolean SANGUINARE_DEBUG = Boolean.getBoolean("vampirism.sanguinareDebug");
    private static final Set<UUID> CONVERSION_WARNED_ONCE = ConcurrentHashMap.newKeySet();

    /**
     * @param player whether to use the player effect duration or the mob duration
     */
    public static void addRandom(@NotNull LivingEntity entity, boolean player) {
        addRandom(entity, player, false);
    }

    public static void addRandom(@NotNull LivingEntity entity, boolean player, boolean fasterInfection) {
        if (!player && entity instanceof PathfinderMob mob) {
            if (!canAttemptMobConversion(mob)) {
                if (SANGUINARE_DEBUG) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM SANGUINARE DEBUG] skipped addRandom target={} reason=invalid_target",
                            entity.getType());
                }
                return;
            }
        }
        if (entity.hasEffect(ModEffects.SANGUINARE.get())) {
            if (SANGUINARE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM SANGUINARE DEBUG] skipped addRandom target={} reason=already_infected",
                        entity.getType());
            }
            return;
        }
        int avgDuration = 20 * (player
                ? VampirismConfig.BALANCE.vpSanguinareAverageDuration.get()
                : BalanceMobProps.mobProps.SANGUINARE_AVG_DURATION);
        if (fasterInfection) {
            avgDuration /= 2;
        }
        int duration = (int) ((entity.getRandom().nextFloat() + 0.5F) * avgDuration);
        entity.addEffect(new MobEffectInstance(ModEffects.SANGUINARE.get(), duration, 0, false, true));
    }

    public SanguinareEffect(@NotNull MobEffectCategory effectType, int potionColor) {
        super(effectType, potionColor);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, "22663B89-116E-49DC-9B6B-9971489B5BE5",
                2.0D, AttributeModifier.Operation.ADDITION);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        MobEffectInstance active = entity.getEffect(this);
        if (active != null && active.getDuration() <= 2 && entity instanceof PathfinderMob mob) {
            if (!canAttemptMobConversion(mob)) {
                entity.removeEffect(this);
                if (SANGUINARE_DEBUG) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM SANGUINARE DEBUG] conversion skipped target={} reason=invalid_target",
                            entity.getType());
                }
                return;
            }

            VampirismAPI.getExtendedCreatureVampirism(mob).ifPresent(creature -> {
                if (creature.makeVampire() == null) {
                    if (CONVERSION_WARNED_ONCE.add(entity.getUUID())) {
                        VampirismModFabric.LOGGER.warn("Sanguinare conversion failed once for {} ({})",
                                entity.getName().getString(), entity.getType());
                    } else if (SANGUINARE_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM SANGUINARE DEBUG] repeated conversion failure suppressed entity={} type={}",
                                entity.getUUID(), entity.getType());
                    }
                }
                entity.removeEffect(this);
            });
            return;
        }
        if (entity instanceof Player player && active != null && active.getDuration() <= 2) {
            VampirismAPI.getVampirePlayer(player)
                    .filter(VampirePlayer.class::isInstance)
                    .map(VampirePlayer.class::cast)
                    .ifPresent(VampirePlayer::onSanguinareFinished);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration <= 2;
    }

    private static boolean canAttemptMobConversion(@NotNull PathfinderMob mob) {
        if (!mob.isAlive() || mob.isRemoved()) {
            return false;
        }
        if (mob instanceof IVampire || mob instanceof IConvertedCreature<?>) {
            return false;
        }
        return VampirismAPI.getExtendedCreatureVampirism(mob)
                .map(creature -> creature.canBecomeVampire() && !creature.hasPoisonousBlood())
                .orElse(false);
    }
}
