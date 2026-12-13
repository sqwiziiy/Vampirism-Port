package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Vampire jump boost action - increases jump height.
 *
 * Phase 25J: Fixed client-side rubberbanding by using vanilla JUMP_BOOST effect
 * instead of custom velocity manipulation in mixin.
 */
public class JumpBoostAction extends DefaultVampireAction implements ILastingAction<IVampirePlayer> {
    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaJumpBoostEnabled.get();
    }

    @Override
    protected boolean activate(IVampirePlayer player, ActivationContext context) {
        applyEffect(player);
        return true;
    }

    @Override
    public int getDuration(IVampirePlayer player) {
        return Mth.clamp(VampirismConfig.BALANCE.vaJumpBoostDuration.get(), 10, Integer.MAX_VALUE / 20 - 1) * 20;
    }
    
    private void applyEffect(IVampirePlayer vampire) {
        int amplifier = VampirismConfig.BALANCE.vsJumpBoost.get();
        ((VampirePlayer) vampire).getSpecialAttributes().setJumpBoost(Math.max(0, amplifier + 1));
        if (amplifier < 0) {
            removePotionEffect(vampire, MobEffects.JUMP);
            return;
        }

        // Vanilla Jump Boost uses the same +0.1 vertical impulse per amplifier level as Forge's jump hook.
        // Keep the effect short and refresh it while active so server effect packets remain authoritative.
        addEffectInstance(vampire, new MobEffectInstance(
                MobEffects.JUMP, 3, amplifier, false, false, false));
    }

    @Override
    public void onActivatedClient(IVampirePlayer player) {
        // The server sends the authoritative potion effect and configured special attribute.
        // Do not synthesize a client default: a serverconfig override may differ from client defaults.
    }

    @Override
    public void onDeactivated(IVampirePlayer player) {
        removePotionEffect(player, MobEffects.JUMP);
        ((VampirePlayer) player).getSpecialAttributes().setJumpBoost(0);
    }

    @Override
    public void onReActivated(IVampirePlayer player) {
        applyEffect(player);
    }

    @Override
    public boolean onUpdate(IVampirePlayer player) {
        // Refresh the effect every tick to maintain it while action is active
        applyEffect(player);
        return false;
    }

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaJumpBoostCooldown.get() * 20 + 1;
    }
}
