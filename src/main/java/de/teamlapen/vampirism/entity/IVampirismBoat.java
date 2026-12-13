package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.world.level.block.Block;

import java.util.function.Supplier;

public interface IVampirismBoat {

    void setType(BoatType type);

    BoatType getBType();

    enum BoatType {
        DARK_SPRUCE(() -> ModBlocks.DARK_SPRUCE_PLANKS, "dark_spruce"),
        CURSED_SPRUCE(() -> ModBlocks.CURSED_SPRUCE_PLANKS, "cursed_spruce");

        private final Supplier<Block> planks;
        private final String name;

        BoatType(Supplier<Block> planks, String name) {
            this.planks = planks;
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public Block getPlanks() {
            return planks.get();
        }

        @Override
        public String toString() {
            return name;
        }

        public static BoatType byId(int id) {
            BoatType[] values = values();
            if (id < 0 || id >= values.length) {
                id = 0;
            }
            return values[id];
        }

        public static BoatType byName(String name) {
            for (BoatType type : values()) {
                if (type.getName().equals(name)) {
                    return type;
                }
            }
            return values()[0];
        }
    }
}
