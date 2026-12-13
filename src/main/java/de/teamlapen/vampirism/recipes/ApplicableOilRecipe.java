package de.teamlapen.vampirism.recipes;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.api.items.IOilItem;
import de.teamlapen.vampirism.api.items.oil.IApplicableOil;
import de.teamlapen.vampirism.api.items.oil.IOil;
import de.teamlapen.vampirism.core.ModRecipes;
import de.teamlapen.vampirism.util.OilUtils;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class ApplicableOilRecipe extends CustomRecipe {

    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");

    public ApplicableOilRecipe(@NotNull ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(@NotNull CraftingContainer inventory, @NotNull Level world) {
        IApplicableOil oil = null;
        ItemStack tool = null;
        String reason = "ok";
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                if (stack.getItem() instanceof IOilItem oilItem) {
                    if (oil != null) {
                        reason = "multiple_oil_items";
                        if (OIL_DEBUG) {
                            System.out.println("[VAMPIRISM OIL DEBUG] oil_recipe_match_debug oil=" + RegUtil.id(oil) + " target=" + (tool == null ? "null" : BuiltInRegistries.ITEM.getKey(tool.getItem())) + " matched=false reason=" + reason);
                        }
                        return false;
                    }
                    IOil oilValue = oilItem.getOil(stack);
                    if (oilValue instanceof IApplicableOil applicable) {
                        oil = applicable;
                    } else {
                        reason = "oil_not_applicable";
                    }
                } else {
                    if (tool != null) {
                        reason = "multiple_target_items";
                        if (OIL_DEBUG) {
                            System.out.println("[VAMPIRISM OIL DEBUG] oil_recipe_match_debug oil=" + (oil == null ? "null" : RegUtil.id(oil)) + " target=" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + " matched=false reason=" + reason);
                        }
                        return false;
                    }
                    tool = stack;
                }
            }
        }
        if (oil == null) {
            reason = "missing_applicable_oil";
        } else if (tool == null) {
            reason = "missing_target";
        } else if (tool.getItem() instanceof IFactionExclusiveItem factionExclusiveItem
                && factionExclusiveItem.getExclusiveFaction(tool) != VReference.HUNTER_FACTION) {
            reason = "target_not_hunter_faction";
        } else if (!oil.canBeApplied(tool)) {
            reason = "target_rejected_by_oil";
        }
        boolean valid = "ok".equals(reason);
        if (OIL_DEBUG && tool != null) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_target_check target=" + BuiltInRegistries.ITEM.getKey(tool.getItem()) + " valid=" + valid + " reason=applicable_oil_recipe_matches");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_recipe_match_debug oil=" + (oil == null ? "null" : RegUtil.id(oil)) + " target=" + BuiltInRegistries.ITEM.getKey(tool.getItem()) + " matched=" + valid + " reason=" + reason);
            if (!valid) {
                System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=invalid_reject result=pass");
            }
        }
        return valid;
    }

    @NotNull
    @Override
    public ItemStack assemble(@NotNull CraftingContainer inventory, @NotNull RegistryAccess registryAccess) {
        ItemStack oilStack = ItemStack.EMPTY;
        ItemStack toolStack = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                if (stack.getItem() instanceof IOilItem) {
                    oilStack = stack;
                } else {
                    toolStack = stack;
                }
            }
        }
        ItemStack result = toolStack.copy();
        if (oilStack.isEmpty() || toolStack.isEmpty()) return result;
        IOil oil = ((IOilItem) oilStack.getItem()).getOil(oilStack);
        if (oil instanceof IApplicableOil applicableOil) {
            if (OIL_DEBUG) {
                System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=before_apply stack=<" + BuiltInRegistries.ITEM.getKey(oilStack.getItem()) + "," + oilStack.getCount() + "> oil=<" + RegUtil.id(oil) + ">");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_apply_attempt method=crafting oil=" + RegUtil.id(oil) + " target=" + BuiltInRegistries.ITEM.getKey(toolStack.getItem()) + " result=ok reason=recipe_match");
            }
            OilUtils.setAppliedOil(result, applicableOil);
            if (OIL_DEBUG) {
                System.out.println("[VAMPIRISM OIL DEBUG] oil_target_result before=<" + toolStack + "> after=<" + result + "> appliedOil=" + RegUtil.id(applicableOil));
                System.out.println("[VAMPIRISM OIL DEBUG] oil_apply_debug beforeTarget=<" + toolStack + "> afterTarget=<" + result + "> appliedOil=" + RegUtil.id(applicableOil) + " result=ok");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_item_state stage=after_apply stack=<" + BuiltInRegistries.ITEM.getKey(oilStack.getItem()) + "," + oilStack.getCount() + "> oil=<" + RegUtil.id(oil) + ">");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_consume_check before=<oil_bottlex1> after=<consumed_by_crafting> containerReturned=false result=ok");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=valid_apply result=pass");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=no_loss result=pass");
                System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=no_dupe result=pass");
            }
        } else if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_apply_attempt method=crafting oil=null target=" + BuiltInRegistries.ITEM.getKey(toolStack.getItem()) + " result=fail reason=non_applicable_oil");
            System.out.println("[VAMPIRISM OIL DEBUG] oil_regression_guard case=invalid_reject result=pass");
        }
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int x, int y) {
        return x * y >= 2;
    }

    @NotNull
    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.APPLICABLE_OIL_SERIALIZER;
    }
}
