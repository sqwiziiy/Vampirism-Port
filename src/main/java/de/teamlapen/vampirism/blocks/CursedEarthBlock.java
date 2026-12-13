package de.teamlapen.vampirism.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Cursed Earth Block for Vampirism Fabric Port.
 * 
 * <p>Phase 31C1: Basic implementation - simple dirt-like block with gravel sound.
 * 
 * <p>Features:
 * <ul>
 *   <li>Dirt-like properties (strength 0.5f, resistance 2.0f)
 *   <li>Gravel sound type (darker, more ominous than dirt)
 *   <li>Brown terracotta map color
 * </ul>
 * 
 * <p>Deferred to Phase 31C5:
 * <ul>
 *   <li>Holy Water interaction (requires HolyWaterBottleItem port)
 *   <li>Plant sustainability (Forge IPlantable API)
 * </ul>
 * 
 * <p>Forge equivalent: {@code CursedEarthBlock} in Vampirism/src/main/java/de/teamlapen/vampirism/blocks/CursedEarthBlock.java
 */
public class CursedEarthBlock extends Block {

    public CursedEarthBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
