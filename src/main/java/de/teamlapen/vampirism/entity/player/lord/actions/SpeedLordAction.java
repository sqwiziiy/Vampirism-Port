package de.teamlapen.vampirism.entity.player.lord.actions;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class SpeedLordAction<T extends IFactionPlayer<T>> extends LordRangeEffectAction<T> {

    public SpeedLordAction() {
        super(() -> ModEffects.LORD_SPEED.get());
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.laLordSpeedEnabled.get();
    }

    @Override
    public int getCooldown(@NotNull T player) {
        return super.getCooldown(player) + VampirismConfig.BALANCE.laLordSpeedCooldown.get();
    }

    @Override
    protected int getEffectDuration(@NotNull T player) {
        return VampirismConfig.BALANCE.laLordSpeedDuration.get() * 20;
    }

    @Override
    protected @NotNull Attribute getDebugAttribute() {
        return Attributes.MOVEMENT_SPEED;
    }

    @Override
    protected @NotNull UUID getDebugModifierUuid() {
        return UUID.fromString("efe607d8-db8a-4156-b9d0-6a0640593057");
    }

    @Override
    protected double getDebugModifierValue() {
        return 0.07D;
    }

    @Override
    protected @NotNull String getDebugOperation() {
        return "MULTIPLY_TOTAL";
    }

    @Override
    protected void logApply(@NotNull Player source, @NotNull LivingEntity target) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_speed_modifier_apply player={} value=0.07 operation=MULTIPLY_TOTAL uuid=efe607d8-db8a-4156-b9d0-6a0640593057 target={}",
                    source.getGameProfile().getName(), target.getUUID());
        }
    }
}
