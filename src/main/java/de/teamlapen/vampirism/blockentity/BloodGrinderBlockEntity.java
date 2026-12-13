package de.teamlapen.vampirism.blockentity;

import de.teamlapen.lib.lib.blockentity.InventoryBlockEntity;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.fluids.VampirismFluidStorage;
import de.teamlapen.vampirism.inventory.BloodGrinderMenu;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Blood Grinder BlockEntity for Fabric.
 */
public class BloodGrinderBlockEntity extends InventoryBlockEntity {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean GRINDER_DEBUG = Boolean.getBoolean("vampirism.grinderDebug");
    private static final String TAG_FLUID_STORAGE = "fluid_storage";
    private static final long CAPACITY = VampirismFluidStorage.dropletsFromMb(10_000);
    private static final long TRANSFER_AMOUNT = VampirismFluidStorage.dropletsFromMb(2 * VReference.FOOD_TO_FLUID_BLOOD);

    private static @NotNull List<ItemEntity> getCaptureItems(@NotNull Level worldIn, @NotNull BlockPos pos) {
        int posX = pos.getX();
        int posY = pos.getY();
        int posZ = pos.getZ();
        return worldIn.getEntitiesOfClass(ItemEntity.class, new AABB(posX, posY + 0.5D, posZ, posX + 1D, posY + 1.5D, posZ + 1D), EntitySelector.ENTITY_STILL_ALIVE);
    }

    private int cooldownPull = 0;
    private int cooldownProcess = 0;
    private int openMenus = 0;
    private static boolean loggedHotfixStart;
    private static boolean loggedForgeAudit;
    private static boolean loggedFabricAudit;
    public final VampirismFluidStorage fluidStorage = new VampirismFluidStorage(
            CAPACITY,
            this::setChangedAndSync,
            ModFluids::isImpureBlood,
            ModFluids::isImpureBlood
    );
    private final ContainerData fluidData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> fluidStorage.getAmountMb();
                case 1 -> fluidStorage.getCapacityMb();
                case 2 -> fluidStorage.getFluidTypeCode();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public BloodGrinderBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(de.teamlapen.vampirism.core.ModBlockEntities.BLOOD_GRINDER, pos, state, 1, BloodGrinderMenu.SELECTOR_INFOS);
    }

    @Override
    public void load(@NotNull CompoundTag tagCompound) {
        super.load(tagCompound);
        cooldownPull = tagCompound.getInt("cooldown_pull");
        cooldownProcess = tagCompound.getInt("cooldown_process");
        if (tagCompound.contains(TAG_FLUID_STORAGE)) {
            fluidStorage.readNbt(tagCompound.getCompound(TAG_FLUID_STORAGE));
        }
    }

    @Override
    public void saveAdditional(@NotNull CompoundTag compound) {
        super.saveAdditional(compound);
        compound.putInt("cooldown_pull", cooldownPull);
        compound.putInt("cooldown_process", cooldownProcess);
        CompoundTag fluidTag = new CompoundTag();
        fluidStorage.writeNbt(fluidTag);
        compound.put(TAG_FLUID_STORAGE, fluidTag);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, BlockState state, @NotNull BloodGrinderBlockEntity blockEntity) {
        if (GRINDER_DEBUG && !loggedHotfixStart) {
            loggedHotfixStart = true;
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_start");
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_processing_start");
        }
        if (GRINDER_DEBUG && !loggedForgeAudit) {
            loggedForgeAudit = true;
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_forge_audit blockEntity={} recipeType={} validInputs={} outputs={}",
                    "de.teamlapen.vampirism.blockentity.BloodGrinderBlockEntity",
                    "null",
                    "bloodvalues/items + uncooked edible meat fallback",
                    "vampirism:impure_blood (fluid below)");
        }
        if (GRINDER_DEBUG && !loggedFabricAudit) {
            loggedFabricAudit = true;
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_fabric_audit blockEntity={} ticker={} recipeType={} recipesLoaded={}",
                    blockEntity.getClass().getName(),
                    true,
                    "null",
                    BloodConversionRegistry.getItemConversions().size());
            ItemStack beefProbe = new ItemStack(Items.BEEF);
            Integer beefValue = BloodConversionRegistry.getImpureBloodValue(Items.BEEF);
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_beef_probe canConvert={} value={} source={}",
                    BloodConversionRegistry.canBeConverted(beefProbe),
                    beefValue > 0 ? beefValue : null,
                    BloodConversionRegistry.getItemConversions().containsKey(new ResourceLocation("minecraft", "beef")) ? "datapack" : "fallback");
        }
        if (GRINDER_DEBUG) {
            ItemStack current = blockEntity.getItem(0);
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_tick_enter pos=<{},{},{}> side={} slot=<{},{}>",
                    pos.getX(), pos.getY(), pos.getZ(),
                    level.isClientSide ? "client" : "server",
                    itemId(current), current.getCount());
            ItemStack beefProbe = new ItemStack(Items.BEEF);
            int beefValue = BloodConversionRegistry.getImpureBloodValue(Items.BEEF);
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_beef_runtime_lookup registryValue={} canConvert={}",
                    beefValue > 0 ? beefValue : null,
                    BloodConversionRegistry.canBeConverted(beefProbe));
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_ticker_probe side={} pos=<{},{},{}> ticking={}",
                    level.isClientSide ? "client" : "server",
                    pos.getX(), pos.getY(), pos.getZ(),
                    true);
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_tick side={} pos=<{},{},{}> progress={} canProcess={}",
                    level.isClientSide ? "client" : "server",
                    pos.getX(), pos.getY(), pos.getZ(),
                    blockEntity.cooldownProcess,
                    !blockEntity.isEmpty());
        }
        blockEntity.pushFluidToBelow(level, pos);

        --blockEntity.cooldownPull;
        if (blockEntity.cooldownPull <= 0) {
            blockEntity.cooldownPull = 10;
            if (!blockEntity.isFull()) {
                boolean flag = pullItems(blockEntity, level, pos);
                if (flag) {
                    blockEntity.cooldownPull = 20;
                }
            }
        }

        --blockEntity.cooldownProcess;
        if (blockEntity.cooldownProcess <= 0) {
            blockEntity.cooldownProcess = 10;
            blockEntity.updateProcess();
        }
    }

    @NotNull
    @Override
    protected AbstractContainerMenu createMenu(int id, @NotNull Inventory player) {
        return new BloodGrinderMenu(id, player, this, ContainerLevelAccess.create(player.player.getCommandSenderWorld(), this.getBlockPos()));
    }

    @Override
    public void startOpen(@NotNull Player player) {
        super.startOpen(player);
        this.openMenus++;
    }

    @Override
    public void stopOpen(@NotNull Player player) {
        super.stopOpen(player);
        this.openMenus = Math.max(0, this.openMenus - 1);
    }

    public ContainerData getFluidData() {
        return fluidData;
    }

    @NotNull
    @Override
    protected Component getDefaultName() {
        return Component.translatable("tile.vampirism.blood_grinder");
    }

    @Override
    public boolean isFull() {
        for (ItemStack stack : inventorySlots) {
            if (stack.isEmpty() || stack.getCount() < stack.getMaxStackSize()) {
                return false;
            }
        }
        return true;
    }

    private static boolean pullItems(@NotNull BloodGrinderBlockEntity blockEntity, @NotNull Level level, @NotNull BlockPos pos) {
        // Try to pull from item entities above the grinder
        for (ItemEntity entityItem : getCaptureItems(level, pos)) {
            ItemStack stack = entityItem.getItem();
            for (int i = 0; i < blockEntity.getContainerSize(); i++) {
                ItemStack existing = blockEntity.getItem(i);
                if (existing.isEmpty()) {
                    blockEntity.setItem(i, stack.copy());
                    entityItem.discard();
                    return true;
                } else if (ItemStack.isSameItemSameTags(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    int toAdd = Math.min(space, stack.getCount());
                    existing.grow(toAdd);
                    stack.shrink(toAdd);
                    if (stack.isEmpty()) {
                        entityItem.discard();
                    } else {
                        entityItem.setItem(stack);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private void updateProcess() {
        if (level != null && !isEmpty()) {
            for (int i = 0; i < getContainerSize(); i++) {
                ItemStack stack = getItem(i);
                boolean valid = !stack.isEmpty() && BloodConversionRegistry.canBeConverted(stack);
                int bloodValue = !stack.isEmpty() ? BloodConversionRegistry.getImpureBloodValue(stack.getItem()) : 0;
                if (GRINDER_DEBUG) {
                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_runtime_state pos=<{},{},{}> slotItem={} count={} canConvert={} value={}",
                            worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                            itemId(stack), stack.getCount(), valid, bloodValue);
                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_slot_runtime slot={} item={} count={} sameInventoryAsMenu={}",
                            i, itemId(stack), stack.getCount(), this.openMenus > 0);
                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_slot_check slot={} item={} count={} valid={} reason={}",
                            i,
                            itemId(stack),
                            stack.getCount(),
                            valid,
                            valid ? "conversion_registry" : "not_convertible");
                }
                if (valid) {
                    int blood = bloodValue;
                    if (GRINDER_DEBUG) {
                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_amount_compute input={} amount={} result={}",
                                itemId(stack), blood, blood > 0 ? "ok" : "fail");
                    }
                    if (blood > 0) {
                        BlockState belowState = level.getBlockState(worldPosition.below());
                        BlockEntity belowEntity = level.getBlockEntity(worldPosition.below());
                        String belowBe = belowEntity != null
                                ? belowEntity.getClass().getName()
                                : "null";
                        if (GRINDER_DEBUG) {
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_below_probe below={} be={}",
                                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(belowState.getBlock()),
                                    belowBe);
                        }
                        FluidVariant impureBlood = FluidVariant.of(ModFluids.IMPURE_BLOOD);
                        long amount = VampirismFluidStorage.dropletsFromMb(blood);

                        Storage<FluidVariant> up = FluidStorage.SIDED.find(level, worldPosition.below(), Direction.UP);
                        Storage<FluidVariant> down = FluidStorage.SIDED.find(level, worldPosition.below(), Direction.DOWN);
                        Storage<FluidVariant> none = FluidStorage.SIDED.find(level, worldPosition.below(), null);
                        Storage<FluidVariant> direct = belowEntity instanceof BloodContainerBlockEntity container ? container.fluidStorage : null;
                        long upSim = up != null ? StorageUtil.simulateInsert(up, impureBlood, amount, null) : 0;
                        long downSim = down != null ? StorageUtil.simulateInsert(down, impureBlood, amount, null) : 0;
                        long noneSim = none != null ? StorageUtil.simulateInsert(none, impureBlood, amount, null) : 0;
                        long directSim = direct != null ? StorageUtil.simulateInsert(direct, impureBlood, amount, null) : 0;

                        if (GRINDER_DEBUG) {
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_storage_probe side={} found={} acceptSim={}", "UP", up != null, upSim);
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_storage_probe side={} found={} acceptSim={}", "DOWN", down != null, downSim);
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_storage_probe side={} found={} acceptSim={}", "null", none != null, noneSim);
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_storage_probe side={} found={} acceptSim={}", "direct", direct != null, directSim);
                        }

                        Storage<FluidVariant> target = null;
                        long accepted = 0;
                        String chosenSide = "none";
                        if (up != null && upSim > 0) {
                            target = up;
                            accepted = upSim;
                            chosenSide = "UP";
                        } else if (down != null && downSim > 0) {
                            target = down;
                            accepted = downSim;
                            chosenSide = "DOWN";
                        } else if (none != null && noneSim > 0) {
                            target = none;
                            accepted = noneSim;
                            chosenSide = "null";
                        } else if (direct != null && directSim > 0) {
                            target = direct;
                            accepted = directSim;
                            chosenSide = "direct";
                        }

                        if (target == null || accepted <= 0) {
                            if (GRINDER_DEBUG) {
                                LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_sync_check result={} reason={}",
                                        "fail", "missing_target_storage_below");
                            }
                            continue;
                        }
                        if (GRINDER_DEBUG) {
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_recipe_check input={} matched={} recipe={}",
                                    itemId(stack), true, "null");
                        }
                        if (accepted >= amount * 9 / 10) {
                            ItemStack inputBefore = stack.copy();
                            ItemStack outputBefore = ItemStack.EMPTY;
                            long containerBeforeDroplets = level.getBlockEntity(worldPosition.below()) instanceof BloodContainerBlockEntity bc
                                    ? bc.fluidStorage.getAmount() : -1L;
                            try (Transaction transaction = Transaction.openOuter()) {
                                long inserted = target.insert(impureBlood, amount, transaction);
                                if (GRINDER_DEBUG) {
                                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_insert_runtime fluid={} requested={} simulated={} inserted={}",
                                            "vampirism:impure_blood",
                                            amount,
                                            accepted,
                                            inserted);
                                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_output_target_probe below={} blockEntity={} storageFound={} side={}",
                                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(belowState.getBlock()),
                                            belowBe,
                                            true,
                                            chosenSide);
                                }
                                if (inserted > 0) {
                                    if (GRINDER_DEBUG) {
                                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_process_start input={} output={} progress={}",
                                                itemId(stack), "vampirism:impure_blood", cooldownProcess);
                                    }
                                    removeItem(i, 1);
                                    transaction.commit();
                                    long containerAfterDroplets = level.getBlockEntity(worldPosition.below()) instanceof BloodContainerBlockEntity bc
                                            ? bc.fluidStorage.getAmount() : -1L;
                                    level.playSound(null, worldPosition, de.teamlapen.vampirism.core.ModSounds.GRINDER,
                                            SoundSource.BLOCKS, 0.5F, 0.7F);
                                    this.cooldownProcess = Mth.clamp(20 * VampirismFluidStorage.mbFromDroplets(inserted) / VReference.FOOD_TO_FLUID_BLOOD, 20, 100);
                                    setChangedAndSync();
                                    if (GRINDER_DEBUG) {
                                        ItemStack inputAfter = getItem(i);
                                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_consume_runtime before=<{},{}> after=<{},{}> consumed={} reason={}",
                                                itemId(inputBefore), inputBefore.getCount(),
                                                itemId(inputAfter), inputAfter.getCount(),
                                                inputAfter.getCount() < inputBefore.getCount(),
                                                "insert_success");
                                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_container_amount_snapshot beforeDroplets={} afterDroplets={}",
                                                containerBeforeDroplets, containerAfterDroplets);
                                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_process_finish inputBefore={} inputAfter={} outputBefore={} outputAfter={}",
                                                inputBefore, inputAfter, outputBefore, "vampirism:impure_blood+" + inserted + "d");
                                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_transaction_commit insertedDroplets={} inputCountBefore={} inputCountAfter={}",
                                                inserted, inputBefore.getCount(), inputAfter.getCount());
                                    }
                                    break;
                                }
                            }
                        } else if (GRINDER_DEBUG) {
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_output_threshold requestedDroplets={} simulatedDroplets={} thresholdDroplets={} inputConsumed={}",
                                    amount, accepted, amount * 9 / 10, false);
                            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_consume_runtime before=<{},{}> after=<{},{}> consumed={} reason={}",
                                    itemId(stack), stack.getCount(), itemId(stack), stack.getCount(), false, "accept_below_threshold");
                        }
                    } else if (GRINDER_DEBUG) {
                        LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_recipe_check input={} matched={} recipe={}",
                                itemId(stack), false, "null");
                    }
                } else if (GRINDER_DEBUG && !stack.isEmpty()) {
                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_recipe_check input={} matched={} recipe={}",
                            itemId(stack), false, "null");
                    LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_grinder_consume_runtime before=<{},{}> after=<{},{}> consumed={} reason={}",
                            itemId(stack), stack.getCount(), itemId(stack), stack.getCount(), false, "invalid");
                }
            }
        }
    }

    private static String itemId(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return "minecraft:air";
        }
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null ? id.toString() : "unknown";
    }

    private long pushFluidToBelow(@NotNull Level level, @NotNull BlockPos pos) {
        Storage<FluidVariant> target = FluidStorage.SIDED.find(level, pos.below(), Direction.UP);
        if (target == null || fluidStorage.amount <= 0) {
            return 0;
        }

        try (Transaction transaction = Transaction.openOuter()) {
            long moved = StorageUtil.move(fluidStorage, target, variant -> !variant.isBlank(), TRANSFER_AMOUNT, transaction);
            if (moved > 0) {
                transaction.commit();
                return moved;
            }
        }
        return 0;
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }
}
