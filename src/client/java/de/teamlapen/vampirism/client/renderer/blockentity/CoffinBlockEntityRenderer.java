package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.blockentity.CoffinBlockEntity;
import de.teamlapen.vampirism.blocks.CoffinBlock;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.jetbrains.annotations.NotNull;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/**
 * Renders coffins with different colors and lid opening animation.
 * 
 * <p>Ported from Forge's CoffinBESR. Key differences:
 * - Uses Fabric's rendering API instead of Forge's ModelData
 * - Renders models directly without RenderTypeHelper
 * - Maintains all animation and orientation logic from Forge
 */
@Environment(EnvType.CLIENT)
public class CoffinBlockEntityRenderer implements BlockEntityRenderer<CoffinBlockEntity> {
    private static final Marker COFFIN = new MarkerManager.Log4jMarker("COFFIN");
    private final Logger LOGGER = LogManager.getLogger();

    public CoffinBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull CoffinBlockEntity tile, float partialTicks, @NotNull PoseStack matrixStack, 
                       @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        assert tile.getLevel() != null;
        BlockState state = tile.getBlockState();
        Direction direction = state.getValue(HORIZONTAL_FACING);

        if (!isHeadSafe(tile.getLevel(), tile.getBlockPos())) return;

        matrixStack.pushPose();
        boolean vertical = state.getValue(CoffinBlock.VERTICAL);
        
        // Apply rotation and translation based on direction and vertical orientation
        switch (direction) {
            case EAST -> {
                if (vertical) {
                    matrixStack.mulPose(Axis.ZP.rotationDegrees(90));
                    matrixStack.translate(0, -1, 0);
                }
                matrixStack.mulPose(Axis.YP.rotationDegrees(90));
                matrixStack.translate(-1, 0, -1);
            }
            case WEST -> {
                if (vertical) {
                    matrixStack.mulPose(Axis.ZN.rotationDegrees(90));
                    matrixStack.translate(-1, 0, 0);
                }
                matrixStack.mulPose(Axis.YN.rotationDegrees(90));
                matrixStack.translate(0, 0, -2);
            }
            case SOUTH -> {
                if (vertical) {
                    matrixStack.mulPose(Axis.XN.rotationDegrees(90));
                    matrixStack.translate(0, -1, 0);
                }
                matrixStack.translate(0, 0, -1);
            }
            case NORTH -> {
                if (vertical) {
                    matrixStack.mulPose(Axis.XP.rotationDegrees(90));
                    matrixStack.translate(0, 0, -1);
                }
                matrixStack.mulPose(Axis.YP.rotationDegrees(180));
                matrixStack.translate(-1, 0, -2);
            }
        }

        Minecraft minecraft = Minecraft.getInstance();

        // Render coffin bottom
        BakedModel baseModel = getCoffinModel(
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/coffin/coffin_bottom_" + tile.color.getName()),
                minecraft.getModelManager()
        );
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(
                matrixStack.last(),
                bufferSource.getBuffer(RenderType.solid()),
                state,
                baseModel,
                1.0f, 1.0f, 1.0f,
                packedLight,
                packedOverlay
        );

        // Render coffin lid with animation
        matrixStack.pushPose();
        if (vertical) {
            matrixStack.mulPose(Axis.ZP.rotationDegrees(80 * tile.lidPos));
            matrixStack.translate(0, -0.5 * tile.lidPos, 0);
        } else {
            matrixStack.mulPose(Axis.YN.rotationDegrees(35 * tile.lidPos));
            matrixStack.translate(0, 0, -0.5 * tile.lidPos);
        }

        BakedModel lidModel = getCoffinModel(
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "block/coffin/coffin_top_" + tile.color.getName()),
                minecraft.getModelManager()
        );
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(
                matrixStack.last(),
                bufferSource.getBuffer(RenderType.solid()),
                state,
                lidModel,
                1.0f, 1.0f, 1.0f,
                packedLight,
                packedOverlay
        );
        
        matrixStack.popPose();
        matrixStack.popPose();
    }

    /**
     * Checks if the coffin part at the given pos is the head of the coffin. 
     * Any exception is caught and false is returned.
     */
    private boolean isHeadSafe(@NotNull Level world, @NotNull BlockPos pos) {
        try {
            return CoffinBlock.isHead(world, pos);
        } catch (IllegalArgumentException e) {
            LOGGER.error(COFFIN, "Failed to check coffin head at {} caused by wrong blockstate. Block at that pos: {}", 
                    pos, world.getBlockState(pos));
        } catch (Exception e) {
            LOGGER.error(COFFIN, "Failed to check coffin head at " + pos + ".", e);
        }
        return false;
    }

    private @NotNull BakedModel getCoffinModel(@NotNull ResourceLocation id, @NotNull ModelManager modelManager) {
        BakedModel model = modelManager.getModel(id);
        if (model == null) {
            LOGGER.warn(COFFIN, "Missing baked coffin model {}. Rendering missing model fallback.", id);
            return modelManager.getMissingModel();
        }
        return model;
    }
}
