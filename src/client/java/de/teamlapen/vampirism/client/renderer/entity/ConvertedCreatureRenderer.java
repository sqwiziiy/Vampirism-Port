package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class ConvertedCreatureRenderer extends EntityRenderer<ConvertedCreatureEntity<?>> {

    public static boolean renderOverlay = false;

    public ConvertedCreatureRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context);
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull ConvertedCreatureEntity<?> entity) {
        return new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png");
    }

    @Override
    public void render(@NotNull ConvertedCreatureEntity<?> entity, float entityYaw, float partialTicks,
                       @NotNull PoseStack matrixStack, @NotNull MultiBufferSource renderTypeBuffer, int packedLightIn) {
        entity.getOldCreature().ifPresent(creature -> {
            renderOverlay = true;
            try {
                this.entityRenderDispatcher.render(creature, 0, 0, 0, entityYaw, partialTicks, matrixStack, renderTypeBuffer, packedLightIn);
            } finally {
                renderOverlay = false;
            }
        });
    }
}
