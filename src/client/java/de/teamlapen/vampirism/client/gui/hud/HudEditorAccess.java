package de.teamlapen.vampirism.client.gui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;

/** Standalone HUD editor shortcut. Mod Menu opens the configuration hub instead. */
@Environment(EnvType.CLIENT)
public final class HudEditorAccess {
    private HudEditorAccess() {}

    /** A new working copy every time, with the exact caller as its return screen. */
    public static Screen createEditor(Screen parent) {
        return new HudEditorScreen(parent);
    }

    static KeyMapping createShortcut() {
        return new KeyMapping("keys.vampirism.hud_editor", InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(), "keys.vampirism.category");
    }

    public static void registerShortcut() {
        KeyMapping binding = KeyBindingHelper.registerKeyBinding(createShortcut());
        Shortcut shortcut = new Shortcut(binding::consumeClick);
        ScanHold scan = new ScanHold();
        // GLFW cannot poll unidentified raw scancodes. Observe their screen press/release
        // notifications without consuming input or changing another screen's event handling.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            scan.screenOpened();
            ScreenKeyboardEvents.beforeKeyPress(screen).register((s, key, code, mods) ->
                    scan.screenKey(scanCode(KeyBindingHelper.getBoundKeyOf(binding)), binding.matches(key, code), true));
            ScreenKeyboardEvents.beforeKeyRelease(screen).register((s, key, code, mods) ->
                    scan.screenKey(scanCode(KeyBindingHelper.getBoundKeyOf(binding)), binding.matches(key, code), false));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean focused = client.isWindowActive();
            boolean gameplay = client.screen == null && client.getOverlay() == null;
            boolean unbound = binding.isUnbound();
            boolean canOpen = !unbound && focused && gameplay && client.player != null && client.level != null
                    && client.player.isAlive()
                    && VampirePlayer.getOpt(client.player).map(v -> !v.isDBNO()).orElse(true);
            boolean held = focused && held(client, binding, scan, gameplay);
            if (!focused) scan.focusLost();
            if (shortcut.poll(unbound, canOpen, held)) {
                scan.screenOpened(); // KeyMapping.releaseAll during setScreen is not a physical release.
                client.setScreen(createEditor(null));
            }
        });
    }

    private static int scanCode(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : -1;
    }

    private static boolean held(Minecraft client, KeyMapping binding, ScanHold scan, boolean gameplay) {
        InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(binding);
        scan.rebind(scanCode(key));
        if (binding.isUnbound()) return false;
        long window = client.getWindow().getWindow();
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> scan.held(key.getValue(), binding.isDown(), gameplay);
        };
    }

    /** Drain the whole queue even in menus/loading screens. A held key opens at most once. */
    static final class Shortcut {
        private final BooleanSupplier consumeClick;
        private boolean waitForRelease;
        Shortcut(BooleanSupplier consumeClick) { this.consumeClick = consumeClick; }
        boolean poll(boolean unbound, boolean available, boolean held) {
            boolean click = false;
            while (consumeClick.getAsBoolean()) click = true;
            if (unbound) {
                waitForRelease = false;
                return false;
            }
            if (!available) {
                waitForRelease = held;
                return false;
            }
            if (waitForRelease) {
                if (!held) waitForRelease = false;
                return false;
            }
            if (click) {
                waitForRelease = held;
                return true;
            }
            return false;
        }
    }

    /** Conservative latch for a raw, unmapped scancode (normal keyboard/mouse use hardware state). */
    static final class ScanHold {
        private boolean held, observedGameplayDown;
        private int previous = -1;
        private void rebind(int code) {
            if (code != previous) {
                focusLost();
                previous = code;
            }
        }
        void screenOpened() { observedGameplayDown = false; }
        void focusLost() { held = observedGameplayDown = false; }
        void screenKey(int code, boolean matches, boolean pressed) {
            rebind(code);
            if (code >= 0 && matches) {
                held = pressed;
                observedGameplayDown = false;
            }
        }
        boolean held(int code, boolean mappingDown, boolean gameplay) {
            rebind(code);
            if (gameplay) {
                if (mappingDown) held = observedGameplayDown = true;
                else if (observedGameplayDown) focusLost();
            }
            return held;
        }
    }
}
