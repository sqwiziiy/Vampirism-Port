package de.teamlapen.vampirism.world.gen.structure.huntercamp;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.core.ModStructures;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.world.gen.structure.StructureEx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Forge-compatible Hunter Camp structure using vanilla's biome-tag holder codec.
 * The Forge-only forge:and/forge:not biome codec is represented by an additional
 * runtime tag check at the exact generated surface position.
 */
public class HunterCampStructure extends StructureEx {
    public static final Codec<HunterCampStructure> CODEC = simpleCodec(HunterCampStructure::new);

    public HunterCampStructure(@NotNull Structure.StructureSettings settings) {
        super(settings);
    }

    @NotNull
    @Override
    public Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        return onSurface(context, (builder, pos) -> HunterCampPieces.addStartPieces(builder, context.random(), pos))
                .filter(stub -> !context.chunkGenerator().getBiomeSource().getNoiseBiome(
                        QuartPos.fromBlock(stub.position().getX()),
                        QuartPos.fromBlock(stub.position().getY()),
                        QuartPos.fromBlock(stub.position().getZ()),
                        context.randomState().sampler()).is(ModTags.Biomes.IS_FACTION_BIOME));
    }

    @NotNull
    @Override
    public StructureType<?> type() {
        return ModStructures.HUNTER_CAMP_TYPE;
    }
}
