package de.teamlapen.vampirism.api.general;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import de.teamlapen.vampirism.api.VReference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Store blood conversion factors.
 * Item -> impure blood.
 * Fluids -> blood (fluid referenced by ResourceLocation + mB amount)
 */
public class BloodConversionRegistry {

    /** stores conversion rate from items to impure blood */
    @NotNull
    private static final Map<ResourceLocation, Float> items = Maps.newHashMap();

    /** stores conversion rate from fluids to blood (value = mB of blood per mB of fluid) */
    @NotNull
    private static final Map<ResourceLocation, Float> fluids = Maps.newHashMap();

    @NotNull
    private static final Map<ResourceLocation, Float> entities = Maps.newHashMap();

    /** stores conversion rate from not listed items to impure blood */
    @NotNull
    private static final Map<ResourceLocation, Float> items_calculated = Maps.newHashMap();

    /** stores items with no conversion rate */
    @NotNull
    private static final Set<ResourceLocation> items_blacklist = Sets.newHashSet();

    public static void applyNewFluidResources(@NotNull Map<ResourceLocation, Float> values) {
        fluids.clear();
        fluids.putAll(values);
    }

    public static void applyNewEntitiesResources(@NotNull Map<ResourceLocation, Float> values) {
        entities.clear();
        entities.putAll(values);
    }

    public static void applyNewItemResources(@NotNull Map<ResourceLocation, Float> values) {
        items.clear();
        for (Map.Entry<ResourceLocation, Float> value : values.entrySet()) {
            if (value.getValue() != 0) {
                items.put(value.getKey(), value.getValue());
            } else {
                items_blacklist.add(value.getKey());
            }
        }
    }

    public static @NotNull Map<ResourceLocation, Float> getItemConversions() {
        return Collections.unmodifiableMap(items);
    }

    public static @NotNull Map<ResourceLocation, Float> getEntityConversions() {
        return Collections.unmodifiableMap(entities);
    }

    public static @NotNull Map<ResourceLocation, Float> getFluidConversions() {
        return Collections.unmodifiableMap(fluids);
    }

    public static @NotNull Map<ResourceLocation, Float> getItemConversionCalculated() {
        return Collections.unmodifiableMap(items_calculated);
    }

    /**
     * Get the amount of impure blood the given item is worth.
     * @return Impure blood amount in mB or 0
     */
    public static int getImpureBloodValue(@NotNull Item item) {
        if (items.containsKey(id(item)) || items_calculated.containsKey(id(item))) {
            return (items.containsKey(id(item)) ? items.get(id(item)) : items_calculated.get(id(item))).intValue();
        }
        return 0;
    }

    public static boolean canBeConverted(@NotNull ItemStack stack) {
        ResourceLocation id = id(stack.getItem());
        if (items.containsKey(id) || items_calculated.containsKey(id)) {
            return true;
        } else if (items_blacklist.contains(id)) {
            return false;
        } else {
            if (stack.isEdible() && stack.getItem().getFoodProperties().isMeat()) {
                int value = Mth.clamp((id != null && id.getPath().contains("cooked")) ? 0 : stack.getItem().getFoodProperties().getNutrition() / 2, 0, 5);
                if (value > 0) {
                    items_calculated.put(id, (float) (value * 100));
                    return true;
                }
            }
            items_blacklist.add(id);
            return false;
        }
    }

    /**
     * Get the amount of blood the given fluid is worth (in mB of blood per mB of input fluid).
     * @return blood conversion factor or 0
     */
    public static float getBloodValue(@NotNull Fluid fluid) {
        ResourceLocation key = id(fluid);
        if (key != null && fluids.containsKey(key)) {
            return fluids.get(key);
        }
        return 0f;
    }

    public static boolean existsBloodValue(@NotNull Fluid fluid) {
        return fluids.containsKey(id(fluid));
    }

    /**
     * Get the amount of blood (in mB) equivalent to the given amount of the given fluid.
     * @return mB of blood, or 0 if no conversion exists
     */
    public static int getBloodFromFluid(@NotNull Fluid fluid, int amountMb) {
        if (VReference.BLOOD != null && fluid == VReference.BLOOD.get()) {
            return amountMb;
        }
        return (int) (getBloodValue(fluid) * amountMb);
    }

    public static @Nullable ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static @Nullable ResourceLocation id(Fluid fluid) {
        return BuiltInRegistries.FLUID.getKey(fluid);
    }
}
