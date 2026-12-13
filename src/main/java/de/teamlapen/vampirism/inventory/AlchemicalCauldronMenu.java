package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.blockentity.AlchemicalCauldronBlockEntity;
import de.teamlapen.vampirism.core.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public class AlchemicalCauldronMenu extends AbstractContainerMenu {

    private static final int MACHINE_SLOT_COUNT = 4;
    private static final int INV_START = MACHINE_SLOT_COUNT;
    private static final int INV_END = INV_START + 27;
    private static final int HOTBAR_START = INV_END;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Container container;
    private final ContainerData data;

    @SuppressWarnings("DeprecatedIsStillUsed")
    @Deprecated
    public AlchemicalCauldronMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(4), new SimpleContainerData(4), ContainerLevelAccess.NULL);
    }

    public AlchemicalCauldronMenu(int id, @NotNull Inventory playerInventory, @NotNull Container inv, @NotNull ContainerData data, ContainerLevelAccess worldPos) {
        super(ModMenus.ALCHEMICAL_CAULDRON, id);
        checkContainerSize(inv, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, 4);
        this.container = inv;
        this.data = data;
        inv.startOpen(playerInventory.player);

        this.addSlot(new Slot(inv, 0, 44, 17));
        this.addSlot(new Slot(inv, 1, 68, 17));
        this.addSlot(new FurnaceResultSlot(playerInventory.player, inv, 2, 116, 35) {
            @Override
            protected void checkTakeAchievements(@NotNull ItemStack stack) {
                super.checkTakeAchievements(stack);
                if (inv instanceof AlchemicalCauldronBlockEntity cauldron
                        && playerInventory.player instanceof ServerPlayer serverPlayer) {
                    cauldron.awardUsedRecipesAndPopExperience(serverPlayer);
                }
            }
        });
        this.addSlot(new Slot(inv, 3, 56, 53) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return AlchemicalCauldronMenu.this.isFuel(stack);
            }
        });

        for (int row = 0; row < 3; ++row) {
            for (int column = 0; column < 9; ++column) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }

        for (int column = 0; column < 9; ++column) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 142));
        }

        this.addDataSlots(data);
    }

    public boolean isFuel(@NotNull ItemStack stack) {
        return AbstractFurnaceBlockEntity.isFuel(stack);
    }

    public boolean isLit() {
        return data.get(0) > 0;
    }

    public int getLitProgress() {
        int burnTime = data.get(0);
        int burnDuration = data.get(1);
        if (burnDuration == 0) {
            burnDuration = 200;
        }
        return burnTime * 13 / burnDuration;
    }

    public int getBurnProgress() {
        int cookTime = data.get(2);
        int cookTimeTotal = data.get(3);
        return cookTimeTotal != 0 && cookTime != 0 ? cookTime * 24 / cookTimeTotal : 0;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return container.stillValid(player);
    }

    @NotNull
    @Override
    public ItemStack quickMoveStack(@NotNull Player playerEntity, int index) {
        ItemStack stackCopy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            stackCopy = slotStack.copy();
            if (index == 2) {
                if (!this.moveItemStackTo(slotStack, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, stackCopy);
            } else if (index != 1 && index != 0 && index != 3) {
                if (this.isFuel(slotStack)) {
                    if (!this.moveItemStackTo(slotStack, 3, MACHINE_SLOT_COUNT, false)) {
                        return ItemStack.EMPTY;
                    }

                } else if (!this.moveItemStackTo(slotStack, 0, 2, false)) {
                    return ItemStack.EMPTY;

                } else if (index >= INV_START && index < INV_END) {
                    if (!this.moveItemStackTo(slotStack, HOTBAR_START, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= HOTBAR_START && index < HOTBAR_END && !this.moveItemStackTo(slotStack, INV_START, INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(slotStack, INV_START, HOTBAR_END, false)) {
                return ItemStack.EMPTY;
            }

            if (slotStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == stackCopy.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(playerEntity, slotStack);
        }

        return stackCopy;
    }
}
