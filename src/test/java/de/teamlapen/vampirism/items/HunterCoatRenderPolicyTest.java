package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.util.HunterCoatRenderPolicy;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterCoatRenderPolicyTest {
    private static final Path RENDERER = Path.of(
            "src/client/java/de/teamlapen/vampirism/client/renderer/item/VampirismArmorRenderers.java");

    @Test
    void selectsForgeEquivalentInnerAndOuterLayersForEveryPlayerModel() {
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_OUTER,
                HunterCoatRenderPolicy.armorLayer(false, EquipmentSlot.HEAD));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_OUTER,
                HunterCoatRenderPolicy.armorLayer(false, EquipmentSlot.CHEST));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_INNER,
                HunterCoatRenderPolicy.armorLayer(false, EquipmentSlot.LEGS));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_OUTER,
                HunterCoatRenderPolicy.armorLayer(false, EquipmentSlot.FEET));

        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_SLIM_OUTER,
                HunterCoatRenderPolicy.armorLayer(true, EquipmentSlot.HEAD));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_SLIM_OUTER,
                HunterCoatRenderPolicy.armorLayer(true, EquipmentSlot.CHEST));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_SLIM_INNER,
                HunterCoatRenderPolicy.armorLayer(true, EquipmentSlot.LEGS));
        assertEquals(HunterCoatRenderPolicy.ArmorLayer.PLAYER_SLIM_OUTER,
                HunterCoatRenderPolicy.armorLayer(true, EquipmentSlot.FEET));
    }

    @Test
    void eachArmorSlotEnablesOnlyItsVanillaArmorParts() {
        assertEquals(new HunterCoatRenderPolicy.SlotParts(true, true, false, false, false),
                HunterCoatRenderPolicy.partsForSlot(EquipmentSlot.HEAD));
        assertEquals(new HunterCoatRenderPolicy.SlotParts(false, false, true, true, false),
                HunterCoatRenderPolicy.partsForSlot(EquipmentSlot.CHEST));
        assertEquals(new HunterCoatRenderPolicy.SlotParts(false, false, true, false, true),
                HunterCoatRenderPolicy.partsForSlot(EquipmentSlot.LEGS));
        assertEquals(new HunterCoatRenderPolicy.SlotParts(false, false, false, false, true),
                HunterCoatRenderPolicy.partsForSlot(EquipmentSlot.FEET));
        assertEquals(new HunterCoatRenderPolicy.SlotParts(false, false, false, false, false),
                HunterCoatRenderPolicy.partsForSlot(EquipmentSlot.MAINHAND));
    }

    @Test
    void rendererUsesInflatedArmorModelAndAppliesTheSlotPolicy() throws IOException {
        String renderer = Files.readString(RENDERER);
        assertTrue(renderer.contains("new HumanoidArmorModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(key))"));
        assertTrue(renderer.contains("prepareHunterCoatModel(contextModel, armorModel, slot);"));
        assertTrue(renderer.contains("armorModel.setAllVisible(false);"));
        assertTrue(renderer.contains("HunterCoatRenderPolicy.partsForSlot(slot)"));
        assertTrue(renderer.contains("renderPart(matrices, vertexConsumers, light, stack, armorModel,"));
    }
}
