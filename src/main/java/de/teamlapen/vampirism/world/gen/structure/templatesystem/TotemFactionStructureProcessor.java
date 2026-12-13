package de.teamlapen.vampirism.world.gen.structure.templatesystem;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModStructures;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Randomly assigns generated village totems to a faction.
 */
public class TotemFactionStructureProcessor extends StructureProcessor {

    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");

    public static final Codec<TotemFactionStructureProcessor> CODEC = Codec.FLOAT
            .optionalFieldOf("chance")
            .xmap(chance -> new TotemFactionStructureProcessor(chance.orElseGet(
                            () -> VampirismConfig.COMMON.villageTotemFactionChance.get().floatValue())),
                    processor -> Optional.of(processor.chance))
            .codec();

    private final float chance;

    public TotemFactionStructureProcessor(float chance) {
        this.chance = Mth.clamp(chance, 0.0F, 1.0F);
    }

    float chance() {
        return chance;
    }

    @Override
    public @Nullable StructureTemplate.StructureBlockInfo processBlock(@NotNull LevelReader level,
                                                                        @NotNull BlockPos structureOrigin,
                                                                        @NotNull BlockPos pieceOrigin,
                                                                        StructureTemplate.@NotNull StructureBlockInfo originalInfo,
                                                                        StructureTemplate.@NotNull StructureBlockInfo currentInfo,
                                                                        @NotNull StructurePlaceSettings settings) {
        if (currentInfo.state().getBlock() != ModBlocks.TOTEM_TOP) {
            return currentInfo;
        }

        RandomSource random = RandomSource.create(Mth.getSeed(currentInfo.pos()));
        if (random.nextFloat() >= chance) {
            debug("left generated totem neutral pos={} chance={}", currentInfo.pos(), chance);
            return currentInfo;
        }

        BlockState replacement = random.nextBoolean()
                ? ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER.defaultBlockState()
                : ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE.defaultBlockState();
        debug("assigned generated totem faction pos={} replacement={} chance={}",
                currentInfo.pos(), replacement.getBlock(), chance);
        return new StructureTemplate.StructureBlockInfo(currentInfo.pos(), replacement, currentInfo.nbt());
    }

    @Override
    protected @NotNull StructureProcessorType<?> getType() {
        return ModStructures.TOTEM_FACTION_PROCESSOR;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (VILLAGE_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger()
                    .info("[VAMPIRISM VILLAGE DEBUG] " + message, args);
        }
    }
}
