package de.teamlapen.vampirism.client.gui.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Vanilla-only, keyboard-accessible paged list, including at the smallest usual scaled GUI size. */
abstract class ConfigListScreen extends Screen {
    static final String KEY = "gui.vampirism.config_hub.";
    private static final int TOP = 30, ROW = 34, FOOTER = 26;
    protected final Screen parent;
    private int page;
    private Layout layout;
    private List<Entry> shown = List.of();
    record Entry(Component label, Component description, boolean enabled, Runnable action) {
        Entry(Component label, Component description, Runnable action) {
            this(label, description, true, action);
        }
    }

    ConfigListScreen(Screen parent, Component title) {
        super(title);
        this.parent = parent;
    }

    abstract List<Entry> entries();

    static Component tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    /** Fixed shape independent of font/language; all long labels or messages have complete tooltips. */
    record Layout(int left, int width, int perPage, int page, int pages, int first, int end, int footerY) {
        static Layout calculate(int width, int height, int requestedPage, int total) {
            int w = Math.max(1, Math.min(360, width - 12));
            int capacity = Math.max(1, (height - TOP - FOOTER) / ROW);
            int pages = Math.max(1, (total + capacity - 1) / capacity);
            int page = Math.max(0, Math.min(pages - 1, requestedPage));
            return new Layout((width - w) / 2, w, capacity, page, pages,
                    page * capacity, Math.min(total, (page + 1) * capacity), height - 23);
        }
    }

    @Override protected void init() {
        clearWidgets();
        List<Entry> items = entries();
        layout = Layout.calculate(width, height, page, items.size());
        page = layout.page;
        shown = new ArrayList<>(items.subList(layout.first, layout.end));
        int y = TOP;
        for (Entry entry : shown) {
            Button button = Button.builder(entry.label, b -> {
                if (entry.enabled) entry.action.run();
            }).bounds(layout.left, y, layout.width, 20)
                    .tooltip(Tooltip.create(entry.description)).build();
            button.active = entry.enabled;
            addRenderableWidget(button);
            y += ROW;
        }
        int done = Math.min(140, layout.width - (layout.pages > 1 ? 64 : 0));
        done = Math.max(1, done);
        if (layout.pages > 1) {
            Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
                    .bounds(layout.left, layout.footerY, 24, 20).tooltip(Tooltip.create(tr("previous"))).build());
            prev.active = page > 0;
            Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
                    .bounds(layout.left + layout.width - 24, layout.footerY, 24, 20).tooltip(Tooltip.create(tr("next"))).build());
            next.active = page + 1 < layout.pages;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds((width - done) / 2, layout.footerY, done, 20).build());
    }

    private void turn(int by) {
        int next = Math.max(0, Math.min(layout.pages - 1, page + by));
        if (next != page) {
            page = next;
            rebuildWidgets();
        }
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (layout != null && layout.pages > 1 && amount != 0) {
            turn(amount > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics);
        drawLine(graphics, getTitle(), 6, 0xFFFFFF);
        if (layout.pages > 1) {
            drawLine(graphics, tr("page", page + 1, layout.pages), 17, 0xA0A0A0);
        }
        int y = TOP + 22;
        for (Entry entry : shown) {
            drawLine(graphics, entry.description, y, entry.enabled ? 0xAAAAAA : 0xFFD080);
            y += ROW;
        }
        super.render(graphics, mouseX, mouseY, delta);
    }

    private void drawLine(GuiGraphics graphics, Component text, int y, int color) {
        FormattedCharSequence line = font.width(text) <= width - 10 ? text.getVisualOrderText()
                : Component.literal(font.substrByWidth(text, Math.max(1, width - 18)).getString() + "…").getVisualOrderText();
        graphics.drawString(font, line, (width - font.width(line)) / 2, y, color, false);
    }

    @Override public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }
}
