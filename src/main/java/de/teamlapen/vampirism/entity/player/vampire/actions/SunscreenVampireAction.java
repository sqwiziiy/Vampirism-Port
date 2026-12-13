package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModRefinements;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Sunscreen action - applies SUNSCREEN effect to prevent sun damage.
 * Fabric port of Forge SunscreenVampireAction.
 */
public class SunscreenVampireAction extends DefaultVampireAction implements ILastingAction<IVampirePlayer> {

    public SunscreenVampireAction() {
        super();
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaSunscreenEnabled.get();
    }

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaSunscreenCooldown.get() * 20;
    }

    @Override
    public int getDuration(IVampirePlayer player) {
        int duration = VampirismConfig.BALANCE.vaSunscreenDuration.get() * 20;
        var sunscreen = ModRefinements.SUN_SCREEN == null ? null : ModRefinements.SUN_SCREEN.get();
        if (sunscreen != null && player.getSkillHandler().isRefinementEquipped(sunscreen)) {
            duration = (int) (duration * VampirismConfig.BALANCE.vrSunscreenDurationMod.get());
        }
        return duration;
    }

    @Override
    protected boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        applyEffect(vampire);
        return true;
    }

    @Override
    public void onActivatedClient(@NotNull IVampirePlayer vampire) {
        // Client-side effects deferred to Phase 10
    }

    @Override
    public void onDeactivated(@NotNull IVampirePlayer vampire) {
        removePotionEffect(vampire, ModEffects.SUNSCREEN.get());
    }

    @Override
    public void onReActivated(@NotNull IVampirePlayer vampire) {
    }

    @Override
    public boolean onUpdate(@NotNull IVampirePlayer vampire) {
        if (!vampire.isRemote() && vampire.getRepresentingPlayer().tickCount % 20 == 0) {
            applyEffect(vampire);
        }
        return false; // Continue action
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }

    protected void applyEffect(@NotNull IVampirePlayer vampire) {
        addEffectInstance(vampire, new MobEffectInstance(ModEffects.SUNSCREEN.get(), 22, 3, false, false));
    }
}
