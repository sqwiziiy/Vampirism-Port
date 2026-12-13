package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Mirrors Forge's first-person crossbow renderer branch for modded crossbows.
 */
@Environment(EnvType.CLIENT)
@Mixin(ItemInHandRenderer.class)
public abstract class BasicCrossbowFirstPersonRendererMixin {
    private static final boolean VAMPIRISM$CROSSBOW_ANIM_DEBUG =
            Boolean.getBoolean("vampirism.crossbowAnimDebug");
    private static final boolean VAMPIRISM$CROSSBOW_PROD_DEBUG =
            Boolean.getBoolean("vampirism.crossbowProdDebug");
    private static boolean vampirism$loggedRendererBranch = false;

    @Redirect(
            method = "method_3228(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/class_1799;method_31574(Lnet/minecraft/class_1792;)Z"),
            remap = false
    )
    private boolean vampirism$useForgeCrossbowRendererCheck(ItemStack stack, Item item) {
        if (item == Items.CROSSBOW && stack.getItem() instanceof CrossbowItem) {
            if ((VAMPIRISM$CROSSBOW_ANIM_DEBUG || VAMPIRISM$CROSSBOW_PROD_DEBUG) && stack.getItem() == ModItems.BASIC_CROSSBOW
                    && !vampirism$loggedRendererBranch) {
                vampirism$loggedRendererBranch = true;
                if (VAMPIRISM$CROSSBOW_ANIM_DEBUG) {
                    System.out.println("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_model_selection_check state=using predicate=runtime model=Forge-like CrossbowItem first-person renderer branch result=ok");
                    System.out.println("[VAMPIRISM CROSSBOW ANIM DEBUG] crossbow_reload_visual_regression_guard case=reload_animation result=pending_manual_validation");
                }
                if (VAMPIRISM$CROSSBOW_PROD_DEBUG) {
                    System.out.println("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_renderer_branch_check item=vampirism:basic_crossbow vanillaCrossbow=false vampirismCrossbow=true result=crossbow_branch");
                    System.out.println("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_regression_guard case=reload_animation result=pending_manual_validation");
                    System.out.println("[VAMPIRISM CROSSBOW PROD DEBUG] crossbow_prod_regression_guard case=charged_visual result=pending_manual_validation");
                }
            }
            return true;
        }
        return stack.is(item);
    }
}
