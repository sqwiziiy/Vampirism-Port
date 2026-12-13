package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.client.renderer.entity.ConvertedCreatureRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

/**
 * Render the vampiric villager overlay.
 */
@Environment(EnvType.CLIENT)
public class ConvertedVampireEntityLayer<T extends LivingEntity, U extends EntityModel<T>> extends RenderLayer<T, U> {

    private final ResourceLocation overlayTexture;
    private final boolean checkIfRender;

    public ConvertedVampireEntityLayer(@NotNull RenderLayerParent<T, U> entityRendererIn, @NotNull ResourceLocation overlayTexture) {
        super(entityRendererIn);
        this.overlayTexture = overlayTexture;
        this.checkIfRender = false;
    }

    public ConvertedVampireEntityLayer(@NotNull RenderLayerParent<T, U> entityRendererIn, boolean checkIfRender) {
        super(entityRendererIn);
        this.overlayTexture = null;
        this.checkIfRender = checkIfRender;
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }
        ResourceLocation texture = resolveTexture(entity);
        if (texture == null) return;
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) {
            return;
        }
        this.getParentModel().renderToBuffer(
                poseStack,
                buffer.getBuffer(RenderType.entityCutoutNoCull(texture)),
                packedLight,
                OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, 1.0F
        );
    }

    private @org.jetbrains.annotations.Nullable ResourceLocation resolveTexture(@NotNull T entity) {
        if (overlayTexture != null) {
            if (entity instanceof IConvertedCreature<?> converted && converted.getSourceEntityId() == null) {
                return null;
            }
            return overlayTexture;
        }
        String sourceId = null;
        if (ConvertedCreatureRenderer.renderOverlay) {
            sourceId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        } else if (!checkIfRender && entity instanceof IConvertedCreature<?> converted) {
            sourceId = converted.getSourceEntityId();
        }
        return sourceId == null ? null : VampirismAPI.entityRegistry().getConvertibleOverlay(sourceId);
    }
}
