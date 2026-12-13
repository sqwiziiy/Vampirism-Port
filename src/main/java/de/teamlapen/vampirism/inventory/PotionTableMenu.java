package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.core.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Phase 43: Potion Table menu (screen handler).
 *
 * <p>Slot layout (non-extended, 6 slots):
 * <pre>
 *   0  – blaze powder fuel       (x=23, y=14)
 *   1  – extra ingredient        (x=101, y=16)
 *   2  – main ingredient         (x=126, y=8)
 *   3  – bottle slot             (x=148, y=59)
 *   4  – bottle slot             (x=126, y=59)
 *   5  – bottle slot             (x=104, y=59)
 * </pre>
 *
 * <p>Predicates reference {@link VampirismAPI#extendedBrewingRecipeRegistry()} lazily (evaluated on item insertion,
 * after the API is fully set up) so static initialisation is safe.
 */
public class PotionTableMenu extends InventoryContainerMenu {

    public static final SelectorInfo[] SELECTOR_INFOS;
    public static final SelectorInfo[] SELECTOR_INFOS_EXTENDED;

    static {
        SELECTOR_INFOS = new SelectorInfo[6];
        SELECTOR_INFOS_EXTENDED = new SelectorInfo[8];

        // slot 0: blaze powder fuel
        SELECTOR_INFOS[0] = SELECTOR_INFOS_EXTENDED[0] =
                new SelectorInfo(Ingredient.of(Items.BLAZE_POWDER), 23, 14);

        // slot 1: extra (vampirism) ingredient
        SELECTOR_INFOS[1] = SELECTOR_INFOS_EXTENDED[1] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidExtraIngredient(stack), 101, 16);

        // slot 2: main ingredient
        SELECTOR_INFOS[2] = SELECTOR_INFOS_EXTENDED[2] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidIngredient(stack), 126, 8);

        // slots 3-5: bottle input/output
        SELECTOR_INFOS[3] = SELECTOR_INFOS_EXTENDED[3] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidInput(stack), 148, 59);
        SELECTOR_INFOS[4] = SELECTOR_INFOS_EXTENDED[4] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidInput(stack), 126, 59);
        SELECTOR_INFOS[5] = SELECTOR_INFOS_EXTENDED[5] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidInput(stack), 104, 59);

        // extended-only slots 6-7
        SELECTOR_INFOS_EXTENDED[6] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidInput(stack), 82, 59);
        SELECTOR_INFOS_EXTENDED[7] =
                new SelectorInfo(stack -> VampirismAPI.extendedBrewingRecipeRegistry().isValidInput(stack), 60, 59);
    }

    private final boolean extended;
    private final @NotNull ContainerData syncedProperties;
    private final @NotNull Container tableInventory;

    /**
     * Full constructor used by the block entity.
     */
    public PotionTableMenu(int id, @NotNull Inventory playerInventory, ContainerLevelAccess worldPos,
                           @NotNull Container inventory, boolean extended, @Nullable ContainerData syncedProperties) {
        super(ModMenus.POTION_TABLE, id, playerInventory, worldPos, inventory,
                extended ? SELECTOR_INFOS_EXTENDED : SELECTOR_INFOS);
        this.tableInventory = inventory;
        this.syncedProperties = syncedProperties == null ? new SimpleContainerData(2) : syncedProperties;
        this.extended = extended;
        addPlayerSlots(playerInventory);
        this.addDataSlots(this.syncedProperties);
    }

    /**
     * Simple constructor used by {@link net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry}
     * (client-side menu reconstruction from packet).
     */
    @SuppressWarnings("DeprecatedIsStillUsed")
    @Deprecated
    public PotionTableMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, ContainerLevelAccess.NULL, new SimpleContainer(6), false, null);
    }

    /** Client constructor for the six/eight-slot mode sent by the server on open. */
    public PotionTableMenu(int id, @NotNull Inventory playerInventory, @NotNull FriendlyByteBuf openingData) {
        this(id, playerInventory, openingData.readBoolean());
    }

    private PotionTableMenu(int id, @NotNull Inventory playerInventory, boolean extended) {
        this(id, playerInventory, ContainerLevelAccess.NULL, new SimpleContainer(extended ? 8 : 6), extended, null);
    }

    public int getBrewTime() { return syncedProperties.get(0); }

    public int getFuelTime() { return syncedProperties.get(1); }

    public boolean isExtendedTable() { return this.extended; }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return tableInventory.stillValid(player);
    }

    @Override
    protected boolean isSlotEnabled(int id) {
        return id <= 5 || this.isExtendedTable();
    }
}
