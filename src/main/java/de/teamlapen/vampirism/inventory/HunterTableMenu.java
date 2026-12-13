package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryHelper;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.HunterTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.items.PureBloodItem;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Hunter table menu for creating hunter intel consumed by trainer levels.
 */
public class HunterTableMenu extends AbstractContainerMenu {

    private static final int INPUT_SIZE = 4;
    private static final int RESULT_SLOT = 4;
    private static final int PLAYER_SLOT_START = 5;
    private static final int PLAYER_SLOT_END = PLAYER_SLOT_START + 36;

    private final @NotNull ContainerLevelAccess access;
    private final @NotNull SimpleContainer inputSlots;
    private final @NotNull ResultContainer resultSlots = new ResultContainer();
    private final @NotNull Optional<HunterLeveling.HunterTableRequirement> tableRequirement;

    public HunterTableMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, ContainerLevelAccess.NULL);
    }

    public HunterTableMenu(int id, @NotNull Inventory playerInventory, @NotNull ContainerLevelAccess access) {
        super(ModMenus.HUNTER_TABLE, id);
        this.access = access;
        this.inputSlots = new SimpleContainer(INPUT_SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                HunterTableMenu.this.slotsChanged(this);
            }
        };
        int hunterLevel = FactionPlayerHandler.getOpt(playerInventory.player)
                .map(handler -> handler.getCurrentLevel(VReference.HUNTER_FACTION))
                .orElse(0);
        this.tableRequirement = HunterLeveling.getTrainerRequirement(hunterLevel + 1)
                .map(HunterLeveling.HunterTrainerRequirement::tableRequirement);

        this.addSlot(new Slot(inputSlots, 0, 15, 28) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(Items.BOOK);
            }
        });
        this.addSlot(new Slot(inputSlots, 1, 42, 28) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(ModItems.VAMPIRE_FANG);
            }
        });
        this.addSlot(new Slot(inputSlots, 2, 69, 28) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return tableRequirement
                        .filter(req -> req.pureBloodLevel() <= (stack.getItem() instanceof PureBloodItem pureBlood ? pureBlood.getLevel() : -1))
                        .isPresent();
            }
        });
        this.addSlot(new Slot(inputSlots, 3, 96, 28) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(ModItems.VAMPIRE_BOOK);
            }
        });
        this.addSlot(new Slot(resultSlots, 0, 146, 28) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(@NotNull Player player, @NotNull ItemStack stack) {
                super.onTake(player, stack);
                HunterTableMenu.this.tableRequirement.ifPresent(req ->
                        InventoryHelper.removeItems(inputSlots, req.bookQuantity(), req.vampireFangQuantity(),
                                req.pureBloodQuantity(), req.vampireBookQuantity()));
                HunterTableMenu.this.createResult();
            }
        });
        addPlayerSlots(playerInventory, 8, 84);
        createResult();
    }

    public @NotNull Optional<HunterLeveling.HunterTableRequirement> getTableRequirement() {
        return this.tableRequirement.filter(this::doesTableFulfillRequirement);
    }

    public @NotNull Optional<HunterLeveling.HunterTableRequirement> getRequirement() {
        return this.tableRequirement;
    }

    @Override
    public void slotsChanged(@NotNull Container container) {
        super.slotsChanged(container);
        if (container == this.inputSlots) {
            createResult();
        }
    }

    public void createResult() {
        this.tableRequirement.filter(this::isRequirementFulfilled)
                .map(req -> req.resultIntelItem().get().getDefaultInstance())
                .ifPresentOrElse(stack -> this.resultSlots.setItem(0, stack), () -> this.resultSlots.setItem(0, ItemStack.EMPTY));
        this.broadcastChanges();
    }

    private boolean isRequirementFulfilled(@NotNull HunterLeveling.HunterTableRequirement req) {
        return this.inputSlots.countItem(Items.BOOK) >= req.bookQuantity()
                && this.inputSlots.countItem(ModItems.VAMPIRE_FANG) >= req.vampireFangQuantity()
                && countPureBlood(req) >= req.pureBloodQuantity()
                && this.inputSlots.countItem(ModItems.VAMPIRE_BOOK) >= req.vampireBookQuantity();
    }

    private int countPureBlood(@NotNull HunterLeveling.HunterTableRequirement req) {
        return IntStream.range(req.pureBloodLevel(), 5)
                .mapToObj(PureBloodItem::getBloodItemForLevel)
                .mapToInt(this.inputSlots::countItem)
                .sum();
    }

    public boolean doesTableFulfillRequirement(@NotNull HunterLeveling.HunterTableRequirement req) {
        return req.requiredTableTier() <= this.access.evaluate((level, pos) -> {
            BlockState state = level.getBlockState(pos);
            return state.hasProperty(HunterTableBlock.VARIANT) ? state.getValue(HunterTableBlock.VARIANT).tier : 0;
        }, 0);
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return this.access.evaluate((level, pos) -> level.getBlockState(pos).is(ModBlocks.HUNTER_TABLE)
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            result = slotStack.copy();
            if (index == RESULT_SLOT) {
                if (!this.moveItemStackTo(slotStack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, result);
            } else if (index < PLAYER_SLOT_START) {
                if (!this.moveItemStackTo(slotStack, PLAYER_SLOT_START, PLAYER_SLOT_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(slotStack, 0, INPUT_SIZE, false)) {
                return ItemStack.EMPTY;
            }

            if (slotStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, slotStack);
        }
        return result;
    }

    @Override
    public void removed(@NotNull Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.inputSlots));
    }

    private void addPlayerSlots(@NotNull Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(inventory, col, x + col * 18, y + 58));
        }
    }
}
