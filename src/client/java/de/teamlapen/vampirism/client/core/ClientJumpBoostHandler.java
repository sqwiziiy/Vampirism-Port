package de.teamlapen.vampirism.client.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Phase 25L: Client-side handler for ensuring Jump Boost effect is applied locally.
 * 
 * This fixes the issue where Jump Boost action is active on the server but the client
 * doesn't have the physics effect, causing no visible jump height change.
 * 
 * Hard-sync approach: Every tick on client, check if JUMP_BOOST action is active
 * and ensure the JUMP status effect is present locally.
 */
@Environment(EnvType.CLIENT)
public class ClientJumpBoostHandler {
    private static final int JUMP_BOOST_AMPLIFIER = 1;
    
    /**
     * Register client-side tick event to hard-sync Jump Boost effect.
     */
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientJumpBoostHandler::onClientTick);
    }
    
    /**
     * Called every client tick. Ensures Jump Boost effect is present when action is active.
     */
    private static void onClientTick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        
        // Get vampire player component
        VampirePlayer.getOpt(player).ifPresent(vampirePlayer -> {
            // Check if Jump Boost action is active (using ResourceLocation)
            ResourceLocation jumpBoostId = new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "jump_boost");
            boolean jumpBoostActive = vampirePlayer.getActionHandler().isActionActive(jumpBoostId);
            
            if (jumpBoostActive) {
                // Action is active - ensure client has the effect
                MobEffectInstance currentEffect = player.getEffect(MobEffects.JUMP);
                
                // Apply or refresh the effect if missing or about to expire
                if (currentEffect == null || currentEffect.getDuration() < 2) {
                    player.addEffect(new MobEffectInstance(
                        MobEffects.JUMP,      // Vanilla jump boost effect
                        5,                     // 5 ticks duration (refreshed every tick)
                        JUMP_BOOST_AMPLIFIER,  // Jump Boost II for roughly 2-block jumps
                        false,                 // Not ambient
                        false,                 // No particles
                        false                  // No icon in HUD
                    ));
                }
            }
        });
    }
}
