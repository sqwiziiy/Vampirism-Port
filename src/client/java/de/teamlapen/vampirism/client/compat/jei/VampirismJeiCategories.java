package de.teamlapen.vampirism.client.compat.jei;

import com.mojang.blaze3d.systems.RenderSystem;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.task.Task;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.tasks.reward.ItemReward;
import de.teamlapen.vampirism.items.BlessableItem;
import de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe;
import de.teamlapen.vampirism.recipes.AlchemyTableRecipe;
import de.teamlapen.vampirism.recipes.ShapedWeaponTableRecipe;
import de.teamlapen.vampirism.recipes.ShapelessWeaponTableRecipe;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

final class VampirismJeiCategories {
    private VampirismJeiCategories() {
    }

    private abstract static class Base<T> implements IRecipeCategory<T> {
        private final Component title;
        private final IDrawable icon;
        private final IDrawable background;

        Base(IGuiHelper helper, Component title, net.minecraft.world.level.block.Block block,
             ResourceLocation texture, int u, int v, int width, int height, int bottomPadding) {
            this(helper, title, new ItemStack(block), texture, u, v, width, height, 0, bottomPadding, 0, 0);
        }

        Base(IGuiHelper helper, Component title, net.minecraft.world.level.block.Block block,
             ResourceLocation texture, int u, int v, int width, int height,
             int topPadding, int bottomPadding, int leftPadding, int rightPadding) {
            this(helper, title, new ItemStack(block), texture, u, v, width, height,
                    topPadding, bottomPadding, leftPadding, rightPadding);
        }

        Base(IGuiHelper helper, Component title, ItemStack iconStack, ResourceLocation texture,
             int u, int v, int width, int height,
             int topPadding, int bottomPadding, int leftPadding, int rightPadding) {
            this(helper, title, iconStack,
                    helper.drawableBuilder(texture, u, v, width, height)
                            .addPadding(topPadding, bottomPadding, leftPadding, rightPadding).build());
        }

        Base(IGuiHelper helper, Component title, ItemStack iconStack, IDrawable background) {
            this.title = title;
            this.icon = helper.createDrawableIngredient(VanillaTypes.ITEM_STACK, iconStack);
            this.background = background;
        }

        Base(IGuiHelper helper, Component title, ItemStack iconStack, int width, int height) {
            this(helper, title, iconStack, new SolidBackground(width, height));
        }

        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public IDrawable getBackground() { return background; }

        final void drawLines(GuiGraphics graphics, List<Component> lines, int width) {
            if (lines.isEmpty()) return;
            var font = Minecraft.getInstance().font;
            int y = Math.max(2, getBackground().getHeight() - lines.size() * (font.lineHeight + 1));
            for (Component line : lines) {
                String text = font.plainSubstrByWidth(line.getString(), Math.max(1, width));
                graphics.drawString(font, text, 2, y, 0xff555555, false);
                y += font.lineHeight + 1;
            }
        }

        final List<Component> skillLines(ISkill<?>[] skills, String key) {
            List<Component> lines = new ArrayList<>();
            for (ISkill<?> skill : skills) {
                lines.add(Component.translatable(key, skill.getName()));
            }
            return lines;
        }
    }

    static final class AlchemyTable extends Base<AlchemyTableRecipe> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(REFERENCE.MODID, "textures/gui/container/alchemy_table.png");
        private final IDrawableStatic blazeHeat;
        private final IDrawableAnimated arrow;
        private final IDrawableAnimated pool;

        AlchemyTable(IGuiHelper helper) {
            super(helper, Component.translatable(ModBlocks.ALCHEMY_TABLE.getDescriptionId()), ModBlocks.ALCHEMY_TABLE,
                    TEXTURE, 11, 12, 149, 80, 30);
            this.blazeHeat = helper.createDrawable(TEXTURE, 176, 9, 18, 4);
            this.arrow = helper.drawableBuilder(TEXTURE, 176, 1, 28, 8)
                    .buildAnimated(600, IDrawableAnimated.StartDirection.LEFT, false);
            this.pool = helper.drawableBuilder(TEXTURE, 176, 13, 32, 32)
                    .buildAnimated(600, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override public RecipeType<AlchemyTableRecipe> getRecipeType() { return VampirismJeiPlugin.ALCHEMY_TABLE; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, AlchemyTableRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 13).addIngredients(recipe.getInput());
            builder.addSlot(RecipeIngredientRole.INPUT, 44, 4).addIngredients(recipe.getIngredient());
            builder.addSlot(RecipeIngredientRole.INPUT, 68, 4).addIngredients(recipe.getIngredient());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 101, 60).addItemStack(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 129, 32).addItemStack(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()));
            builder.addSlot(RecipeIngredientRole.INPUT, 23, 57).addItemStack(new ItemStack(Items.BLAZE_POWDER));
        }

        @Override
        public void draw(AlchemyTableRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            blazeHeat.draw(graphics, 22, 48);
            arrow.draw(graphics, 62, 45);
            int color = de.teamlapen.vampirism.util.OilUtils.getOil(
                    recipe.getResultItem(Minecraft.getInstance().level.registryAccess())).getColor();
            RenderSystem.setShaderColor(((color >> 16) & 0xff) / 255f,
                    ((color >> 8) & 0xff) / 255f, (color & 0xff) / 255f, 1f);
            try {
                pool.draw(graphics, 93, 24);
            } finally {
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            }
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("jei.vampirism.brew_time", 600));
            lines.add(Component.translatable("jei.vampirism.blaze_powder_fuel", 20));
            for (ISkill<?> skill : recipe.getRequiredSkills()) lines.add(Component.translatable("jei.vampirism.required_skill", skill.getName()));
            drawLines(graphics, lines, getBackground().getWidth() - 4);
        }
    }

    static final class Cauldron extends Base<AlchemicalCauldronRecipe> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(REFERENCE.MODID, "textures/gui/alchemical_cauldron.png");
        private final IDrawableAnimated flame;
        private final IDrawableAnimated arrow;
        private final IDrawableAnimated bubbles;

        Cauldron(IGuiHelper helper) {
            super(helper, Component.translatable(ModBlocks.ALCHEMICAL_CAULDRON.getDescriptionId()), ModBlocks.ALCHEMICAL_CAULDRON,
                    TEXTURE, 38, 10, 120, 70, 33);
            this.flame = helper.createAnimatedDrawable(helper.createDrawable(TEXTURE, 176, 0, 14, 14),
                    300, IDrawableAnimated.StartDirection.TOP, true);
            this.arrow = helper.createAnimatedDrawable(helper.createDrawable(TEXTURE, 176, 14, 24, 17),
                    200, IDrawableAnimated.StartDirection.LEFT, false);
            this.bubbles = helper.createAnimatedDrawable(helper.createDrawable(TEXTURE, 176, 31, 12, 29),
                    200, IDrawableAnimated.StartDirection.BOTTOM, false);
        }

        @Override public RecipeType<AlchemicalCauldronRecipe> getRecipeType() { return VampirismJeiPlugin.ALCHEMICAL_CAULDRON; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, AlchemicalCauldronRecipe recipe, IFocusGroup focuses) {
            if (!recipe.usesGenericFluid()) {
                builder.addSlot(RecipeIngredientRole.INPUT, 6, 7).addIngredients(recipe.getLiquidIngredient());
            } else {
                ItemStack bucket = bucketFor(recipe.getGenericFluid());
                if (!bucket.isEmpty()) {
                    builder.addSlot(RecipeIngredientRole.INPUT, 6, 7).addItemStack(bucket);
                }
            }
            builder.addSlot(RecipeIngredientRole.INPUT, 30, 7).addIngredients(recipe.getIngredients().get(1));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 78, 25).addItemStack(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()));
        }

        @Override
        public void draw(AlchemicalCauldronRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("jei.vampirism.cook_time", recipe.getCookingTime()));
            lines.add(Component.translatable("jei.vampirism.experience", recipe.getExperience()));
            if (recipe.usesGenericFluid()) lines.add(Component.translatable("jei.vampirism.fluid_amount",
                    Component.literal(BuiltInRegistries.FLUID.getKey(recipe.getGenericFluid()).toString()),
                    recipe.getGenericFluidAmountMillibuckets()));
            if (recipe.getRequiredLevel() > 1) lines.add(Component.translatable("jei.vampirism.required_level", recipe.getRequiredLevel()));
            for (ISkill<?> skill : recipe.getRequiredSkills()) lines.add(Component.translatable("jei.vampirism.required_skill", skill.getName()));
            drawLines(graphics, lines, getBackground().getWidth() - 4);
            flame.draw(graphics, 19, 27);
            arrow.draw(graphics, 41, 25);
            bubbles.draw(graphics, 104, 19);
        }

        private static ItemStack bucketFor(Fluid fluid) {
            return fluid == null ? ItemStack.EMPTY : new ItemStack(fluid.getBucket());
        }
    }

    static final class WeaponTable extends Base<de.teamlapen.vampirism.api.items.IWeaponTableRecipe> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(REFERENCE.MODID, WeaponTableJeiLayout.TEXTURE_PATH);
        private static final ItemStack LAVA_BUCKET = new ItemStack(Items.LAVA_BUCKET);

        WeaponTable(IGuiHelper helper) {
            super(helper, Component.translatable(ModBlocks.WEAPON_TABLE.getDescriptionId()), ModBlocks.WEAPON_TABLE,
                    TEXTURE, WeaponTableJeiLayout.TEXTURE_U, WeaponTableJeiLayout.TEXTURE_V,
                    WeaponTableJeiLayout.BACKGROUND_WIDTH, WeaponTableJeiLayout.BACKGROUND_HEIGHT,
                    0, WeaponTableJeiLayout.BACKGROUND_BOTTOM_PADDING, 0, 0);
        }

        @Override public RecipeType<de.teamlapen.vampirism.api.items.IWeaponTableRecipe> getRecipeType() { return VampirismJeiPlugin.WEAPON_TABLE; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, de.teamlapen.vampirism.api.items.IWeaponTableRecipe recipe, IFocusGroup focuses) {
            List<Ingredient> ingredients = recipe.getIngredients();
            int width = recipe instanceof ShapedWeaponTableRecipe shaped ? shaped.getRecipeWidth() : 4;
            int height = recipe instanceof ShapedWeaponTableRecipe shaped ? shaped.getRecipeHeight() : 4;
            boolean shapeless = recipe instanceof ShapelessWeaponTableRecipe;
            if (shapeless) builder.setShapeless();
            List<IRecipeSlotBuilder> inputSlots = new ArrayList<>(16);
            for (int slotIndex = 0; slotIndex < WeaponTableJeiLayout.INPUT_SLOT_COUNT; slotIndex++) {
                inputSlots.add(builder.addSlot(RecipeIngredientRole.INPUT,
                        WeaponTableJeiLayout.xForSlot(slotIndex), WeaponTableJeiLayout.yForSlot(slotIndex)));
            }
            for (int ingredientIndex = 0; ingredientIndex < ingredients.size(); ingredientIndex++) {
                int slotIndex = WeaponTableJeiLayout.slotFor(ingredientIndex, width, height, shapeless);
                if (slotIndex >= 0 && slotIndex < inputSlots.size()) {
                    inputSlots.get(slotIndex).addIngredients(ingredients.get(ingredientIndex));
                }
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, WeaponTableJeiLayout.OUTPUT_X, WeaponTableJeiLayout.OUTPUT_Y)
                    .addItemStack(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()));
        }

        @Override
        public void draw(de.teamlapen.vampirism.api.items.IWeaponTableRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            if (recipe.getRequiredLavaUnits() > 0) graphics.renderItem(LAVA_BUCKET, WeaponTableJeiLayout.LAVA_X, WeaponTableJeiLayout.LAVA_Y);
            List<Component> lines = new ArrayList<>();
            if (recipe.getRequiredLevel() > 1) lines.add(Component.translatable("jei.vampirism.required_level", recipe.getRequiredLevel()));
            if (recipe.getRequiredLavaUnits() > 0) {
                int millibuckets = recipe.getRequiredLavaUnits() * 1000 / 5;
                lines.add(Component.translatable("jei.vampirism.lava_amount", millibuckets, recipe.getRequiredLavaUnits()));
            }
            for (ISkill<?> skill : recipe.getRequiredSkills()) lines.add(Component.translatable("jei.vampirism.required_skill", skill.getName()));
            drawLines(graphics, lines, getBackground().getWidth() - 4);
        }

    }

    static final class PotionTable extends Base<JeiPotionMix> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(REFERENCE.MODID, "textures/gui/potion_table.png");

        PotionTable(IGuiHelper helper) {
            super(helper, Component.translatable(ModBlocks.POTION_TABLE.getDescriptionId()), ModBlocks.POTION_TABLE,
                    TEXTURE, 65, 6, 103, 73, 0, 33, 0, 25);
        }

        @Override public RecipeType<JeiPotionMix> getRecipeType() { return VampirismJeiPlugin.POTION; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, JeiPotionMix recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 39, 53).addItemStack(recipe.getPotionInput());
            builder.addSlot(RecipeIngredientRole.INPUT, 61, 53).addItemStack(recipe.getPotionInput());
            builder.addSlot(RecipeIngredientRole.INPUT, 83, 53).addItemStack(recipe.getPotionInput());
            builder.addSlot(RecipeIngredientRole.INPUT, 61, 2).addItemStacks(recipe.getReagent1());
            builder.addSlot(RecipeIngredientRole.INPUT, 36, 10).addItemStacks(recipe.getReagent2());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 105, 15).addItemStack(recipe.getPotionOutput()).setOutputSlotBackground();
        }

        @Override
        public void draw(JeiPotionMix recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            List<Component> lines = new ArrayList<>();
            var original = recipe.getOriginal();
            if (original.durable && original.concentrated) lines.add(HunterSkills.CONCENTRATED_DURABLE_BREWING.getName());
            else if (original.durable) lines.add(HunterSkills.DURABLE_BREWING.getName());
            else if (original.concentrated) lines.add(HunterSkills.CONCENTRATED_BREWING.getName());
            if (original.master) lines.add(HunterSkills.MASTER_BREWER.getName());
            if (original.efficient) lines.add(HunterSkills.EFFICIENT_BREWING.getName());
            drawLines(graphics, lines, getBackground().getWidth() - 4);
        }
    }

    static final class Blessing extends Base<BlessableItem.Recipe> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(REFERENCE.MODID, JeiTextureLayout.BLESSING_PATH);

        Blessing(IGuiHelper helper) {
            super(helper, Component.translatable("text.vampirism.blessing"), new ItemStack(ModBlocks.ALTAR_CLEANSING),
                    helper.drawableBuilder(TEXTURE, JeiTextureLayout.BLESSING_U, JeiTextureLayout.BLESSING_V,
                                    JeiTextureLayout.BLESSING_WIDTH, JeiTextureLayout.BLESSING_HEIGHT)
                            .setTextureSize(JeiTextureLayout.BLESSING_WIDTH, JeiTextureLayout.BLESSING_HEIGHT)
                            .addPadding(JeiTextureLayout.BLESSING_TOP_PADDING, JeiTextureLayout.BLESSING_BOTTOM_PADDING,
                                    JeiTextureLayout.BLESSING_LEFT_PADDING, JeiTextureLayout.BLESSING_RIGHT_PADDING).build());
        }

        @Override public RecipeType<BlessableItem.Recipe> getRecipeType() { return VampirismJeiPlugin.BLESSING; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, BlessableItem.Recipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 24, 27).addItemStack(recipe.input.getDefaultInstance());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 76, 27).addItemStack(recipe.output.getDefaultInstance());
        }

        @Override
        public void draw(BlessableItem.Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            if (recipe.enhanced) drawLines(graphics, List.of(Component.translatable("jei.vampirism.required_skill", HunterSkills.ENHANCED_BLESSING.getName())), getBackground().getWidth() - 4);
        }
    }

    static final class TaskRewards extends Base<Task> {
        TaskRewards(IGuiHelper helper) {
            super(helper, Component.translatable("text.vampirism.task.reward"), new ItemStack(ModItems.VAMPIRE_FANG), 180, 110);
        }

        @Override public RecipeType<Task> getRecipeType() { return VampirismJeiPlugin.TASK; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Task task, IFocusGroup focuses) {
            if (task.getReward() instanceof ItemReward reward) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 76, 15).addItemStacks(reward.getAllPossibleRewards()).setOutputSlotBackground();
            }
        }

        @Override
        public void draw(Task task, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            List<Component> lines = new ArrayList<>();
            lines.add(task.getTitle());
            task.getDescription().ifPresent(lines::add);
            for (var unlocker : task.getUnlocker()) lines.add(unlocker.getDescription());
            drawLines(graphics, lines, getBackground().getWidth() - 4);
        }
    }

    private record SolidBackground(int width, int height) implements IDrawable {
        @Override public int getWidth() { return width; }
        @Override public int getHeight() { return height; }

        @Override
        public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
            graphics.fill(xOffset, yOffset, xOffset + width, yOffset + height, 0xffd0d0d0);
            graphics.fill(xOffset, yOffset, xOffset + width, yOffset + 1, 0xff555555);
            graphics.fill(xOffset, yOffset + height - 1, xOffset + width, yOffset + height, 0xff555555);
            graphics.fill(xOffset, yOffset, xOffset + 1, yOffset + height, 0xff555555);
            graphics.fill(xOffset + width - 1, yOffset, xOffset + width, yOffset + height, 0xff555555);
        }
    }
}
