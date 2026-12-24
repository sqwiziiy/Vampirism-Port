package de.teamlapen.vampirism.world.gen;

import de.teamlapen.vampirism.core.ModBlocks;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;

/** Exercises the Minecraft collector used by both vanilla and alternate jigsaw generation. */
public final class VillageTotemCollectorGameTest {
    private static final String TOTEM = "vampirism:village/totem";

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc5_village_totems")
    public void sevenSubmittedTotemsBecomeOnePerStart(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getStructureManager();
        var village = new StructurePiecesBuilder();
        var first = piece(manager, TOTEM, 0, false);
        var house = piece(manager, "minecraft:village/plains/houses/plains_small_house_1", 1, false);
        var foreign = piece(manager, "other:village/totem", 2, false);
        var trainer = piece(manager, "vampirism:village/plains/houses/hunter_trainer", 3, false);
        for (var p : List.of(first, house, foreign, trainer)) village.addPiece(p);
        for (int i = 1; i < 7; i++) village.addPiece(piece(manager, TOTEM, i + 3, i % 2 == 0));
        helper.assertTrue(village.build().pieces().equals(List.of(first, house, foreign, trainer)),
                "Keep first accepted totem and all unrelated pieces in order; discard 6 duplicate leaf pieces");

        var otherVillage = new StructurePiecesBuilder();
        var second = piece(manager, TOTEM, 32, true);
        otherVillage.addPiece(second);
        helper.assertTrue(otherVillage.build().pieces().equals(List.of(second)), "Do not share allowance between starts");
        village.clear();
        village.addPiece(second);
        helper.assertTrue(village.build().pieces().equals(List.of(second)), "Clearing a collector resets its allowance");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc5_village_totems")
    public void generatedTotemIsAnIndependentLeaf(GameTestHelper helper) {
        var template = helper.getLevel().getServer().getStructureManager().get(new ResourceLocation(TOTEM)).orElseThrow();
        var settings = new StructurePlaceSettings();
        var connectors = template.filterBlocks(BlockPos.ZERO, settings, Blocks.JIGSAW);
        helper.assertTrue(connectors.size() == 1 && connectors.get(0).nbt() != null
                        && "minecraft:empty".equals(connectors.get(0).nbt().getString("pool")),
                "Rejecting an extra totem piece must not orphan children");
        helper.assertTrue(template.filterBlocks(BlockPos.ZERO, settings, ModBlocks.TOTEM_BASE).size() == 1
                        && template.filterBlocks(BlockPos.ZERO, settings, ModBlocks.TOTEM_TOP).size() == 1,
                "The retained village totem template contains exactly one complete totem");
        helper.succeed();
    }

    private static PoolElementStructurePiece piece(StructureTemplateManager manager, String id, int x, boolean legacy) {
        var pos = new BlockPos(x, 64, 0);
        var projection = StructureTemplatePool.Projection.RIGID;
        StructurePoolElement element = legacy ? StructurePoolElement.legacy(id).apply(projection)
                : StructurePoolElement.single(id).apply(projection);
        return new PoolElementStructurePiece(manager, element, pos, 0, Rotation.NONE, BoundingBox.fromCorners(pos, pos));
    }
}
