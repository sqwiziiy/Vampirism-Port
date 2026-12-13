package de.teamlapen.vampirism.entity.player.lord.actions;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.DefaultAction;
import de.teamlapen.vampirism.api.entity.effect.EffectInstanceWithSource;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public abstract class LordRangeEffectAction<T extends IFactionPlayer<T>> extends DefaultAction<T> {

    private static final Set<String> AVAILABILITY_LOGGED = ConcurrentHashMap.newKeySet();

    private final Supplier<? extends MobEffect> effect;

    protected LordRangeEffectAction(@NotNull Supplier<? extends MobEffect> effect) {
        this.effect = effect;
    }

    @Override
    public boolean canBeUsedBy(T player) {
        if (Boolean.getBoolean("vampirism.skillDebug") && AVAILABILITY_LOGGED.add(player.getRepresentingPlayer().getUUID() + ":" + RegUtil.id(this))) {
            boolean lord = FactionPlayerHandler.getOpt(player.getRepresentingPlayer()).map(FactionPlayerHandler::getLordLevel).orElse(0) > 0;
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_available player={} action={} unlocked=<handler> lord={} result=true",
                    player.getRepresentingPlayer().getGameProfile().getName(), RegUtil.id(this), lord);
        }
        return true;
    }

    @Override
    protected boolean activate(@NotNull T factionPlayer, ActivationContext context) {
        Player player = factionPlayer.getRepresentingPlayer();
        String actionId = RegUtil.id(this).toString();
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_activate player={} action={} result=pending reason=scan_targets",
                    player.getGameProfile().getName(), RegUtil.id(this));
        }
        int lordLevel = FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0);
        List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.blockPosition()).inflate(10, 10, 10),
                entity -> factionPlayer.getFaction() == VampirismAPI.factionRegistry().getFaction(entity));
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            if (actionId.endsWith("lord_speed")) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_speed_target_audit forgeTarget=aura fabricTarget=aura");
            } else if (actionId.endsWith("lord_attack_speed")) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_attack_speed_target_audit forgeTarget=aura fabricTarget=aura");
            }
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_target_scan action={} count={} range=10", actionId, entities.size());
        }
        int applied = 0;
        for (LivingEntity entity : entities) {
            if (entity instanceof Player otherPlayer
                    && FactionPlayerHandler.getOpt(otherPlayer).map(FactionPlayerHandler::getLordLevel).filter(level -> level >= lordLevel).isPresent()) {
                logSkip(player, entity, "same_or_higher_lord_player");
                continue;
            }
            double before = getAttributeValue(entity);
            logAttribute(player, entity, "lord_attribute_before", before);
            MobEffectInstance instance = new MobEffectInstance(effect.get(), getEffectDuration(factionPlayer), getEffectAmplifier(factionPlayer));
            ((EffectInstanceWithSource) instance).setSource(RegUtil.id(this));
            entity.addEffect(instance);
            applied++;
            if (Boolean.getBoolean("vampirism.skillDebug")) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_target_apply action={} target={} type={} effect={} duration={} amplifier={}",
                        actionId,
                        entity.getUUID(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                        BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect()),
                        instance.getDuration(),
                        instance.getAmplifier());
                if (entity.getUUID().equals(player.getUUID())) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_self_apply action={} player={} effect={} duration={} amplifier={}",
                            actionId,
                            player.getGameProfile().getName(),
                            BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect()),
                            instance.getDuration(),
                            instance.getAmplifier());
                }
            }
            logEffectApply(player, entity, instance);
            logApply(player, entity);
            double after = getAttributeValue(entity);
            logAttribute(player, entity, "lord_attribute_after", after);
            logModifierApply(player, entity);
        }
        if (Boolean.getBoolean("vampirism.skillDebug") && applied == 0) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_no_targets action={} reason={}",
                    actionId, entities.isEmpty() ? "no_same_faction_targets" : "no_eligible_targets_forge_skip");
        }
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            boolean success = !entities.isEmpty();
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_activate player={} action={} result={} reason={} scanned={} applied={}",
                    player.getGameProfile().getName(), RegUtil.id(this), success ? "success" : "fail",
                    applied > 0 ? "effect_applied" : (entities.isEmpty() ? "no_same_faction_targets" : "no_eligible_targets_forge_skip"),
                    entities.size(), applied);
        }
        return !entities.isEmpty();
    }

    @Override
    public int getCooldown(@NotNull T player) {
        return getEffectDuration(player);
    }

    @Override
    public @NotNull Optional<IPlayableFaction<?>> getFaction() {
        return Optional.empty();
    }

    protected abstract int getEffectDuration(@NotNull T player);

    protected int getEffectAmplifier(@NotNull T player) {
        return 0;
    }

    protected abstract @NotNull Attribute getDebugAttribute();

    protected abstract @NotNull UUID getDebugModifierUuid();

    protected abstract double getDebugModifierValue();

    protected abstract @NotNull String getDebugOperation();

    protected abstract void logApply(@NotNull Player source, @NotNull LivingEntity target);

    private double getAttributeValue(@NotNull LivingEntity entity) {
        AttributeInstance attribute = entity.getAttribute(getDebugAttribute());
        return attribute == null ? Double.NaN : attribute.getValue();
    }

    private void logSkip(@NotNull Player source, @NotNull LivingEntity target, @NotNull String reason) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_activate player={} action={} result=skip reason={} target={}",
                    source.getGameProfile().getName(), RegUtil.id(this), reason, target.getUUID());
        }
    }

    private void logEffectApply(@NotNull Player source, @NotNull LivingEntity target, @NotNull MobEffectInstance instance) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_effect_apply player={} target={} effect={} duration={} amplifier={}",
                    source.getGameProfile().getName(), target.getUUID(), BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect()),
                    instance.getDuration(), instance.getAmplifier());
        }
    }

    private void logAttribute(@NotNull Player source, @NotNull LivingEntity target, @NotNull String key, double value) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] {} player={} target={} attribute={} value={}",
                    key, source.getGameProfile().getName(), target.getUUID(), BuiltInRegistries.ATTRIBUTE.getKey(getDebugAttribute()), value);
        }
    }

    private void logModifierApply(@NotNull Player source, @NotNull LivingEntity target) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            AttributeInstance attribute = target.getAttribute(getDebugAttribute());
            boolean hasModifier = attribute != null && attribute.getModifier(getDebugModifierUuid()) != null;
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_modifier_duplicate_guard player={} attribute={} result={}",
                    source.getGameProfile().getName(), BuiltInRegistries.ATTRIBUTE.getKey(getDebugAttribute()),
                    hasModifier ? "applied" : "skipped");
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_modifier_apply player={} target={} attribute={} uuid={} value={} operation={}",
                    source.getGameProfile().getName(), target.getUUID(), BuiltInRegistries.ATTRIBUTE.getKey(getDebugAttribute()),
                    getDebugModifierUuid(), getDebugModifierValue(), getDebugOperation());
        }
    }
}
