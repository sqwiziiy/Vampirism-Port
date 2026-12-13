package de.teamlapen.vampirism.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.blockentity.VampireBeaconBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class VampireBeaconBlockEntityRenderer implements BlockEntityRenderer<VampireBeaconBlockEntity> {
    private static final ResourceLocation BEAM_LOCATION = new ResourceLocation("textures/entity/beacon_beam.png");
    private static final int MAX_RENDER_Y = 1024;

    public VampireBeaconBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(@NotNull VampireBeaconBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (blockEntity.getLevel() == null) {
            return;
        }
        long gameTime = blockEntity.getLevel().getGameTime();
        List<BeaconBlockEntity.BeaconBeamSection> sections = blockEntity.getBeamSections();
        int yOffset = 0;
        for (int i = 0; i < sections.size(); i++) {
            BeaconBlockEntity.BeaconBeamSection section = sections.get(i);
            int height = i == sections.size() - 1 ? MAX_RENDER_Y : section.getHeight();
            BeaconRenderer.renderBeaconBeam(poseStack, buffer, BEAM_LOCATION, partialTick, 1.0F, gameTime, yOffset, height, section.getColor(), 0.2F, 0.25F);
            yOffset += section.getHeight();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull VampireBeaconBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public boolean shouldRender(@NotNull VampireBeaconBlockEntity blockEntity, @NotNull Vec3 cameraPos) {
        return Vec3.atCenterOf(blockEntity.getBlockPos()).multiply(1.0D, 0.0D, 1.0D).closerThan(cameraPos.multiply(1.0D, 0.0D, 1.0D), this.getViewDistance());
    }
}
