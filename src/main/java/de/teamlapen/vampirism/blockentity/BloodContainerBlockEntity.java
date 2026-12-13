package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.fluids.VampirismFluidStorage;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Internal blood store for the Blood Container.
 *
 * <p>Forge backs this with a fluid tank. Fabric exposes the same tank through
 * Transfer API while preserving the exact mB amount used by Vampirism's blood
 * logic and persisted directly.
 */
public class BloodContainerBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean BLOOD_CONTAINER_DEBUG = Boolean.getBoolean("vampirism.bloodContainerDebug");

    public static final int LEVEL_AMOUNT = BloodBottleItem.AMOUNT * VReference.FOOD_TO_FLUID_BLOOD;
    public static final int CAPACITY = LEVEL_AMOUNT * 14;

    public static final String TAG_BLOOD = "blood";
    private static final String TAG_FLUID_STORAGE = "fluid_storage";
    private static final String TAG_FLUID = "fluid";
    private static final String TAG_FLUID_AMOUNT = "Amount";
    private static final String TAG_FLUID_NAME = "FluidName";
    private static final String BLOOD_ID = "vampirism:blood";
    private static final String IMPURE_BLOOD_ID = "vampirism:impure_blood";
    private int bloodAmount;
    public final VampirismFluidStorage fluidStorage = new VampirismFluidStorage(
            VampirismFluidStorage.dropletsFromMb(CAPACITY),
            this::onFluidStorageChanged,
            variant -> ModFluids.isBlood(variant) || ModFluids.isImpureBlood(variant),
            variant -> ModFluids.isBlood(variant) || ModFluids.isImpureBlood(variant)
    );

    public BloodContainerBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.BLOOD_CONTAINER, pos, state);
    }

    public static int adjustAmount(int amount) {
        return amount - amount % VReference.FOOD_TO_FLUID_BLOOD;
    }

    public static int readBloodAmountFromStackTag(@Nullable CompoundTag tag) {
        if (tag == null) {
            return 0;
        }
        if (tag.contains(TAG_BLOOD, Tag.TAG_INT)) {
            return BloodContainerAmountPolicy.clampToCapacity(tag.getInt(TAG_BLOOD), CAPACITY);
        }
        if (tag.contains(TAG_FLUID, Tag.TAG_COMPOUND)) {
            CompoundTag fluid = tag.getCompound(TAG_FLUID);
            FluidVariant variant = variantFromFluidName(fluid.getString(TAG_FLUID_NAME));
            if (!variant.isBlank()) {
                return BloodContainerAmountPolicy.clampToCapacity(fluid.getInt(TAG_FLUID_AMOUNT), CAPACITY);
            }
        }
        return 0;
    }

    public static @NotNull FluidVariant readFluidVariantFromStackTag(@Nullable CompoundTag tag) {
        if (tag == null) {
            return FluidVariant.blank();
        }
        if (tag.contains(TAG_FLUID, Tag.TAG_COMPOUND)) {
            CompoundTag fluid = tag.getCompound(TAG_FLUID);
            FluidVariant variant = variantFromFluidName(fluid.getString(TAG_FLUID_NAME));
            if (!variant.isBlank()
                    && BloodContainerAmountPolicy.clampToCapacity(fluid.getInt(TAG_FLUID_AMOUNT), CAPACITY) > 0) {
                return variant;
            }
            return FluidVariant.blank();
        }
        if (tag.contains(TAG_BLOOD, Tag.TAG_INT)
                && BloodContainerAmountPolicy.clampToCapacity(tag.getInt(TAG_BLOOD), CAPACITY) > 0) {
            return FluidVariant.of(ModFluids.BLOOD);
        }
        return FluidVariant.blank();
    }

    public static void writeBloodAmountToStackTag(@NotNull CompoundTag tag, int amount) {
        writeFluidToStackTag(tag, FluidVariant.of(ModFluids.BLOOD), amount);
    }

    public static void writeFluidToStackTag(@NotNull CompoundTag tag, @NotNull FluidVariant variant, int amount) {
        int storedAmount = BloodContainerAmountPolicy.clampToCapacity(amount, CAPACITY);
        if (storedAmount <= 0) {
            tag.remove(TAG_BLOOD);
            tag.remove(TAG_FLUID);
            return;
        }
        String fluidId = fluidId(variant);
        if (fluidId.isEmpty()) {
            tag.remove(TAG_BLOOD);
            tag.remove(TAG_FLUID);
            return;
        }
        tag.putInt(TAG_BLOOD, storedAmount);
        CompoundTag fluid = new CompoundTag();
        fluid.putString(TAG_FLUID_NAME, fluidId);
        fluid.putInt(TAG_FLUID_AMOUNT, storedAmount);
        tag.put(TAG_FLUID, fluid);
    }

    public int getBloodAmount() {
        return bloodAmount;
    }

    public int getCapacity() {
        return CAPACITY;
    }

    public int fillBlood(int amount) {
        int adjusted = adjustAmount(amount);
        if (adjusted <= 0) {
            return 0;
        }
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = fluidStorage.insert(FluidVariant.of(ModFluids.BLOOD),
                    VampirismFluidStorage.dropletsFromMb(adjusted), tx);
            if (inserted > 0) {
                tx.commit();
            }
            return VampirismFluidStorage.mbFromDroplets(inserted);
        }
    }

    public int drainBlood(int amount) {
        // Gameplay consumers use a typed BLOOD request in Forge. Keep this helper
        // strict; callers that intentionally transfer impure blood must use the
        // variant-aware Transfer API storage directly.
        int adjusted = adjustAmount(amount);
        if (adjusted <= 0) {
            return 0;
        }
        long wanted = VampirismFluidStorage.dropletsFromMb(adjusted);
        try (Transaction tx = Transaction.openOuter()) {
            long drained = fluidStorage.extract(FluidVariant.of(ModFluids.BLOOD), wanted, tx);
            if (drained > 0) {
                tx.commit();
            }
            return VampirismFluidStorage.mbFromDroplets(drained);
        }
    }

    public void setBloodAmount(int amount) {
        setStoredFluid(FluidVariant.of(ModFluids.BLOOD), amount);
    }

    public void setStoredFluid(@NotNull FluidVariant variant, int amount) {
        int storedAmount = BloodContainerAmountPolicy.clampToCapacity(amount, CAPACITY);
        FluidVariant sanitizedVariant = sanitizeVariant(variant);
        try (Transaction tx = Transaction.openOuter()) {
            long current = fluidStorage.getAmount();
            if (current > 0) {
                fluidStorage.extract(FluidVariant.of(ModFluids.BLOOD), current, tx);
                fluidStorage.extract(FluidVariant.of(ModFluids.IMPURE_BLOOD), current, tx);
            }
            if (storedAmount > 0 && !sanitizedVariant.isBlank()) {
                fluidStorage.insert(sanitizedVariant, VampirismFluidStorage.dropletsFromMb(storedAmount), tx);
            }
            tx.commit();
        }
    }

    public @NotNull FluidVariant getStoredFluidVariant() {
        FluidVariant variant = fluidStorage.getResource();
        return sanitizeVariant(variant);
    }

    public int getFluidLevel() {
        if (bloodAmount <= 0) {
            return 0;
        }
        float level = bloodAmount / (float) LEVEL_AMOUNT;
        return level > 0 && level < 1 ? 1 : Mth.clamp((int) level, 1, 14);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        if (BLOOD_CONTAINER_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD CONTAINER DEBUG] blood_container_sync_snapshot packetFluid={} packetAmountMb={} storageDroplets={}",
                    displayFluidId(getStoredFluidVariant()),
                    bloodAmount,
                    fluidStorage.getAmount());
        }
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        if (BLOOD_CONTAINER_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD CONTAINER DEBUG] blood_container_sync_snapshot packetFluid={} packetAmountMb={} storageDroplets={} nbt={}",
                    displayFluidId(getStoredFluidVariant()),
                    bloodAmount,
                    fluidStorage.getAmount(),
                    summarizeNbt(tag));
        }
        return tag;
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);

        FluidVariant fluidBefore = getStoredFluidVariant();
        int amountBefore = bloodAmount;
        boolean sanitized = false;
        String source;

        if (tag.contains(TAG_FLUID_STORAGE, Tag.TAG_COMPOUND)) {
            source = "fabric_storage";
            fluidStorage.readNbt(tag.getCompound(TAG_FLUID_STORAGE));
            FluidVariant loadedVariant = sanitizeVariant(fluidStorage.getResource());
            long loadedDroplets = fluidStorage.getAmount();
            if (loadedDroplets <= 0 || loadedVariant.isBlank()) {
                fluidStorage.readNbt(new CompoundTag());
                sanitized = true;
                bloodAmount = 0;
            } else {
                // Keep the exact Fabric transfer amount; Forge tanks preserve
                // arbitrary whole-mB amounts rather than rounding to blood units.
                bloodAmount = Math.min(fluidStorage.getAmountMb(), CAPACITY);
            }
        } else {
            source = "legacy_stack";
            FluidVariant legacyVariant = readFluidVariantFromStackTag(tag);
            int legacyAmount = readBloodAmountFromStackTag(tag);
            // Forge's FluidTank writes its NBT directly on the block-entity
            // compound. Structure templates (including the Vampire Hut) use
            // this root form rather than the nested Fabric/item representation.
            if (legacyAmount <= 0
                    && tag.contains(TAG_FLUID_NAME, Tag.TAG_STRING)
                    && tag.contains(TAG_FLUID_AMOUNT, Tag.TAG_INT)) {
                String forgeFluidName = tag.getString(TAG_FLUID_NAME);
                FluidVariant forgeVariant = forgeFluidName.isEmpty()
                        ? FluidVariant.blank()
                        : variantFromFluidName(forgeFluidName);
                int forgeAmount = BloodContainerAmountPolicy.clampToCapacity(
                        tag.getInt(TAG_FLUID_AMOUNT), CAPACITY);
                if (!forgeVariant.isBlank() && forgeAmount > 0) {
                    legacyVariant = forgeVariant;
                    legacyAmount = forgeAmount;
                }
            }
            if (legacyAmount <= 0) {
                legacyVariant = FluidVariant.blank();
            } else if (legacyVariant.isBlank()) {
                legacyAmount = 0;
                sanitized = true;
            }
            setStoredFluid(legacyVariant, legacyAmount);
            bloodAmount = legacyAmount;
        }

        if (BLOOD_CONTAINER_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD CONTAINER DEBUG] blood_container_load_snapshot source={} oldFluid={} oldAmountMb={} loadedFluid={} loadedAmountMb={} storageDroplets={} sanitized={} inputNbt={}",
                    source,
                    displayFluidId(fluidBefore),
                    amountBefore,
                    displayFluidId(getStoredFluidVariant()),
                    bloodAmount,
                    fluidStorage.getAmount(),
                    sanitized,
                    summarizeNbt(tag));
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        FluidVariant variant = getStoredFluidVariant();
        bloodAmount = Math.min(fluidStorage.getAmountMb(), CAPACITY);

        CompoundTag storageTag = new CompoundTag();
        if (fluidStorage.getAmount() > 0 && !variant.isBlank()) {
            fluidStorage.writeNbt(storageTag);
        }
        tag.put(TAG_FLUID_STORAGE, storageTag);

        writeFluidToStackTag(tag, variant, bloodAmount);

        if (BLOOD_CONTAINER_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD CONTAINER DEBUG] blood_container_save_snapshot fluid={} amountMb={} storageDroplets={} nbt={}",
                    displayFluidId(variant),
                    bloodAmount,
                    fluidStorage.getAmount(),
                    summarizeNbt(tag));
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null) {
            BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    private void onFluidStorageChanged() {
        int previous = this.bloodAmount;
        int updated = Mth.clamp(fluidStorage.getAmountMb(), 0, CAPACITY);
        if (this.bloodAmount != updated) {
            this.bloodAmount = updated;
        }
        FluidVariant variant = getStoredFluidVariant();
        if (BLOOD_CONTAINER_DEBUG && updated > previous && ModFluids.isImpureBlood(variant)) {
            LOGGER.info("[VAMPIRISM BLOOD CONTAINER DEBUG] blood_container_storage_delta previousAmountMb={} amountMb={} addedAmountMb={} fluid={} storageDroplets={} target=<{},{},{}>",
                    previous,
                    updated,
                    updated - previous,
                    IMPURE_BLOOD_ID,
                    fluidStorage.getAmount(),
                    worldPosition.getX(),
                    worldPosition.getY(),
                    worldPosition.getZ());
        }
        setChanged();
    }

    private static @NotNull FluidVariant sanitizeVariant(@NotNull FluidVariant variant) {
        if (ModFluids.isBlood(variant) || ModFluids.isImpureBlood(variant)) {
            return variant;
        }
        return FluidVariant.blank();
    }

    private static @NotNull FluidVariant variantFromFluidName(@NotNull String fluidName) {
        if (fluidName.isEmpty() || BLOOD_ID.equals(fluidName)) {
            return FluidVariant.of(ModFluids.BLOOD);
        }
        if (IMPURE_BLOOD_ID.equals(fluidName)) {
            return FluidVariant.of(ModFluids.IMPURE_BLOOD);
        }
        return FluidVariant.blank();
    }

    private static @NotNull String fluidId(@NotNull FluidVariant variant) {
        if (variant.isBlank()) {
            return "";
        }
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(variant.getFluid());
        return id != null ? id.toString() : "";
    }

    private static @NotNull String displayFluidId(@NotNull FluidVariant variant) {
        String id = fluidId(variant);
        return id.isEmpty() ? "empty" : id;
    }

    private static @NotNull String summarizeNbt(@NotNull CompoundTag tag) {
        boolean hasBlood = tag.contains(TAG_BLOOD, Tag.TAG_INT);
        boolean hasFluid = tag.contains(TAG_FLUID, Tag.TAG_COMPOUND);
        boolean hasStorage = tag.contains(TAG_FLUID_STORAGE, Tag.TAG_COMPOUND);
        return "hasBlood=" + hasBlood + ",hasFluid=" + hasFluid + ",hasStorage=" + hasStorage;
    }

}
