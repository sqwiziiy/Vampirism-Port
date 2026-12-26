package de.teamlapen.vampirism.client.gui.hud;

/**
 * A letterboxed view of the actual scaled GUI, not of the framebuffer. The
 * editor chrome lives outside this rectangle, so even corner anchors can be grabbed.
 */
record HudEditorViewport(int width, int height, double left, double top, double zoom) {
    static HudEditorViewport fit(int width, int height) {
        int top = 33, bottom = 53;
        double zoom = Math.min(Math.max(1, width - 12) / (double) width,
                Math.max(1, height - top - bottom) / (double) height);
        return new HudEditorViewport(width, height, (width - width * zoom) / 2.0,
                top + (height - top - bottom - height * zoom) / 2.0, zoom);
    }

    boolean contains(double x, double y) {
        return x >= left && x < left + width * zoom && y >= top && y < top + height * zoom;
    }

    double hudX(double x) { return (x - left) / zoom; }
    double hudY(double y) { return (y - top) / zoom; }
    double screenX(double x) { return left + x * zoom; }
    double screenY(double y) { return top + y * zoom; }
}
