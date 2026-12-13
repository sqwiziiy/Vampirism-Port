package de.teamlapen.vampirism.items;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;

/**
 * Simple hunter headwear. The custom 3D model is registered client-side via ArmorRenderer.
 */
public class HunterHatItem extends VampirismHunterArmorItem {
    private final int hatType;
    private String descriptionId;

    public HunterHatItem(int hatType) {
        super(ArmorMaterials.IRON, Type.HELMET, new Properties());
        this.hatType = hatType;
    }

    public int getHatType() {
        return hatType;
    }

    @Override
    protected String getOrCreateDescriptionId() {
        if (this.descriptionId == null) {
            this.descriptionId = super.getOrCreateDescriptionId().replaceAll("_0|_1", "");
        }
        return this.descriptionId;
    }
}
