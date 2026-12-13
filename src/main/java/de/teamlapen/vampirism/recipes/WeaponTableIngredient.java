package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class WeaponTableIngredient {
    static final WeaponTableIngredient EMPTY = new WeaponTableIngredient(Ingredient.EMPTY, null);

    private final @Nullable Ingredient vanilla;
    private final @Nullable List<WeaponTableRecipeHelper.NbtStackSpec> nbtSpecs;

    private WeaponTableIngredient(@Nullable Ingredient vanilla, @Nullable List<WeaponTableRecipeHelper.NbtStackSpec> nbtSpecs) {
        this.vanilla = vanilla;
        this.nbtSpecs = nbtSpecs;
    }

    static @NotNull WeaponTableIngredient fromJson(@NotNull JsonObject json) {
        if ("vampirism:nbt".equals(GsonHelper.getAsString(json, "type", ""))) {
            List<WeaponTableRecipeHelper.NbtStackSpec> specs = new ArrayList<>();
            if (json.has("items")) {
                JsonArray items = GsonHelper.getAsJsonArray(json, "items");
                for (int i = 0; i < items.size(); i++) {
                    specs.add(readNbtSpec(items.get(i).getAsJsonObject()));
                }
            } else {
                specs.add(readNbtSpec(json));
            }
            return new WeaponTableIngredient(null, specs);
        }
        return new WeaponTableIngredient(Ingredient.fromJson(json), null);
    }

    static @NotNull WeaponTableIngredient fromNetwork(@NotNull FriendlyByteBuf buffer) {
        boolean customNbt = buffer.readBoolean();
        if (!customNbt) {
            return new WeaponTableIngredient(Ingredient.fromNetwork(buffer), null);
        }
        int size = buffer.readVarInt();
        List<WeaponTableRecipeHelper.NbtStackSpec> specs = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ItemStack stack = buffer.readItem();
            specs.add(new WeaponTableRecipeHelper.NbtStackSpec(stack.getItem(), stack.getTag() == null ? null : stack.getTag().copy()));
        }
        return new WeaponTableIngredient(null, specs);
    }

    void toNetwork(@NotNull FriendlyByteBuf buffer) {
        buffer.writeBoolean(nbtSpecs != null);
        if (nbtSpecs == null) {
            vanillaView().toNetwork(buffer);
            return;
        }
        buffer.writeVarInt(nbtSpecs.size());
        for (WeaponTableRecipeHelper.NbtStackSpec spec : nbtSpecs) {
            buffer.writeItem(spec.toStack());
        }
    }

    boolean test(@NotNull ItemStack stack) {
        if (nbtSpecs != null) {
            for (WeaponTableRecipeHelper.NbtStackSpec spec : nbtSpecs) {
                if (spec.matches(stack)) {
                    return true;
                }
            }
            return false;
        }
        return vanilla != null && vanilla.test(stack);
    }

    boolean isEmpty() {
        return nbtSpecs == null && (vanilla == null || vanilla.isEmpty());
    }

    @NotNull Ingredient vanillaView() {
        if (vanilla != null) {
            return vanilla;
        }
        if (nbtSpecs == null || nbtSpecs.isEmpty()) {
            return Ingredient.EMPTY;
        }
        ItemStack[] stacks = nbtSpecs.stream().map(WeaponTableRecipeHelper.NbtStackSpec::toStack).toArray(ItemStack[]::new);
        return Ingredient.of(stacks);
    }

    private static @NotNull WeaponTableRecipeHelper.NbtStackSpec readNbtSpec(@NotNull JsonObject json) {
        ResourceLocation id = new ResourceLocation(GsonHelper.getAsString(json, "item"));
        Item item = BuiltInRegistries.ITEM.get(id);
        return new WeaponTableRecipeHelper.NbtStackSpec(item, json.has("nbt") ? WeaponTableRecipeHelper.jsonToTag(GsonHelper.getAsJsonObject(json, "nbt")) : null);
    }
}
