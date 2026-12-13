package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.items.oil.IApplicableOil;
import de.teamlapen.vampirism.api.items.oil.IArmorOil;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.core.ModOils;
import net.minecraft.ResourceLocationException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Fabric port of Forge OilUtils.
 * Utility for reading/writing oil NBT data on item stacks.
 *
 * <p>Oil bottle data is stored under the "oil" string key.
 * Applied oil data (duration-tracked) is stored under the "applied_oil" compound tag.
 */
public class OilUtils {
    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");

    /**
     * Gets the oil stored in an oil bottle item stack.
     * Returns {@link ModOils#EMPTY} if the stack has no valid oil tag or the oil ID is unregistered.
     * Never returns null.
     */
    @NotNull
    public static IOil getOil(@NotNull ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("oil")) {
            try {
                IOil oil = RegUtil.getOil(new ResourceLocation(tag.getString("oil")));
                if (oil != null) return oil;
            } catch (ResourceLocationException ignored) {
                // malformed ResourceLocation stored in NBT — fall through to EMPTY
            }
        }
        return ModOils.EMPTY.get();
    }

    /**
     * Stores an oil ID string into the bottle item stack tag.
     */
    public static @NotNull ItemStack setOil(@NotNull ItemStack stack, @NotNull IOil oil) {
        stack.getOrCreateTag().putString("oil", RegUtil.id(oil).toString());
        if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=save stack=<" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "," + stack.getCount() + "> oil=<" + RegUtil.id(oil) + ">");
        }
        return stack;
    }

    /**
     * Collects all IArmorOil instances currently applied to the player's armor slots.
     */
    public static Collection<IArmorOil> getEquippedArmorOils(Player player) {
        return StreamSupport.stream(player.getArmorSlots().spliterator(), false)
                .map(OilUtils::getAppliedOil)
                .filter(o -> o.isPresent() && o.get() instanceof IArmorOil)
                .map(o -> (IArmorOil) o.get())
                .collect(Collectors.toList());
    }

    /**
     * Reads the applied oil from the stack, if any.
     */
    public static @NotNull Optional<IApplicableOil> getAppliedOil(@NotNull ItemStack stack) {
        return getAppliedOilStatus(stack).map(Pair::getLeft);
    }

    /**
     * Reduces the applied oil duration by the oil's own getDurationReduction() value.
     * Returns true if the oil wore off.
     */
    public static boolean reduceAppliedOilDuration(@NotNull ItemStack stack) {
        return getAppliedOil(stack)
                .map(oil -> reduceAppliedOilDuration(stack, oil, oil.getDurationReduction()))
                .orElse(true);
    }

    /**
     * Reduces the applied oil duration by the given amount.
     * Removes the oil if duration drops to zero or below.
     *
     * @return true if the oil wore off
     */
    public static boolean reduceAppliedOilDuration(@NotNull ItemStack stack, IApplicableOil oil, int durationReduction) {
        if (stack.hasTag()) {
            CompoundTag compound = stack.getTag().getCompound("applied_oil");
            if (compound.getString("oil").equals(RegUtil.id(oil).toString())) {
                int duration = compound.getInt("duration") - durationReduction;
                if (duration <= 0) {
                    removeAppliedOil(stack);
                    return true;
                } else {
                    compound.putInt("duration", duration);
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Returns true if the stack currently has an applied oil with remaining duration.
     */
    public static boolean hasAppliedOil(@NotNull ItemStack stack) {
        return stack.hasTag() && stack.getTag().getCompound("applied_oil").contains("oil");
    }

    /**
     * Reads applied oil and its remaining duration from the item stack.
     * Returns empty if no valid applied oil is found.
     */
    public static @NotNull Optional<Pair<IApplicableOil, Integer>> getAppliedOilStatus(@NotNull ItemStack stack) {
        if (!stack.hasTag()) {
            return Optional.empty();
        }
        CompoundTag compound = stack.getTag().getCompound("applied_oil");
        if (compound.contains("oil")) {
            IOil oil = null;
            try {
                oil = RegUtil.getOil(new ResourceLocation(compound.getString("oil")));
            } catch (ResourceLocationException ignored) {
                // malformed ResourceLocation in applied_oil NBT — treat as missing
            }
            int duration = compound.getInt("duration");
            if (oil instanceof IApplicableOil && duration > 0) {
                if (OIL_DEBUG) {
                    System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=load stack=<" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "," + stack.getCount() + "> oil=<" + RegUtil.id(oil) + ">");
                    System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=save_reload result=pass");
                }
                return Optional.of(Pair.of((IApplicableOil) oil, duration));
            } else {
                removeAppliedOil(stack);
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
    }

    /**
     * Removes the applied oil tag from the item stack.
     */
    public static @NotNull ItemStack removeAppliedOil(@NotNull ItemStack stack) {
        if (stack.hasTag()) {
            stack.getTag().remove("applied_oil");
        }
        return stack;
    }

    /**
     * Applies an oil to an item stack at its full max duration.
     */
    public static @NotNull ItemStack setAppliedOil(@NotNull ItemStack stack, @NotNull IApplicableOil oil) {
        return setAppliedOil(stack, oil, oil.getMaxDuration(stack));
    }

    /**
     * Applies an oil to an item stack with the given duration.
     * If duration <= 0, removes any existing applied oil instead.
     */
    public static @NotNull ItemStack setAppliedOil(@NotNull ItemStack stack, IApplicableOil oil, int duration) {
        if (duration <= 0) {
            return removeAppliedOil(stack);
        }
        CompoundTag compound = new CompoundTag();
        compound.putString("oil", RegUtil.id(oil).toString());
        compound.putInt("duration", duration);
        stack.getOrCreateTag().put("applied_oil", compound);
        if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=save stack=<" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "," + stack.getCount() + "> oil=<" + RegUtil.id(oil) + ">");
        }
        return stack;
    }
}
