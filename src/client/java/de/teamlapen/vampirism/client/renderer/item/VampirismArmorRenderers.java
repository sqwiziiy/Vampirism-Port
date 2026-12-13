package de.teamlapen.vampirism.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.model.armor.CloakModel;
import de.teamlapen.vampirism.client.model.armor.ClothingBootsModel;
import de.teamlapen.vampirism.client.model.armor.ClothingCrownModel;
import de.teamlapen.vampirism.client.model.armor.ClothingPantsModel;
import de.teamlapen.vampirism.client.model.armor.HunterHatModel;
import de.teamlapen.vampirism.client.model.armor.VampireHatModel;
import de.teamlapen.vampirism.client.model.armor.VampirismArmorModel;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.ArmorOfSwiftnessItem;
import de.teamlapen.vampirism.items.ColoredVampireClothingItem;
import de.teamlapen.vampirism.items.HunterCoatItem;
import de.teamlapen.vampirism.items.HunterHatItem;
import de.teamlapen.vampirism.items.VampireClothingItem;
import de.teamlapen.vampirism.util.HunterCoatRenderPolicy;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public final class VampirismArmorRenderers {
    private static final Map<ModelLayerLocation, HumanoidArmorModel<LivingEntity>> HUNTER_COAT_ARMOR_MODELS = new HashMap<>();

    private VampirismArmorRenderers() {
    }

    public static void register() {
        ArmorRenderer.register(VampirismArmorRenderers::render,
                ModItems.ARMOR_OF_SWIFTNESS_CHEST_NORMAL,
                ModItems.ARMOR_OF_SWIFTNESS_CHEST_ENHANCED,
                ModItems.ARMOR_OF_SWIFTNESS_CHEST_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_FEET_NORMAL,
                ModItems.ARMOR_OF_SWIFTNESS_FEET_ENHANCED,
                ModItems.ARMOR_OF_SWIFTNESS_FEET_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_HEAD_NORMAL,
                ModItems.ARMOR_OF_SWIFTNESS_HEAD_ENHANCED,
                ModItems.ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE,
                ModItems.ARMOR_OF_SWIFTNESS_LEGS_NORMAL,
                ModItems.ARMOR_OF_SWIFTNESS_LEGS_ENHANCED,
                ModItems.ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE,
                ModItems.HUNTER_COAT_CHEST_NORMAL,
                ModItems.HUNTER_COAT_CHEST_ENHANCED,
                ModItems.HUNTER_COAT_CHEST_ULTIMATE,
                ModItems.HUNTER_COAT_FEET_NORMAL,
                ModItems.HUNTER_COAT_FEET_ENHANCED,
                ModItems.HUNTER_COAT_FEET_ULTIMATE,
                ModItems.HUNTER_COAT_HEAD_NORMAL,
                ModItems.HUNTER_COAT_HEAD_ENHANCED,
                ModItems.HUNTER_COAT_HEAD_ULTIMATE,
                ModItems.HUNTER_COAT_LEGS_NORMAL,
                ModItems.HUNTER_COAT_LEGS_ENHANCED,
                ModItems.HUNTER_COAT_LEGS_ULTIMATE,
                ModItems.HUNTER_HAT_HEAD_0,
                ModItems.HUNTER_HAT_HEAD_1,
                ModItems.VAMPIRE_CLOAK_BLACK_BLUE,
                ModItems.VAMPIRE_CLOAK_BLACK_RED,
                ModItems.VAMPIRE_CLOAK_BLACK_WHITE,
                ModItems.VAMPIRE_CLOAK_RED_BLACK,
                ModItems.VAMPIRE_CLOAK_WHITE_BLACK,
                ModItems.VAMPIRE_CLOTHING_CROWN,
                ModItems.VAMPIRE_CLOTHING_LEGS,
                ModItems.VAMPIRE_CLOTHING_BOOTS,
                ModItems.VAMPIRE_CLOTHING_HAT);
    }

    private static void render(PoseStack matrices, MultiBufferSource vertexConsumers, ItemStack stack,
                               LivingEntity entity, EquipmentSlot slot, int light,
                               HumanoidModel<LivingEntity> contextModel) {
        Item item = stack.getItem();
        if (item instanceof HunterHatItem hat) {
            VampirismArmorModel model = hat.getHatType() == 0
                    ? HunterHatModel.getAdjustedInstance0(contextModel)
                    : HunterHatModel.getAdjustedInstance1(contextModel);
            renderPart(matrices, vertexConsumers, light, stack, model,
                    texture("models/armor/hunter_hat_head_" + hat.getHatType() + ".png"));
            return;
        }
        if (item instanceof ColoredVampireClothingItem cloak) {
            renderPart(matrices, vertexConsumers, light, stack, CloakModel.getAdjustedCloak(contextModel, entity),
                    texture(cloak.getArmorTexturePath()));
            return;
        }
        if (item instanceof VampireClothingItem) {
            renderVampireClothing(matrices, vertexConsumers, stack, slot, light, contextModel);
            return;
        }
        if (item instanceof HunterCoatItem coat) {
            String baseName = switch (coat.getVampirismTier()) {
                case NORMAL -> "hunter_coat";
                case ENHANCED -> "hunter_coat_enhanced";
                case ULTIMATE -> "hunter_coat_ultimate";
            };
            HumanoidArmorModel<LivingEntity> armorModel = getHunterCoatArmorModel(entity, slot);
            prepareHunterCoatModel(contextModel, armorModel, slot);
            renderPart(matrices, vertexConsumers, light, stack, armorModel,
                    armorTexture(baseName, slot, null));
            return;
        }
        if (item instanceof ArmorOfSwiftnessItem swiftness) {
            String baseName = "armor_of_swiftness_" + swiftness.getVampirismTier().getSerializedName();
            renderSwiftness(matrices, vertexConsumers, stack, slot, light, contextModel, swiftness, baseName);
        }
    }

    private static void renderVampireClothing(PoseStack matrices, MultiBufferSource vertexConsumers, ItemStack stack,
                                              EquipmentSlot slot, int light, HumanoidModel<LivingEntity> contextModel) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        Model model = switch (path) {
            case "vampire_clothing_crown" -> ClothingCrownModel.getAdjustedInstance(contextModel);
            case "vampire_clothing_legs" -> ClothingPantsModel.getAdjustedInstance(contextModel);
            case "vampire_clothing_boots" -> ClothingBootsModel.getAdjustedInstance(contextModel);
            case "vampire_clothing_hat" -> VampireHatModel.getAdjustedInstance(contextModel);
            default -> contextModel;
        };
        renderPart(matrices, vertexConsumers, light, stack, model, texture("models/armor/" + path + ".png"));
    }

    private static void renderSwiftness(PoseStack matrices, MultiBufferSource vertexConsumers, ItemStack stack,
                                        EquipmentSlot slot, int light, HumanoidModel<LivingEntity> contextModel,
                                        ArmorOfSwiftnessItem swiftness, String baseName) {
        int color = swiftness.getColor(stack);
        if (color == -1) {
            renderPart(matrices, vertexConsumers, light, stack, contextModel, armorTexture(baseName, slot, null));
        } else {
            float red = (float) (color >> 16 & 255) / 255.0F;
            float green = (float) (color >> 8 & 255) / 255.0F;
            float blue = (float) (color & 255) / 255.0F;
            renderTinted(matrices, vertexConsumers, light, stack, contextModel, armorTexture(baseName, slot, null), red, green, blue);
        }
        renderPart(matrices, vertexConsumers, light, stack, contextModel, armorTexture(baseName, slot, "overlay"));
    }

    private static ResourceLocation armorTexture(String name, EquipmentSlot slot, String type) {
        return texture("models/armor/" + name + "_layer_" + (slot == EquipmentSlot.LEGS ? 2 : 1)
                + (type == null ? "" : "_" + type) + ".png");
    }

    private static ResourceLocation texture(String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "textures/" + path);
    }

    private static HumanoidArmorModel<LivingEntity> getHunterCoatArmorModel(LivingEntity entity, EquipmentSlot slot) {
        boolean slim = entity instanceof AbstractClientPlayer player && "slim".equals(player.getModelName());
        ModelLayerLocation layer = hunterCoatArmorLayer(slim, slot);
        return HUNTER_COAT_ARMOR_MODELS.computeIfAbsent(layer, key ->
                new HumanoidArmorModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(key)));
    }

    static ModelLayerLocation hunterCoatArmorLayer(boolean slim, EquipmentSlot slot) {
        return switch (HunterCoatRenderPolicy.armorLayer(slim, slot)) {
            case PLAYER_INNER -> ModelLayers.PLAYER_INNER_ARMOR;
            case PLAYER_OUTER -> ModelLayers.PLAYER_OUTER_ARMOR;
            case PLAYER_SLIM_INNER -> ModelLayers.PLAYER_SLIM_INNER_ARMOR;
            case PLAYER_SLIM_OUTER -> ModelLayers.PLAYER_SLIM_OUTER_ARMOR;
        };
    }

    static <T extends LivingEntity> void prepareHunterCoatModel(HumanoidModel<T> wearerModel,
                                                                 HumanoidArmorModel<T> armorModel,
                                                                 EquipmentSlot slot) {
        wearerModel.copyPropertiesTo(armorModel);
        armorModel.setAllVisible(false);
        HunterCoatRenderPolicy.SlotParts parts = HunterCoatRenderPolicy.partsForSlot(slot);
        armorModel.head.visible = parts.head();
        armorModel.hat.visible = parts.hat();
        armorModel.body.visible = parts.body();
        armorModel.rightArm.visible = parts.arms();
        armorModel.leftArm.visible = parts.arms();
        armorModel.rightLeg.visible = parts.legs();
        armorModel.leftLeg.visible = parts.legs();
    }

    private static void renderPart(PoseStack matrices, MultiBufferSource vertexConsumers, int light, ItemStack stack,
                                   Model model, ResourceLocation texture) {
        ArmorRenderer.renderPart(matrices, vertexConsumers, light, stack, model, texture);
    }

    private static void renderTinted(PoseStack matrices, MultiBufferSource vertexConsumers, int light, ItemStack stack,
                                     Model model, ResourceLocation texture, float red, float green, float blue) {
        VertexConsumer consumer = ItemRenderer.getArmorFoilBuffer(vertexConsumers, RenderType.armorCutoutNoCull(texture), false, stack.hasFoil());
        model.renderToBuffer(matrices, consumer, light, OverlayTexture.NO_OVERLAY, red, green, blue, 1.0F);
    }
}
