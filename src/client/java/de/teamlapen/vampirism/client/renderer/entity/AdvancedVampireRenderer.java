package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.renderer.entity.layers.AdvancedMobPlayerFaceLayer;
import de.teamlapen.vampirism.client.renderer.entity.layers.AdvancedVampireFeatureOverlayLayer;
import de.teamlapen.vampirism.entity.vampire.AdvancedVampireEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;


@Environment(EnvType.CLIENT)
public class AdvancedVampireRenderer extends HumanoidMobRenderer<AdvancedVampireEntity, HumanoidModel<AdvancedVampireEntity>> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/advanced_vampire.png");

    private final ResourceLocation @NotNull [] textures;

    public AdvancedVampireRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        if (de.teamlapen.vampirism.config.VampirismConfig.CLIENT.renderAdvancedMobPlayerFaces.get()) {
            this.addLayer(new AdvancedMobPlayerFaceLayer<>(this, AdvancedVampireEntity::getTextureName));
            this.addLayer(new AdvancedVampireFeatureOverlayLayer(this));
        }
        this.textures = Minecraft.getInstance().getResourceManager()
                .listResources("textures/entity/vampire", resource -> resource.getPath().endsWith(".png"))
                .keySet().stream()
                .filter(resource -> VampirismModFabric.REGISTRY_NAMESPACE.equals(resource.getNamespace()))
                .sorted(alphaNumericComparator())
                .toArray(ResourceLocation[]::new);
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull AdvancedVampireEntity entity) {
        if (textures.length == 0) {
            return FALLBACK_TEXTURE;
        }
        int textureIndex = entity.getBodyTexture() & textures.length;
        return textures[textureIndex < textures.length ? textureIndex : 0];
    }

    private static Comparator<ResourceLocation> alphaNumericComparator() {
        return (left, right) -> {
            String[] leftParts = left.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            String[] rightParts = right.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            int length = Math.min(leftParts.length, rightParts.length);
            for (int i = 0; i < length; i++) {
                if (isInteger(leftParts[i]) && isInteger(rightParts[i])) {
                    int comparison = Integer.compare(Integer.parseInt(leftParts[i]), Integer.parseInt(rightParts[i]));
                    if (comparison != 0) {
                        return comparison;
                    }
                } else {
                    int comparison = leftParts[i].compareTo(rightParts[i]);
                    if (comparison != 0) {
                        return comparison;
                    }
                }
            }
            return Integer.compare(leftParts.length, rightParts.length);
        };
    }

    private static boolean isInteger(String value) {
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    @Override
    protected void renderNameTag(@NotNull AdvancedVampireEntity entity, @NotNull Component displayName,
                                 @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        if (this.entityRenderDispatcher.distanceToSqr(entity) <= 256) {
            super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
        }
    }
}
