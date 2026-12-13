package de.teamlapen.vampirism.blocks;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public class VampireOrchidBlock extends FlowerBlock {

    public VampireOrchidBlock() {
        super(MobEffects.BLINDNESS, 7,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .noCollission()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY)
                        .offsetType(BlockBehaviour.OffsetType.XZ));
    }
}
