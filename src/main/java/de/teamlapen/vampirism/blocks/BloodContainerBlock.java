package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Blood container with an internal Vampirism blood store.
 */
public class BloodContainerBlock extends VampirismBlockContainer implements ModDisplayItemGenerator.CreativeTabItemProvider {

    private static final VoxelShape CONTAINER_SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public BloodContainerBlock() {
        super(Properties.of().strength(1f).noOcclusion());
    }

    public static int getBloodFromItemStack(@NotNull ItemStack stack) {
        return stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()
                ? BloodContainerBlockEntity.readBloodAmountFromStackTag(stack.getTag())
                : 0;
    }

    public static @NotNull FluidVariant getFluidVariantFromItemStack(@NotNull ItemStack stack) {
        return stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()
                ? BloodContainerBlockEntity.readFluidVariantFromStackTag(stack.getTag())
                : FluidVariant.blank();
    }

    public static void writeBloodToItemStack(@NotNull ItemStack stack, int amount) {
        writeFluidToItemStack(stack, FluidVariant.of(ModFluids.BLOOD), amount);
    }

    public static void writeFluidToItemStack(@NotNull ItemStack stack, @NotNull FluidVariant variant, int amount) {
        CompoundTag tag = stack.getOrCreateTag();
        BloodContainerBlockEntity.writeFluidToStackTag(tag, variant, amount);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable BlockGetter level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        int blood = getBloodFromItemStack(stack);
        if (blood > 0) {
            FluidVariant variant = getFluidVariantFromItemStack(stack);
            String key = ModFluids.isImpureBlood(variant) ? "block.vampirism.impure_blood" : "block.vampirism.blood";
            tooltip.add(Component.translatable(key)
                    .append(Component.literal(": " + blood + "mB"))
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new BloodContainerBlockEntity(pos, state);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return CONTAINER_SHAPE;
    }

    @Override
    public void playerDestroy(@NotNull Level level, @NotNull Player player, @NotNull BlockPos pos,
                              @NotNull BlockState state, @Nullable BlockEntity blockEntity,
                              @NotNull ItemStack heldStack) {
        ItemStack stack = new ItemStack(ModBlocks.BLOOD_CONTAINER, 1);
        if (blockEntity instanceof BloodContainerBlockEntity container
                && container.getBloodAmount() >= VReference.FOOD_TO_FLUID_BLOOD) {
            writeFluidToItemStack(stack, container.getStoredFluidVariant(), container.getBloodAmount());
        }
        popResource(level, pos, stack);
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof BloodContainerBlockEntity container) {
            container.setStoredFluid(getFluidVariantFromItemStack(stack), getBloodFromItemStack(stack));
        }
    }

    @Override
    public void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters,
                                    CreativeModeTab.Output output) {
        ItemStack empty = new ItemStack(this, 1);
        output.accept(empty);
        ItemStack full = empty.copy();
        writeFluidToItemStack(full, FluidVariant.of(ModFluids.BLOOD), BloodContainerBlockEntity.CAPACITY);
        output.accept(full);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof BloodContainerBlockEntity container)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof BloodBottleItem) {
            if (!level.isClientSide) {
                pourBloodBottleIntoContainer(container, player, hand, held);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (held.is(ModItems.VAMPIRE_BLOOD_BOTTLE)) {
            if (!level.isClientSide) {
                pourVampireBloodBottleIntoContainer(container, player, hand, held);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (held.is(Items.GLASS_BOTTLE) && VampirismConfig.COMMON.autoConvertGlassBottles.get()) {
            if (!level.isClientSide) {
                fillGlassBottleFromContainer(container, player, hand, held);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.SUCCESS;
    }

    private static void pourBloodBottleIntoContainer(@NotNull BloodContainerBlockEntity container,
                                                     @NotNull Player player, @NotNull InteractionHand hand,
                                                     @NotNull ItemStack held) {
        FluidVariant storedFluid = container.getStoredFluidVariant();
        if (!storedFluid.isBlank() && !storedFluid.equals(FluidVariant.of(ModFluids.BLOOD))) {
            return;
        }
        int availableSpace = container.getCapacity() - container.getBloodAmount();
        int drained = BloodBottleItem.drain(held, availableSpace, false);
        if (drained > 0) {
            int filled = container.fillBlood(drained);
            if (filled < drained) {
                BloodBottleItem.fill(held, drained - filled);
            }
            if (filled > 0) {
                BloodBottleItem.replaceEmptyBottleIfNeeded(held, player, hand);
            }
        }
    }

    private static void pourVampireBloodBottleIntoContainer(@NotNull BloodContainerBlockEntity container,
                                                            @NotNull Player player, @NotNull InteractionHand hand,
                                                            @NotNull ItemStack held) {
        int bottleAmount = 4 * VReference.FOOD_TO_FLUID_BLOOD;
        if (container.getCapacity() - container.getBloodAmount() < bottleAmount) {
            return;
        }
        int filled = container.fillBlood(bottleAmount);
        if (filled > 0) {
            held.shrink(1);
            ItemStack glass = new ItemStack(Items.GLASS_BOTTLE);
            if (held.isEmpty()) {
                player.setItemInHand(hand, glass);
            } else if (!player.getInventory().add(glass)) {
                player.drop(glass, false);
            }
        }
    }

    private static void fillGlassBottleFromContainer(@NotNull BloodContainerBlockEntity container,
                                                     @NotNull Player player, @NotNull InteractionHand hand,
                                                     @NotNull ItemStack held) {
        if (container.getBloodAmount() < BloodBottleItem.CAPACITY) {
            player.displayClientMessage(Component.translatable("text.vampirism.container.not_enough_blood"), true);
            return;
        }
        int drained = container.drainBlood(BloodBottleItem.CAPACITY);
        if (drained <= 0) {
            return;
        }
        ItemStack bloodBottle = BloodBottleItem.getStackWithDamage(drained / VReference.FOOD_TO_FLUID_BLOOD);
        held.shrink(1);
        if (held.isEmpty()) {
            player.setItemInHand(hand, bloodBottle);
        } else if (!player.getInventory().add(bloodBottle)) {
            player.drop(bloodBottle, false);
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(@NotNull BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof BloodContainerBlockEntity container) {
            return (int) ((container.getBloodAmount() * 14F) / (float) container.getCapacity());
        }
        return 0;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state,
                                                                  @NotNull BlockEntityType<T> type) {
        return null;
    }
}
