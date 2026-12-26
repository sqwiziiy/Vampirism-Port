package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.client.gui.hud.HudEditorAccess;
import de.teamlapen.vampirism.config.ConfigEditSession;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;

/** Discovered through Mod Menu's optional entrypoint only; no vanilla menu insertion. */
@Environment(EnvType.CLIENT)
public final class VampirismConfigHub extends ConfigListScreen {
    private static final Logger LOGGER = LogManager.getLogger(VampirismConfigHub.class);
    private static final String CLOTH_EDITOR = "de.teamlapen.vampirism.client.gui.config.ClothConfigScreen";
    private boolean lastWorldAccess, clothFailed;

    public VampirismConfigHub(Screen parent) {
        super(parent, tr("title"));
    }

    private boolean clothInstalled() {
        return FabricLoader.getInstance().isModLoaded("cloth-config");
    }

    private boolean localWorldAllowed() {
        if (minecraft == null || minecraft.player == null || minecraft.level == null || !minecraft.isLocalServer()) {
            return false;
        }
        IntegratedServer server = minecraft.getSingleplayerServer();
        return server != null && server.isSingleplayerOwner(minecraft.player.getGameProfile())
                && !server.isPublished() && ConfigEditSession.canEditWorld(server);
    }

    @Override List<Entry> entries() {
        lastWorldAccess = localWorldAllowed();
        return List.of(
                setting("client", ConfigEditSession.Scope.CLIENT, true),
                setting("common", ConfigEditSession.Scope.COMMON, true),
                setting("world", ConfigEditSession.Scope.WORLD, lastWorldAccess),
                setting("template", ConfigEditSession.Scope.TEMPLATE, true),
                new Entry(tr("hud"), tr("hud.info"),
                        () -> minecraft.setScreen(HudEditorAccess.createEditor(this))),
                new Entry(tr("compatibility"), tr("compatibility.info"),
                        () -> minecraft.setScreen(new ConfigCompatibilityScreen(this)))
        );
    }

    static boolean settingAllowed(boolean clothPresent, boolean clothFailure, boolean scopeAllowed) {
        return clothPresent && !clothFailure && scopeAllowed;
    }

    private Entry setting(String label, ConfigEditSession.Scope scope, boolean scopeAllowed) {
        boolean installed = clothInstalled();
        Component explanation = !scopeAllowed ? tr("world.unavailable")
                : !installed ? tr("cloth_missing") : clothFailed ? tr("cloth_error") : tr(label + ".info");
        return new Entry(tr(label), explanation, settingAllowed(installed, clothFailed, scopeAllowed),
                () -> openSettings(scope));
    }

    private void openSettings(ConfigEditSession.Scope scope) {
        // Recheck, not a stale permission from init or a button created before a LAN transition.
        if (!settingAllowed(clothInstalled(), clothFailed,
                scope != ConfigEditSession.Scope.WORLD || localWorldAllowed())) {
            rebuildWidgets();
            return;
        }
        // Never load the optional Cloth class merely by opening the hub, by inspecting it or by
        // opening HUD Editor; this also works with optional dependencies absent.
        try {
            Class<?> editor = Class.forName(CLOTH_EDITOR, true, VampirismConfigHub.class.getClassLoader());
            Object next = editor.getMethod("create", Screen.class, ConfigEditSession.Scope.class)
                    .invoke(null, this, scope);
            if (!(next instanceof Screen screen)) throw new IllegalStateException("Cloth editor did not return a screen");
            minecraft.setScreen(screen);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            clothFailed = true;
            LOGGER.warn("Optional Vampirism Cloth Config screen unavailable; native hub/HUD remain usable", e);
            rebuildWidgets();
        }
    }

    @Override public void tick() {
        if (lastWorldAccess != localWorldAllowed()) rebuildWidgets();
    }
}
