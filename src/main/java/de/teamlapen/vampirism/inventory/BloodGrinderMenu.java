package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import de.teamlapen.vampirism.blockentity.BloodGrinderBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

public class BloodGrinderMenu extends InventoryContainerMenu {
    private static final Predicate<ItemStack> canProcess = BloodConversionRegistry::canBeConverted;
    public static final SelectorInfo[] SELECTOR_INFOS = new SelectorInfo[]{new SelectorInfo(canProcess, 80, 34)};
    private final ContainerData fluidData;

    @SuppressWarnings("DeprecatedIsStillUsed")
    @Deprecated
    public BloodGrinderMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(1), ContainerLevelAccess.NULL, new SimpleContainerData(3));
    }

    public BloodGrinderMenu(int id, @NotNull Inventory playerInventory, @NotNull Container inventory, ContainerLevelAccess worldPosIn) {
        this(id, playerInventory, inventory, worldPosIn,
                inventory instanceof BloodGrinderBlockEntity grinder ? grinder.getFluidData() : new SimpleContainerData(3));
    }

    private BloodGrinderMenu(int id, @NotNull Inventory playerInventory, @NotNull Container inventory,
                             ContainerLevelAccess worldPosIn, @NotNull ContainerData fluidData) {
        super(de.teamlapen.vampirism.core.ModMenus.BLOOD_GRINDER, id, playerInventory, worldPosIn, inventory, SELECTOR_INFOS);
        this.fluidData = fluidData;
        this.addDataSlots(fluidData);
        this.addPlayerSlots(playerInventory);
    }

    public int getFluidAmountMb() {
        return this.fluidData.get(0);
    }

    public int getFluidCapacityMb() {
        return this.fluidData.get(1);
    }

    public int getFluidTypeCode() {
        return this.fluidData.get(2);
    }
}
