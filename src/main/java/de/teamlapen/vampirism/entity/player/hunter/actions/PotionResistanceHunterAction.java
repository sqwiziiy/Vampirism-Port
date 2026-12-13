package de.teamlapen.vampirism.entity.player.hunter.actions;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.hunter.DefaultHunterAction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class PotionResistanceHunterAction extends DefaultHunterAction implements ILastingAction<IHunterPlayer> {
    private static final Logger LOGGER = LogManager.getLogger(PotionResistanceHunterAction.class);
    private static final boolean ABILITY_DEBUG = Boolean.getBoolean("vampirism.abilityDebug");
    private static boolean FINAL_AUDIT_LOGGED;

    public static boolean shouldRemove(@NotNull MobEffect effect) {
        return effect == MobEffects.BLINDNESS
                || effect == MobEffects.CONFUSION
                || effect == MobEffects.HUNGER
                || effect == MobEffects.POISON
                || (ModEffects.FREEZE != null && effect == ModEffects.FREEZE.get());
    }

    @Override
    public int getCooldown(IHunterPlayer player) {
        return VampirismConfig.BALANCE.haPotionResistanceCooldown.get();
    }

    @Override
    public int getDuration(IHunterPlayer player) {
        return VampirismConfig.BALANCE.haPotionResistanceDuration.get();
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.haPotionResistanceEnabled.get();
    }

    @Override
    public void onActivatedClient(@NotNull IHunterPlayer player) {
        onUpdate(player);
    }

    @Override
    public void onDeactivated(IHunterPlayer player) {
    }

    @Override
    public void onReActivated(@NotNull IHunterPlayer player) {
        onUpdate(player);
    }

    @Override
    public boolean onUpdate(@NotNull IHunterPlayer player) {
        logHotfix1StartIfNeeded();
        boolean hasSkill = HunterSkills.POTION_RESISTANCE != null
                && player.getSkillHandler().isSkillEnabled(HunterSkills.POTION_RESISTANCE);
        boolean active = player.getActionHandler() != null && player.getActionHandler().isActionActive(this);

        if (player.getRepresentingPlayer().level().isClientSide) {
            abilityDebug("potion_resistance_skip reason=client_side");
            return false;
        }
        if (!active) {
            abilityDebug("potion_resistance_skip reason=not_active");
            return false;
        }
        if (!hasSkill) {
            abilityDebug("potion_resistance_skip reason=no_skill");
            return false;
        }
        if (player.getRepresentingEntity().tickCount % 3 != 0) {
            List<MobEffectInstance> snapshot = List.copyOf(player.getRepresentingEntity().getActiveEffects());
            abilityDebug("potion_resistance_snapshot size={}", snapshot.size());
            List<MobEffect> effectsToRemove = snapshot.stream()
                    .filter(instance -> {
                        ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect());
                        boolean remove = shouldRemove(instance.getEffect());
                        String reason;
                        if (remove) {
                            reason = "in_filter";
                        } else if (instance.getEffect().getCategory() == MobEffectCategory.BENEFICIAL) {
                            reason = "beneficial";
                            abilityDebug("potion_resistance_skip reason=beneficial");
                        } else {
                            reason = "not_in_filter";
                            abilityDebug("potion_resistance_skip reason=not_in_filter");
                        }
                        abilityDebug("potion_resistance_collect effect={} result={} reason={}",
                                effectId, remove ? "remove" : "keep", reason);
                        return remove;
                    })
                    .map(MobEffectInstance::getEffect)
                    .distinct()
                    .toList();

            for (MobEffect effect : effectsToRemove) {
                ResourceLocation effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect);
                boolean removed = player.getRepresentingPlayer().removeEffect(effect);
                abilityDebug("potion_resistance_remove effect={} result={}", effectId, removed);
            }
            abilityDebug("potion_resistance_no_concurrent_modification result=ok");
        }
        return false;
    }

    @Override
    protected boolean activate(@NotNull IHunterPlayer player, ActivationContext context) {
        if (!matchesFaction(player.getFaction())) {
            abilityDebug("potion_resistance_skip reason=wrong_faction");
            abilityDebug("potion_resistance_activate player={} result=fail reason=wrong_faction",
                    player.getRepresentingPlayer().getGameProfile().getName());
            return false;
        }
        onUpdate(player);
        abilityDebug("potion_resistance_activate player={} result=success reason=activated",
                player.getRepresentingPlayer().getGameProfile().getName());
        return true;
    }

    @Override
    public boolean showInSelectAction(Player player) {
        boolean visible = true;
        String reason = isEnabled() ? "enabled" : "disabled";
        abilityDebug("potion_resistance_action_visible player={} visible={} reason={}",
                player.getGameProfile().getName(), visible, reason);
        return visible;
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }

    private static void logHotfix1StartIfNeeded() {
        if (!ABILITY_DEBUG || FINAL_AUDIT_LOGGED) {
            return;
        }
        FINAL_AUDIT_LOGGED = true;
        abilityDebug("potion_resistance_start");
        abilityDebug("potion_resistance_final_audit forgeMode={} effects={} faction={}",
                "lasting",
                "minecraft:blindness,minecraft:nausea,minecraft:hunger,minecraft:poison,vampirism:freeze",
                "hunter");
    }

    private static void abilityDebug(@NotNull String message, Object... args) {
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] " + message, args);
        }
    }
}
