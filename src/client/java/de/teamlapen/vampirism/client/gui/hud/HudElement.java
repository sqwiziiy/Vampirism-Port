package de.teamlapen.vampirism.client.gui.hud;

/** Independent, client-owned render groups. IDs are part of the on-disk format. */
public enum HudElement {
    LEVEL("level", true, HudLayout.Anchor.BOTTOM_CENTER),
    BLOOD("blood", false, HudLayout.Anchor.BOTTOM_CENTER),
    ACTIONS("actions", true, HudLayout.Anchor.BOTTOM_RIGHT),
    FEED_PROGRESS("feed_progress", false, HudLayout.Anchor.CENTER),
    TARGET_BLOOD("target_blood", true, HudLayout.Anchor.CENTER);

    public final String id;
    public final boolean hideable;
    public final HudLayout.Anchor defaultAnchor;
    HudElement(String id, boolean hideable, HudLayout.Anchor defaultAnchor) {
        this.id = id;
        this.hideable = hideable;
        this.defaultAnchor = defaultAnchor;
    }
}
