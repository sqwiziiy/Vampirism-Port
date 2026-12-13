package de.teamlapen.vampirism.client.renderer.entity.layers;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class MinionArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends HumanoidArmorLayer<T, M, HumanoidModel<T>> {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    public MinionArmorLayer(@NotNull RenderLayerParent<T, M> parent, @NotNull HumanoidModel<T> innerModel,
                            @NotNull HumanoidModel<T> outerModel, @NotNull ModelManager modelManager) {
        super(parent, innerModel, outerModel, modelManager);
    }

    @Override
    public void render(@NotNull PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight,
                       @NotNull T entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        debug("minion_layer_render entity={} layer=armor parts=armor_slots", entity.getUUID());
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty()) {
                debug("minion_armor_layer_skip reason=empty entity={} slot={}", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), slot);
                continue;
            }
            if (!(stack.getItem() instanceof ArmorItem)) {
                debug("minion_armor_layer_skip reason=incompatible entity={} slot={} stack={}",
                        BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), slot, BuiltInRegistries.ITEM.getKey(stack.getItem()));
                continue;
            }
            debug("minion_armor_layer_render entity={} slot={} stack={}",
                    entity.getUUID(), slot, stack);
        }
        super.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(MinionArmorLayer.class).info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
