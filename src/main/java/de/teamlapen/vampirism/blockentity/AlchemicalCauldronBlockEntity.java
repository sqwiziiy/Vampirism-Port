package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.blocks.AlchemicalCauldronBlock;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.inventory.AlchemicalCauldronMenu;
import de.teamlapen.vampirism.recipes.AlchemicalCauldronFluidStorage;
import de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Four-slot Alchemical Cauldron inventory.
 *
 * <p>Slots match Forge:
 * <ul>
 *   <li>0: item ingredient or fluid container</li>
 *   <li>1: ingredient</li>
 *   <li>2: result</li>
 *   <li>3: fuel</li>
 * </ul>
 */
public class AlchemicalCauldronBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {

    private static final int SLOT_LIQUID = 0;
    private static final int SLOT_INGREDIENT = 1;
    private static final int SLOT_RESULT = 2;
    private static final int SLOT_FUEL = 3;
    private static final int DATA_BURN_TIME = 0;
    private static final int DATA_BURN_DURATION = 1;
    private static final int DATA_COOK_TIME = 2;
    private static final int DATA_COOK_TIME_TOTAL = 3;

    private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    private final AlchemicalCauldronRecipeUseTracker recipeUseTracker = new AlchemicalCauldronRecipeUseTracker();
    private final int[] data = new int[]{0, 0, 0, 200};
    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return data[index];
        }

        @Override
        public void set(int index, int value) {
            data[index] = value;
        }

        @Override
        public int getCount() {
            return data.length;
        }
    };

    @Nullable
    private UUID ownerID;
    @Nullable
    private String ownerName;

    public AlchemicalCauldronBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.ALCHEMICAL_CAULDRON, pos, state);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull AlchemicalCauldronBlockEntity blockEntity) {
        boolean wasBurning = blockEntity.isBurning();
        boolean dirty = false;
        if (wasBurning) {
            blockEntity.data[DATA_BURN_TIME]--;
        }

        ItemStack fuel = blockEntity.items.get(SLOT_FUEL);
        boolean hasInputs = !blockEntity.items.get(SLOT_LIQUID).isEmpty()
                && !blockEntity.items.get(SLOT_INGREDIENT).isEmpty();
        Optional<AlchemicalCauldronRecipe> recipe = hasInputs
                ? level.getRecipeManager().getRecipeFor(ModRecipes.ALCHEMICAL_CAULDRON_TYPE, blockEntity, level)
                : Optional.empty();

        if (blockEntity.isBurning() || !fuel.isEmpty() && recipe.isPresent()) {
            if (!blockEntity.isBurning()
                    && recipe.isPresent()
                    && blockEntity.canBurn(level, recipe.get())
                    && blockEntity.canPlayerCook(recipe.get())) {
                blockEntity.data[DATA_BURN_TIME] = getBurnDuration(fuel);
                blockEntity.data[DATA_BURN_DURATION] = blockEntity.data[DATA_BURN_TIME];
                if (blockEntity.isBurning()) {
                    dirty = true;
                    consumeItemWithRemainder(blockEntity.items, SLOT_FUEL, level, pos);
                }
            }

            if (blockEntity.isBurning()
                    && recipe.isPresent()
                    && blockEntity.canBurn(level, recipe.get())
                    && blockEntity.canPlayerCook(recipe.get())) {
                blockEntity.data[DATA_COOK_TIME]++;
                blockEntity.data[DATA_COOK_TIME_TOTAL] = recipe.get().getCookingTime();
                if (blockEntity.data[DATA_COOK_TIME] >= blockEntity.data[DATA_COOK_TIME_TOTAL]) {
                    blockEntity.data[DATA_COOK_TIME] = 0;
                    blockEntity.finishCooking(level, pos, recipe.get());
                    dirty = true;
                }
            } else {
                blockEntity.data[DATA_COOK_TIME] = 0;
            }
        } else if (!blockEntity.isBurning() && blockEntity.data[DATA_COOK_TIME] > 0) {
            blockEntity.data[DATA_COOK_TIME] = Mth.clamp(blockEntity.data[DATA_COOK_TIME] - 2, 0,
                    blockEntity.data[DATA_COOK_TIME_TOTAL]);
        }

        if (wasBurning != blockEntity.isBurning()) {
            dirty = true;
        }
        if (dirty) {
            blockEntity.setChanged();
        }
    }

    public boolean canOpen(@NotNull Player player) {
        if (!stillValid(player)) {
            return false;
        }
        if (!Helper.isHunter(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            return false;
        }
        boolean hasAlchemy = VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(hunter -> hunter.getSkillHandler().isSkillEnabled(HunterSkills.BASIC_ALCHEMY))
                .orElse(false);
        if (!hasAlchemy) {
            player.displayClientMessage(Component.translatable("text.vampirism.not_learned"), true);
            return false;
        }
        if (ownerID == null) {
            setOwnerID(player);
            return true;
        }
        if (ownerID.equals(player.getUUID())) {
            return true;
        }
        player.displayClientMessage(Component.translatable("text.vampirism.alchemical_cauldron.other", getOwnerName()), true);
        return false;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    public void setOwnerID(@NotNull Player player) {
        ownerID = player.getUUID();
        ownerName = player.getName().getString();
        setChanged();
    }

    public @NotNull Component getOwnerName() {
        return Component.literal(ownerName == null ? "Unknown" : ownerName);
    }

    public int getLiquidColorClient() {
        return ModRecipes.getLiquidColor(items.get(SLOT_LIQUID));
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public @NotNull ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public @NotNull ItemStack removeItem(int slot, int amount) {
        ItemStack stack = ContainerHelper.removeItem(items, slot, amount);
        if (!stack.isEmpty()) {
            setChanged();
        }
        return stack;
    }

    @Override
    public @NotNull ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, @NotNull ItemStack stack) {
        ItemStack old = items.get(slot);
        boolean same = !stack.isEmpty() && ItemStack.isSameItemSameTags(stack, old);
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        if ((slot == SLOT_LIQUID || slot == SLOT_INGREDIENT) && !same) {
            data[DATA_COOK_TIME] = 0;
        }
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
        return AlchemicalCauldronSidedPolicy.canPlace(slot, AbstractFurnaceBlockEntity.isFuel(stack),
                stack.is(net.minecraft.world.item.Items.BUCKET),
                slot == SLOT_INGREDIENT && items.get(SLOT_INGREDIENT).is(net.minecraft.world.item.Items.BUCKET));
    }

    @Override
    public int[] getSlotsForFace(@NotNull Direction side) {
        return AlchemicalCauldronSidedPolicy.slotsForFace(toSidedPolicyFace(side));
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, @NotNull ItemStack stack, @NotNull Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, @NotNull ItemStack stack, @NotNull Direction side) {
        return AlchemicalCauldronSidedPolicy.canTake(slot, toSidedPolicyFace(side),
                stack.is(net.minecraft.world.item.Items.WATER_BUCKET) || stack.is(net.minecraft.world.item.Items.BUCKET));
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        data[DATA_BURN_TIME] = tag.getInt("BurnTime");
        data[DATA_BURN_DURATION] = tag.getInt("BurnDuration");
        data[DATA_COOK_TIME] = tag.getInt("CookTime");
        data[DATA_COOK_TIME_TOTAL] = tag.contains("CookTimeTotal") ? tag.getInt("CookTimeTotal") : 200;
        recipeUseTracker.clear();
        if (tag.contains("RecipesUsed", Tag.TAG_COMPOUND)) {
            CompoundTag recipesUsed = tag.getCompound("RecipesUsed");
            int loadedEntries = 0;
            for (String recipeId : recipesUsed.getAllKeys()) {
                if (loadedEntries++ >= 1_024) {
                    break;
                }
                if (recipesUsed.contains(recipeId, Tag.TAG_INT)) {
                    recipeUseTracker.loadEntry(recipeId, recipesUsed.getInt(recipeId));
                }
            }
        }
        ownerID = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.contains("owner_name") ? tag.getString("owner_name") : null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("BurnTime", data[DATA_BURN_TIME]);
        tag.putInt("BurnDuration", data[DATA_BURN_DURATION]);
        tag.putInt("CookTime", data[DATA_COOK_TIME]);
        tag.putInt("CookTimeTotal", data[DATA_COOK_TIME_TOTAL]);
        CompoundTag recipesUsed = new CompoundTag();
        recipeUseTracker.snapshot().forEach(recipesUsed::putInt);
        tag.put("RecipesUsed", recipesUsed);
        if (ownerID != null) {
            tag.putUUID("owner", ownerID);
        }
        if (ownerName != null) {
            tag.putString("owner_name", ownerName);
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        ContainerHelper.saveAllItems(tag, items);
        if (ownerID != null) {
            tag.putUUID("owner", ownerID);
        }
        if (ownerName != null) {
            tag.putString("owner_name", ownerName);
        }
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState old = level.getBlockState(worldPosition);
        if (old.getBlock() instanceof AlchemicalCauldronBlock) {
            BlockState updated = old
                    .setValue(AlchemicalCauldronBlock.LIT, isBurning())
                    .setValue(AlchemicalCauldronBlock.LIQUID, items.get(SLOT_LIQUID).isEmpty() ? 0 : isBurning() ? 2 : 1);
            if (!updated.equals(old)) {
                level.setBlock(worldPosition, updated, 3);
            } else {
                level.sendBlockUpdated(worldPosition, old, updated, 2);
            }
        }
    }

    @Override
    protected @NotNull Component getDefaultName() {
        return Component.translatable("tile.vampirism.alchemical_cauldron");
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("tile.vampirism.alchemical_cauldron.display",
                getOwnerName(),
                Component.translatable("tile.vampirism.alchemical_cauldron"));
    }

    @Override
    protected @NotNull AbstractContainerMenu createMenu(int id, @NotNull Inventory playerInventory) {
        return new AlchemicalCauldronMenu(id, playerInventory, this, dataAccess,
                level == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(level, worldPosition));
    }

    private boolean isBurning() {
        return data[DATA_BURN_TIME] > 0;
    }

    private boolean canBurn(@NotNull Level level, @NotNull AlchemicalCauldronRecipe recipe) {
        if (!recipe.matches(this, level)) {
            return false;
        }
        ItemStack result = recipe.getResultItem(level.registryAccess());
        if (result.isEmpty()) {
            return false;
        }
        ItemStack output = items.get(SLOT_RESULT);
        if (output.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameTags(output, result)) {
            return false;
        }
        return AlchemicalCauldronOutputPolicy.canAppend(output.getCount(), result.getCount(),
                Math.min(output.getMaxStackSize(), getMaxStackSize()));
    }

    private boolean canPlayerCook(@NotNull AlchemicalCauldronRecipe recipe) {
        if (level == null || ownerID == null) {
            return false;
        }
        Player player = level.getPlayerByUUID(ownerID);
        if (player == null || !player.isAlive()) {
            return false;
        }
        return VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(hunter -> recipe.canBeCooked(hunter.getLevel(), hunter.getSkillHandler()))
                .orElse(false);
    }

    private boolean finishCooking(@NotNull Level level, @NotNull BlockPos pos, @NotNull AlchemicalCauldronRecipe recipe) {
        if (!canBurn(level, recipe) || !canPlayerCook(recipe)) {
            return false;
        }
        if (recipe.usesGenericFluid()) {
            if (!consumeGenericFluid(recipe)) {
                return false;
            }
        } else {
            consumeLiquid(recipe, level, pos);
        }
        ItemStack result = recipe.getResultItem(level.registryAccess()).copy();
        ItemStack output = items.get(SLOT_RESULT);
        if (output.isEmpty()) {
            items.set(SLOT_RESULT, result);
        } else {
            output.grow(result.getCount());
        }

        items.get(SLOT_INGREDIENT).shrink(1);
        recipeUseTracker.record(recipe.getId().toString());
        return true;
    }

    private boolean consumeGenericFluid(@NotNull AlchemicalCauldronRecipe recipe) {
        if (recipe.getGenericFluid() == null || level == null || level.isClientSide()) {
            return false;
        }
        FluidVariant requiredFluid = FluidVariant.of(recipe.getGenericFluid());
        long requiredAmount = recipe.getGenericFluidAmountDroplets();
        CauldronItemSlotStorage itemSlot = new CauldronItemSlotStorage(SLOT_LIQUID);
        ContainerItemContext context = ContainerItemContext.ofSingleSlot(itemSlot);
        Storage<FluidVariant> fluidStorage = context.find(FluidStorage.ITEM);
        if (fluidStorage == null) {
            return false;
        }
        try (Transaction transaction = Transaction.openOuter()) {
            long drained = AlchemicalCauldronFluidStorage.acceptedDrain(
                    fluidStorage, requiredFluid, requiredAmount, transaction);
            if (drained <= 0) {
                return false;
            }
            transaction.commit();
            return true;
        }
    }

    /** Awards recipe unlocks and furnace-style XP once for the saved cook counts. */
    public void awardUsedRecipesAndPopExperience(@NotNull ServerPlayer player) {
        if (recipeUseTracker.isEmpty()) {
            return;
        }
        Map<String, Integer> usedRecipes = recipeUseTracker.drain();
        List<Recipe<?>> recipesToAward = new ArrayList<>();
        ServerLevel playerLevel = player.serverLevel();
        Map<String, Integer> knownRecipes = AlchemicalCauldronRecipeUseTracker.resolveKnown(
                usedRecipes, rawId -> {
                    ResourceLocation recipeId = ResourceLocation.tryParse(rawId);
                    return recipeId != null && playerLevel.getRecipeManager().byKey(recipeId).isPresent();
                });
        for (Map.Entry<String, Integer> entry : knownRecipes.entrySet()) {
            ResourceLocation recipeId = ResourceLocation.tryParse(entry.getKey());
            if (recipeId == null) {
                continue;
            }
            Recipe<?> recipe = playerLevel.getRecipeManager().byKey(recipeId).orElse(null);
            if (!(recipe instanceof AbstractCookingRecipe cookingRecipe)) {
                continue;
            }
            recipesToAward.add(recipe);
            int experience = AlchemicalCauldronExperiencePolicy.rollExperience(
                    entry.getValue(), cookingRecipe.getExperience(), Math.random());
            ExperienceOrb.award(playerLevel, player.position(), experience);
        }
        if (!recipesToAward.isEmpty()) {
            player.awardRecipes(recipesToAward);
            for (Recipe<?> recipe : recipesToAward) {
                player.triggerRecipeCrafted(recipe, items);
            }
        }
        setChanged();
    }

    private void consumeLiquid(@NotNull AlchemicalCauldronRecipe recipe, @NotNull Level level, @NotNull BlockPos pos) {
        ItemStack stack = items.get(SLOT_LIQUID);
        ItemStack remainder = recipe.getLiquidRemainder(stack);
        stack.shrink(1);
        if (stack.isEmpty()) {
            items.set(SLOT_LIQUID, remainder);
        } else if (!remainder.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, remainder);
        }
    }

    private static int getBurnDuration(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return AbstractFurnaceBlockEntity.getFuel().getOrDefault(stack.getItem(), 0);
    }

    private static AlchemicalCauldronSidedPolicy.Face toSidedPolicyFace(Direction side) {
        return switch (side) {
            case UP -> AlchemicalCauldronSidedPolicy.Face.UP;
            case DOWN -> AlchemicalCauldronSidedPolicy.Face.DOWN;
            case WEST -> AlchemicalCauldronSidedPolicy.Face.WEST;
            case NORTH -> AlchemicalCauldronSidedPolicy.Face.NORTH;
            case EAST -> AlchemicalCauldronSidedPolicy.Face.EAST;
            case SOUTH -> AlchemicalCauldronSidedPolicy.Face.SOUTH;
        };
    }

    private static void consumeItemWithRemainder(@NotNull NonNullList<ItemStack> stacks, int slot,
                                                 @NotNull Level level, @NotNull BlockPos pos) {
        ItemStack stack = stacks.get(slot);
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        ItemStack remainder = item.hasCraftingRemainingItem() ? new ItemStack(item.getCraftingRemainingItem()) : ItemStack.EMPTY;
        stack.shrink(1);
        if (stack.isEmpty()) {
            stacks.set(slot, remainder);
        } else if (!remainder.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, remainder);
        }
    }

    private final class CauldronItemSlotStorage extends SnapshotParticipant<ItemStack>
            implements SingleSlotStorage<ItemVariant> {
        private final int slot;

        private CauldronItemSlotStorage(int slot) {
            this.slot = slot;
        }

        @Override
        public ItemVariant getResource() {
            ItemStack stack = items.get(slot);
            return stack.isEmpty() ? ItemVariant.blank() : ItemVariant.of(stack);
        }

        @Override
        public long getAmount() {
            return items.get(slot).getCount();
        }

        @Override
        public long getCapacity() {
            ItemStack stack = items.get(slot);
            return stack.isEmpty() ? getMaxStackSize() : Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }

        @Override
        public boolean isResourceBlank() {
            return items.get(slot).isEmpty();
        }

        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (resource.isBlank() || maxAmount <= 0) {
                return 0;
            }
            ItemStack current = items.get(slot);
            ItemStack proposed = resource.toStack(1);
            if (!canPlaceItem(slot, proposed)) {
                return 0;
            }
            int capacity = current.isEmpty() ? Math.min(getMaxStackSize(), proposed.getMaxStackSize())
                    : ItemStack.isSameItemSameTags(current, proposed)
                    ? Math.min(getMaxStackSize(), current.getMaxStackSize()) - current.getCount() : 0;
            int inserted = (int) Math.min(Math.min(maxAmount, Integer.MAX_VALUE), Math.max(0, capacity));
            if (inserted <= 0) {
                return 0;
            }
            updateSnapshots(transaction);
            if (current.isEmpty()) {
                items.set(slot, resource.toStack(inserted));
            } else {
                current.grow(inserted);
            }
            return inserted;
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            ItemStack current = items.get(slot);
            if (resource.isBlank() || current.isEmpty() || maxAmount <= 0 || !resource.matches(current)) {
                return 0;
            }
            int extracted = (int) Math.min(Math.min(maxAmount, Integer.MAX_VALUE), current.getCount());
            if (extracted <= 0) {
                return 0;
            }
            updateSnapshots(transaction);
            if (extracted == current.getCount()) {
                items.set(slot, ItemStack.EMPTY);
            } else {
                current.shrink(extracted);
            }
            return extracted;
        }

        @Override
        protected ItemStack createSnapshot() {
            return items.get(slot).copy();
        }

        @Override
        protected void readSnapshot(ItemStack snapshot) {
            items.set(slot, snapshot.copy());
        }

        @Override
        protected void onFinalCommit() {
            AlchemicalCauldronBlockEntity.this.setChanged();
        }
    }
}
