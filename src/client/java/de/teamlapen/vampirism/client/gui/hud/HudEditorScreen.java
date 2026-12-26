package de.teamlapen.vampirism.client.gui.hud;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Client-only options screen. Only Save writes the immutable working document. */
public final class HudEditorScreen extends Screen {
    private enum Page { CANVAS, ADJUST, PRESETS }
    private record Choice(HudLayout.Builtin builtin, String name) {
        Component label() {
            return builtin == null ? tr("user_preset", name) : tr("builtin." + key(builtin));
        }
    }

    private static final String PREFIX = "gui.vampirism.hud_editor.";
    private static final HudElement[] ELEMENTS = HudElement.values();
    private static final int CREAM = 0xffede8df, GOLD = 0xffffc66a, MUTED = 0xffaeb2c2;
    private static final int FRAME = 0xff727680, GUIDE = 0xff4b4b55;
    private final Screen parent;
    private final HudConfig.Document original;
    private HudConfig.Document draft;
    // Current primary (also the previous/next cursor if no elements are selected). Never null.
    private HudElement element = HudElement.LEVEL;
    private EnumSet<HudElement> selected = EnumSet.of(element);
    private Page page = Page.CANVAS;
    private HudEditorViewport view;
    private boolean snap = true, dragging, marquee;
    private double grabX, grabY;
    private HudSelection.Rectangle selectionRectangle;
    private HudLayout dragOrigin;
    private Map<HudElement, HudLayout.Box> dragNatural;
    private int choiceIndex;
    private String nameText = "";
    private String pendingX, pendingY;
    private Component status;
    private EditBox xBox, yBox, nameBox;
    private Button elementButton, adjustButton;
    private int left, rowWidth, formTop, step, controlHeight;

    public HudEditorScreen(Screen parent) {
        this(parent, HudConfig.edit());
    }

    HudEditorScreen(Screen parent, HudConfig.Document initial) {
        super(tr("title"));
        this.parent = parent;
        original = initial;
        draft = original;
    }

    private static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
    private static Component tr(String id, Object... args) { return Component.translatable(PREFIX + id, args); }
    private static Component name(HudElement element) { return tr("element." + element.id); }
    private static Component anchor(HudLayout.Anchor a) { return tr("anchor." + key(a)); }
    private HudLayout.Placement placement() { return draft.layout().get(element); }
    private HudLayout.Box natural(HudElement e) { return HudPreview.classic(e, width, height, font); }
    private HudLayout.Box bounds(HudElement e) {
        return HudLayout.resolve(draft.layout().get(e), width, height, natural(e));
    }

    @Override
    protected void init() {
        endGesture();
        view = HudEditorViewport.fit(width, height);
        rowWidth = Math.min(380, Math.max(1, width - 12));
        left = (width - rowWidth) / 2;
        step = Math.max(12, Math.min(23, (height - 42) / 8));
        controlHeight = Math.min(20, step - 2);
        formTop = Math.max(26, (height - 7 * step) / 2);
        xBox = yBox = nameBox = null;
        elementButton = adjustButton = null;
        if (tooSmall()) {
            button(left, Math.max(0, height - 23), rowWidth, Component.translatable("gui.cancel"), this::onClose);
        } else {
            switch (page) {
                case CANVAS -> canvasButtons();
                case ADJUST -> adjustButtons();
                case PRESETS -> presetButtons();
            }
        }
    }

    private boolean tooSmall() { return width < 220 || height < 158; }
    private int row(int index) { return formTop + index * step; }
    private Button button(int x, int y, int w, Component message, Runnable action) {
        Button b = addRenderableWidget(Button.builder(message, ignored -> action.run())
                .bounds(x, y, w, controlHeight).build());
        if (font.width(message.getString()) > w - 8) b.setTooltip(Tooltip.create(message));
        return b;
    }
    private void hint(Button button, Component help) {
        // Preserve the full label on compact GUIs; the visible button may scroll/clip it.
        Component label = button.getMessage();
        Component text = font.width(label.getString()) > button.getWidth() - 8
                ? label.copy().append("\n").append(help) : help;
        button.setTooltip(Tooltip.create(text));
    }
    private Button cell(int row, int column, int count, Component message, Runnable action) {
        int x = left + column * rowWidth / count, end = left + (column + 1) * rowWidth / count;
        return button(x, row(row), end - x - 2, message, action);
    }

    private void refresh() { rebuildWidgets(); }
    private void open(Page next) {
        page = next;
        pendingX = pendingY = null;
        status = null;
        refresh();
    }
    private Component selectionLabel() {
        return selected.isEmpty() ? tr("selection_none") : selected.size() == 1
                ? name(element) : tr("selection_count", selected.size());
    }

    private void updateSelectionControls() {
        if (elementButton != null) {
            elementButton.setMessage(selectionLabel());
            hint(elementButton, tr("next_element").copy().append("\n").append(tr("marquee_hint")));
        }
        if (adjustButton != null) {
            adjustButton.active = selected.size() == 1;
            hint(adjustButton, tr(adjustButton.active ? "adjust" : "selection_adjust"));
        }
    }

    private void select(HudElement next) {
        element = next;
        selected = EnumSet.of(next);
        status = null;
        updateSelectionControls();
    }

    private void selectMany(EnumSet<HudElement> next) {
        selected = next;
        if (!selected.isEmpty() && !selected.contains(element)) element = selected.iterator().next();
        status = null;
        updateSelectionControls();
    }

    private void endGesture() {
        marquee = dragging = false;
        selectionRectangle = null;
        dragOrigin = null;
        dragNatural = null;
    }

    private void selectNext(int step) {
        select(ELEMENTS[Math.floorMod(element.ordinal() + step, ELEMENTS.length)]);
    }
    private void canvasButtons() {
        int y = height - 46, third = rowWidth / 3;
        button(left, y, 18, Component.literal("‹"), () -> selectNext(-1)).setTooltip(Tooltip.create(tr("previous_element")));
        elementButton = button(left + 20, y, rowWidth - 2 * third - 42, selectionLabel(), () -> selectNext(1));
        button(left + rowWidth - 2 * third - 20, y, 18, Component.literal("›"), () -> selectNext(1))
                .setTooltip(Tooltip.create(tr("next_element")));
        adjustButton = button(left + rowWidth - 2 * third, y, third - 2, tr("adjust"), () -> {
            if (selected.size() == 1) open(Page.ADJUST);
        });
        updateSelectionControls();
        button(left + rowWidth - third, y, third, tr("presets"), () -> open(Page.PRESETS));
        y = height - 23;
        button(left, y, third - 2, tr(snap ? "snap_on" : "snap_off"), () -> {
            snap = !snap;
            refresh();
        }).setTooltip(Tooltip.create(tr("snap_hint")));
        button(left + third, y, third - 2, Component.translatable("gui.cancel"), this::onClose);
        button(left + 2 * third, y, rowWidth - 2 * third, tr("save"), this::save);
    }

    private void replace(HudLayout.Placement p) {
        pendingX = pendingY = null;
        draft = draft.withLayout(draft.layout().with(element, p));
        status = null;
    }
    private void move(int x, int y, boolean snapNow) {
        var p = placement();
        replace(HudLayout.placeAt(p, p.anchor(), width, height, natural(element), x, y, snapNow));
    }
    private HudLayout.Placement explicit() {
        var p = placement();
        if (!p.classic()) return p;
        var b = bounds(element);
        return HudLayout.placeAt(p, p.anchor(), width, height, natural(element), b.x(), b.y(), false);
    }

    private void adjustButtons() {
        for (var a : HudLayout.Anchor.values()) {
            Button b = cell(a.ordinal()/3, a.ordinal()%3, 3, anchor(a), () -> {
                if (!applyPendingOffsets()) return;
                var old = bounds(element);
                replace(HudLayout.placeAt(placement(), a, width, height, natural(element), old.x(), old.y(), false));
                refresh();
            });
            b.active = a != placement().anchor();
            hint(b, tr("reanchor_hint"));
        }

        int third = rowWidth / 3;
        var explicit = explicit();
        xBox = offsetField(left + 14, row(3), third - 17, "x", explicit.x());
        yBox = offsetField(left + third + 14, row(3), third - 17, "y", explicit.y());
        cell(3, 2, 3, tr("set_xy"), this::setOffsets);
        cell(4, 0, 3, tr("smaller"), () -> scale(-10)).active = placement().scale() > 50;
        cell(4, 1, 3, tr("scale", placement().scale()), () -> scale(100 - placement().scale()))
                .setTooltip(Tooltip.create(tr("scale_reset")));
        cell(4, 2, 3, tr("larger"), () -> scale(10)).active = placement().scale() < 200;
        var visibility = cell(5, 0, 2, tr(placement().visible() ? "shown" : "hidden"), () -> {
            if (!applyPendingOffsets()) return;
            var p = placement();
            replace(new HudLayout.Placement(p.anchor(), p.x(), p.y(), p.scale(), !p.visible(), p.classic()));
            refresh();
        });
        visibility.active = element.hideable;
        if (!element.hideable) visibility.setTooltip(Tooltip.create(tr("required")));
        cell(5, 1, 2, tr("place_anchor"), () -> {
            var p = placement();
            replace(new HudLayout.Placement(p.anchor(), 0, 0, p.scale(), p.visible(), false));
            refresh();
        }).setTooltip(Tooltip.create(tr("place_hint")));
        cell(6, 0, 2, tr("reset_one"), () -> {
            pendingX = pendingY = null;
            draft = draft.withLayout(draft.layout().reset(element));
            status = null;
            refresh();
        });
        cell(6, 1, 2, tr("back_canvas"), () -> {
            if (applyPendingOffsets()) open(Page.CANVAS);
        });
    }

    private EditBox offsetField(int x, int y, int w, String id, int value) {
        var box = addRenderableWidget(new EditBox(font, x, y, w, controlHeight, tr("offset_" + id)));
        box.setMaxLength(6);
        box.setFilter(s -> s.matches("-?[0-9]{0,5}"));
        String pending = "x".equals(id) ? pendingX : pendingY;
        box.setValue(pending != null ? pending : Integer.toString(value));
        box.setResponder(s -> { if ("x".equals(id)) pendingX = s; else pendingY = s; });
        return box;
    }
    private boolean applyPendingOffsets() {
        if (page != Page.ADJUST || xBox == null) return true;
        var p = explicit();
        if (xBox.getValue().equals(Integer.toString(p.x())) && yBox.getValue().equals(Integer.toString(p.y()))) return true;
        return setOffsets();
    }
    private boolean setOffsets() {
        try {
            int dx = Integer.parseInt(xBox.getValue()), dy = Integer.parseInt(yBox.getValue());
            var p = explicit();
            var q = new HudLayout.Placement(p.anchor(), dx, dy, p.scale(), p.visible(), false);
            var classic = natural(element);
            var safe = HudLayout.resolve(q, width, height, classic);
            replace(HudLayout.placeAt(q, q.anchor(), width, height, classic, safe.x(), safe.y(), false));
            refresh();
            return true;
        } catch (IllegalArgumentException ex) {
            status = tr("bad_offset");
            return false;
        }
    }
    private void scale(int delta) {
        if (!applyPendingOffsets()) return;
        var p = placement();
        int scale = Math.max(50, Math.min(200, p.scale() + delta));
        if (scale == p.scale()) return;
        var b = bounds(element);
        var q = new HudLayout.Placement(p.anchor(), 0, 0, scale, p.visible(), false);
        replace(HudLayout.placeAt(q, q.anchor(), width, height, natural(element), b.x(), b.y(), false));
        refresh();
    }

    private List<Choice> choices() {
        List<Choice> list = new ArrayList<>();
        for (var b : HudLayout.Builtin.values()) list.add(new Choice(b, null));
        for (var n : draft.presets().keySet()) list.add(new Choice(null, n));
        return list;
    }
    private void cycleChoice(int delta) {
        var choices = choices();
        choiceIndex = Math.floorMod(choiceIndex + delta, choices.size());
        var choice = choices.get(choiceIndex);
        nameText = choice.builtin() == null ? choice.name() : "";
        status = null;
        refresh();
    }
    private void chooseNamed(String name) {
        var choices = choices();
        for (int i = 0; i < choices.size(); i++) if (Objects.equals(name, choices.get(i).name())) {
            choiceIndex = i;
            nameText = name;
            break;
        }
    }
    private void presetButtons() {
        var choices = choices();
        choiceIndex = Math.min(choiceIndex, choices.size() - 1);
        Choice c = choices.get(choiceIndex);
        button(left, row(0), 25, Component.literal("‹"), () -> cycleChoice(-1));
        hint(button(left + 27, row(0), rowWidth - 54, c.label(), () -> cycleChoice(1)), tr("cycle_preset"));
        button(left + rowWidth - 25, row(0), 25, Component.literal("›"), () -> cycleChoice(1));
        cell(1, 0, 2, tr("apply_preset"), () -> {
            HudLayout layout = c.builtin() == null ? draft.presets().get(c.name()) : HudLayout.preset(c.builtin());
            Runnable use = () -> { draft = draft.withLayout(layout); select(element); open(Page.CANVAS); };
            if (!layout.equals(draft.layout()) && (c.builtin() == HudLayout.Builtin.CLASSIC ||
                    !draft.layout().equals(original.layout())))
                confirm(c.builtin() == HudLayout.Builtin.CLASSIC ? tr("confirm_reset") : tr("confirm_replace_layout"), use);
            else use.run();
        });
        cell(1, 1, 2, tr("reset_all"), () -> confirm(tr("confirm_reset"), () -> {
            draft = draft.withLayout(HudLayout.preset(HudLayout.Builtin.CLASSIC));
            select(element);
            open(Page.CANVAS);
        }));
        nameBox = addRenderableWidget(new EditBox(font, left, row(3), rowWidth - 2, controlHeight, tr("preset_name")));
        nameBox.setMaxLength(64); // Up to 32 Unicode code points; model validates on submit.
        nameBox.setValue(nameText);
        nameBox.setHint(tr("preset_name"));
        nameBox.setResponder(s -> nameText = s);
        cell(4, 0, 3, tr("save_as"), () -> {
            String name = nameText.strip();
            Runnable saveAs = () -> manage(() -> {
                draft = draft.store(name);
                chooseNamed(name);
            });
            if (draft.presets().containsKey(name)) confirm(tr("confirm_overwrite", name), saveAs);
            else saveAs.run();
        });
        cell(4, 1, 3, tr("rename"), () -> {
            String next = nameText.strip();
            if (next.equals(c.name())) return;
            if (!HudConfig.validName(next)) { status = tr("bad_preset"); return; }
            confirm(tr("confirm_rename", c.name(), next), () -> manage(() -> {
                draft = draft.rename(c.name(), next);
                chooseNamed(next);
            }));
        }).active = c.builtin() == null;
        cell(4, 2, 3, tr("delete"), () -> confirm(tr("confirm_delete", c.name()), () -> manage(() -> {
            draft = draft.delete(c.name()); choiceIndex = 0; nameText = "";
        }))).active = c.builtin() == null;
        button(left, row(6), rowWidth - 2, tr("back_canvas"), () -> open(Page.CANVAS));
    }

    private void manage(Runnable edit) {
        try {
            edit.run();
            status = tr("draft_updated");
            refresh();
        } catch (IllegalArgumentException ex) {
            status = tr("bad_preset");
        }
    }
    private void confirm(Component prompt, Runnable yes) {
        minecraft.setScreen(new ConfirmScreen(approved -> {
            minecraft.setScreen(this);
            if (approved) yes.run();
        }, getTitle(), prompt));
    }
    private void save() {
        try {
            HudConfig.save(draft);
            minecraft.setScreen(parent);
        } catch (IOException ex) {
            status = tr("save_error");
        }
    }
    @Override public void onClose() {
        // Escape always means cancel the edit session, not implicitly apply a page.
        boolean pending = page == Page.ADJUST && xBox != null &&
                (!xBox.getValue().equals(Integer.toString(explicit().x())) ||
                 !yBox.getValue().equals(Integer.toString(explicit().y())));
        if (!draft.equals(original) || pending) confirm(tr("confirm_discard"), () -> minecraft.setScreen(parent));
        else minecraft.setScreen(parent);
    }

    @Override public void tick() {
        if (xBox != null) xBox.tick();
        if (yBox != null) yBox.tick();
        if (nameBox != null) nameBox.tick();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, height, 0xff20212a, 0xff141219);
        g.drawCenteredString(font, getTitle(), width / 2, 4, CREAM);
        if (tooSmall()) {
            g.drawWordWrap(font, tr("resize"), 5, Math.max(16, height/2 - 9), Math.max(1, width - 10), GOLD);
        } else if (page == Page.CANVAS) {
            // Reserve room for an error message even if the simulator occupies the entire canvas.
            Component caption;
            if (status != null) caption = status;
            else if (selected.size() == 1) {
                var p = explicit();
                caption = tr("summary", name(element), anchor(p.anchor()), p.x(), p.y(), p.scale());
            } else caption = selected.isEmpty() ? tr("marquee_hint") : tr("selection_move", selected.size());
            line(g, caption, 17, status == null ? MUTED : GOLD);
            drawCanvas(g);
        } else {
            Component label = page == Page.ADJUST ? name(element) : tr("presets");
            line(g, label, 16, GOLD);
            if (page == Page.ADJUST) {
                g.drawString(font, "X", left + 2, row(3) + (controlHeight - 8)/2, CREAM);
                g.drawString(font, "Y", left + rowWidth / 3 + 2, row(3) + (controlHeight - 8)/2, CREAM);
            } else {
                line(g, tr("preset_name"), row(2) + 4, MUTED);
            }
            if (status != null) line(g, status, Math.min(height - 10, row(7)), GOLD);
        }
        super.render(g, mouseX, mouseY, delta);
    }
    private void line(GuiGraphics g, Component message, int y, int color) {
        String text = message.getString();
        if (font.width(text) > width - 8) text = font.plainSubstrByWidth(text, width - 16) + "…";
        g.drawCenteredString(font, text, width/2, y, color);
    }
    private void drawCanvas(GuiGraphics g) {
        int x0 = (int)Math.floor(view.left()), y0 = (int)Math.floor(view.top());
        int x1 = (int)Math.ceil(view.screenX(width)), y1 = (int)Math.ceil(view.screenY(height));
        g.enableScissor(x0, y0, x1, y1);
        g.pose().pushPose();
        try {
            g.pose().translate(view.left(), view.top(), 0.0);
            g.pose().scale((float)view.zoom(), (float)view.zoom(), 1);
            g.fillGradient(0, 0, width, height, 0xff30303b, 0xff22232b);
            g.renderOutline(0, 0, width, height, FRAME);
            if (snap || dragging) {
                g.vLine(width/2, 1, height-2, GUIDE);
                g.hLine(1, width-2, height/2, GUIDE);
            }
            g.drawString(font, tr("preview"), 5, 4, MUTED, false);
            for (var e : ELEMENTS) {
                if (draft.layout().get(e).visible()) HudPreview.draw(g, e, draft.layout(), width, height);
                else outline(g, bounds(e), FRAME);
            }
            for (var e : selected) outline(g, bounds(e), GOLD);
            if (marquee && selectionRectangle != null) {
                int x = (int)Math.floor(selectionRectangle.left()), y = (int)Math.floor(selectionRectangle.top());
                int w = (int)Math.ceil(selectionRectangle.right()) - x;
                int h = (int)Math.ceil(selectionRectangle.bottom()) - y;
                if (w > 0 && h > 0) {
                    g.fill(x, y, x + w, y + h, 0x28ffc66a);
                    g.renderOutline(x, y, w, h, GOLD);
                }
            }
        } finally {
            g.pose().popPose();
            g.disableScissor();
        }
    }
    private static void outline(GuiGraphics g, HudLayout.Box b, int color) {
        g.renderOutline(b.x(), b.y(), b.w(), b.h(), color);
    }

    private Map<HudElement, HudLayout.Box> boxes(boolean classic) {
        var result = new EnumMap<HudElement, HudLayout.Box>(HudElement.class);
        for (var e : ELEMENTS) result.put(e, classic ? natural(e) : bounds(e));
        return result;
    }

    private void updateMarquee(double hx, double hy) {
        selectionRectangle = HudSelection.Rectangle.between(grabX, grabY, hx, hy, width, height);
        selectMany(HudSelection.hits(selectionRectangle, boxes(false)));
    }

    private void moveGroup(HudLayout origin, Map<HudElement, HudLayout.Box> natural,
                           int dx, int dy, boolean snapNow) {
        var result = HudSelection.translate(origin, selected, natural, width, height, dx, dy, snapNow);
        draft = draft.withLayout(result.layout());
        status = result.blocked() ? tr("selection_blocked") : null;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (page == Page.CANVAS && !tooSmall() && button == 0 && view.contains(x, y)) {
            endGesture();
            double hx = view.hudX(x), hy = view.hudY(y);
            // Prefer a selected element even with overlapping render groups; a gap between actual
            // rectangles remains empty space and starts a marquee, never a hidden group handle.
            HudElement hit = selected.contains(element) && bounds(element).contains(hx, hy) ? element : null;
            for (int i = ELEMENTS.length - 1; hit == null && i >= 0; i--)
                if (selected.contains(ELEMENTS[i]) && bounds(ELEMENTS[i]).contains(hx, hy)) hit = ELEMENTS[i];
            for (int i = ELEMENTS.length - 1; hit == null && i >= 0; i--)
                if (bounds(ELEMENTS[i]).contains(hx, hy)) hit = ELEMENTS[i];
            if (hit != null) {
                if (!selected.contains(hit)) select(hit);
                else {
                    element = hit;
                    status = null;
                    updateSelectionControls();
                }
                if (selected.size() == 1) {
                    var b = bounds(hit);
                    grabX = hx - b.x(); grabY = hy - b.y();
                } else {
                    dragOrigin = draft.layout();
                    dragNatural = boxes(true);
                    grabX = hx; grabY = hy;
                }
                dragging = true;
            } else {
                grabX = hx; grabY = hy;
                marquee = true;
                updateMarquee(hx, hy);
            }
            setFocused(null);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (marquee && button == 0) {
            updateMarquee(view.hudX(x), view.hudY(y));
            return true;
        }
        if (dragging && button == 0) {
            int nextX = (int)Math.round(view.hudX(x) - grabX), nextY = (int)Math.round(view.hudY(y) - grabY);
            boolean snapNow = snap && !hasAltDown();
            if (dragOrigin != null) moveGroup(dragOrigin, dragNatural, nextX, nextY, snapNow);
            else move(nextX, nextY, snapNow);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && (marquee || dragging)) {
            if (marquee) updateMarquee(view.hudX(x), view.hudY(y));
            endGesture();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (page == Page.ADJUST && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                && xBox != null && (xBox.isFocused() || yBox.isFocused())) {
            setOffsets();
            return true;
        }
        if (page == Page.CANVAS && !tooSmall()) {
            int dx = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
            int dy = keyCode == GLFW.GLFW_KEY_UP ? -1 : keyCode == GLFW.GLFW_KEY_DOWN ? 1 : 0;
            if ((dx != 0 || dy != 0) && !selected.isEmpty() && !dragging && !marquee) {
                int n = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
                if (selected.size() > 1) moveGroup(draft.layout(), boxes(true), dx*n, dy*n, false);
                else {
                    var b = bounds(element);
                    move(b.x() + dx*n, b.y() + dy*n, false);
                }
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
