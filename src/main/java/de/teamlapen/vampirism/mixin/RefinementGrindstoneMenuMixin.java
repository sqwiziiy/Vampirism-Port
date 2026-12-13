package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.items.RefinementItem;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents the grindstone's two-item durability repair for Forge no-repair accessories. */
@Mixin(GrindstoneMenu.class)
public abstract class RefinementGrindstoneMenuMixin {
    @Inject(method = "createResult()V", at = @At("HEAD"), cancellable = true)
    private void vampirism$rejectRefinementRepair(CallbackInfo ci) {
        GrindstoneMenu menu = (GrindstoneMenu) (Object) this;
        ItemStack first = menu.getSlot(0).getItem();
        ItemStack second = menu.getSlot(1).getItem();
        if (!first.isEmpty() && !second.isEmpty()
                && first.getItem() instanceof RefinementItem
                && second.getItem() == first.getItem()) {
            menu.getSlot(2).set(ItemStack.EMPTY);
            ci.cancel();
        }
    }
}
