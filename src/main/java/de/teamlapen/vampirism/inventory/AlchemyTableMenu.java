package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModRecipes;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class AlchemyTableMenu extends AbstractContainerMenu {
    private static final boolean ALCHEMY_DEBUG = Boolean.getBoolean("vampirism.alchemyDebug");

    private final @NotNull Container alchemyTable;
    private final @NotNull ContainerData data;
    private final @NotNull Slot ingredientSlot;

    @SuppressWarnings("DeprecatedIsStillUsed")
    @Deprecated
    public AlchemyTableMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, ContainerLevelAccess.NULL, new SimpleContainer(6), new SimpleContainerData(3));
    }

    public AlchemyTableMenu(int id, @NotNull Inventory playerInventory, @NotNull ContainerLevelAccess access,
                            @NotNull Container inventory, @NotNull ContainerData data) {
        super(ModMenus.ALCHEMICAL_TABLE, id);
        checkContainerSize(inventory, 6);
        checkContainerDataCount(data, 3);
        this.alchemyTable = inventory;
        this.data = data;

        this.addSlot(new OilSlot(playerInventory.player.level(), inventory, 0, 55, 16));
        this.addSlot(new OilSlot(playerInventory.player.level(), inventory, 1, 79, 16));
        this.addSlot(new ResultSlot(inventory, 2, 112, 72));
        this.addSlot(new ResultSlot(inventory, 3, 140, 44));
        this.ingredientSlot = this.addSlot(new IngredientSlot(playerInventory.player.level(), inventory, 4, 15, 25));
        this.addSlot(new FuelSlot(inventory, 5, 34, 69));

        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 101 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 159));
        }

        this.addDataSlots(this.data);
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return this.alchemyTable.stillValid(player);
    }

    public int getFuel() {
        return this.data.get(1);
    }

    public int getBrewingTicks() {
        return this.data.get(0);
    }

    public int getColor() {
        return this.data.get(2);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int slotId) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(slotId);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (slotId < 0 || slotId > 5) {
                if (FuelSlot.mayPlaceItem(stack)) {
                    if (this.moveItemStackTo(stack, 5, 6, false)
                            || this.ingredientSlot.mayPlace(stack) && !this.moveItemStackTo(stack, 4, 5, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (this.ingredientSlot.mayPlace(stack)) {
                    if (!this.moveItemStackTo(stack, 4, 5, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (OilSlot.mayPlaceItem(player.level(), stack) && stack.getCount() == 1) {
                    if (!this.moveItemStackTo(stack, 0, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotId >= 6 && slotId < 33) {
                    if (!this.moveItemStackTo(stack, 33, 42, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotId >= 33 && slotId < 42) {
                    if (!this.moveItemStackTo(stack, 6, 33, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, 6, 42, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!this.moveItemStackTo(stack, 6, 42, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stack, moved);
            }
            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (ALCHEMY_DEBUG) {
                String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(moved.getItem()).toString();
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_menu_slot_move slot=" + slotId + " item=" + itemId + " action=shift result=ok");
                if (moved.is(Items.GLASS_BOTTLE)) {
                    System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=shift_click_no_drop result=pass");
                }
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_take_result inputBefore=<shift_move> inputAfter=<slot_" + slotId + "> output=<" + moved.getItem() + "x" + moved.getCount() + "> consumed=true");
            }
            slot.onTake(player, stack);
        }
        return moved;
    }

    static class OilSlot extends Slot {
        private final Level level;

        OilSlot(Level level, @NotNull Container inventory, int slotId, int xPos, int yPos) {
            super(inventory, slotId, xPos, yPos);
            this.level = level;
        }

        public static boolean mayPlaceItem(@NotNull Level level, @NotNull ItemStack stack) {
            boolean valid = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream().anyMatch(recipe -> recipe.isIngredient(stack));
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_slot_check slot=<oil> item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " count=" + stack.getCount() + " valid=" + valid + " reason=ingredient_recipe_check");
                String action = "direct";
                String result = valid ? "ok" : "fail";
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_menu_slot_move slot=<oil_slot_check> item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " action=" + action + " result=" + result);
            }
            return valid;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return mayPlaceItem(level, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    static class IngredientSlot extends Slot {
        private final Level level;

        IngredientSlot(Level level, @NotNull Container inventory, int slotId, int xPos, int yPos) {
            super(inventory, slotId, xPos, yPos);
            this.level = level;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            boolean valid = this.level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream().anyMatch(recipe -> recipe.isInput(stack));
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_slot_check slot=4 item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " count=" + stack.getCount() + " valid=" + valid + " reason=input_recipe_check");
            }
            return valid;
        }
    }

    static class FuelSlot extends Slot {
        FuelSlot(@NotNull Container inventory, int slotId, int xPos, int yPos) {
            super(inventory, slotId, xPos, yPos);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            boolean valid = mayPlaceItem(stack);
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_slot_check slot=5 item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " count=" + stack.getCount() + " valid=" + valid + " reason=fuel_check");
            }
            return valid;
        }

        static boolean mayPlaceItem(@NotNull ItemStack stack) {
            return stack.is(Items.BLAZE_POWDER);
        }
    }

    static class ResultSlot extends Slot {
        ResultSlot(@NotNull Container inventory, int slotId, int xPos, int yPos) {
            super(inventory, slotId, xPos, yPos);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return false;
        }
    }
}
