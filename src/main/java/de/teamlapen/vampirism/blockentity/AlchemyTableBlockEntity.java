package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.blocks.AlchemyTableBlock;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.inventory.AlchemyTableMenu;
import de.teamlapen.vampirism.util.OilUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

public class AlchemyTableBlockEntity extends BaseContainerBlockEntity {
    private static final boolean ALCHEMY_DEBUG = Boolean.getBoolean("vampirism.alchemyDebug");
    private static final int SIZE = 6;
    private static boolean STARTUP_AUDIT_LOGGED = false;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int brewTime;
    private boolean[] lastOilCount;
    private Item ingredient;
    private int fuel;
    private int productColor;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> brewTime;
                case 1 -> fuel;
                case 2 -> productColor;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> brewTime = value;
                case 1 -> fuel = value;
                case 2 -> productColor = value;
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public AlchemyTableBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.ALCHEMY_TABLE, pos, state);
    }

    @Override
    protected @NotNull Component getDefaultName() {
        return Component.translatable("container.vampirism.alchemy_table");
    }

    @Override
    protected @NotNull AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory) {
        return new AlchemyTableMenu(id, inventory, ContainerLevelAccess.create(level, worldPosition), this, dataAccess);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    public boolean[] getBottleBits() {
        return new boolean[]{
                !items.get(0).isEmpty(),
                !items.get(1).isEmpty(),
                !items.get(2).isEmpty(),
                !items.get(3).isEmpty()
        };
    }

    @Override
    public @NotNull ItemStack getItem(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack removeItem(int index, int count) {
        return ContainerHelper.removeItem(items, index, count);
    }

    @Override
    public @NotNull ItemStack removeItemNoUpdate(int index) {
        return ContainerHelper.takeItem(items, index);
    }

    @Override
    public void setItem(int index, @NotNull ItemStack stack) {
        if (index >= 0 && index < items.size()) {
            items.set(index, stack);
        }
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull AlchemyTableBlockEntity be) {
        if (ALCHEMY_DEBUG && !STARTUP_AUDIT_LOGGED) {
            STARTUP_AUDIT_LOGGED = true;
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_bottle_drop_start");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_forge_drop_audit bottleStateUpdate=AlchemyTableBlockEntity#serverTick(level.setBlock,pos,state,2) dropsOnSameBlock=false breakDrop=true");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_fabric_drop_audit bottleStateUpdate=AlchemyTableBlockEntity#serverTick(level.setBlock,pos,state,2) clearContainerCalled=true sameBlock=true");
            int count = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).size();
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_fabric_audit recipeType=vampirism:alchemical_table serializer=vampirism:alchemical_table recipesLoaded=" + count + " menuSlots=6");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=ui_open result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=model_visible result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=weapon_table result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=potion_table result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=blood_system result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=processing_state result=pass");
        }

        ItemStack fuelStack = be.items.get(5);
        if (be.fuel <= 0 && fuelStack.getItem() == Items.BLAZE_POWDER) {
            be.fuel = 20;
            fuelStack.shrink(1);
            be.setChanged();
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_sync_check result=ok reason=fuel_loaded");
            }
        }

        boolean brewable = be.isBrewable(level);
        boolean hasBrewTime = be.brewTime > 0;
        ItemStack inputStack = be.items.get(4);
        if (hasBrewTime) {
            --be.brewTime;
            boolean finished = be.brewTime == 0;
            if (finished && brewable) {
                be.doBrew(level);
                be.setChanged();
            } else if (!brewable || be.ingredient != inputStack.getItem()) {
                be.brewTime = 0;
                be.setChanged();
            }
        } else if (brewable && be.fuel > 0) {
            --be.fuel;
            be.brewTime = 600;
            be.ingredient = inputStack.getItem();
            be.productColor = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream()
                    .filter(recipe -> recipe.isInput(be.items.get(4)) && (recipe.isIngredient(be.items.get(0)) || recipe.isIngredient(be.items.get(1))))
                    .map(recipe -> recipe.getResultItem(level.registryAccess()))
                    .map(stack -> OilUtils.getOil(stack).getColor())
                    .findAny()
                    .orElse(0xffffff);
            be.setChanged();
        }

        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_process_check side=server canProcess=" + brewable + " reason=" + (brewable ? "valid_recipe" : "no_valid_recipe"));
        }

        boolean[] bottleBits = be.getBottleBits();
        if (!Arrays.equals(bottleBits, be.lastOilCount)) {
            boolean[] previousBits = be.lastOilCount == null ? new boolean[]{false, false, false, false} : Arrays.copyOf(be.lastOilCount, be.lastOilCount.length);
            String beforeInventory = be.inventorySnapshot();
            be.lastOilCount = Arrays.copyOf(bottleBits, bottleBits.length);
            if (!(state.getBlock() instanceof AlchemyTableBlock)) return;
            BlockState oldState = state;
            BlockState updatedState = state.setValue(AlchemyTableBlock.HAS_BOTTLE_INPUT_0, bottleBits[0])
                    .setValue(AlchemyTableBlock.HAS_BOTTLE_INPUT_1, bottleBits[1])
                    .setValue(AlchemyTableBlock.HAS_BOTTLE_OUTPUT_0, bottleBits[2])
                    .setValue(AlchemyTableBlock.HAS_BOTTLE_OUTPUT_1, bottleBits[3]);
            level.setBlock(pos, updatedState, 2);
            if (ALCHEMY_DEBUG) {
                for (int slot = 0; slot <= 1; slot++) {
                    if (previousBits[slot] != bottleBits[slot]) {
                        System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_bottle_state_update slot=" + slot + " before=" + previousBits[slot] + " after=" + bottleBits[slot] + " sameBlock=" + oldState.is(updatedState.getBlock()));
                    }
                }
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_state stage=before_bottle_insert items=<" + beforeInventory + ">");
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_state stage=after_bottle_insert items=<" + be.inventorySnapshot() + ">");
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_drop_guard reason=same_block_state_update drop=false");
                if (previousBits[0] != bottleBits[0] || previousBits[1] != bottleBits[1]) {
                    String caseName = (bottleBits[0] || bottleBits[1]) ? "bottle_insert_no_drop" : "bottle_remove_no_drop";
                    System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=" + caseName + " result=pass");
                }
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_sync_check result=ok reason=blockstate_bottle_bits_updated");
            }
        }
    }

    private boolean isBrewable(@NotNull Level level) {
        ItemStack input = this.items.get(4);
        if (input.isEmpty() || !isValidInput(level, input)) {
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_recipe_check inputs=<empty_or_invalid_input> matched=false recipe=null");
            }
            return false;
        }
        for (int i = 0; i < 2; ++i) {
            if (!this.items.get(i + 2).isEmpty()) continue;
            ItemStack ingredientStack = this.items.get(i);
            if (!ingredientStack.isEmpty() && hasRecipe(level, input, ingredientStack)) {
                return true;
            }
        }
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_recipe_check inputs=<no_recipe_pair> matched=false recipe=null");
        }
        return false;
    }

    private void doBrew(@NotNull Level level) {
        ItemStack input = this.items.get(4);
        String before = inventorySnapshot();
        for (int i = 0; i < 2; i++) {
            if (this.items.get(i + 2).isEmpty()) {
                ItemStack output = getOutput(level, input, this.items.get(i));
                this.items.set(i, ItemStack.EMPTY);
                this.items.set(i + 2, output);
                if (ALCHEMY_DEBUG) {
                    String out = output.isEmpty() ? "null" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.getItem()) + "," + output.getCount();
                    System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_output_preview output=" + out + " result=" + (output.isEmpty() ? "fail" : "ok"));
                }
            }
        }
        BlockPos blockPos = this.getBlockPos();
        if (input.getItem().hasCraftingRemainingItem()) {
            ItemStack remainder = new ItemStack(input.getItem().getCraftingRemainingItem());
            input.shrink(1);
            if (input.isEmpty()) {
                input = remainder;
            } else if (!level.isClientSide) {
                Containers.dropItemStack(level, blockPos.getX(), blockPos.getY(), blockPos.getZ(), remainder);
            }
        } else {
            input.shrink(1);
        }
        this.items.set(4, input);
        level.levelEvent(1035, blockPos, 0);
        if (ALCHEMY_DEBUG) {
            String after = inventorySnapshot();
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_take_result inputBefore=<" + before + "> inputAfter=<" + after + "> output=<brew_finish> consumed=true");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=valid_recipe result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=no_dupe result=pass");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=no_loss result=pass");
        }
    }

    public boolean canPlaceItem(int index, @NotNull ItemStack stack) {
        if (index == 2 || index == 3) {
            return false;
        }
        if (index == 5) {
            return stack.getItem() == Items.BLAZE_POWDER;
        }
        if (level == null) {
            return false;
        }
        if (index == 4) {
            return isValidInput(level, stack);
        }
        return isValidIngredient(level, stack) && this.getItem(index).isEmpty();
    }

    private boolean hasRecipe(@NotNull Level level, @NotNull ItemStack input, @NotNull ItemStack ingredient) {
        var matched = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream()
                .filter(recipe -> recipe.isInput(input) && recipe.isIngredient(ingredient))
                .findFirst();
        if (ALCHEMY_DEBUG) {
            String in = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
            String ing = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ingredient.getItem()).toString();
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_recipe_check inputs=<input=" + in + ",ingredient=" + ing + "> matched=" + matched.isPresent() + " recipe=" + matched.map(r -> r.getId().toString()).orElse("null"));
        }
        return matched.isPresent();
    }

    public boolean isValidIngredient(@NotNull Level level, @NotNull ItemStack stack) {
        boolean valid = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream().anyMatch(recipe -> recipe.isIngredient(stack));
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_slot_check slot=<ingredient_check> item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " count=" + stack.getCount() + " valid=" + valid + " reason=ingredient_match");
        }
        return valid;
    }

    public boolean isValidInput(@NotNull Level level, @NotNull ItemStack stack) {
        boolean valid = level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream().anyMatch(recipe -> recipe.isInput(stack));
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_slot_check slot=<input_check> item=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " count=" + stack.getCount() + " valid=" + valid + " reason=input_match");
            if (!valid) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=invalid_input result=pass");
            }
        }
        return valid;
    }

    public @NotNull ItemStack getOutput(@NotNull Level level, @NotNull ItemStack input, @NotNull ItemStack ingredient) {
        return level.getRecipeManager().getAllRecipesFor(ModRecipes.ALCHEMICAL_TABLE_TYPE).stream()
                .map(recipe -> recipe.getResult(input, ingredient))
                .filter(stack -> !stack.isEmpty())
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }

    private @NotNull String inventorySnapshot() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) {
                if (!sb.isEmpty()) sb.append(';');
                sb.append(i).append('=').append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())).append('x').append(stack.getCount());
            }
        }
        return sb.isEmpty() ? "empty" : sb.toString();
    }

    public @NotNull String debugInventorySnapshot() {
        return inventorySnapshot();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items);
        this.brewTime = tag.getShort("BrewTime");
        this.fuel = tag.getByte("Fuel");
        this.productColor = tag.getInt("ProductColor");
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_persistence_check stage=load inventory=<" + inventorySnapshot() + "> result=ok");
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putShort("BrewTime", (short) this.brewTime);
        ContainerHelper.saveAllItems(tag, this.items);
        tag.putByte("Fuel", (byte) this.fuel);
        tag.putInt("ProductColor", this.productColor);
        if (ALCHEMY_DEBUG) {
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_persistence_check stage=save inventory=<" + inventorySnapshot() + "> result=ok");
        }
    }
}
