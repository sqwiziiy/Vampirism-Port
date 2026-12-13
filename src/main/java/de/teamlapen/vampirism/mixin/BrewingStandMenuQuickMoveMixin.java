package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps Holy Water QUICK_MOVE from merging into occupied one-item potion slots. */
@Mixin(BrewingStandMenu.class)
public abstract class BrewingStandMenuQuickMoveMixin {
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void vampirism$moveHolyWaterToAvailablePotionSlots(
            Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
        // BrewingStandMenu slots 0-2 are the potion slots, 3 is the ingredient slot,
        // 4 is fuel, and the player's inventory starts at 5.
        if (slotIndex < 5) {
            return;
        }

        BrewingStandMenu menu = (BrewingStandMenu) (Object) this;
        Slot sourceSlot = menu.getSlot(slotIndex);
        ItemStack sourceStack = sourceSlot.getItem();
        if (sourceStack.isEmpty() || !vampirism$isHolyWaterBottle(sourceStack)) {
            return;
        }

        ItemStack originalStack = sourceStack.copy();
        boolean movedAny = false;
        for (int potionSlotIndex = 0; potionSlotIndex < 3 && !sourceStack.isEmpty(); potionSlotIndex++) {
            Slot potionSlot = menu.getSlot(potionSlotIndex);
            if (!potionSlot.getItem().isEmpty() || !potionSlot.mayPlace(sourceStack)) {
                continue;
            }

            potionSlot.setByPlayer(sourceStack.split(1));
            movedAny = true;
        }

        if (!movedAny) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        if (sourceStack.isEmpty()) {
            sourceSlot.setByPlayer(ItemStack.EMPTY);
        } else {
            sourceSlot.setChanged();
        }

        // Match AbstractContainerMenu's QUICK_MOVE contract: return the pre-transfer
        // copy and invoke the source slot callback once after the source was updated.
        sourceSlot.onTake(player, sourceStack);
        cir.setReturnValue(originalStack);
    }

    private static boolean vampirism$isHolyWaterBottle(ItemStack stack) {
        return stack.is(ModItems.HOLY_WATER_BOTTLE_NORMAL)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ENHANCED)
                || stack.is(ModItems.HOLY_WATER_BOTTLE_ULTIMATE);
    }
}
