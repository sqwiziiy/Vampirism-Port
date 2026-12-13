package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.blockentity.MotherTrophyBlockEntity;
import de.teamlapen.vampirism.blocks.MotherTrophyBlock;
import de.teamlapen.vampirism.client.model.GhostModel;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class MotherTrophyBlockEntityRenderer implements BlockEntityRenderer<MotherTrophyBlockEntity> {

    public static final ResourceLocation GHOST_TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/ghost.png");

    private final GhostModel model;

    public MotherTrophyBlockEntityRenderer(BlockEntityRendererProvider.@NotNull Context context) {
        this.model = new GhostModel(context.bakeLayer(MotherTrophyBlockEntityRendererLayers.GHOST));
    }

    @Override
    public void render(@NotNull MotherTrophyBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight, int packedOverlay) {
        int rotation = blockEntity.getBlockState().getValue(MotherTrophyBlock.ROTATION);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.translate(0.0F, -1.701F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(RotationSegment.convertToDegrees(rotation)));
        this.model.setupTrophyAnim(blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() + partialTick : 0.0F);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.itemEntityTranslucentCull(GHOST_TEXTURE)),
                packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }
}
