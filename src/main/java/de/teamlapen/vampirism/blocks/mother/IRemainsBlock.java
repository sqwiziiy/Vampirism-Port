package de.teamlapen.vampirism.blocks.mother;

import net.minecraft.world.level.block.state.BlockState;

public interface IRemainsBlock {

    boolean isMother(BlockState state);

    boolean isVulnerability(BlockState state);

    boolean isVulnerable(BlockState state);
}
