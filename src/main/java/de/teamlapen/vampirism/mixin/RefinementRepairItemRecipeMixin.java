package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.items.RefinementItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ports Forge's setNoRepair gate for the vanilla two-item crafting repair recipe. */
@Mixin(RepairItemRecipe.class)
public abstract class RefinementRepairItemRecipeMixin {
    @Inject(method = "matches(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/level/Level;)Z",
            at = @At("HEAD"), cancellable = true)
    private void vampirism$rejectRefinementRepair(CraftingContainer container, Level level,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (vampirism$isRefinementRepair(container)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "assemble(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true)
    private void vampirism$rejectRefinementAssembly(CraftingContainer container, RegistryAccess registryAccess,
                                                     CallbackInfoReturnable<ItemStack> cir) {
        if (vampirism$isRefinementRepair(container)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    private static boolean vampirism$isRefinementRepair(Container container) {
        ItemStack first = ItemStack.EMPTY;
        ItemStack second = ItemStack.EMPTY;
        int nonEmpty = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (nonEmpty++ == 0) first = stack;
            else if (nonEmpty == 2) second = stack;
            else return false;
        }
        return nonEmpty == 2
                && first.getItem() instanceof RefinementItem
                && second.getItem() == first.getItem();
    }
}
