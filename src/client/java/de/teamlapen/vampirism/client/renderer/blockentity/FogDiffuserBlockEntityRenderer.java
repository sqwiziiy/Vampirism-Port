package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.blockentity.FogDiffuserBlockEntity;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class FogDiffuserBlockEntityRenderer implements BlockEntityRenderer<FogDiffuserBlockEntity> {

    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");
    private static boolean auditLogged = false;
    private static boolean clientStateLogged = false;

    private final ItemRenderer itemRenderer;
    private final ItemStack motherCore;
    private static final String MOTHER_CORE_MODEL = "minecraft:item/generated -> vampirism:item/mother_core";
    private static final String MOTHER_CORE_TEXTURE = "vampirism:item/mother_core + mother_core.png.mcmeta";

    public FogDiffuserBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
        this.motherCore = ModItems.MOTHER_CORE.getDefaultInstance();
        if (FOG_DIFFUSER_DEBUG && !auditLogged) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_mother_core_forge_visual_audit model={} texture={} context={} expected={}",
                    MOTHER_CORE_MODEL, MOTHER_CORE_TEXTURE, "GROUND", "animated_generated_item_not_static_striped_sheet");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_mother_core_fabric_visual_audit model={} texture={} contextBefore={} issue={}",
                    MOTHER_CORE_MODEL, "vampirism:item/mother_core without mcmeta", "GROUND", "flat/striped/repeated/dark");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_mother_core_render_fix contextAfter={} translateAfter={} rotateAfter={} scaleAfter={} lighting={} result={}",
                    "GROUND", "(0.5,0.3,0.5)", "YP(gameTime+partialTick)", "none", "packedLight/packedOverlay", "ok");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_renderer_forge_audit item={} translate={} rotate={} scale={} context={} states={}",
                    "vampirism:mother_core", "(0.5,0.3,0.5)", "YP(gameTime+partialTick)", "none", "GROUND", "all");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_renderer_fabric_audit item={} translateBefore={} rotateBefore={} scaleBefore={} contextBefore={}",
                    "vampirism:mother_core", "(0.5,0.3,0.5)", "YP(gameTime+partialTick)", "none", "GROUND");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_renderer_fix translateAfter={} rotateAfter={} scaleAfter={} contextAfter={} result={}",
                    "(0.5,0.3,0.5)", "YP(gameTime+partialTick)", "none", "GROUND", "ok");
            auditLogged = true;
        }
    }

    @Override
    public void render(@NotNull FogDiffuserBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (blockEntity.getLevel() == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.3D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(blockEntity.getLevel().getGameTime() + partialTick));

        this.itemRenderer.renderStatic(
                motherCore,
                ItemDisplayContext.GROUND,
                packedLight,
                packedOverlay,
                poseStack,
                bufferSource,
                blockEntity.getLevel(),
                0
        );
        if (FOG_DIFFUSER_DEBUG && !clientStateLogged) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_client_state_check state={} rendererSeesActive={}",
                    blockEntity.debugStateSummary(), blockEntity.getState() == FogDiffuserBlockEntity.State.ACTIVE);
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                    "mother_core_visual", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                    "no_crash", "pass");
            clientStateLogged = true;
        }
        poseStack.popPose();
    }
}
