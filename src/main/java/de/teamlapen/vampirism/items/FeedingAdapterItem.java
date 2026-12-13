package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.BloodContainerBlock;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FeedingAdapterItem extends Item {

    public FeedingAdapterItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        return 15;
    }

    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack, int count) {
        if (!(entity instanceof Player player) || !player.isAlive()) {
            entity.releaseUsingItem();
            return;
        }

        VampirePlayer.getOpt(player).ifPresentOrElse(vampire -> {
            BloodContainerRef bloodContainer = getPureBloodContainer(player.getInventory());
            if (vampire.getLevel() == 0 || bloodContainer == null || !vampire.getBloodStats().needsBlood()) {
                entity.releaseUsingItem();
                return;
            }
            if (count == 1 && !level.isClientSide) {
                int drink = Math.min(bloodContainer.amount(), 3 * VReference.FOOD_TO_FLUID_BLOOD);
                BloodContainerBlock.writeBloodToItemStack(bloodContainer.stack(), bloodContainer.amount() - drink);
                player.getInventory().setItem(bloodContainer.slot(), bloodContainer.stack());
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
                vampire.drinkBlood(Math.round(((float) drink) / VReference.FOOD_TO_FLUID_BLOOD), 0.45F, false, new DrinkBloodContext(bloodContainer.stack()));
                BloodContainerRef nextContainer = getPureBloodContainer(player.getInventory());
                if (nextContainer != null && vampire.getBloodStats().needsBlood()) {
                    entity.startUsingItem(entity.getUsedItemHand());
                }
            }
        }, entity::releaseUsingItem);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return VampirePlayer.getOpt(player).map(vampire -> {
            if (vampire.getLevel() == 0) {
                return new InteractionResultHolder<>(InteractionResult.PASS, stack);
            }
            if (vampire.getBloodStats().needsBlood() && getPureBloodContainer(player.getInventory()) != null) {
                player.startUsingItem(hand);
                return new InteractionResultHolder<>(InteractionResult.SUCCESS, stack);
            }
            return new InteractionResultHolder<>(InteractionResult.PASS, stack);
        }).orElse(new InteractionResultHolder<>(InteractionResult.PASS, stack));
    }

    private static @Nullable BloodContainerRef getPureBloodContainer(@NotNull Inventory inventory) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            int amount = getPureBloodAmount(stack);
            if (amount > 0) {
                return new BloodContainerRef(i, stack, amount);
            }
        }
        return null;
    }

    private static int getPureBloodAmount(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        FluidVariant variant = BloodContainerBlock.getFluidVariantFromItemStack(stack);
        return variant.equals(FluidVariant.of(ModFluids.BLOOD)) ? BloodContainerBlock.getBloodFromItemStack(stack) : 0;
    }

    private record BloodContainerRef(int slot, @NotNull ItemStack stack, int amount) {
    }
}
