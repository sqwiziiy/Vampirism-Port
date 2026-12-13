package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class AlchemyTableRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final String group;
    private final IngredientMatcher ingredient;
    private final IngredientMatcher input;
    private final ItemStack result;
    private final ISkill<?>[] requiredSkills;

    public AlchemyTableRecipe(@NotNull ResourceLocation id, @NotNull String group, @NotNull IngredientMatcher ingredient,
                              @NotNull IngredientMatcher input, @NotNull ItemStack result, @NotNull ISkill<?>[] requiredSkills) {
        this.id = id;
        this.group = group;
        this.ingredient = ingredient;
        this.input = input;
        this.result = result;
        this.requiredSkills = requiredSkills;
    }

    @Override
    public boolean matches(@NotNull Container container, @NotNull Level level) {
        return this.ingredient.test(container.getItem(0));
    }

    public boolean isInput(@NotNull ItemStack stack) {
        return input.test(stack);
    }

    public boolean isIngredient(@NotNull ItemStack stack) {
        return ingredient.test(stack);
    }

    /** Ingredient variants used to discover this machine recipe in recipe viewers. */
    public @NotNull Ingredient getInput() {
        return input.vanillaView();
    }

    /** Catalyst variants used to discover this machine recipe in recipe viewers. */
    public @NotNull Ingredient getIngredient() {
        return ingredient.vanillaView();
    }

    public @NotNull ItemStack getResult(@NotNull ItemStack inputStack, @NotNull ItemStack ingredientStack) {
        return isInput(inputStack) && isIngredient(ingredientStack) ? result.copy() : ItemStack.EMPTY;
    }

    public ISkill<?> @NotNull [] getRequiredSkills() {
        return requiredSkills;
    }

    @Override
    public @NotNull NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, ingredient.vanillaView());
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull Container container, net.minecraft.core.RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public @NotNull ItemStack getResultItem(net.minecraft.core.RegistryAccess registryAccess) {
        return result;
    }

    @Override
    public @NotNull ResourceLocation getId() {
        return id;
    }

    @Override
    public @NotNull RecipeSerializer<?> getSerializer() {
        return ModRecipes.ALCHEMICAL_TABLE_SERIALIZER;
    }

    @Override
    public @NotNull RecipeType<?> getType() {
        return ModRecipes.ALCHEMICAL_TABLE_TYPE;
    }

    @Override
    public @NotNull String getGroup() {
        return group;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public static class Serializer implements RecipeSerializer<AlchemyTableRecipe> {
        @Override
        public @NotNull AlchemyTableRecipe fromJson(@NotNull ResourceLocation recipeId, @NotNull JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            IngredientMatcher ingredient = IngredientMatcher.fromJson(GsonHelper.getAsJsonObject(json, "ingredient"));
            IngredientMatcher input = IngredientMatcher.fromJson(GsonHelper.getAsJsonObject(json, "input"));
            ItemStack result = itemStackFromJsonWithNbt(GsonHelper.getAsJsonObject(json, "result"));
            ISkill<?>[] skills = deserializeSkills(GsonHelper.getAsJsonArray(json, "skill", null));
            return new AlchemyTableRecipe(recipeId, group, ingredient, input, result, skills);
        }

        @Override
        public @Nullable AlchemyTableRecipe fromNetwork(@NotNull ResourceLocation recipeId, @NotNull FriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            IngredientMatcher ingredient = IngredientMatcher.fromNetwork(buffer);
            IngredientMatcher input = IngredientMatcher.fromNetwork(buffer);
            ItemStack result = buffer.readItem();
            int skillCount = buffer.readVarInt();
            ISkill<?>[] skills = new ISkill[skillCount];
            for (int i = 0; i < skillCount; i++) {
                skills[i] = RegUtil.getSkill(buffer.readResourceLocation());
            }
            return new AlchemyTableRecipe(recipeId, group, ingredient, input, result, skills);
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, @NotNull AlchemyTableRecipe recipe) {
            buffer.writeUtf(recipe.group);
            recipe.ingredient.toNetwork(buffer);
            recipe.input.toNetwork(buffer);
            buffer.writeItem(recipe.result);
            buffer.writeVarInt(recipe.requiredSkills.length);
            for (ISkill<?> skill : recipe.requiredSkills) {
                buffer.writeResourceLocation(RegUtil.id(skill));
            }
        }
    }

    private static ISkill<?> @NotNull [] deserializeSkills(@Nullable JsonArray json) {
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

    private static @NotNull ItemStack itemStackFromJsonWithNbt(@NotNull JsonObject json) {
        ItemStack stack = ShapedRecipe.itemStackFromJson(json);
        if (json.has("nbt")) {
            stack.setTag(jsonToTag(GsonHelper.getAsJsonObject(json, "nbt")));
        }
        return stack;
    }

    private static @NotNull CompoundTag jsonToTag(@NotNull JsonObject json) {
        try {
            return TagParser.parseTag(json.toString());
        } catch (Exception e) {
            throw new JsonSyntaxException("Invalid nbt object: " + json, e);
        }
    }

    private record NbtStackSpec(@NotNull Item item, @Nullable CompoundTag tag) {
        boolean matches(@NotNull ItemStack stack) {
            if (stack.getItem() != item) return false;
            ItemStack test = new ItemStack(item);
            if (tag != null) test.setTag(tag.copy());
            return ItemStack.isSameItemSameTags(stack, test);
        }

        @NotNull ItemStack toNetworkStack() {
            ItemStack stack = new ItemStack(item);
            if (tag != null) stack.setTag(tag.copy());
            return stack;
        }
    }

    static final class IngredientMatcher {
        private final @Nullable Ingredient vanilla;
        private final @Nullable List<NbtStackSpec> nbtSpecs;

        private IngredientMatcher(@Nullable Ingredient vanilla, @Nullable List<NbtStackSpec> nbtSpecs) {
            this.vanilla = vanilla;
            this.nbtSpecs = nbtSpecs;
        }

        static @NotNull IngredientMatcher fromJson(@NotNull JsonObject json) {
            if ("vampirism:nbt".equals(GsonHelper.getAsString(json, "type", ""))) {
                List<NbtStackSpec> specs = new ArrayList<>();
                if (json.has("items")) {
                    JsonArray items = GsonHelper.getAsJsonArray(json, "items");
                    for (JsonElement e : items) {
                        specs.add(readNbtSpec(e.getAsJsonObject()));
                    }
                } else {
                    specs.add(readNbtSpec(json));
                }
                return new IngredientMatcher(null, specs);
            }
            return new IngredientMatcher(Ingredient.fromJson(json), null);
        }

        static @NotNull IngredientMatcher fromNetwork(@NotNull FriendlyByteBuf buffer) {
            boolean customNbt = buffer.readBoolean();
            if (!customNbt) {
                return new IngredientMatcher(Ingredient.fromNetwork(buffer), null);
            }
            int size = buffer.readVarInt();
            List<NbtStackSpec> specs = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                ItemStack stack = buffer.readItem();
                specs.add(new NbtStackSpec(stack.getItem(), stack.getTag() == null ? null : stack.getTag().copy()));
            }
            return new IngredientMatcher(null, specs);
        }

        void toNetwork(@NotNull FriendlyByteBuf buffer) {
            buffer.writeBoolean(nbtSpecs != null);
            if (nbtSpecs == null) {
                vanilla.toNetwork(buffer);
                return;
            }
            buffer.writeVarInt(nbtSpecs.size());
            for (NbtStackSpec spec : nbtSpecs) {
                buffer.writeItem(spec.toNetworkStack());
            }
        }

        boolean test(@NotNull ItemStack stack) {
            if (nbtSpecs != null) {
                for (NbtStackSpec spec : nbtSpecs) {
                    if (spec.matches(stack)) {
                        return true;
                    }
                }
                return false;
            }
            return vanilla != null && vanilla.test(stack);
        }

        @NotNull Ingredient vanillaView() {
            if (vanilla != null) {
                return vanilla;
            }
            ItemStack[] stacks = nbtSpecs.stream().map(NbtStackSpec::toNetworkStack).toArray(ItemStack[]::new);
            return Ingredient.of(stacks);
        }

        private static @NotNull NbtStackSpec readNbtSpec(@NotNull JsonObject json) {
            ResourceLocation id = new ResourceLocation(GsonHelper.getAsString(json, "item"));
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
            if (item == null) {
                throw new JsonSyntaxException("Unknown item '" + id + "'");
            }
            CompoundTag tag = json.has("nbt") ? jsonToTag(GsonHelper.getAsJsonObject(json, "nbt")) : null;
            return new NbtStackSpec(item, tag);
        }
    }
}
