package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Alchemical Cauldron recipe.
 *
 * <p>Forge supports either an item ingredient or a registered fluid with a
 * millibucket requirement in the first slot. Fluid-backed inputs are matched
 * and drained through Fabric Transfer API item storage.
 */
public class AlchemicalCauldronRecipe extends AbstractCookingRecipe {

    private final Ingredient liquidIngredient;
    @Nullable
    private final Fluid genericFluid;
    private final int genericFluidAmountMillibuckets;
    private final ISkill<?>[] requiredSkills;
    private final int requiredLevel;
    private final CookingBookCategory bookCategory;

    public AlchemicalCauldronRecipe(@NotNull ResourceLocation id, @NotNull String group,
                                    @NotNull CookingBookCategory category,
                                    @NotNull Ingredient ingredient, @NotNull Ingredient liquidIngredient,
                                    @Nullable Fluid genericFluid, int genericFluidAmountMillibuckets,
                                    @NotNull ItemStack result, float experience,
                                    int cookingTime, int requiredLevel, ISkill<?> @NotNull [] requiredSkills) {
        super(ModRecipes.ALCHEMICAL_CAULDRON_TYPE, id, group, category, ingredient, result, experience, cookingTime);
        this.liquidIngredient = liquidIngredient;
        this.genericFluid = genericFluid;
        this.genericFluidAmountMillibuckets = genericFluid == null ? 0 : genericFluidAmountMillibuckets;
        this.requiredSkills = requiredSkills;
        this.requiredLevel = requiredLevel;
        this.bookCategory = category;
    }

    public boolean canBeCooked(int level, @NotNull ISkillHandler<?> skillHandler) {
        if (level < requiredLevel) {
            return false;
        }
        for (ISkill<?> skill : requiredSkills) {
            if (!skillHandler.isSkillEnabled(skill)) {
                return false;
            }
        }
        return true;
    }

    public int getRequiredLevel() {
        return requiredLevel;
    }

    public ISkill<?> @NotNull [] getRequiredSkills() {
        return requiredSkills;
    }

    public @NotNull Ingredient getLiquidIngredient() {
        return liquidIngredient;
    }

    public boolean usesWaterFluid() {
        return genericFluid == Fluids.WATER;
    }

    public boolean usesGenericFluid() {
        return genericFluid != null;
    }

    @Nullable
    public Fluid getGenericFluid() {
        return genericFluid;
    }

    public long getGenericFluidAmountDroplets() {
        return genericFluid == null ? 0
                : AlchemicalCauldronFluidAmountPolicy.toDroplets(genericFluidAmountMillibuckets);
    }

    public int getGenericFluidAmountMillibuckets() {
        return genericFluidAmountMillibuckets;
    }

    @Override
    public boolean matches(@NotNull Container container, @NotNull Level level) {
        return container.getContainerSize() >= 2
                && matchesLiquid(container.getItem(0))
                && this.ingredient.test(container.getItem(1));
    }

    public boolean matchesLiquid(@NotNull ItemStack stack) {
        if (genericFluid != null) {
            return AlchemicalCauldronFluidStorage.canConsume(stack, FluidVariant.of(genericFluid),
                    getGenericFluidAmountDroplets());
        }
        return liquidIngredient.test(stack);
    }

    public @NotNull ItemStack getLiquidRemainder(@NotNull ItemStack stack) {
        if (genericFluid != Fluids.WATER) {
            return ItemStack.EMPTY;
        }
        if (stack.is(Items.WATER_BUCKET)) {
            return new ItemStack(Items.BUCKET);
        }
        if (stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER) {
            return new ItemStack(Items.GLASS_BOTTLE);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(liquidIngredient);
        ingredients.add(this.ingredient);
        return ingredients;
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull Container container, @NotNull RegistryAccess registryAccess) {
        return this.result.copy();
    }

    @Override
    public @NotNull RecipeSerializer<?> getSerializer() {
        return ModRecipes.ALCHEMICAL_CAULDRON_SERIALIZER;
    }

    private static @NotNull CookingBookCategory categoryFromJson(@NotNull JsonObject json) {
        return CookingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", (String) null), CookingBookCategory.MISC);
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

    private static @NotNull LiquidInput liquidFromJson(@NotNull JsonObject json) {
        if (json.has("fluidItem")) {
            return new LiquidInput(Ingredient.fromJson(json.get("fluidItem")), null, 0);
        }
        JsonObject fluid = GsonHelper.getAsJsonObject(json, "fluid");
        if (fluid.has("data")) {
            throw new JsonSyntaxException("Disallowed data tag found in alchemical cauldron fluid");
        }
        String fluidIdString = GsonHelper.getAsString(fluid, "fluid");
        ResourceLocation fluidId;
        try {
            fluidId = new ResourceLocation(fluidIdString);
        } catch (IllegalArgumentException exception) {
            throw new JsonSyntaxException("Invalid alchemical cauldron fluid id '" + fluidIdString + "'", exception);
        }
        Fluid registeredFluid = BuiltInRegistries.FLUID.getOptional(fluidId).orElse(null);
        if (registeredFluid == null || registeredFluid == Fluids.EMPTY) {
            throw new JsonSyntaxException("Unknown alchemical cauldron fluid '" + fluidId + "'");
        }
        int amountMillibuckets = AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(fluid);
        Ingredient displayIngredient = registeredFluid == Fluids.WATER
                ? Ingredient.of(Items.POTION, Items.WATER_BUCKET) : Ingredient.EMPTY;
        return new LiquidInput(displayIngredient, registeredFluid, amountMillibuckets);
    }

    public static class Serializer implements RecipeSerializer<AlchemicalCauldronRecipe> {

        @Override
        public @NotNull AlchemicalCauldronRecipe fromJson(@NotNull ResourceLocation recipeId, @NotNull JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CookingBookCategory category = categoryFromJson(json);
            Ingredient ingredient = Ingredient.fromJson(GsonHelper.getAsJsonObject(json, "ingredient"));
            LiquidInput liquid = liquidFromJson(json);
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            float experience = GsonHelper.getAsFloat(json, "experience", 0.2F);
            int cookTime = GsonHelper.getAsInt(json, "cookTime", 200);
            int requiredLevel = GsonHelper.getAsInt(json, "reqLevel", GsonHelper.getAsInt(json, "level", 1));
            ISkill<?>[] skills = deserializeSkills(GsonHelper.getAsJsonArray(json, "skill", null));
            return new AlchemicalCauldronRecipe(recipeId, group, category, ingredient, liquid.ingredient,
                    liquid.genericFluid, liquid.amountMillibuckets, result, experience, cookTime, requiredLevel, skills);
        }

        @Override
        public @Nullable AlchemicalCauldronRecipe fromNetwork(@NotNull ResourceLocation recipeId, @NotNull FriendlyByteBuf buffer) {
            String group = buffer.readUtf();
            CookingBookCategory category = buffer.readEnum(CookingBookCategory.class);
            Ingredient ingredient = Ingredient.fromNetwork(buffer);
            boolean genericFluid = buffer.readBoolean();
            Ingredient liquidIngredient = Ingredient.EMPTY;
            Fluid fluid = null;
            int amountMillibuckets = 0;
            if (genericFluid) {
                ResourceLocation fluidId = buffer.readResourceLocation();
                fluid = BuiltInRegistries.FLUID.getOptional(fluidId).orElse(null);
                if (fluid == null || fluid == Fluids.EMPTY) {
                    throw new IllegalStateException("Unknown alchemical cauldron fluid '" + fluidId + "'");
                }
                amountMillibuckets = buffer.readVarInt();
                if (amountMillibuckets <= 0) {
                    throw new IllegalStateException("Invalid alchemical cauldron fluid amount " + amountMillibuckets);
                }
                if (fluid == Fluids.WATER) {
                    liquidIngredient = Ingredient.of(Items.POTION, Items.WATER_BUCKET);
                }
            } else {
                liquidIngredient = Ingredient.fromNetwork(buffer);
            }
            ItemStack result = buffer.readItem();
            float experience = buffer.readFloat();
            int cookTime = buffer.readVarInt();
            int requiredLevel = buffer.readVarInt();
            int skillCount = buffer.readVarInt();
            ISkill<?>[] skills = new ISkill[skillCount];
            for (int i = 0; i < skillCount; i++) {
                ResourceLocation skillId = buffer.readResourceLocation();
                ISkill<?> skill = RegUtil.getSkill(skillId);
                if (skill == null) {
                    throw new IllegalStateException("Unknown alchemical cauldron skill '" + skillId + "'");
                }
                skills[i] = skill;
            }
            return new AlchemicalCauldronRecipe(recipeId, group, category, ingredient, liquidIngredient,
                    fluid, amountMillibuckets, result, experience, cookTime, requiredLevel, skills);
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, @NotNull AlchemicalCauldronRecipe recipe) {
            buffer.writeUtf(recipe.group);
            buffer.writeEnum(recipe.bookCategory);
            recipe.ingredient.toNetwork(buffer);
            buffer.writeBoolean(recipe.genericFluid != null);
            if (recipe.genericFluid != null) {
                buffer.writeResourceLocation(BuiltInRegistries.FLUID.getKey(recipe.genericFluid));
                buffer.writeVarInt(recipe.genericFluidAmountMillibuckets);
            } else {
                recipe.liquidIngredient.toNetwork(buffer);
            }
            buffer.writeItem(recipe.result);
            buffer.writeFloat(recipe.experience);
            buffer.writeVarInt(recipe.cookingTime);
            buffer.writeVarInt(recipe.requiredLevel);
            buffer.writeVarInt(recipe.requiredSkills.length);
            for (ISkill<?> skill : recipe.requiredSkills) {
                buffer.writeResourceLocation(RegUtil.id(skill));
            }
        }
    }

    private record LiquidInput(@NotNull Ingredient ingredient, @Nullable Fluid genericFluid,
                               int amountMillibuckets) {
    }
}
