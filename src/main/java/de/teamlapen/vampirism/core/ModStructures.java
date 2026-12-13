package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.world.gen.structure.vampirealtar.VampireAltarPieces;
import de.teamlapen.vampirism.world.gen.structure.vampirealtar.VampireAltarStructure;
import de.teamlapen.vampirism.world.gen.structure.huntercamp.HunterCampPieces;
import de.teamlapen.vampirism.world.gen.structure.huntercamp.HunterCampStructure;
import de.teamlapen.vampirism.world.gen.structure.mother.MotherPiece;
import de.teamlapen.vampirism.world.gen.structure.mother.MotherStructure;
import de.teamlapen.vampirism.world.gen.structure.vampirehut.VampireHutPieces;
import de.teamlapen.vampirism.world.gen.structure.vampirehut.VampireHutStructure;
import de.teamlapen.vampirism.world.gen.structure.templatesystem.BiomeTopBlockProcessor;
import de.teamlapen.vampirism.world.gen.structure.templatesystem.TotemFactionStructureProcessor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

public final class ModStructures {

    public static StructureType<HunterCampStructure> HUNTER_CAMP_TYPE;
    public static StructurePieceType HUNTER_CAMP_FIREPLACE;
    public static StructurePieceType HUNTER_CAMP_TENT;
    public static StructurePieceType HUNTER_CAMP_SPECIAL;
    public static final ResourceKey<Structure> HUNTER_CAMP = ResourceKey.create(
        Registries.STRUCTURE, new ResourceLocation("vampirism", "hunter_camp"));
    public static final ResourceKey<StructureSet> HUNTER_CAMP_SET = ResourceKey.create(
        Registries.STRUCTURE_SET, new ResourceLocation("vampirism", "hunter_camp"));

    public static StructureType<VampireHutStructure> VAMPIRE_HUT_TYPE;
    public static StructurePieceType VAMPIRE_HUT_PIECE;

    public static StructureType<VampireAltarStructure> VAMPIRE_ALTAR_TYPE;
    public static StructurePieceType VAMPIRE_ALTAR_PIECE;
    public static StructureType<MotherStructure> MOTHER_TYPE;
    public static StructurePieceType MOTHER_PIECE;
    public static StructureProcessorType<TotemFactionStructureProcessor> TOTEM_FACTION_PROCESSOR;
    public static StructureProcessorType<BiomeTopBlockProcessor> BIOME_TOP_BLOCK_PROCESSOR;

    public static void register() {
        HUNTER_CAMP_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            new ResourceLocation("vampirism", "hunter_camp"),
            () -> HunterCampStructure.CODEC
        );
        HUNTER_CAMP_FIREPLACE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "hunter_camp_fireplace"),
            (StructurePieceType.ContextlessType) HunterCampPieces.Fireplace::new
        );
        HUNTER_CAMP_TENT = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "hunter_camp_tent"),
            (StructurePieceType.ContextlessType) HunterCampPieces.Tent::new
        );
        HUNTER_CAMP_SPECIAL = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "hunter_camp_craftingtable"),
            (StructurePieceType.ContextlessType) HunterCampPieces.SpecialBlock::new
        );
        VAMPIRE_HUT_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            new ResourceLocation("vampirism", "vampire_hut"),
            () -> VampireHutStructure.CODEC
        );
        VAMPIRE_HUT_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "vampire_hut"),
            (StructurePieceType.StructureTemplateType) VampireHutPieces.VampireHutPiece::new
        );
        TOTEM_FACTION_PROCESSOR = Registry.register(
            BuiltInRegistries.STRUCTURE_PROCESSOR,
            new ResourceLocation("vampirism", "totem_faction"),
            () -> TotemFactionStructureProcessor.CODEC
        );
        BIOME_TOP_BLOCK_PROCESSOR = Registry.register(
            BuiltInRegistries.STRUCTURE_PROCESSOR,
            new ResourceLocation("vampirism", "biome_top_block"),
            () -> BiomeTopBlockProcessor.CODEC
        );
        VAMPIRE_ALTAR_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            new ResourceLocation("vampirism", "vampire_altar"),
            () -> VampireAltarStructure.CODEC
        );
        VAMPIRE_ALTAR_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "vampire_altar"),
            (StructurePieceType.StructureTemplateType) VampireAltarPieces.VampireAltarPiece::new
        );
        MOTHER_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            new ResourceLocation("vampirism", "mother"),
            () -> MotherStructure.CODEC
        );
        MOTHER_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            new ResourceLocation("vampirism", "mother"),
            (StructurePieceType.ContextlessType) MotherPiece::new
        );
    }

    private ModStructures() {}
}
