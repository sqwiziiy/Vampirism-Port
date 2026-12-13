package de.teamlapen.vampirism.client.core;

import com.mojang.blaze3d.platform.InputConstants;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import de.teamlapen.vampirism.network.ServerboundSimpleInputPacket;
import de.teamlapen.vampirism.network.ServerboundStartFeedingPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-side key bindings for Vampirism.
 *
 * <p>Phase 11B: Bite (SUCK) key — registered as 'V', triggers
 * {@link ServerboundStartFeedingPacket} toward the looked-at entity.
 * Releasing the key sends {@link ServerboundSimpleInputPacket}(FINISH_SUCK_BLOOD).
 *
 * <p>Deferred: all other keys (actions, ammo select, vampire menu).
 */
@Environment(EnvType.CLIENT)
public final class ModKeys {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModKeys.class);
    private static final String CATEGORY = "keys.vampirism.category";

    /** The Bite / Suck Blood key. Mapped to V by default. */
    public static KeyMapping SUCK;
    /** Switch active vampire vision. Mapped to N by default, matching Forge. */
    public static KeyMapping VISION;
    /** Open action radial menu. Mapped to R by default. */
    public static KeyMapping ACTION;
    /** Open minion task radial menu. Unbound by default. */
    public static KeyMapping MINION;
    /** Open the Hunter crossbow ammunition selector, matching Forge's C key. */
    public static KeyMapping SELECT_AMMO;
    
    /** Action hotkeys 1-9 (ALT+1, ALT+2, ALT+3, unbound 4-9) */
    public static KeyMapping ACTION1;
    public static KeyMapping ACTION2;
    public static KeyMapping ACTION3;
    public static KeyMapping ACTION4;
    public static KeyMapping ACTION5;
    public static KeyMapping ACTION6;
    public static KeyMapping ACTION7;
    public static KeyMapping ACTION8;
    public static KeyMapping ACTION9;
    
    /** Map of action slot numbers (1-9) to their KeyMappings */
    public static final java.util.Map<Integer, KeyMapping> ACTION_KEYS = new java.util.HashMap<>();

    private static boolean suckKeyDown = false;

    private ModKeys() {}

    /**
     * Register key bindings with Fabric's KeyBindingHelper and wire a tick listener.
     * Must be called from {@link de.teamlapen.vampirism.VampirismModFabricClient#onInitializeClient()}.
     */
    public static void register() {
        SUCK = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.suck",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                CATEGORY
        ));
        VISION = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.vision",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N,
                CATEGORY
        ));
        ACTION = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                CATEGORY
        ));
        MINION = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.minion_task",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        SELECT_AMMO = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.select_ammo",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                CATEGORY
        ));
        
        // Register action hotkeys 1-9
        ACTION1 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action1",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_1,
                CATEGORY
        ));
        ACTION2 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action2",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_2,
                CATEGORY
        ));
        ACTION3 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action3",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_3,
                CATEGORY
        ));
        ACTION4 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action4",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        ACTION5 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action5",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        ACTION6 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action6",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        ACTION7 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action7",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        ACTION8 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action8",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        ACTION9 = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "keys.vampirism.action9",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        
        // Populate ACTION_KEYS map
        ACTION_KEYS.put(1, ACTION1);
        ACTION_KEYS.put(2, ACTION2);
        ACTION_KEYS.put(3, ACTION3);
        ACTION_KEYS.put(4, ACTION4);
        ACTION_KEYS.put(5, ACTION5);
        ACTION_KEYS.put(6, ACTION6);
        ACTION_KEYS.put(7, ACTION7);
        ACTION_KEYS.put(8, ACTION8);
        ACTION_KEYS.put(9, ACTION9);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null) return;

            VampirePlayer.getOpt(client.player).ifPresent(VampirePlayer::onUpdate);
            
            // Handle VISION toggle
            while (VISION.consumeClick()) {
                VampirismModFabric.dispatcher.sendToServer(
                        new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.TOGGLE_VAMPIRE_VISION));
            }
            
            // Handle ACTION radial menu (R key)
            while (ACTION.consumeClick()) {
                if (isShiftDown(client)) {
                    toggleSelectedAction(client);
                } else {
                    openActionRadialMenu(client);
                }
            }
            
            // Handle MINION radial menu
            while (MINION.consumeClick()) {
                openMinionRadialMenu(client);
            }

            while (SELECT_AMMO.consumeClick()) {
                de.teamlapen.vampirism.client.gui.screens.SelectAmmoScreen.show();
            }
            
            // Phase 21U: Handle ACTION hotkeys 1-9
            for (java.util.Map.Entry<Integer, KeyMapping> entry : ACTION_KEYS.entrySet()) {
                while (entry.getValue().consumeClick()) {
                    toggleBoundAction(client, entry.getKey());
                }
            }
            
            // Handle SUCK (bite) key
            if (SUCK.isDown()) {
                onSuckDown(client);
            } else {
                onSuckUp();
            }
        });
    }

    /** Called every tick while the SUCK key is held. */
    private static void onSuckDown(Minecraft mc) {
        if (suckKeyDown) return; // already processing this press
        suckKeyDown = true;

        if (mc.player.isSpectator()) return;

        // Only act if the player is a vampire at level > 0
        boolean isVampire = VampirePlayer.getOpt(mc.player)
                .map(vp -> vp.getLevel() > 0)
                .orElse(false);
        if (!isVampire) return;

        boolean inBatForm = VampirePlayer.getOpt(mc.player)
                .map(BatVampireAction::isBat)
                .orElse(false);
        if (inBatForm) return;

        HitResult hitResult = mc.hitResult;
        if (!(hitResult instanceof EntityHitResult)) {
            // Fallback raycast for cases where the crosshair hitResult missed/latched onto a block.
            hitResult = UtilLib.getPlayerLookingSpot(mc.player, 4);
        }
        if (hitResult instanceof EntityHitResult ehr) {
            VampirismModFabric.dispatcher.sendToServer(
                    new ServerboundStartFeedingPacket(ehr.getEntity().getId()));
        } else if (hitResult instanceof BlockHitResult bhr) {
            VampirismModFabric.dispatcher.sendToServer(
                    new ServerboundStartFeedingPacket(bhr.getBlockPos()));
        } else if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
            LOGGER.warn("Unknown hit result type while trying to feed: {}", hitResult.getType());
        }
    }

    /** Called every tick when the SUCK key is no longer held. */
    private static void onSuckUp() {
        if (!suckKeyDown) return;
        suckKeyDown = false;
        if (Minecraft.getInstance().player != null) {
            VampirismModFabric.dispatcher.sendToServer(
                    new ServerboundSimpleInputPacket(ServerboundSimpleInputPacket.Type.FINISH_SUCK_BLOOD));
        }
    }

    /**
     * Opens the action radial menu for selecting and activating vampire/hunter actions.
     * This is the gameplay screen (different from EditSelectActionScreen).
     */
    private static void openActionRadialMenu(Minecraft mc) {
        de.teamlapen.vampirism.client.gui.screens.SelectActionRadialScreen.show();
    }

    private static boolean isShiftDown(Minecraft mc) {
        long window = mc.getWindow().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    /**
     * Toggles the current radial-menu selected action without reopening the selector.
     */
    private static void toggleSelectedAction(Minecraft mc) {
        if (mc.player == null) return;
        de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getCurrentFactionPlayer(mc.player).ifPresentOrElse(factionPlayer -> {
            de.teamlapen.vampirism.api.entity.player.actions.IAction<?> action = factionPlayer.getActionHandler().getSelectedAction();
            if (action == null) {
                mc.player.displayClientMessage(Component.translatable("text.vampirism.action.no_selected"), true);
                return;
            }
            net.minecraft.resources.ResourceLocation actionId = de.teamlapen.vampirism.util.RegUtil.id(action);
            de.teamlapen.vampirism.network.ServerboundToggleActionPacket packet =
                    de.teamlapen.vampirism.network.ServerboundToggleActionPacket.createFromRaytrace(actionId, mc.hitResult);
            VampirismModFabric.dispatcher.sendToServer(packet);
        }, () -> mc.player.displayClientMessage(Component.translatable("text.vampirism.action.no_selected"), true));
    }

    /**
     * Opens the minion task radial menu for controlling minions.
     */
    private static void openMinionRadialMenu(Minecraft mc) {
        de.teamlapen.vampirism.client.gui.screens.SelectMinionTaskRadialScreen.show();
    }

    /**
     * Phase 21U: Toggles the action bound to the specified slot (1-9).
     * Sends ServerboundToggleActionPacket to the server with the current raytrace target.
     */
    private static void toggleBoundAction(Minecraft mc, int slot) {
        if (mc.player == null) return;
        
        de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(mc.player).ifPresent(handler -> {
            de.teamlapen.vampirism.api.entity.player.actions.IAction<?> action = handler.getBoundAction(slot);
            if (action != null) {
                net.minecraft.resources.ResourceLocation actionId = de.teamlapen.vampirism.util.RegUtil.id(action);
                net.minecraft.world.phys.HitResult hitResult = mc.hitResult;
                de.teamlapen.vampirism.network.ServerboundToggleActionPacket packet =
                    de.teamlapen.vampirism.network.ServerboundToggleActionPacket.createFromRaytrace(actionId, hitResult);
                VampirismModFabric.dispatcher.sendToServer(packet);
                LOGGER.debug("Toggling action {} from slot {}", actionId, slot);
            } else {
                LOGGER.debug("No action bound to slot {}", slot);
            }
        });
    }
}
