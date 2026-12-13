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

public class AttackSpeedLordAction<T extends IFactionPlayer<T>> extends LordRangeEffectAction<T> {

    public AttackSpeedLordAction() {
        super(() -> ModEffects.LORD_ATTACK_SPEED.get());
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.laLordAttackSpeedEnabled.get();
    }

    @Override
    public int getCooldown(@NotNull T player) {
        return super.getCooldown(player) + VampirismConfig.BALANCE.laLordAttackSpeedCooldown.get();
    }

    @Override
    protected int getEffectDuration(@NotNull T player) {
        return VampirismConfig.BALANCE.laLordAttackSpeedDuration.get() * 20;
    }

    @Override
    protected @NotNull Attribute getDebugAttribute() {
        return Attributes.ATTACK_SPEED;
    }

    @Override
    protected @NotNull UUID getDebugModifierUuid() {
        return UUID.fromString("a2ca9534-3baf-404f-b159-bc835bf963e6");
    }

    @Override
    protected double getDebugModifierValue() {
        return 0.05D;
    }

    @Override
    protected @NotNull String getDebugOperation() {
        return "MULTIPLY_TOTAL";
    }

    @Override
    protected void logApply(@NotNull Player source, @NotNull LivingEntity target) {
        if (Boolean.getBoolean("vampirism.skillDebug")) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_attack_speed_modifier_apply player={} value=0.05 operation=MULTIPLY_TOTAL uuid=a2ca9534-3baf-404f-b159-bc835bf963e6 target={}",
                    source.getGameProfile().getName(), target.getUUID());
        }
    }
}
