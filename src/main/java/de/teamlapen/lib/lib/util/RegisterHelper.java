package de.teamlapen.lib.lib.util;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.resources.ResourceLocation;

public class RegisterHelper {

    public static <T extends ItemLike> T compostable(T item, float chance) {
        ComposterBlock.COMPOSTABLES.put(item, chance);
        return item;
    }

    public static <T extends Block> T flammable(T block, int encouragement, int flammability) {
        FireBlock fireblock = (FireBlock) Blocks.FIRE;
        fireblock.setFlammable(block, encouragement, flammability);
        return block;
    }

    public static <T extends Block> T potted(T potBlock, ResourceLocation plant) {
        // In vanilla 1.20.1 there is no FlowerPotBlock.addPlant (Forge-only extension).
        // Potted variants must be registered via FlowerPotBlock constructor.
        // TODO Phase 4: Use Fabric event to register flower pot interactions if needed.
        return potBlock;
    }
}

