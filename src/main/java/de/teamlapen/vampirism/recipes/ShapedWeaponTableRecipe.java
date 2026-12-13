package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonObject;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class ShapedWeaponTableRecipe extends ShapedRecipe implements IWeaponTableRecipe {
    private static final int MAX_WIDTH = 4;
    private static final int MAX_HEIGHT = 4;

    private final @NotNull ResourceLocation id;
    private final @NotNull String group;
    private final @NotNull CraftingBookCategory category;
    private final int recipeWidth;
    private final int recipeHeight;
    private final @NotNull NonNullList<WeaponTableIngredient> recipeItems;
    private final @NotNull ItemStack recipeOutput;
    private final int requiredLevel;
    private final ISkill<IHunterPlayer> @NotNull [] requiredSkills;
    private final int requiredLava;

    public ShapedWeaponTableRecipe(@NotNull ResourceLocation id, @NotNull String group, @NotNull CraftingBookCategory category, int recipeWidth, int recipeHeight,
                                   @NotNull NonNullList<WeaponTableIngredient> recipeItems, @NotNull ItemStack recipeOutput, int requiredLevel,
                                   ISkill<IHunterPlayer> @NotNull [] requiredSkills, int requiredLava) {
        super(id, group, category, recipeWidth, recipeHeight, toVanillaIngredients(recipeItems), recipeOutput, true);
        this.id = id;
        this.group = group;
        this.category = category;
        this.recipeWidth = recipeWidth;
        this.recipeHeight = recipeHeight;
        this.recipeItems = recipeItems;
        this.recipeOutput = recipeOutput;
        this.requiredLevel = requiredLevel;
        this.requiredSkills = requiredSkills;
        this.requiredLava = requiredLava;
    }

    @Override
    public boolean matches(@NotNull CraftingContainer inv, @NotNull Level level) {
        for (int x = 0; x <= inv.getWidth() - recipeWidth; x++) {
            for (int y = 0; y <= inv.getHeight() - recipeHeight; y++) {
                if (checkMatch(inv, x, y, true) || checkMatch(inv, x, y, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean checkMatch(@NotNull CraftingContainer inv, int startX, int startY, boolean mirrored) {
        for (int x = 0; x < inv.getWidth(); x++) {
            for (int y = 0; y < inv.getHeight(); y++) {
                int recipeX = x - startX;
                int recipeY = y - startY;
                WeaponTableIngredient ingredient = WeaponTableIngredient.EMPTY;
                if (recipeX >= 0 && recipeY >= 0 && recipeX < recipeWidth && recipeY < recipeHeight) {
                    ingredient = mirrored
                            ? recipeItems.get(recipeWidth - recipeX - 1 + recipeY * recipeWidth)
                            : recipeItems.get(recipeX + recipeY * recipeWidth);
                }
                if (!ingredient.test(inv.getItem(x + y * inv.getWidth()))) {
                    return false;
                }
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
        return width >= recipeWidth && height >= recipeHeight;
    }

    @Override
    public boolean isIncomplete() {
        // Match vanilla ShapedRecipe: intentional blank pattern cells are not
        // missing ingredients, while a defined ingredient without candidates
        // (for example an empty tag) still keeps the recipe incomplete.
        return recipeItems.stream()
                .filter(ingredient -> !ingredient.isEmpty())
                .anyMatch(ingredient -> ingredient.vanillaView().getItems().length == 0);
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
        return ModRecipes.SHAPED_CRAFTING_WEAPONTABLE;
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
        return toVanillaIngredients(recipeItems);
    }

    /**
     * Vanilla's recipe book recognizes shaped recipes by their base class. This
     * custom recipe keeps its own matching/serialization behavior, while extending
     * ShapedRecipe makes the shared vanilla placement helper use the real trimmed
     * pattern width and height just like Forge's IShapedRecipe patch does.
     */
    private static NonNullList<Ingredient> toVanillaIngredients(NonNullList<WeaponTableIngredient> ingredients) {
        NonNullList<Ingredient> vanilla = NonNullList.withSize(ingredients.size(), Ingredient.EMPTY);
        for (int i = 0; i < ingredients.size(); i++) {
            vanilla.set(i, ingredients.get(i).vanillaView());
        }
        return vanilla;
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

    public int getRecipeWidth() {
        return recipeWidth;
    }

    public int getRecipeHeight() {
        return recipeHeight;
    }

    public static class Serializer implements RecipeSerializer<ShapedWeaponTableRecipe> {
        @Override
        public @NotNull ShapedWeaponTableRecipe fromJson(@NotNull ResourceLocation recipeId, @NotNull JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CraftingBookCategory category = CraftingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC);
            Map<String, WeaponTableIngredient> key = WeaponTableRecipeHelper.deserializeKey(GsonHelper.getAsJsonObject(json, "key"));
            String[] pattern = WeaponTableRecipeHelper.shrink(WeaponTableRecipeHelper.patternFromJson(GsonHelper.getAsJsonArray(json, "pattern"), MAX_HEIGHT));
            int width = pattern[0].length();
            int height = pattern.length;
            NonNullList<WeaponTableIngredient> ingredients = WeaponTableRecipeHelper.deserializeIngredients(pattern, key, width, height);
            ItemStack result = WeaponTableRecipeHelper.itemStackFromJsonWithNbt(GsonHelper.getAsJsonObject(json, "result"));
            int level = GsonHelper.getAsInt(json, "level", 1);
            ISkill<?>[] skills = WeaponTableRecipeHelper.deserializeSkills(GsonHelper.getAsJsonArray(json, "skill", null));
            int lava = GsonHelper.getAsInt(json, "lava", 0);
            return new ShapedWeaponTableRecipe(recipeId, group, category, width, height, ingredients, result, level, castSkills(skills), lava);
        }

        @Override
        public ShapedWeaponTableRecipe fromNetwork(@NotNull ResourceLocation recipeId, @NotNull FriendlyByteBuf buffer) {
            int width = buffer.readVarInt();
            int height = buffer.readVarInt();
            String group = buffer.readUtf();
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            NonNullList<WeaponTableIngredient> ingredients = NonNullList.withSize(width * height, WeaponTableIngredient.EMPTY);
            ingredients.replaceAll(ignored -> WeaponTableIngredient.fromNetwork(buffer));
            ItemStack result = buffer.readItem();
            int level = buffer.readVarInt();
            int lava = buffer.readVarInt();
            ISkill<?>[] skills = new ISkill[buffer.readVarInt()];
            for (int i = 0; i < skills.length; i++) {
                skills[i] = RegUtil.getSkill(buffer.readResourceLocation());
            }
            return new ShapedWeaponTableRecipe(recipeId, group, category, width, height, ingredients, result, level, castSkills(skills), lava);
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, @NotNull ShapedWeaponTableRecipe recipe) {
            buffer.writeVarInt(recipe.recipeWidth);
            buffer.writeVarInt(recipe.recipeHeight);
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.category);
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
