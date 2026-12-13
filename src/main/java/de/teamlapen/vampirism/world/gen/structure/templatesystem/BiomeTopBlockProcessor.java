package de.teamlapen.vampirism.world.gen.structure.templatesystem;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.core.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Replaces marker blocks with the local village ground block.
 */
public class BiomeTopBlockProcessor extends StructureProcessor {

    public static final Codec<BiomeTopBlockProcessor> CODEC = BlockState.CODEC
            .fieldOf("replace_block")
            .xmap(BiomeTopBlockProcessor::new, processor -> processor.replaceBlock)
            .codec();

    private static final Map<Block, Block> STREET_BLOCKS = Map.of(
            Blocks.SAND, Blocks.SMOOTH_SANDSTONE,
            Blocks.GRASS_BLOCK, Blocks.DIRT_PATH
    );

    private final BlockState replaceBlock;

    public BiomeTopBlockProcessor(BlockState replaceBlock) {
        this.replaceBlock = replaceBlock;
    }

    @Override
    public @Nullable StructureTemplate.StructureBlockInfo processBlock(@NotNull LevelReader level,
                                                                        @NotNull BlockPos structureOrigin,
                                                                        @NotNull BlockPos pieceOrigin,
                                                                        StructureTemplate.@NotNull StructureBlockInfo originalInfo,
                                                                        StructureTemplate.@NotNull StructureBlockInfo currentInfo,
                                                                        @NotNull StructurePlaceSettings settings) {
        if (!currentInfo.state().equals(replaceBlock)) {
            return currentInfo;
        }
        BlockState topBlock = level.getBlockState(currentInfo.pos());
        Block replacement = STREET_BLOCKS.get(topBlock.getBlock());
        if (replacement != null) {
            topBlock = replacement.defaultBlockState();
        }
        return new StructureTemplate.StructureBlockInfo(currentInfo.pos(), topBlock, currentInfo.nbt());
    }

    @Override
    protected @NotNull StructureProcessorType<?> getType() {
        return ModStructures.BIOME_TOP_BLOCK_PROCESSOR;
    }
}
