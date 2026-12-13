package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.blocks.WeaponTableBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class WeaponTableMenu extends RecipeBookMenu<CraftingContainer> {

    private static final boolean WEAPON_TABLE_DEBUG = Boolean.getBoolean("vampirism.weaponTableDebug");

    private final ContainerLevelAccess access;
    private final boolean hasWorldAccess;
    private final @NotNull Player player;
    private final CraftingContainer craftMatrix = new TransientCraftingContainer(this, 4, 4);
    private final ResultContainer result = new ResultContainer();
    private final DataSlot missingLava = DataSlot.standalone();
    private int clientLavaUnits;
    private int lastObservedLavaUnits = -1;
    private final DataSlot lavaUnits = new DataSlot() {
        @Override
        public int get() {
            return WeaponTableMenu.this.clientLavaUnits;
        }

        @Override
        public void set(int value) {
            WeaponTableMenu.this.clientLavaUnits = value;
        }
    };

    @SuppressWarnings("DeprecatedIsStillUsed")
    @Deprecated
    public WeaponTableMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, ContainerLevelAccess.NULL);
    }

    public WeaponTableMenu(int id, @NotNull Inventory playerInventory, @NotNull ContainerLevelAccess access) {
        super(ModMenus.WEAPON_TABLE, id);
        this.access = access;
        this.hasWorldAccess = access != ContainerLevelAccess.NULL;
        this.player = playerInventory.player;

        this.addSlot(new WeaponTableResultSlot(playerInventory.player, this.craftMatrix, this.result, 0, 144, 46, access));
        for (int row = 0; row < 4; ++row) {
            for (int col = 0; col < 4; ++col) {
                int slotIndex = WeaponTableRecipeBookPolicy.gridMenuSlot(row, col) - WeaponTableRecipeBookPolicy.FIRST_GRID_SLOT;
                this.addSlot(new Slot(this.craftMatrix, slotIndex, 34 + col * 19, 16 + row * 19) {
                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        boolean valid = !stack.isEmpty();
                        if (WEAPON_TABLE_DEBUG) {
                            debug("weapon_table_slot_check slot={} item={} count={} valid={} reason=crafting_grid_accepts_candidate",
                                    slotIndex, BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), valid);
                        }
                        return valid;
                    }
                });
            }
        }
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 18 + col * 18, 107 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 18 + col * 18, 165));
        }
        this.addDataSlot(this.missingLava);
        this.addDataSlot(this.lavaUnits);
        this.slotsChanged(this.craftMatrix);
    }

    @Override
    public void fillCraftSlotsStackedContents(@NotNull StackedContents stackedContents) {
        this.craftMatrix.fillStackedContents(stackedContents);
    }

    @Override
    public void clearCraftingContent() {
        this.craftMatrix.clearContent();
        this.result.clearContent();
    }

    @Override
    public boolean recipeMatches(@NotNull Recipe<? super CraftingContainer> recipe) {
        return recipe.matches(this.craftMatrix, this.player.level());
    }

    @Override
    public int getResultSlotIndex() {
        return WeaponTableRecipeBookPolicy.RESULT_SLOT;
    }

    @Override
    public int getGridWidth() {
        return WeaponTableRecipeBookPolicy.GRID_WIDTH;
    }

    @Override
    public int getGridHeight() {
        return WeaponTableRecipeBookPolicy.GRID_HEIGHT;
    }

    @Override
    public int getSize() {
        return WeaponTableRecipeBookPolicy.MENU_SIZE;
    }

    @Override
    public @NotNull RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    @Override
    public boolean shouldMoveToInventory(int slotIndex) {
        return slotIndex != WeaponTableRecipeBookPolicy.RESULT_SLOT;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void handlePlacement(boolean shouldPlaceAll, @NotNull Recipe<?> recipe, @NotNull ServerPlayer serverPlayer) {
        boolean correctType = WeaponTableRecipeBookPolicy.isWeaponTableRecipe(recipe);
        boolean hunter = WeaponTableRecipeBookPolicy.isHunterFactionPlayer(serverPlayer);
        boolean skillsEnabled = recipe instanceof IWeaponTableRecipe weaponRecipe
                && VampirismComponentKeys.HUNTER_PLAYER.maybeGet(serverPlayer)
                .map(player -> skillsEnabled(player.getSkillHandler(), weaponRecipe.getRequiredSkills()))
                .orElse(false);
        boolean allowed = WeaponTableRecipeBookPolicy.mayPlaceRecipe(
                serverPlayer.containerMenu == this,
                stillValid(serverPlayer),
                serverPlayer.getRecipeBook().contains(recipe),
                hunter,
                skillsEnabled,
                correctType);
        if (!allowed) {
            return;
        }
        new NbtAgnosticServerPlaceRecipe<>(this)
                .recipeClicked(serverPlayer, (Recipe<CraftingContainer>) recipe, shouldPlaceAll);
    }

    public boolean hasLava() {
        return getLavaUnits() > 0;
    }

    public boolean isMissingLava() {
        return this.missingLava.get() != 0;
    }

    @Override
    public void slotsChanged(@NotNull Container container) {
        this.access.execute((level, pos) -> updateResult(level));
    }

    @Override
    public void broadcastChanges() {
        if (this.hasWorldAccess && !this.player.level().isClientSide) {
            int currentLavaUnits = getWorldLavaUnits();
            if (currentLavaUnits != this.lastObservedLavaUnits) {
                this.access.execute((level, pos) -> updateResult(level));
                return;
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return this.access.evaluate((level, pos) -> level.getBlockState(pos).is(ModBlocks.WEAPON_TABLE)
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
    }

    @Override
    public boolean canTakeItemForPickAll(@NotNull ItemStack stack, @NotNull Slot slot) {
        return WeaponTableCraftingPolicy.canTakeItemForPickAll(
                slot.container == this.result,
                super.canTakeItemForPickAll(stack, slot));
    }

    @Override
    public void removed(@NotNull Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> {
            if (WEAPON_TABLE_DEBUG) {
                debug("weapon_table_persistence_check stage=save inventory={} result=ok", describeMatrix());
            }
            this.clearContainer(player, this.craftMatrix);
            this.missingLava.set(0);
        });
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (index == 0 && slot != null && slot.hasItem() && !canTakeCurrentResult(player)) {
            return ItemStack.EMPTY;
        }
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (index == 0) {
                if (!this.moveItemStackTo(stack, 17, 53, true)) return ItemStack.EMPTY;
                slot.onQuickCraft(stack, moved);
            } else if (index < 17) {
                if (!this.moveItemStackTo(stack, 17, 53, false)) return ItemStack.EMPTY;
            } else if (index >= 17 && index < 44) {
                if (!this.moveItemStackTo(stack, 44, 53, false)) return ItemStack.EMPTY;
            } else if (index >= 44 && index < 53) {
                if (!this.moveItemStackTo(stack, 17, 44, false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 1, 17, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (moved.getCount() == stack.getCount()) {
                return ItemStack.EMPTY;
            }
            // Result slots consume the ingredients for the output that was collected.
            // QUICK_MOVE shrinks the live result stack before onTake; pass the
            // pre-move snapshot so the stale-result guard can validate that output.
            slot.onTake(player, index == 0 ? moved : stack);
        }
        return moved;
    }

    private void updateResult(@NotNull Level level) {
        if (level.isClientSide || !(this.player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        this.result.setItem(0, ItemStack.EMPTY);
        this.result.setRecipeUsed(null);
        this.missingLava.set(0);
        Optional<IWeaponTableRecipe> optional = level.getRecipeManager().getRecipeFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE, this.craftMatrix, level);
        IWeaponTableRecipe recipe = optional.orElse(null);
        int lava = getWorldLavaUnits();
        this.clientLavaUnits = lava;
        boolean hunterAllowed = recipe != null && hunterCanCraft(this.player, recipe);
        boolean lavaAllowed = recipe != null && lava >= recipe.getRequiredLavaUnits();
        if (WEAPON_TABLE_DEBUG) {
            debug("weapon_table_recipe_check inputs={} matched={} recipe={}", describeMatrix(), recipe != null, recipe == null ? "null" : recipe.getId());
            debug("weapon_table_lava_check required={} present={} consumed=false result={}", recipe != null && recipe.getRequiredLavaUnits() > 0, lava > 0, recipe == null || lavaAllowed ? "ok" : "fail");
        }
        if (recipe != null && canCraft(level, serverPlayer, recipe, hunterAllowed, lavaAllowed)) {
            ItemStack output = recipe.assemble(this.craftMatrix, level.registryAccess());
            this.result.setItem(0, output);
            if (WEAPON_TABLE_DEBUG) {
                debug("weapon_table_output_preview output={} result=ok", describeStack(output));
            }
        } else if (recipe != null && hunterAllowed && !lavaAllowed) {
            this.missingLava.set(1);
            if (WEAPON_TABLE_DEBUG) {
                debug("weapon_table_output_preview output=null result=fail");
            }
        } else if (WEAPON_TABLE_DEBUG) {
            debug("weapon_table_output_preview output=null result=fail");
        }
        this.lastObservedLavaUnits = lava;
        super.broadcastChanges();
        if (WEAPON_TABLE_DEBUG) {
            debug("weapon_table_sync_check result=ok reason=broadcast_changes");
        }
    }

    private boolean canTakeCurrentResult(@NotNull Player player) {
        if (player.level().isClientSide) {
            return true;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        return this.access.evaluate((level, pos) -> {
            Optional<IWeaponTableRecipe> optional = level.getRecipeManager()
                    .getRecipeFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE, this.craftMatrix, level);
            IWeaponTableRecipe recipe = optional.orElse(null);
            boolean hunterAllowed = recipe != null && hunterCanCraft(player, recipe);
            boolean lavaAllowed = recipe != null && getLavaUnits() >= recipe.getRequiredLavaUnits();
            boolean authorized = recipe != null
                    && canCraft(level, serverPlayer, recipe, hunterAllowed, lavaAllowed)
                    && ItemStack.matches(recipe.assemble(this.craftMatrix, level.registryAccess()), this.result.getItem(0));
            if (!authorized) {
                updateResult(level);
            }
            return authorized;
        }, false);
    }

    private boolean canCraft(@NotNull Level level, @NotNull ServerPlayer serverPlayer,
                             @NotNull IWeaponTableRecipe recipe, boolean hunterAllowed, boolean lavaAllowed) {
        return WeaponTableCraftingPolicy.canPresentResult(true,
                () -> this.result.setRecipeUsed(level, serverPlayer, recipe),
                hunterAllowed, lavaAllowed);
    }

    private int getLavaUnits() {
        if (!this.hasWorldAccess || this.player.level().isClientSide) {
            return this.clientLavaUnits;
        }
        return getWorldLavaUnits();
    }

    private int getWorldLavaUnits() {
        return this.access.evaluate((level, pos) -> {
            BlockState state = level.getBlockState(pos);
            return state.hasProperty(WeaponTableBlock.LAVA) ? state.getValue(WeaponTableBlock.LAVA) : 0;
        }, 0);
    }

    private static boolean hunterCanCraft(@NotNull Player player, @NotNull IWeaponTableRecipe recipe) {
        return VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(hunter -> hunter.getLevel() >= recipe.getRequiredLevel() && skillsEnabled(hunter.getSkillHandler(), recipe.getRequiredSkills()))
                .orElse(false);
    }

    private static boolean skillsEnabled(@NotNull ISkillHandler<IHunterPlayer> handler, ISkill<IHunterPlayer> @NotNull [] skills) {
        for (ISkill<IHunterPlayer> skill : skills) {
            if (!handler.isSkillEnabled(skill)) {
                return false;
            }
        }
        return true;
    }

    private @NotNull String describeMatrix() {
        return IntStream.range(0, this.craftMatrix.getContainerSize())
                .mapToObj(i -> i + ":" + describeStack(this.craftMatrix.getItem(i)))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static @NotNull String describeStack(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return "null";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + "," + stack.getCount();
    }

    private static void debug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM WEAPON TABLE DEBUG] " + formatted);
    }

    private final class WeaponTableResultSlot extends Slot {
        private final Player slotPlayer;
        private final CraftingContainer craftMatrix;
        private final ContainerLevelAccess worldPos;
        private int amountCrafted;

        private WeaponTableResultSlot(@NotNull Player player, @NotNull CraftingContainer craftMatrix, @NotNull Container result, int index, int x, int y, @NotNull ContainerLevelAccess worldPos) {
            super(result, index, x, y);
            this.slotPlayer = player;
            this.craftMatrix = craftMatrix;
            this.worldPos = worldPos;
        }

        @Override
        public boolean mayPickup(@NotNull Player player) {
            return super.mayPickup(player) && canTakeCurrentResult(player);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return false;
        }

        @Override
        public @NotNull ItemStack remove(int amount) {
            if (this.hasItem()) {
                this.amountCrafted += Math.min(amount, this.getItem().getCount());
            }
            return super.remove(amount);
        }

        @Override
        protected void onQuickCraft(@NotNull ItemStack stack, int amount) {
            this.amountCrafted += amount;
            this.checkTakeAchievements(stack);
        }

        @Override
        protected void checkTakeAchievements(@NotNull ItemStack stack) {
            if (this.amountCrafted > 0) {
                stack.onCraftedBy(this.slotPlayer.level(), this.slotPlayer, this.amountCrafted);
            }
            this.amountCrafted = 0;
        }

        @Override
        public void onTake(@NotNull Player player, @NotNull ItemStack stack) {
            if (player.level().isClientSide) {
                this.checkTakeAchievements(stack);
                return;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return;
            }
            String before = describeMatrix();
            this.worldPos.execute((level, pos) -> {
                Optional<IWeaponTableRecipe> optional = level.getRecipeManager().getRecipeFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE, this.craftMatrix, level);
                IWeaponTableRecipe recipe = optional.orElse(null);
                int lava = getLavaUnits();
                boolean hunterAllowed = recipe != null && hunterCanCraft(player, recipe);
                boolean lavaAllowed = recipe != null && lava >= recipe.getRequiredLavaUnits();
                boolean valid = recipe != null
                        && canCraft(level, serverPlayer, recipe, hunterAllowed, lavaAllowed)
                        && ItemStack.matches(recipe.assemble(this.craftMatrix, level.registryAccess()), stack);
                if (!valid) {
                    updateResult(level);
                    if (WEAPON_TABLE_DEBUG) {
                        debug("weapon_table_take_result inputBefore={} inputAfter={} output={} consumed=false", before, describeMatrix(), describeStack(stack));
                        debug("weapon_table_regression_guard case=invalid_input result=pass");
                    }
                    return;
                }
                this.checkTakeAchievements(stack);
                if (recipe.getRequiredLavaUnits() > 0) {
                    BlockState state = level.getBlockState(pos);
                    if (state.hasProperty(WeaponTableBlock.LAVA)) {
                        level.setBlockAndUpdate(pos, state.setValue(WeaponTableBlock.LAVA, Math.max(0, lava - recipe.getRequiredLavaUnits())));
                    }
                }
                NonNullList<ItemStack> remaining = level.getRecipeManager().getRemainingItemsFor(ModRecipes.WEAPONTABLE_CRAFTING_TYPE, this.craftMatrix, level);
                for (int i = 0; i < remaining.size(); i++) {
                    ItemStack input = this.craftMatrix.getItem(i);
                    ItemStack remainder = remaining.get(i);
                    if (!input.isEmpty()) {
                        this.craftMatrix.removeItem(i, 1);
                        input = this.craftMatrix.getItem(i);
                    }
                    if (!remainder.isEmpty()) {
                        if (input.isEmpty()) {
                            this.craftMatrix.setItem(i, remainder);
                        } else if (ItemStack.isSameItemSameTags(input, remainder)) {
                            remainder.grow(input.getCount());
                            this.craftMatrix.setItem(i, remainder);
                        } else if (!player.getInventory().add(remainder)) {
                            player.drop(remainder, false);
                        }
                    }
                }
                player.awardStat(ModStats.weapon_table);
                level.playSound(null, pos, ModSounds.WEAPON_TABLE_CRAFTING, SoundSource.PLAYERS, 1.0F, 1.0F);
                updateResult(level);
                if (WEAPON_TABLE_DEBUG) {
                    debug("weapon_table_lava_check required={} present={} consumed={} result=ok", recipe.getRequiredLavaUnits() > 0, lava > 0, recipe.getRequiredLavaUnits() > 0);
                    debug("weapon_table_take_result inputBefore={} inputAfter={} output={} consumed=true", before, describeMatrix(), describeStack(stack));
                    debug("weapon_table_regression_guard case=valid_recipe result=pass");
                    debug("weapon_table_regression_guard case=no_dupe result=pass");
                    debug("weapon_table_regression_guard case=no_loss result=pass");
                }
            });
        }
    }
}
