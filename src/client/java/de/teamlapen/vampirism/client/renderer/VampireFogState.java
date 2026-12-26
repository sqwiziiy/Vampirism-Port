package de.teamlapen.vampirism.client.renderer;

/** Client-tick fade and RC7 air-distance curve, shared by vanilla, Sodium and cooperating shaders. */
final class VampireFogState {
    private static final int TICKS = 60;
    private Object world, player;
    private boolean inside;
    private int ticks;

    boolean scope(Object world, Object player) {
        if (world == null || player == null) { world = null; player = null; }
        if (this.world == world && this.player == player) return false;
        this.world = world;
        this.player = player;
        inside = false;
        ticks = 0;
        return true;
    }

    boolean hasScope() { return world != null; }
    boolean owns(Object world, Object player) { return hasScope() && this.world == world && this.player == player; }
    void setSources(boolean artificial, boolean biome) { inside = artificial || biome; }
    boolean inside() { return inside; }
    void tick() { ticks = inside ? Math.min(TICKS, ticks + 1) : Math.max(0, ticks - 1); }
    int ticks() { return ticks; }
    float fade(float multiplier) { return ((float) TICKS) / ticks / 1.5F * multiplier; } // Called only for positive ticks.
    static float near(float distance, float fade) { return Math.min(distance * 0.75F, 6F * fade); }
    static float far(float distance, float fade) { return Math.min(distance, 50F * fade); }
    static boolean airAllowed(boolean air, boolean obscuringEffect) { return air && !obscuringEffect; }
}
