package de.teamlapen.vampirism.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.renderer.entity.layers.AdvancedHunterCloakLayer;
import de.teamlapen.vampirism.client.renderer.entity.layers.AdvancedMobPlayerFaceLayer;
import de.teamlapen.vampirism.entity.hunter.AdvancedHunterEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;

@Environment(EnvType.CLIENT)
public class AdvancedHunterRenderer extends HumanoidMobRenderer<AdvancedHunterEntity, PlayerModel<AdvancedHunterEntity>> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/entity/hunter_base1.png");

    private final PlayerModel<AdvancedHunterEntity> normalModel;
    private final PlayerModel<AdvancedHunterEntity> slimModel;
    @SuppressWarnings("rawtypes")
    private final Pair[] textures;
    private ResourceLocation currentTexture = FALLBACK_TEXTURE;

    @SuppressWarnings("unchecked")
    public AdvancedHunterRenderer(EntityRendererProvider.@NotNull Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.normalModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new AdvancedHunterCloakLayer(this));
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        if (de.teamlapen.vampirism.config.VampirismConfig.CLIENT.renderAdvancedMobPlayerFaces.get()) {
            this.addLayer(new AdvancedMobPlayerFaceLayer<>(this, AdvancedHunterEntity::getTextureName));
            this.normalModel.head.visible = false;
            this.normalModel.hat.visible = false;
            this.slimModel.head.visible = false;
            this.slimModel.hat.visible = false;
        }
        this.textures = Minecraft.getInstance().getResourceManager()
                .listResources("textures/entity/hunter", resource -> resource.getPath().endsWith(".png"))
                .keySet().stream()
                .filter(resource -> VampirismModFabric.REGISTRY_NAMESPACE.equals(resource.getNamespace()))
                .sorted(alphaNumericComparator())
                .map(resource -> Pair.of(resource, resource.getPath().endsWith("slim.png")))
                .toArray(Pair[]::new);
    }

    @NotNull
    @Override
    public ResourceLocation getTextureLocation(@NotNull AdvancedHunterEntity entity) {
        return currentTexture;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void render(@NotNull AdvancedHunterEntity entity, float entityYaw, float partialTicks,
                       @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        if (textures.length > 0) {
            Pair<ResourceLocation, Boolean> pair =
                    (Pair<ResourceLocation, Boolean>) textures[entity.getBodyTexture() % textures.length];
            this.currentTexture = pair.getLeft();
            this.model = Boolean.TRUE.equals(pair.getRight()) ? slimModel : normalModel;
        } else {
            this.currentTexture = FALLBACK_TEXTURE;
            this.model = normalModel;
        }
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void renderNameTag(@NotNull AdvancedHunterEntity entity, @NotNull Component displayName,
                                 @NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        if (this.entityRenderDispatcher.distanceToSqr(entity) <= 256) {
            super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
        }
    }

    private static Comparator<ResourceLocation> alphaNumericComparator() {
        return (left, right) -> {
            String[] leftParts = left.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            String[] rightParts = right.toString().split("(?<=\\D)(?=\\d)|(?<=\\d)(?=\\D)");
            int length = Math.min(leftParts.length, rightParts.length);
            for (int i = 0; i < length; i++) {
                int cmp;
                try {
                    cmp = Integer.compare(Integer.parseInt(leftParts[i]), Integer.parseInt(rightParts[i]));
                } catch (NumberFormatException e) {
                    cmp = leftParts[i].compareTo(rightParts[i]);
                }
                if (cmp != 0) return cmp;
            }
            return Integer.compare(leftParts.length, rightParts.length);
        };
    }
}
