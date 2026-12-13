package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.MinionInventory;
import de.teamlapen.vampirism.entity.minion.management.MinionTasks;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class MinionMenu extends AbstractContainerMenu {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    protected final @Nullable MinionInventoryAccess minion;
    private final int extraSlots;
    private final @NotNull List<TaskOption> taskOptions;

    public MinionMenu(int id, @NotNull Inventory playerInventory, @NotNull FriendlyByteBuf buf) {
        this(id, playerInventory, resolveMinion(playerInventory, buf.readVarInt()), buf.readVarInt());
    }

    public MinionMenu(int id, @NotNull Inventory playerInventory, @Nullable MinionInventoryAccess minion) {
        this(id, playerInventory, minion, minion == null ? 9 : minion.getMinionInventory().getAvailableSize());
    }

    private MinionMenu(int id, @NotNull Inventory playerInventory, @Nullable MinionInventoryAccess minion, int availableSize) {
        super(ModMenus.MINION, id);
        this.minion = minion;
        MinionInventory inventory = minion == null ? new MinionInventory() : minion.getMinionInventory();
        inventory.setAvailableSize(availableSize);
        this.extraSlots = inventory.getAvailableSize();
        this.taskOptions = createTaskOptions(playerInventory.player, minion);
        addMinionSlots(inventory, minion);
        addPlayerSlots(playerInventory, 27, 103);
    }

    public @Nullable MinionInventoryAccess getMinion() {
        return minion;
    }

    public int getExtraSlots() {
        return extraSlots;
    }

    public @NotNull MinionCommandState getSelectedTask() {
        return minion == null ? MinionCommandState.STAY : minion.getCommandState();
    }

    public @NotNull ResourceLocation getSelectedTaskId() {
        if (minion instanceof VampireMinionEntity vampireMinion && vampireMinion.getActiveTaskId() != null) {
            return vampireMinion.getActiveTaskId();
        }
        return getSelectedTask().taskId();
    }

    public @NotNull Component getSelectedTaskLabel() {
        ResourceLocation selectedTaskId = getSelectedTaskId();
        var task = RegUtil.getMinionTask(selectedTaskId);
        return task != null ? task.getName() : Component.translatable("minion_task." + selectedTaskId.getNamespace() + "." + selectedTaskId.getPath());
    }

    public @NotNull List<TaskOption> getTaskOptions() {
        return taskOptions;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return minion != null
                && minion.asLivingEntity().isAlive()
                && minion.isOwnedBy(player)
                && player.distanceToSqr(minion.asLivingEntity()) < 64.0D;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int slotIndex) {
        Slot slot = this.slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack original = slot.getItem();
        ItemStack copy = original.copy();
        int minionSlots = 6 + extraSlots;
        if (slotIndex < minionSlots) {
            if (!this.moveItemStackTo(original, minionSlots, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(original, 0, minionSlots, false)) {
            return ItemStack.EMPTY;
        }
        if (original.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (original.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, original);
        return copy;
    }

    private void addMinionSlots(@NotNull MinionInventory inventory, @Nullable MinionInventoryAccess minion) {
        Predicate<ItemStack> mainHandPredicate = minion == null
                ? stack -> true
                : minion.getEquipmentPredicate(EquipmentSlot.MAINHAND).and(stack -> net.minecraft.world.entity.Mob.getEquipmentSlotForItem(stack) == EquipmentSlot.MAINHAND);
        Predicate<ItemStack> offhandPredicate = minion == null
                ? stack -> true
                : minion.getEquipmentPredicate(EquipmentSlot.OFFHAND).and(stack ->
                        net.minecraft.world.entity.Mob.getEquipmentSlotForItem(stack) == EquipmentSlot.OFFHAND || stack.getUseAnimation() == UseAnim.DRINK || stack.getUseAnimation() == UseAnim.EAT);

        addSlot(new HandSlot(this, inventory, 0, 7, 60, mainHandPredicate, EquipmentSlot.MAINHAND, 1, minion));
        addSlot(new HandSlot(this, inventory, 1, 7, 78, offhandPredicate, EquipmentSlot.OFFHAND, 5, minion));
        addSlot(new ArmorSlot(this, inventory, 2, 81, 22, EquipmentSlot.FEET, minion));
        addSlot(new ArmorSlot(this, inventory, 3, 63, 22, EquipmentSlot.LEGS, minion));
        addSlot(new ArmorSlot(this, inventory, 4, 45, 22, EquipmentSlot.CHEST, minion));
        addSlot(new ArmorSlot(this, inventory, 5, 27, 22, EquipmentSlot.HEAD, minion));
        for (int i = 0; i < extraSlots; i++) {
            addSlot(new Slot(inventory, 6 + i, 27 + 18 * (i / 3), 42 + 18 * (i % 3)));
        }
    }

    private void addPlayerSlots(@NotNull Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; ++row) {
            for (int column = 0; column < 9; ++column) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9, x + column * 18, y + row * 18));
            }
        }
        for (int column = 0; column < 9; ++column) {
            this.addSlot(new Slot(inventory, column, x + column * 18, y + 58));
        }
    }

    private static @Nullable MinionInventoryAccess resolveMinion(@NotNull Inventory playerInventory, int entityId) {
        Entity entity = playerInventory.player.level().getEntity(entityId);
        return entity instanceof MinionInventoryAccess access ? access : null;
    }

    public record TaskOption(@NotNull ResourceLocation id, @NotNull Component label, boolean available, @NotNull String reason) {
    }

    private static @NotNull List<TaskOption> createTaskOptions(@NotNull Player player, @Nullable MinionInventoryAccess minion) {
        List<TaskOption> options = new ArrayList<>();
        if (minion == null) {
            return options;
        }
        var handler = FactionPlayerHandler.getOpt(player).orElse(null);
        options.add(taskOption(new ResourceLocation("vampirism", "follow_lord"), "ok", handler));
        options.add(taskOption(new ResourceLocation("vampirism", "stay"), "ok", handler));
        options.add(taskOption(new ResourceLocation("vampirism", "defend_area"), "ok", handler));
        if (minion instanceof VampireMinionEntity) {
            options.add(taskOption(new ResourceLocation("vampirism", "collect_blood"), "ok", handler));
        } else if (minion instanceof HunterMinionEntity) {
            options.add(taskOption(new ResourceLocation("vampirism", "collect_hunter_items"), "ok", handler));
        }
        options.add(taskOption(new ResourceLocation("vampirism", "protect_lord"), "ok", handler));
        return options;
    }

    private static @NotNull TaskOption taskOption(@NotNull ResourceLocation taskId, @NotNull String defaultReason, @Nullable FactionPlayerHandler handler) {
        var task = RegUtil.getMinionTask(taskId);
        if (task == null) {
            return new TaskOption(taskId, Component.translatable("minion_task." + taskId.getNamespace() + "." + taskId.getPath()), false, "missing_task");
        }
        boolean available = handler != null && handler.getCurrentFactionPlayer()
                .map(player -> task.isAvailable(player.getFaction(), handler))
                .orElse(false);
        return new TaskOption(taskId, task.getName(), available, available ? "ok" : defaultReason);
    }

    private static class FilteredSlot extends Slot {
        private final @Nullable MinionMenu menu;
        private final Predicate<ItemStack> predicate;
        protected final @Nullable MinionInventoryAccess minion;
        private final @Nullable EquipmentSlot equipmentSlot;
        private final int stackLimit;

        private FilteredSlot(@Nullable MinionMenu menu, @NotNull Container container, int slot, int x, int y, @NotNull Predicate<ItemStack> predicate, int stackLimit, @Nullable MinionInventoryAccess minion, @Nullable EquipmentSlot equipmentSlot) {
            super(container, slot, x, y);
            this.menu = menu;
            this.predicate = predicate;
            this.stackLimit = stackLimit;
            this.minion = minion;
            this.equipmentSlot = equipmentSlot;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            boolean result = predicate.test(stack);
            if (this.equipmentSlot != null && this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
                logMinionDebug("armor_may_place slot={} equipment={} stack={} result={}",
                        this.getContainerSlot(),
                        this.equipmentSlot,
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()),
                        result);
            }
            return result;
        }

        @Override
        public int getMaxStackSize() {
            return stackLimit;
        }

        @Override
        public int getMaxStackSize(@NotNull ItemStack stack) {
            return Math.min(stack.getMaxStackSize(), stackLimit);
        }

        @Override
        public void set(@NotNull ItemStack stack) {
            if (this.equipmentSlot != null && this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
                logMinionDebug("armor_click_before uiSlot={} carried={} slotStack={} entityStack={} invStack={}",
                        this.getContainerSlot(),
                        stack,
                        this.getItem(),
                        this.minion == null ? ItemStack.EMPTY : this.minion.asLivingEntity().getItemBySlot(this.equipmentSlot),
                        this.minion == null ? ItemStack.EMPTY : this.minion.getMinionInventory().getItem(this.getContainerSlot()));
            }
            super.set(stack);
            syncEquipment(stack);
        }

        @Override
        public void setByPlayer(@NotNull ItemStack stack) {
            if (this.equipmentSlot != null && this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
                logMinionDebug("armor_click_before uiSlot={} carried={} slotStack={} entityStack={} invStack={}",
                        this.getContainerSlot(),
                        stack,
                        this.getItem(),
                        this.minion == null ? ItemStack.EMPTY : this.minion.asLivingEntity().getItemBySlot(this.equipmentSlot),
                        this.minion == null ? ItemStack.EMPTY : this.minion.getMinionInventory().getItem(this.getContainerSlot()));
            }
            super.setByPlayer(stack);
            syncEquipment(stack);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            syncEquipment(this.getItem());
        }

        private void syncEquipment(@NotNull ItemStack stack) {
            if (this.minion == null || this.equipmentSlot == null) {
               return;
            }
            if (this.minion.asLivingEntity().level().isClientSide()) {
               if (this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
                   logMinionDebug("armor_slot_changed side=client uiSlot={} container={}",
                           this.getContainerSlot(),
                           this.getItem());
               }
               return;
            }
            if (this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
               logMinionDebug("armor_slot_set side=server uiSlot={} oldContainer={} oldEntity={} new={}",
                       this.getContainerSlot(),
                       this.minion.getMinionInventory().getItem(this.getContainerSlot()),
                       this.minion.asLivingEntity().getItemBySlot(this.equipmentSlot),
                       stack);
            }
            this.minion.asLivingEntity().setItemSlot(this.equipmentSlot, stack.copy());
            if (this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
               logMinionDebug("armor_slot_changed side=server uiSlot={} container={} entity={}",
                       this.getContainerSlot(),
                       this.minion.getMinionInventory().getItem(this.getContainerSlot()),
                       this.minion.asLivingEntity().getItemBySlot(this.equipmentSlot));
            }
            this.minion.syncToTrackingPlayers();
            if (this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
               logMinionDebug("armor_broadcast side=server uiSlot={} slotGetItem={}", this.getContainerSlot(), this.getItem());
            }
            if (this.menu != null) {
               this.menu.broadcastChanges();
            }
        }
    }

    private static class HandSlot extends FilteredSlot {
        private HandSlot(@Nullable MinionMenu menu, @NotNull Container container, int slot, int x, int y, @NotNull Predicate<ItemStack> predicate, @NotNull EquipmentSlot equipmentSlot, int stackLimit, @Nullable MinionInventoryAccess minion) {
            super(menu, container, slot, x, y, predicate, stackLimit, minion, equipmentSlot);
        }
    }

    private static class ArmorSlot extends FilteredSlot {
        private final EquipmentSlot equipmentSlot;

        private ArmorSlot(@Nullable MinionMenu menu, @NotNull Container container, int slot, int x, int y, @NotNull EquipmentSlot equipmentSlot, @Nullable MinionInventoryAccess minion) {
            super(menu, container, slot, x, y,
                    stack -> {
                        if (net.minecraft.world.entity.Mob.getEquipmentSlotForItem(stack) != equipmentSlot) {
                            return false;
                        }
                        if (minion == null) {
                            return true;
                        }
                        return minion.getEquipmentPredicate(equipmentSlot).test(stack);
                    },
                    1, minion, equipmentSlot);
            this.equipmentSlot = equipmentSlot;
            if (minion != null) {
                String side = minion.asLivingEntity().level().isClientSide() ? "client" : "server";
                logMinionDebug("armor_menu_construct side={} entity={} slot={} equipment={} containerStack={} entityStack={}",
                        side,
                        minion.asLivingEntity().getUUID(),
                        this.getContainerSlot(),
                        this.equipmentSlot,
                        minion.getMinionInventory().getItem(this.getContainerSlot()),
                        minion.asLivingEntity().getItemBySlot(this.equipmentSlot));
            }
        }

        @Override
        public @NotNull ItemStack getItem() {
            ItemStack stack = super.getItem();
            if (this.equipmentSlot != null && this.equipmentSlot.getType() == EquipmentSlot.Type.ARMOR) {
                logMinionDebug("armor_slot_get side={} uiSlot={} returned={} source=container",
                        this.minion != null && this.minion.asLivingEntity().level().isClientSide() ? "client" : "server",
                        this.getContainerSlot(),
                        stack);
            }
            return stack;
        }

        @Override
        public @Nullable com.mojang.datafixers.util.Pair<net.minecraft.resources.ResourceLocation, net.minecraft.resources.ResourceLocation> getNoItemIcon() {
            return switch (equipmentSlot) {
                case HEAD -> com.mojang.datafixers.util.Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_HELMET);
                case CHEST -> com.mojang.datafixers.util.Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE);
                case LEGS -> com.mojang.datafixers.util.Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS);
                case FEET -> com.mojang.datafixers.util.Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS);
                default -> null;
            };
        }
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
