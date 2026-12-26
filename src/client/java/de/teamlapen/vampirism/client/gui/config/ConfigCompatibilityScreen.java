package de.teamlapen.vampirism.client.gui.config;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.Arrays;
import java.util.List;

/** Reports local Loader metadata; it never queries arbitrary profiles, remote nodes or shader archives. */
final class ConfigCompatibilityScreen extends ConfigListScreen {
    record Integration(String id, String label, String description) {}
    static final Integration[] MODS = {
            new Integration("modmenu", "Mod Menu", "modmenu"),
            new Integration("cloth-config", "Cloth Config", "cloth"),
            new Integration("guideapi_vp", "Guide API VP Fabric", "guide"),
            new Integration("jei", "Just Enough Items (JEI)", "jei"),
            new Integration("jade", "Jade", "jade"),
            new Integration("fabric-permissions-api-v0", "Fabric Permissions API", "permissions"),
            new Integration("iris", "Iris / BSL", "iris"),
            new Integration("sodium", "Sodium", "sodium"),
            new Integration("homeostatic", "Homeostatic", "homeostatic"),
            new Integration("mentalitybc", "Mentality Bind Core", "bindcore"),
            new Integration("iceandfire", "Ice and Fire", "iceandfire")
    };

    ConfigCompatibilityScreen(Screen parent) {
        super(parent, tr("compat_title"));
    }

    static String statusKey(Integration integration, String version) {
        if (version == null) return "compat.absent";
        if (!integration.id.equals("iris")) return "compat.detected";
        return version.equals("1.7.6+mc1.20.1") ? "compat.iris_limited" : "compat.iris_untested";
    }

    @Override List<Entry> entries() {
        return Arrays.stream(MODS).map(mod -> {
            String version = FabricLoader.getInstance().getModContainer(mod.id)
                    .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse(null);
            Component status = tr(statusKey(mod, version), version == null ? "" : version);
            return new Entry(Component.literal(mod.label), status,
                    () -> minecraft.setScreen(new Details(this, mod, status)));
        }).toList();
    }

    /** Short, wrappable explanations; paginate instead of clipping the BSL restriction on small GUIs. */
    private static final class Details extends Screen {
        private final Screen parent;
        private final Integration mod;
        private final Component status;
        private List<FormattedCharSequence> lines = List.of();
        private int page, capacity, pages, bodyLeft;
        Details(Screen parent, Integration mod, Component status) {
            super(tr("details", mod.label));
            this.mod = mod;
            this.parent = parent;
            this.status = status;
        }
        @Override protected void init() {
            clearWidgets();
            int w = Math.max(1, Math.min(width - 16, 360));
            bodyLeft = (width - w) / 2;
            Component body = Component.empty().append(status).append("\n\n").append(tr("compat." + mod.description));
            lines = font.split(body, w);
            capacity = Math.max(1, (height - 48) / 11);
            pages = Math.max(1, (lines.size() + capacity - 1) / capacity);
            page = Math.max(0, Math.min(page, pages - 1));
            int y = height - 23;
            if (pages > 1) {
                addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
                        .bounds(bodyLeft, y, 24, 20).tooltip(Tooltip.create(tr("previous"))).build()).active = page > 0;
                addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
                        .bounds(bodyLeft+w-24, y, 24, 20).tooltip(Tooltip.create(tr("next"))).build()).active = page + 1 < pages;
            }
            int done = Math.max(1, Math.min(140, w - (pages > 1 ? 60 : 0)));
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                    .bounds((width - done) / 2, y, done, 20).build());
        }
        private void turn(int by) {
            page = Math.max(0, Math.min(page + by, pages - 1));
            rebuildWidgets();
        }
        @Override public boolean mouseScrolled(double x, double y, double amount) {
            if (pages > 1 && amount != 0) {
                turn(amount > 0 ? -1 : 1);
                return true;
            }
            return super.mouseScrolled(x,y,amount);
        }
        @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            renderBackground(graphics);
            String title = font.substrByWidth(getTitle(), width - 10).getString();
            graphics.drawCenteredString(font, title, width/2, 6, 0xFFFFFF);
            if (pages > 1) graphics.drawCenteredString(font, tr("page", page+1, pages), width/2, 16, 0xAAAAAA);
            int y = 28;
            for (int i = page*capacity; i < Math.min(lines.size(), (page+1)*capacity); i++) {
                graphics.drawString(font, lines.get(i), bodyLeft, y, 0xE0E0E0, false);
                y += 11;
            }
            super.render(graphics,mouseX,mouseY,delta);
        }
        @Override public void onClose() {
            if (minecraft != null) minecraft.setScreen(parent);
        }
    }
}
