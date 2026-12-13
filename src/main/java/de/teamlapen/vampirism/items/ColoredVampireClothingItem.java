package de.teamlapen.vampirism.items;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ArmorItem;
import org.jetbrains.annotations.NotNull;

public class ColoredVampireClothingItem extends VampireClothingItem {
    private final String baseName;
    private final EnumClothingColor color;
    private final EnumModel model;

    public ColoredVampireClothingItem(@NotNull ArmorItem.Type type, EnumModel model, String baseName, EnumClothingColor color) {
        super(type);
        this.baseName = baseName;
        this.color = color;
        this.model = model;
    }

    public String getArmorTexturePath() {
        return "models/armor/" + baseName + "/" + baseName + "_" + color.getName() + ".png";
    }

    public EnumModel getModel() {
        return model;
    }

    public enum EnumModel {
        CLOAK
    }

    public enum EnumClothingColor implements StringRepresentable {
        REDBLACK("red_black"),
        BLACKRED("black_red"),
        BLACKWHITE("black_white"),
        WHITEBLACK("white_black"),
        BLACKBLUE("black_blue");

        private final String name;

        EnumClothingColor(String name) {
            this.name = name;
        }

        public @NotNull String getName() {
            return getSerializedName();
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }
}
