package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class ShapelessWeaponTableRecipe implements CraftingRecipe, IWeaponTableRecipe {
    private static final int MAX_WIDTH = 4;
    private static final int MAX_HEIGHT = 4;

    private final @NotNull CraftingBookCategory category;
    private final @NotNull ResourceLocation id;
    private final @NotNull String group;
    private final @NotNull NonNullList<WeaponTableIngredient> recipeItems;
    private final @NotNull ItemStack recipeOutput;
    private final int requiredLevel;
    private final ISkill<IHunterPlayer> @NotNull [] requiredSkills;
    private final int requiredLava;

    public ShapelessWeaponTableRecipe(@NotNull CraftingBookCategory category, @NotNull ResourceLocation id, @NotNull String group,
                                      @NotNull NonNullList<WeaponTableIngredient> recipeItems, @NotNull ItemStack recipeOutput,
                                      int requiredLevel, int requiredLava, ISkill<IHunterPlayer> @NotNull [] requiredSkills) {
        this.category = category;
        this.id = id;
        this.group = group;
        this.recipeItems = recipeItems;
        this.recipeOutput = recipeOutput;
        this.requiredLevel = requiredLevel;
        this.requiredLava = requiredLava;
        this.requiredSkills = requiredSkills;
    }

    @Override
    public boolean matches(@NotNull CraftingContainer inv, @NotNull Level level) {
        List<ItemStack> inputs = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                inputs.add(stack);
            }
        }
        if (inputs.size() != recipeItems.size()) {
            return false;
        }
        boolean[] matched = new boolean[recipeItems.size()];
        for (ItemStack input : inputs) {
            boolean found = false;
            for (int i = 0; i < recipeItems.size(); i++) {
                if (!matched[i] && recipeItems.get(i).test(input)) {
                    matched[i] = true;
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull CraftingContainer inv, @NotNull RegistryAccess registryAccess) {
        return recipeOutput.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= recipeItems.size();
    }

    @Override
    public @NotNull ItemStack getResultItem(@NotNull RegistryAccess registryAccess) {
        return recipeOutput;
    }

    @Override
    public @NotNull ResourceLocation getId() {
        return id;
    }

    @Override
    public @NotNull RecipeSerializer<?> getSerializer() {
        return ModRecipes.SHAPELESS_CRAFTING_WEAPONTABLE;
    }

    @Override
    public @NotNull RecipeType<?> getType() {
        return ModRecipes.WEAPONTABLE_CRAFTING_TYPE;
    }

    @Override
    public @NotNull String getGroup() {
        return group;
    }

    @Override
    public @NotNull CraftingBookCategory category() {
        return category;
    }

    @Override
    public @NotNull NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.withSize(recipeItems.size(), Ingredient.EMPTY);
        for (int i = 0; i < recipeItems.size(); i++) {
            ingredients.set(i, recipeItems.get(i).vanillaView());
        }
        return ingredients;
    }

    @Override
    public int getRequiredLavaUnits() {
        return requiredLava;
    }

    @Override
    public int getRequiredLevel() {
        return requiredLevel;
    }

    @Override
    public ISkill<IHunterPlayer> @NotNull [] getRequiredSkills() {
        return requiredSkills;
    }

    public static class Serializer implements RecipeSerializer<ShapelessWeaponTableRecipe> {
        @Override
        public @NotNull ShapelessWeaponTableRecipe fromJson(@NotNull ResourceLocation recipeId, @NotNull JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CraftingBookCategory category = CraftingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC);
            NonNullList<WeaponTableIngredient> ingredients = WeaponTableRecipeHelper.readIngredients(GsonHelper.getAsJsonArray(json, "ingredients"));
            int level = GsonHelper.getAsInt(json, "level", 1);
            ISkill<?>[] skills = WeaponTableRecipeHelper.deserializeSkills(GsonHelper.getAsJsonArray(json, "skill", null));
            int lava = GsonHelper.getAsInt(json, "lava", 0);
            if (ingredients.isEmpty()) {
                throw new JsonParseException("No ingredients for shapeless recipe");
            }
            if (ingredients.size() > MAX_WIDTH * MAX_HEIGHT) {
                throw new JsonParseException("Too many ingredients for shapeless recipe; max is " + (MAX_WIDTH * MAX_HEIGHT));
            }
            ItemStack result = WeaponTableRecipeHelper.itemStackFromJsonWithNbt(GsonHelper.getAsJsonObject(json, "result"));
            return new ShapelessWeaponTableRecipe(category, recipeId, group, ingredients, result, level, lava, castSkills(skills));
        }

        @Override
        public ShapelessWeaponTableRecipe fromNetwork(@NotNull ResourceLocation recipeId, @NotNull FriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            NonNullList<WeaponTableIngredient> ingredients = NonNullList.withSize(buffer.readVarInt(), WeaponTableIngredient.EMPTY);
            ingredients.replaceAll(ignored -> WeaponTableIngredient.fromNetwork(buffer));
            ItemStack result = buffer.readItem();
            int level = buffer.readVarInt();
            int lava = buffer.readVarInt();
            ISkill<?>[] skills = new ISkill[buffer.readVarInt()];
            for (int i = 0; i < skills.length; i++) {
                skills[i] = RegUtil.getSkill(buffer.readResourceLocation());
            }
            return new ShapelessWeaponTableRecipe(category, recipeId, group, ingredients, result, level, lava, castSkills(skills));
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, @NotNull ShapelessWeaponTableRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
            buffer.writeVarInt(recipe.recipeItems.size());
            for (WeaponTableIngredient ingredient : recipe.recipeItems) {
                ingredient.toNetwork(buffer);
            }
            buffer.writeItem(recipe.recipeOutput);
            buffer.writeVarInt(recipe.requiredLevel);
            buffer.writeVarInt(recipe.requiredLava);
            buffer.writeVarInt(recipe.requiredSkills.length);
            for (ISkill<?> skill : recipe.requiredSkills) {
                buffer.writeResourceLocation(RegUtil.id(skill));
            }
        }

        @SuppressWarnings("unchecked")
        private static ISkill<IHunterPlayer> @NotNull [] castSkills(ISkill<?> @NotNull [] skills) {
            return (ISkill<IHunterPlayer>[]) skills;
        }
    }
}
