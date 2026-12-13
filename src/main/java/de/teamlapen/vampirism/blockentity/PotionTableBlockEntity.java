package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.items.IExtendedBrewingRecipeRegistry;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.inventory.PotionTableMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Server-owned inventory and brewing state for the Vampirism Potion Table. */
public class PotionTableBlockEntity extends BaseContainerBlockEntity implements ExtendedScreenHandlerFactory, WorldlyContainer {
    private static final int SIZE = 8;
    private static final int[] OUTPUT_SLOTS = {3, 4, 5};
    private static final int[] OUTPUT_SLOTS_EXTENDED = {3, 4, 5, 6, 7};
    private static final int[] SLOTS_FOR_UP = {0, 1, 2};
    private static final int[] SLOTS_FOR_DOWN = {3, 4, 5, 1, 2};
    private static final int[] SLOTS_FOR_DOWN_EXTENDED = {3, 4, 5, 6, 7, 1, 2};
    private static final int[] AUTOMATION_OUTPUT_SLOTS = {3, 4, 5, 0};
    private static final int[] AUTOMATION_OUTPUT_SLOTS_EXTENDED = {3, 4, 5, 6, 7, 0};

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private final BrewingCapabilities capabilities = new BrewingCapabilities();
    @Nullable private UUID ownerId;
    @Nullable private Component ownerName;
    private int brewTime;
    private int fuel;
    @Nullable private Item ingredientId;
    @Nullable private Item extraIngredientId;

    protected final ContainerData syncedProperties = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) { case 0 -> brewTime; case 1 -> fuel; default -> 0; };
        }
        @Override public void set(int index, int value) {
            switch (index) { case 0 -> brewTime = value; case 1 -> fuel = value; }
        }
        @Override public int getCount() { return 2; }
    };

    public PotionTableBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.POTION_TABLE, pos, state);
    }

    @Override public int getContainerSize() { return SIZE; }

    @Override public boolean isEmpty() {
        for (ItemStack stack : items) if (!stack.isEmpty()) return false;
        return true;
    }

    @Override public @NotNull ItemStack getItem(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : ItemStack.EMPTY;
    }

    @Override public @NotNull ItemStack removeItem(int index, int count) {
        ItemStack removed = ContainerHelper.removeItem(items, index, count);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }

    @Override public @NotNull ItemStack removeItemNoUpdate(int index) {
        ItemStack removed = ContainerHelper.takeItem(items, index);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }

    @Override public void setItem(int index, @NotNull ItemStack stack) {
        if (index < 0 || index >= items.size()) return;
        items.set(index, stack);
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
        setChanged();
    }

    @Override public void clearContent() {
        for (int slot = 0; slot < items.size(); slot++) items.set(slot, ItemStack.EMPTY);
        setChanged();
    }

    @Override public boolean canPlaceItem(int index, @NotNull ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (index == 2) return PotionBrewing.isIngredient(stack);
        if (index == 0) return stack.is(Items.BLAZE_POWDER);
        return (index == 1 || index >= 3 && index <= 7)
                && isVanillaBrewingInput(stack) && getItem(index).isEmpty();
    }

    private static boolean isVanillaBrewingInput(@NotNull ItemStack stack) {
        return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)
                || stack.is(Items.LINGERING_POTION) || stack.is(Items.GLASS_BOTTLE);
    }

    @Override public int @NotNull [] getSlotsForFace(@NotNull Direction side) {
        if (side == Direction.UP) return SLOTS_FOR_UP;
        if (side == Direction.DOWN) {
            return capabilities.isMultiTaskBrewing() ? SLOTS_FOR_DOWN_EXTENDED : SLOTS_FOR_DOWN;
        }
        return capabilities.isMultiTaskBrewing() ? AUTOMATION_OUTPUT_SLOTS_EXTENDED : AUTOMATION_OUTPUT_SLOTS;
    }

    @Override public boolean canPlaceItemThroughFace(int index, @NotNull ItemStack stack,
                                                      @Nullable Direction side) {
        return canPlaceItem(index, stack);
    }

    @Override public boolean canTakeItemThroughFace(int index, @NotNull ItemStack stack,
                                                     @NotNull Direction side) {
        return index != 1 && index != 2 || stack.is(Items.GLASS_BOTTLE);
    }

    @Override public boolean stillValid(@NotNull Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    /** Forge-equivalent owner and Hunter-level gate, evaluated on the server before opening. */
    public boolean canOpen(@NotNull Player player) {
        @Nullable IHunterPlayer hunter = VampirismAPI.getHunterPlayer(player).orElse(null);
        if (hunter == null || hunter.getLevel() <= 0) {
            player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            return false;
        }
        if (ownerId == null) {
            setOwner(player);
        } else if (!ownerId.equals(player.getUUID())) {
            player.displayClientMessage(Component.translatable("text.vampirism.potion_table.other", getOwnerName()), true);
            return false;
        }
        deriveCapabilities(hunter);
        return true;
    }

    public void setOwner(@NotNull Player player) {
        ownerId = player.getUUID();
        ownerName = player.getName();
        VampirismAPI.getHunterPlayer(player).ifPresent(this::deriveCapabilities);
        setChanged();
    }

    private @NotNull Component getOwnerName() {
        return ownerName == null ? Component.literal("Unknown") : ownerName;
    }

    @Override protected @NotNull Component getDefaultName() {
        return Component.translatable("container.brewing");
    }

    @Override protected @NotNull AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory) {
        return new PotionTableMenu(id, inventory, ContainerLevelAccess.create(level, worldPosition), this,
                capabilities.isMultiTaskBrewing(), syncedProperties);
    }

    @Override public void writeScreenOpeningData(@NotNull ServerPlayer player, @NotNull FriendlyByteBuf buffer) {
        buffer.writeBoolean(capabilities.isMultiTaskBrewing());
    }

    @Override public @NotNull AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory,
                                                               @NotNull Player player) {
        return createMenu(id, inventory);
    }

    public int getBrewTime() { return brewTime; }
    public int getFuel() { return fuel; }

    @Override public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items);
        brewTime = tag.getShort("BrewTime");
        fuel = tag.getByte("Fuel");
        ownerId = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.contains("owner_name") ? Component.Serializer.fromJsonLenient(tag.getString("owner_name")) : null;
        capabilities.fromByte(tag.getByte("config"));
    }

    @Override protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putShort("BrewTime", (short) brewTime);
        tag.putByte("Fuel", (byte) fuel);
        tag.putByte("config", capabilities.toByte());
        ContainerHelper.saveAllItems(tag, items);
        if (ownerId != null) {
            tag.putUUID("owner", ownerId);
            if (ownerName != null) tag.putString("owner_name", Component.Serializer.toJson(ownerName));
        }
    }

    public static void tick(@NotNull Level level, @NotNull BlockPos pos,
                            @NotNull BlockState state, @NotNull PotionTableBlockEntity be) {
        if (level.isClientSide) return;
        ItemStack fuelStack = be.items.get(0);
        if (be.fuel <= 0 && fuelStack.is(Items.BLAZE_POWDER)) {
            be.fuel = 20;
            fuelStack.shrink(1);
            be.setChanged();
        }

        if (be.ownerId != null && level.getGameTime() % 64 == 0) {
            Player owner = level.getPlayerByUUID(be.ownerId);
            if (owner != null) VampirismAPI.getHunterPlayer(owner).ifPresent(be::deriveCapabilities);
        }

        boolean canBrew = be.canBrew();
        if (be.brewTime > 0) {
            --be.brewTime;
            if (be.brewTime == 0 && canBrew) {
                be.brewPotions();
                be.setChanged();
            } else if (!canBrew || be.ingredientId != be.items.get(2).getItem()
                    || be.extraIngredientId != be.items.get(1).getItem()) {
                be.brewTime = 0;
                be.setChanged();
            }
        } else if (canBrew && be.fuel > 0) {
            --be.fuel;
            be.brewTime = be.capabilities.isSwiftBrewing() ? 400 : 200;
            be.ingredientId = be.items.get(2).getItem();
            be.extraIngredientId = be.items.get(1).getItem();
            be.setChanged();
        }
    }

    private boolean canBrew() {
        ItemStack ingredient = items.get(2);
        int[] outputSlots = capabilities.isMultiTaskBrewing() ? OUTPUT_SLOTS_EXTENDED : OUTPUT_SLOTS;
        return !ingredient.isEmpty() && VampirismAPI.extendedBrewingRecipeRegistry()
                .canBrew(items, ingredient, items.get(1), capabilities, outputSlots);
    }

    private void brewPotions() {
        ItemStack ingredient = items.get(2);
        ItemStack extraIngredient = items.get(1);
        var recipes = VampirismAPI.extendedBrewingRecipeRegistry();
        int[] outputSlots = capabilities.isMultiTaskBrewing() ? OUTPUT_SLOTS_EXTENDED : OUTPUT_SLOTS;
        boolean brewed = recipes.brewPotions(items, ingredient, extraIngredient, capabilities, outputSlots, true);
        if (!brewed) brewed = recipes.brewPotions(items, ingredient, extraIngredient, capabilities, outputSlots, false);
        if (!brewed) return;

        returnCraftingRemainder(ingredient, 2);
        returnCraftingRemainder(extraIngredient, 1);
        level.playSound(null, worldPosition, ModSounds.POTION_TABLE_CRAFTING, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.levelEvent(1035, worldPosition, 0);
    }

    private void returnCraftingRemainder(ItemStack ingredient, int slot) {
        Item item = ingredient.getItem();
        if (!item.hasCraftingRemainingItem()) return;
        ItemStack remainder = new ItemStack(item.getCraftingRemainingItem());
        if (ingredient.isEmpty()) items.set(slot, remainder);
        else if (level != null && !level.isClientSide) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remainder);
        }
    }

    private void deriveCapabilities(@NotNull IHunterPlayer hunter) {
        ISkillHandler<IHunterPlayer> skills = hunter.getSkillHandler();
        capabilities.durableBrewing = skills.isSkillEnabled(HunterSkills.DURABLE_BREWING)
                || skills.isSkillEnabled(HunterSkills.CONCENTRATED_DURABLE_BREWING);
        capabilities.concentratedBrewing = skills.isSkillEnabled(HunterSkills.CONCENTRATED_BREWING)
                || skills.isSkillEnabled(HunterSkills.CONCENTRATED_DURABLE_BREWING);
        capabilities.swiftBrewing = skills.isSkillEnabled(HunterSkills.SWIFT_BREWING);
        capabilities.masterBrewing = skills.isSkillEnabled(HunterSkills.MASTER_BREWER);
        capabilities.efficientBrewing = skills.isSkillEnabled(HunterSkills.EFFICIENT_BREWING);
        capabilities.multiTaskBrewing = skills.isSkillEnabled(HunterSkills.MULTITASK_BREWING);
    }

    private static final class BrewingCapabilities implements IExtendedBrewingRecipeRegistry.IExtendedBrewingCapabilities {
        private boolean durableBrewing;
        private boolean concentratedBrewing;
        private boolean swiftBrewing;
        private boolean masterBrewing;
        private boolean efficientBrewing;
        private boolean multiTaskBrewing;

        @Override public boolean isDurableBrewing() { return durableBrewing; }
        @Override public boolean isConcentratedBrewing() { return concentratedBrewing; }
        @Override public boolean isSwiftBrewing() { return swiftBrewing; }
        @Override public boolean isMasterBrewing() { return masterBrewing; }
        @Override public boolean isEfficientBrewing() { return efficientBrewing; }
        @Override public boolean isMultiTaskBrewing() { return multiTaskBrewing; }

        private void fromByte(byte bits) {
            durableBrewing = (bits & 1) != 0;
            concentratedBrewing = (bits & (1 << 1)) != 0;
            swiftBrewing = (bits & (1 << 2)) != 0;
            masterBrewing = (bits & (1 << 3)) != 0;
            efficientBrewing = (bits & (1 << 4)) != 0;
            multiTaskBrewing = (bits & (1 << 5)) != 0;
        }

        private byte toByte() {
            int bits = (durableBrewing ? 1 : 0) | (concentratedBrewing ? 1 << 1 : 0)
                    | (swiftBrewing ? 1 << 2 : 0) | (masterBrewing ? 1 << 3 : 0)
                    | (efficientBrewing ? 1 << 4 : 0) | (multiTaskBrewing ? 1 << 5 : 0);
            return (byte) bits;
        }
    }
}
