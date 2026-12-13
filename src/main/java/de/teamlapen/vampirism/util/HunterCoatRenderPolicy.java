package de.teamlapen.vampirism.util;

import net.minecraft.world.entity.EquipmentSlot;

/** Slot and model-layer decisions for the Fabric Hunter Coat armor renderer. */
public final class HunterCoatRenderPolicy {
    private HunterCoatRenderPolicy() {
    }

    public enum ArmorLayer {
        PLAYER_INNER,
        PLAYER_OUTER,
        PLAYER_SLIM_INNER,
        PLAYER_SLIM_OUTER
    }

    public record SlotParts(boolean head, boolean hat, boolean body, boolean arms, boolean legs) {
    }

    public static ArmorLayer armorLayer(boolean slim, EquipmentSlot slot) {
        boolean inner = slot == EquipmentSlot.LEGS;
        if (slim) {
            return inner ? ArmorLayer.PLAYER_SLIM_INNER : ArmorLayer.PLAYER_SLIM_OUTER;
        }
        return inner ? ArmorLayer.PLAYER_INNER : ArmorLayer.PLAYER_OUTER;
    }

    public static SlotParts partsForSlot(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> new SlotParts(true, true, false, false, false);
            case CHEST -> new SlotParts(false, false, true, true, false);
            case LEGS -> new SlotParts(false, false, true, false, true);
            case FEET -> new SlotParts(false, false, false, false, true);
            default -> new SlotParts(false, false, false, false, false);
        };
    }
}
