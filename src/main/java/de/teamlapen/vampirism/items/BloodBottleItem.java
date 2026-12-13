package de.teamlapen.vampirism.items;

import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Internal-blood equivalent of Forge {@code BloodBottleItem}.
 *
 * <p>The Forge item stores blood through a fluid handler and mirrors the stored
 * amount into item damage. Fabric exposes the same data through Transfer API
 * item storage while retaining the same visible/durable data shape:
 * damage value {@code 0..9} equals blood units, each worth
 * {@link VReference#FOOD_TO_FLUID_BLOOD} mB.
 */
public class BloodBottleItem extends Item implements ModDisplayItemGenerator.CreativeTabItemProvider {

    public static final int AMOUNT = 9;
    public static final int CAPACITY = AMOUNT * VReference.FOOD_TO_FLUID_BLOOD;

    public static @NotNull ItemStack getStackWithDamage(int damage) {
        ItemStack stack = new ItemStack(de.teamlapen.vampirism.core.ModItems.BLOOD_BOTTLE);
        stack.setDamageValue(Mth.clamp(damage, 0, AMOUNT));
        return stack;
    }

    public static int getBlood(@NotNull ItemStack stack) {
        return stack.getItem() instanceof BloodBottleItem ? stack.getDamageValue() * VReference.FOOD_TO_FLUID_BLOOD : 0;
    }

    public static int getBloodUnits(@NotNull ItemStack stack) {
        return getBlood(stack) / VReference.FOOD_TO_FLUID_BLOOD;
    }

    public static void setBlood(@NotNull ItemStack stack, int amount) {
        if (stack.getCount() == 1 && stack.getItem() instanceof BloodBottleItem) {
            int adjusted = amount - amount % VReference.FOOD_TO_FLUID_BLOOD;
            stack.setDamageValue(Mth.clamp(adjusted / VReference.FOOD_TO_FLUID_BLOOD, 0, AMOUNT));
        }
    }

    public static int fill(@NotNull ItemStack stack, int amount) {
        if (stack.getCount() != 1) {
            return 0;
        }
        int current = getBlood(stack);
        int adjusted = amount - amount % VReference.FOOD_TO_FLUID_BLOOD;
        int filled = Math.min(CAPACITY - current, adjusted);
        if (filled > 0) {
            setBlood(stack, current + filled);
        }
        return filled;
    }

    public static int drain(@NotNull ItemStack stack, int amount, boolean exact) {
        if (stack.getCount() != 1) {
            return 0;
        }
        int current = getBlood(stack);
        int adjusted = amount - amount % VReference.FOOD_TO_FLUID_BLOOD;
        if (exact && current < adjusted) {
            return 0;
        }
        int drained = Math.min(current, adjusted);
        if (drained > 0) {
            setBlood(stack, current - drained);
        }
        return drained;
    }

    @Override
    public void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters,
                                    CreativeModeTab.Output output) {
        for (int units = 0; units < AMOUNT; units++) {
            output.accept(getStackWithDamage(units), CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
        }
        output.accept(getStackWithDamage(0), CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
        output.accept(getStackWithDamage(AMOUNT), CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
    }

    public static void replaceEmptyBottleIfNeeded(@NotNull ItemStack stack, @NotNull Player player,
                                                  @NotNull InteractionHand hand) {
        if (stack.getCount() != 1 || getBlood(stack) > 0 || !VampirismConfig.COMMON.autoConvertGlassBottles.get()) {
            return;
        }
        ItemStack glass = new ItemStack(Items.GLASS_BOTTLE);
        stack.shrink(1);
        if (stack.isEmpty()) {
            player.setItemInHand(hand, glass);
        } else if (!player.getInventory().add(glass)) {
            player.drop(glass, false);
        }
    }

    public BloodBottleItem() {
        super(new Properties().defaultDurability(AMOUNT));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        tooltip.add(Component.literal(getBloodUnits(stack) + "/" + AMOUNT)
                .append(Component.literal(" "))
                .append(Component.translatable("item.vampirism.blood_bottle"))
                .withStyle(ChatFormatting.DARK_RED));
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level,
                                              @NotNull LivingEntity entity) {
        if (stack.getCount() == 1 && !level.isClientSide && entity instanceof Player player) {
            ItemStack before = stack.copy();
            int drained = drain(stack, VReference.FOOD_TO_FLUID_BLOOD, false);
            if (drained > 0) {
                VampirismAPI.getVampirePlayer(player).ifPresent(vampire ->
                        vampire.drinkBlood(drained / VReference.FOOD_TO_FLUID_BLOOD, 0.45F, false,
                                new DrinkBloodContext(before)));
            }

            if (drained > 0 && getBlood(stack) <= 0 && VampirismConfig.COMMON.autoConvertGlassBottles.get()) {
                ItemStack glass = new ItemStack(Items.GLASS_BOTTLE);
                stack.shrink(1);
                if (stack.isEmpty()) {
                    return glass;
                }
                if (!player.getInventory().add(glass)) {
                    player.drop(glass, false);
                }
            }
        }
        return stack;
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
    public boolean isBarVisible(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public boolean isEnchantable(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getCount() != 1 || getBlood(stack) <= 0) {
            return new InteractionResultHolder<>(InteractionResult.PASS, stack);
        }
        return VampirismAPI.getVampirePlayer(player)
                .filter(vampire -> vampire.getLevel() > 0 && vampire.getBloodStats().needsBlood())
                .map(vampire -> {
                    player.startUsingItem(hand);
                    return new InteractionResultHolder<>(InteractionResult.SUCCESS, stack);
                })
                .orElse(new InteractionResultHolder<>(InteractionResult.PASS, stack));
    }
}
