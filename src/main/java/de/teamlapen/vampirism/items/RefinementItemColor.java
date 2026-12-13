package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import net.minecraft.ResourceLocationException;
import net.minecraft.world.item.ItemStack;

/** Shared refinement-set tint logic; the Fabric color provider itself is client-only. */
public final class RefinementItemColor {
    private static final int WHITE = 0xFFFFFF;

    private RefinementItemColor() {
    }

    public static int getColor(ItemStack stack, int tintIndex) {
        if (tintIndex != 1 || stack.isEmpty() || !(stack.getItem() instanceof IRefinementItem refinementItem)) {
            return WHITE;
        }
        try {
            IRefinementSet set = refinementItem.getRefinementSet(stack);
            return set == null ? WHITE : set.getColor();
        } catch (IllegalArgumentException | ResourceLocationException ex) {
            // A malformed/unknown legacy resource id should render safely as an untinted layer.
            return WHITE;
        }
    }
}
