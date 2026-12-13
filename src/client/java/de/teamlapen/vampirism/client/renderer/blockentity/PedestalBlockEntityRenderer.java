package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.blockentity.PedestalBlockEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Renders items floating on pedestals with 360° rotation animation.
 * 
 * <p>Matches Forge's PedestalBESR behavior:
 * - Item floats at 0.8 blocks above pedestal
 * - Rotates 360° over 512 ticks (25.6 seconds)
 * - Uses GROUND display context for proper item scaling
 */
@Environment(EnvType.CLIENT)
public class PedestalBlockEntityRenderer implements BlockEntityRenderer<PedestalBlockEntity> {

    public PedestalBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull PedestalBlockEntity pedestal, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack stack = pedestal.getStackForRender();
        if (stack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        
        // Center item horizontally and float at 0.8 blocks height
        poseStack.translate(0.5D, 0.8D, 0.5D);
        
        // Calculate smooth rotation: 360° over 512 ticks
        float rotation = (pedestal.getTickForRender() % 512 + partialTick) / 512f * 360f;
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        
        // Render item using Minecraft's item renderer
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack,
                ItemDisplayContext.GROUND,
                packedLight,
                packedOverlay,
                poseStack,
                bufferSource,
                pedestal.getLevel(),
                0
        );
        
        poseStack.popPose();
    }
}
