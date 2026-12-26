package de.teamlapen.vampirism.client.gui.hud;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Pure editor-only rectangle selection and rigid group translation in logical GUI coordinates. */
final class HudSelection {
    private HudSelection() {}

    record Rectangle(double left, double top, double right, double bottom) {
        static Rectangle between(double x0, double y0, double x1, double y1, int sw, int sh) {
            double a = Math.max(0, Math.min(sw, x0)), b = Math.max(0, Math.min(sw, x1));
            double c = Math.max(0, Math.min(sh, y0)), d = Math.max(0, Math.min(sh, y1));
            return new Rectangle(Math.min(a,b), Math.min(c,d), Math.max(a,b), Math.max(c,d));
        }

        boolean intersects(HudLayout.Box box) {
            return left < right && top < bottom && box.x() < right && box.y() < bottom
                    && (long)box.x() + box.w() > left && (long)box.y() + box.h() > top;
        }
    }

    static EnumSet<HudElement> hits(Rectangle rectangle, Map<HudElement, HudLayout.Box> bounds) {
        var found = EnumSet.noneOf(HudElement.class);
        bounds.forEach((element, box) -> {
            if (rectangle.intersects(box)) found.add(element);
        });
        return found;
    }

    record Motion(HudLayout layout, boolean blocked) {}

    /**
     * Resolve the selection from the drag-start snapshot, so pressing a screen edge and dragging
     * back does not accumulate clamping or per-element snapping. Selection is editor state only.
     */
    static Motion translate(HudLayout origin, Set<HudElement> selected,
                            Map<HudElement, HudLayout.Box> natural, int sw, int sh,
                            int requestedX, int requestedY, boolean snap) {
        if (selected.isEmpty()) return new Motion(origin, false);
        var boxes = new EnumMap<HudElement, HudLayout.Box>(HudElement.class);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        long maxX = Long.MIN_VALUE, maxY = Long.MIN_VALUE;
        for (HudElement element : selected) {
            var b = HudLayout.resolve(origin.get(element), sw, sh, natural.get(element));
            boxes.put(element, b);
            minX = Math.min(minX, b.x()); minY = Math.min(minY, b.y());
            maxX = Math.max(maxX, (long)b.x() + b.w());
            maxY = Math.max(maxY, (long)b.y() + b.h());
        }
        // Classic coordinates may already be outside screen from a legacy config. If the union
        // cannot fit, refuse the move rather than secretly distort its geometry or change a scale.
        long unionWidth = maxX - minX, unionHeight = maxY - minY;
        if (unionWidth > sw || unionHeight > sh) return new Motion(origin, true);
        int x = clamp((long)minX + requestedX, sw - (int)unionWidth);
        int y = clamp((long)minY + requestedY, sh - (int)unionHeight);
        if (snap) {
            x = HudLayout.snapped(x, sw - (int)unionWidth);
            y = HudLayout.snapped(y, sh - (int)unionHeight);
        }
        long dx = (long)x - minX, dy = (long)y - minY;
        if (dx == 0 && dy == 0) return new Motion(origin, false);
        var result = origin;
        for (var entry : boxes.entrySet()) {
            var base = entry.getValue();
            int targetX = (int)(base.x() + dx), targetY = (int)(base.y() + dy);
            HudElement element = entry.getKey();
            var old = origin.get(element);
            var classic = natural.get(element);
            HudLayout.Placement moved;
            try {
                moved = HudLayout.placeAt(old, old.anchor(), sw, sh, classic, targetX, targetY, false);
            } catch (IllegalArgumentException ex) {
                return new Motion(origin, true);
            }
            var check = HudLayout.resolve(moved, sw, sh, classic);
            // The group is indivisible: if a legacy box would be resized by leaving Classic,
            // or an unusual viewport is unrepresentable, leave the original draft unchanged.
            if (check.x() != targetX || check.y() != targetY || check.w() != base.w() || check.h() != base.h())
                return new Motion(origin, true);
            result = result.with(element, moved);
        }
        return new Motion(result, false);
    }

    private static int clamp(long n, int max) {
        return (int)Math.max(0, Math.min(n, max));
    }

}
