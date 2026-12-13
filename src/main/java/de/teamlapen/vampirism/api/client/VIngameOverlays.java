package de.teamlapen.vampirism.api.client;


import net.minecraft.resources.ResourceLocation;

/**
 * Holds all Vampirism HUD overlay elements.
 * TODO Phase 7: wire these to Fabric HudRenderCallback or similar.
 */
public class VIngameOverlays {

    /** Functional interface replacing Forge's IGuiOverlay for Fabric HUD rendering */
    @FunctionalInterface
    public interface HudOverlay {
        void render(Object graphics, float tickDelta);
    }

    /** Blood bar element - rendered above food bar (food rendering canceled for vampires) */
    public static HudOverlay BLOOD_BAR_ELEMENT;
    public static final ResourceLocation BLOOD_BAR_ID = new ResourceLocation("vampirism", "blood_bar");

    /** Faction raid bar element - rendered above boss event progress */
    public static HudOverlay FACTION_RAID_BAR_ELEMENT;
    public static final ResourceLocation FACTION_RAID_BAR_ID = new ResourceLocation("vampirism", "raid_bar");

    /** Faction level element - rendered above experience bar */
    public static HudOverlay FACTION_LEVEL_ELEMENT;
    public static final ResourceLocation FACTION_LEVEL_ID = new ResourceLocation("vampirism", "faction_level");

    /** Action cooldown element - rendered in lower left corner */
    public static HudOverlay ACTION_COOLDOWN_ELEMENT;
    public static final ResourceLocation ACTION_COOLDOWN_ID = new ResourceLocation("vampirism", "action_cooldown");

    /** Action duration element - rendered in lower right corner */
    public static HudOverlay ACTION_DURATION_ELEMENT;
    public static final ResourceLocation ACTION_DURATION_ID = new ResourceLocation("vampirism", "action_duration");
}
