package de.teamlapen.vampirism.client.gui.hud;

import java.util.EnumMap;
import java.util.Objects;

/** Immutable client layout. Coordinates and offsets are always logical GUI pixels. */
public final class HudLayout {
    public enum Anchor {
        TOP_LEFT(0,0), TOP_CENTER(1,0), TOP_RIGHT(2,0),
        MIDDLE_LEFT(0,1), CENTER(1,1), MIDDLE_RIGHT(2,1),
        BOTTOM_LEFT(0,2), BOTTOM_CENTER(1,2), BOTTOM_RIGHT(2,2);
        final int horizontal, vertical;
        Anchor(int horizontal, int vertical) { this.horizontal = horizontal; this.vertical = vertical; }
    }
    public enum Builtin { CLASSIC, MINIMAL, LEFT_SIDE, RIGHT_SIDE }
    public record Placement(Anchor anchor, int x, int y, int scale, boolean visible, boolean classic) {
        public Placement {
            Objects.requireNonNull(anchor);
            if (Math.abs((long)x) > 65535 || Math.abs((long)y) > 65535 || scale < 50 || scale > 200)
                throw new IllegalArgumentException("Invalid HUD placement");
        }
    }
    public record Box(int x, int y, int w, int h) {
        public Box {
            if (w <= 0 || h <= 0) throw new IllegalArgumentException("Empty HUD bounds");
        }
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < (long)x + w && py < (long)y + h;
        }
    }

    private final EnumMap<HudElement, Placement> elements;
    private HudLayout(EnumMap<HudElement, Placement> elements) { this.elements = elements; }
    public Placement get(HudElement element) { return elements.get(element); }
    public HudLayout with(HudElement element, Placement placement) {
        Objects.requireNonNull(element);
        Objects.requireNonNull(placement);
        if (!element.hideable && !placement.visible())
            throw new IllegalArgumentException("Essential HUD group cannot be hidden");
        if (placement.equals(get(element))) return this;
        var copy = new EnumMap<>(elements);
        copy.put(element, placement);
        return new HudLayout(copy);
    }
    public HudLayout reset(HudElement element) { return with(element, standard(element)); }
    @Override public boolean equals(Object other) { return other instanceof HudLayout l && elements.equals(l.elements); }
    @Override public int hashCode() { return elements.hashCode(); }

    private static Placement standard(HudElement element) {
        return new Placement(element.defaultAnchor, 0, 0, 100, true, true);
    }
    public static HudLayout preset(Builtin builtin) {
        var elements = new EnumMap<HudElement, Placement>(HudElement.class);
        for (var e : HudElement.values()) {
            Placement p = standard(e);
            if (builtin == Builtin.MINIMAL) {
                // Compact secondary information, never remove the level, blood or progress.
                p = new Placement(e.defaultAnchor, 0, 0, e == HudElement.ACTIONS ? 75 : 100,
                        e != HudElement.TARGET_BLOOD, true);
            } else if (builtin == Builtin.LEFT_SIDE || builtin == Builtin.RIGHT_SIDE) {
                boolean right = builtin == Builtin.RIGHT_SIDE;
                // Top edges are aligned; dynamic text and growing action rows expand inwards.
                p = new Placement(right ? Anchor.TOP_RIGHT : Anchor.TOP_LEFT, right ? -6 : 6,
                        switch (e) { case LEVEL -> 8; case BLOOD -> 25; case ACTIONS -> 40;
                            case FEED_PROGRESS -> 68; case TARGET_BLOOD -> 76; }, 100, true, false);
            }
            elements.put(e, p);
        }
        return new HudLayout(elements);
    }

    /** Classic at 100%, 0/0 uses the exact caller position even with legacy config offsets. */
    public static Box resolve(Placement p, int sw, int sh, Box classic) {
        float factor = fitScale(p, sw, sh, classic);
        int w = scaled(classic.w, factor, sw), h = scaled(classic.h, factor, sh);
        if (p.classic && p.scale == 100 && p.x == 0 && p.y == 0) return classic;
        int rawX = p.classic ? classic.x + basis(classic.w - w, p.anchor.horizontal)
                : basis(sw - w, p.anchor.horizontal);
        int rawY = p.classic ? classic.y + basis(classic.h - h, p.anchor.vertical)
                : basis(sh - h, p.anchor.vertical);
        return new Box(clamp(rawX + p.x, sw - w), clamp(rawY + p.y, sh - h), w, h);
    }

    /** Translate the visual top-left to offsets from the selected anchor. */
    public static Placement placeAt(Placement p, Anchor anchor, int sw, int sh, Box classic,
                                    int wantedX, int wantedY, boolean snap) {
        float factor = fitScale(p, sw, sh, classic);
        int w = scaled(classic.w, factor, sw), h = scaled(classic.h, factor, sh);
        int x = clamp(wantedX, sw - w), y = clamp(wantedY, sh - h);
        if (snap) {
            x = snapped(x, sw - w);
            y = snapped(y, sh - h);
        }
        return new Placement(anchor, x - basis(sw - w, anchor.horizontal), y - basis(sh - h, anchor.vertical),
                p.scale, p.visible, false);
    }
    // Oversized custom action rows fit without placing their leading/trailing icons off screen.
    public static float fitScale(Placement p, int sw, int sh, Box box) {
        return Math.min(p.scale / 100F, Math.min(Math.max(1, sw) / (float)box.w, Math.max(1, sh) / (float)box.h));
    }
    private static int scaled(int n, float factor, int screen) {
        // A fitted float can round above the screen by one ulp, e.g. 14 actions in 321px.
        // Also keep integer pixel extents exact for decimal percentage steps.
        float value = n * factor;
        double nearest = Math.rint(value);
        int pixels = (int)(Math.abs(value - nearest) <= Math.ulp(value) ? nearest : Math.ceil(value));
        return Math.max(1, Math.min(screen, pixels));
    }
    private static int basis(int space, int axis) { return axis == 0 ? 0 : axis == 1 ? space / 2 : space; }
    private static int clamp(int n, int max) { return Math.max(0, Math.min(n, max)); }
    // Shared editor snap policy for single elements and the multi-selection union.
    static int snapped(int n, int space) {
        space = Math.max(0, space);
        int mid = space / 2, best = n, distance = 4;
        for (int i = 0; i < 3; i++) {
            int target = i == 0 ? 0 : i == 1 ? mid : space;
            int delta = Math.abs(n - target);
            if (delta < distance) { best = target; distance = delta; }
        }
        return best;
    }
}
