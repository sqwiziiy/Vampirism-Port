package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class WeaponTableRecipeHelper {

    private WeaponTableRecipeHelper() {
    }

    static ISkill<?> @NotNull [] deserializeSkills(@Nullable JsonArray json) {
        if (json == null || json.size() == 0) {
            return new ISkill[0];
        }
        ISkill<?>[] skills = new ISkill[json.size()];
        for (int i = 0; i < skills.length; i++) {
            String id = GsonHelper.convertToString(json.get(i), "skill[" + i + "]");
            ISkill<?> skill = RegUtil.getSkill(new ResourceLocation(id));
            if (skill == null) {
                throw new JsonSyntaxException("Unknown skill '" + id + "'");
            }
            skills[i] = skill;
        }
        return skills;
    }

    static @NotNull ItemStack itemStackFromJsonWithNbt(@NotNull JsonObject json) {
        ItemStack stack = ShapedRecipe.itemStackFromJson(json);
        if (json.has("nbt")) {
            stack.setTag(jsonToTag(GsonHelper.getAsJsonObject(json, "nbt")));
        }
        return stack;
    }

    static @NotNull CompoundTag jsonToTag(@NotNull JsonObject json) {
        try {
            return TagParser.parseTag(json.toString());
        } catch (Exception e) {
            throw new JsonSyntaxException("Invalid nbt object: " + json, e);
        }
    }

    static String @NotNull [] shrink(String @NotNull ... toShrink) {
        int min = Integer.MAX_VALUE;
        int max = 0;
        int leadingEmpty = 0;
        int trailingEmpty = 0;

        for (int i = 0; i < toShrink.length; i++) {
            String line = toShrink[i];
            min = Math.min(min, firstNonSpace(line));
            int last = lastNonSpace(line);
            max = Math.max(max, last);
            if (last < 0) {
                if (leadingEmpty == i) {
                    leadingEmpty++;
                }
                trailingEmpty++;
            } else {
                trailingEmpty = 0;
            }
        }

        if (toShrink.length == trailingEmpty) {
            return new String[0];
        }
        String[] result = new String[toShrink.length - trailingEmpty - leadingEmpty];
        for (int i = 0; i < result.length; i++) {
            result[i] = toShrink[i + leadingEmpty].substring(min, max + 1);
        }
        return result;
    }

    private static int firstNonSpace(@NotNull String str) {
        int i = 0;
        while (i < str.length() && str.charAt(i) == ' ') {
            i++;
        }
        return i;
    }

    private static int lastNonSpace(@NotNull String str) {
        int i = str.length() - 1;
        while (i >= 0 && str.charAt(i) == ' ') {
            i--;
        }
        return i;
    }

    static @NotNull Map<String, WeaponTableIngredient> deserializeKey(@NotNull JsonObject json) {
        Map<String, WeaponTableIngredient> map = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getKey().length() != 1) {
                throw new JsonSyntaxException("Invalid key entry: '" + entry.getKey() + "' is an invalid symbol (must be 1 character only).");
            }
            if (" ".equals(entry.getKey())) {
                throw new JsonSyntaxException("Invalid key entry: ' ' is a reserved symbol.");
            }
            map.put(entry.getKey(), WeaponTableIngredient.fromJson(entry.getValue().getAsJsonObject()));
        }
        map.put(" ", WeaponTableIngredient.EMPTY);
        return map;
    }

    static @NotNull NonNullList<WeaponTableIngredient> deserializeIngredients(String @NotNull [] pattern, @NotNull Map<String, WeaponTableIngredient> keys, int width, int height) {
        NonNullList<WeaponTableIngredient> ingredients = NonNullList.withSize(width * height, WeaponTableIngredient.EMPTY);
        Set<String> unused = new HashSet<>(keys.keySet());
        unused.remove(" ");
        for (int row = 0; row < pattern.length; row++) {
            for (int col = 0; col < pattern[row].length(); col++) {
                String symbol = pattern[row].substring(col, col + 1);
                WeaponTableIngredient ingredient = keys.get(symbol);
                if (ingredient == null) {
                    throw new JsonSyntaxException("Pattern references symbol '" + symbol + "' but it is not defined in the key");
                }
                unused.remove(symbol);
                ingredients.set(col + width * row, ingredient);
            }
        }
        if (!unused.isEmpty()) {
            throw new JsonSyntaxException("Key defines symbols that are not used in pattern: " + unused);
        }
        return ingredients;
    }

    static String @NotNull [] patternFromJson(@NotNull JsonArray json, int max) {
        String[] pattern = new String[json.size()];
        if (pattern.length > max) {
            throw new JsonSyntaxException("Invalid pattern: too many rows, " + max + " is maximum");
        }
        if (pattern.length == 0) {
            throw new JsonSyntaxException("Invalid pattern: empty pattern not allowed");
        }
        for (int i = 0; i < pattern.length; i++) {
            String row = GsonHelper.convertToString(json.get(i), "pattern[" + i + "]");
            if (row.length() > max) {
                throw new JsonSyntaxException("Invalid pattern: too many columns, " + max + " is maximum");
            }
            if (i > 0 && pattern[0].length() != row.length()) {
                throw new JsonSyntaxException("Invalid pattern: each row must be the same width");
            }
            pattern[i] = row;
        }
        return pattern;
    }

    static @NotNull NonNullList<WeaponTableIngredient> readIngredients(@NotNull JsonArray json) {
        NonNullList<WeaponTableIngredient> ingredients = NonNullList.create();
        for (JsonElement element : json) {
            WeaponTableIngredient ingredient = WeaponTableIngredient.fromJson(element.getAsJsonObject());
            if (!ingredient.isEmpty()) {
                ingredients.add(ingredient);
            }
        }
        return ingredients;
    }

    record NbtStackSpec(@NotNull Item item, @Nullable CompoundTag tag) {
        boolean matches(@NotNull ItemStack stack) {
            if (stack.getItem() != item) {
                return false;
            }
            ItemStack test = new ItemStack(item);
            if (tag != null) {
                test.setTag(tag.copy());
            }
            return ItemStack.isSameItemSameTags(stack, test);
        }

        @NotNull ItemStack toStack() {
            ItemStack stack = new ItemStack(item);
            if (tag != null) {
                stack.setTag(tag.copy());
            }
            return stack;
        }
    }
}
