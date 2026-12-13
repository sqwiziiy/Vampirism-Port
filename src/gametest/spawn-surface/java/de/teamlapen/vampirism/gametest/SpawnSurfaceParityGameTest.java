package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModTags;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** Exercises the production Mob.finalizeSpawn and world insertion path. */
public final class SpawnSurfaceParityGameTest {

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void noSpawnSurfaceCancelsVanillaHunterAndVampire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean zombieAdded = finalizeAndAdd(helper, EntityType.ZOMBIE, ModBlocks.DARK_STONE, 2, MobSpawnType.NATURAL);
        boolean hunterAdded = finalizeAndAdd(helper, ModEntities.HUNTER, ModBlocks.DARK_STONE, 6, MobSpawnType.NATURAL);
        boolean vampireAdded = finalizeAndAdd(helper, ModEntities.VAMPIRE, ModBlocks.DARK_STONE, 10, MobSpawnType.NATURAL);

        helper.assertFalse(zombieAdded, "the no_spawn block tag must reject a vanilla Zombie");
        helper.assertFalse(hunterAdded, "the no_spawn block tag must reject a registered Hunter");
        helper.assertFalse(vampireAdded, "the no_spawn block tag must reject a registered Vampire");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void vampireSpawnSurfaceAllowsOnlyVampireCategory(GameTestHelper helper) {
        boolean zombieAdded = finalizeAndAdd(helper, EntityType.ZOMBIE, ModBlocks.DARK_STONE_BRICKS, 2, MobSpawnType.NATURAL);
        boolean hunterAdded = finalizeAndAdd(helper, ModEntities.HUNTER, ModBlocks.DARK_STONE_BRICKS, 6, MobSpawnType.NATURAL);
        boolean vampireAdded = finalizeAndAdd(helper, ModEntities.VAMPIRE, ModBlocks.DARK_STONE_BRICKS, 10, MobSpawnType.NATURAL);

        helper.assertFalse(zombieAdded, "the vampire_spawn block tag must reject a vanilla MONSTER-category Zombie");
        helper.assertFalse(hunterAdded, "the vampire_spawn block tag must reject a Hunter-category mob");
        helper.assertTrue(vampireAdded, "the vampire_spawn block tag must allow the registered Vampire category");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void ordinarySurfaceAllowsVanillaHunterAndVampire(GameTestHelper helper) {
        boolean zombieAdded = finalizeAndAdd(helper, EntityType.ZOMBIE, Blocks.STONE, 2, MobSpawnType.NATURAL);
        boolean hunterAdded = finalizeAndAdd(helper, ModEntities.HUNTER, Blocks.STONE, 6, MobSpawnType.NATURAL);
        boolean vampireAdded = finalizeAndAdd(helper, ModEntities.VAMPIRE, Blocks.STONE, 10, MobSpawnType.NATURAL);

        helper.assertTrue(zombieAdded, "ordinary stone must preserve the vanilla Zombie control");
        helper.assertTrue(hunterAdded, "ordinary stone must preserve the registered Hunter control");
        helper.assertTrue(vampireAdded, "ordinary stone must preserve the registered Vampire control");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void spawnEggReasonDoesNotBypassNoSpawnSurface(GameTestHelper helper) {
        boolean added = finalizeAndAdd(helper, EntityType.ZOMBIE, ModBlocks.DARK_STONE, 2, MobSpawnType.SPAWN_EGG);
        helper.assertFalse(added, "Forge applies the finalization surface rule without filtering spawn reason");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void darkStoneBlockAndItemTagsMatchForgeMembership(GameTestHelper helper) {
        Block[] noSpawnBlocks = {
                ModBlocks.DARK_STONE, ModBlocks.DARK_STONE_STAIRS, ModBlocks.DARK_STONE_SLAB,
                ModBlocks.DARK_STONE_WALL, ModBlocks.INFESTED_DARK_STONE
        };
        Block[] vampireSpawnBlocks = {
                ModBlocks.DARK_STONE_BRICKS, ModBlocks.DARK_STONE_BRICK_STAIRS,
                ModBlocks.DARK_STONE_BRICK_SLAB, ModBlocks.DARK_STONE_BRICK_WALL,
                ModBlocks.CHISELED_DARK_STONE_BRICKS, ModBlocks.BLOODY_DARK_STONE_BRICKS,
                ModBlocks.CRACKED_DARK_STONE_BRICKS, ModBlocks.COBBLED_DARK_STONE,
                ModBlocks.COBBLED_DARK_STONE_STAIRS, ModBlocks.COBBLED_DARK_STONE_SLAB,
                ModBlocks.POLISHED_DARK_STONE, ModBlocks.POLISHED_DARK_STONE_STAIRS,
                ModBlocks.POLISHED_DARK_STONE_SLAB, ModBlocks.POLISHED_DARK_STONE_WALL,
                ModBlocks.DARK_STONE_TILES, ModBlocks.DARK_STONE_TILES_STAIRS,
                ModBlocks.DARK_STONE_TILES_SLAB, ModBlocks.DARK_STONE_TILES_WALL,
                ModBlocks.CRACKED_DARK_STONE_TILES
        };
        for (Block block : noSpawnBlocks) {
            helper.assertTrue(block.defaultBlockState().is(ModTags.Blocks.NO_SPAWN),
                    "Forge no_spawn block membership missing for " + block);
            helper.assertTrue(new ItemStack(block).is(ModTags.Items.NO_SPAWN),
                    "Forge no_spawn item membership missing for " + block);
        }
        for (Block block : vampireSpawnBlocks) {
            helper.assertTrue(block.defaultBlockState().is(ModTags.Blocks.VAMPIRE_SPAWN),
                    "Forge vampire_spawn block membership missing for " + block);
            helper.assertTrue(new ItemStack(block).is(ModTags.Items.VAMPIRE_SPAWN),
                    "Forge vampire_spawn item membership missing for " + block);
        }
        helper.assertFalse(Blocks.STONE.defaultBlockState().is(ModTags.Blocks.NO_SPAWN)
                        || Blocks.STONE.defaultBlockState().is(ModTags.Blocks.VAMPIRE_SPAWN),
                "vanilla stone must not enter either Vampirism spawn-surface block tag");
        helper.assertFalse(new ItemStack(Blocks.STONE).is(ModTags.Items.NO_SPAWN)
                        || new ItemStack(Blocks.STONE).is(ModTags.Items.VAMPIRE_SPAWN),
                "vanilla stone item must not enter either Vampirism spawn-surface item tag");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_spawn_surface", timeoutTicks = 120)
    public void darkStoneTooltipCollectionMatchesForgeConsumers(GameTestHelper helper) {
        assertTooltip(helper, ModBlocks.DARK_STONE, "block.vampirism.castle_block.no_spawn", 1);
        assertTooltip(helper, ModBlocks.DARK_STONE_STAIRS, "block.vampirism.castle_block.no_spawn", 1);
        assertTooltip(helper, ModBlocks.DARK_STONE_SLAB, "block.vampirism.castle_block.no_spawn", 1);
        assertTooltip(helper, ModBlocks.INFESTED_DARK_STONE, "block.vampirism.castle_block.no_spawn", 1);

        Block[] vampireTooltipConsumers = {
                ModBlocks.DARK_STONE_BRICKS, ModBlocks.DARK_STONE_BRICK_STAIRS,
                ModBlocks.DARK_STONE_BRICK_SLAB, ModBlocks.CRACKED_DARK_STONE_BRICKS,
                ModBlocks.COBBLED_DARK_STONE, ModBlocks.COBBLED_DARK_STONE_STAIRS,
                ModBlocks.COBBLED_DARK_STONE_SLAB, ModBlocks.POLISHED_DARK_STONE,
                ModBlocks.POLISHED_DARK_STONE_STAIRS, ModBlocks.POLISHED_DARK_STONE_SLAB,
                ModBlocks.DARK_STONE_TILES, ModBlocks.DARK_STONE_TILES_STAIRS,
                ModBlocks.DARK_STONE_TILES_SLAB, ModBlocks.CRACKED_DARK_STONE_TILES,
                ModBlocks.CHISELED_DARK_STONE_BRICKS, ModBlocks.BLOODY_DARK_STONE_BRICKS
        };
        for (Block block : vampireTooltipConsumers) {
            assertTooltip(helper, block, "block.vampirism.castle_block.vampire_spawn", 1);
        }

        // Forge's walls belong to copied item tags, but their registered vanilla WallBlock classes
        // do not override appendHoverText; preserve that consumer boundary.
        assertTooltip(helper, ModBlocks.DARK_STONE_WALL, "block.vampirism.castle_block.no_spawn", 0);
        assertTooltip(helper, ModBlocks.DARK_STONE_BRICK_WALL, "block.vampirism.castle_block.vampire_spawn", 0);
        assertTooltip(helper, ModBlocks.POLISHED_DARK_STONE_WALL, "block.vampirism.castle_block.vampire_spawn", 0);
        assertTooltip(helper, Blocks.STONE, "block.vampirism.castle_block.no_spawn", 0);
        assertTooltip(helper, Blocks.STONE, "block.vampirism.castle_block.vampire_spawn", 0);
        helper.succeed();
    }

    private static void assertTooltip(GameTestHelper helper, Block block, String key, long expectedCount) {
        List<Component> lines = new ItemStack(block).getTooltipLines(null, TooltipFlag.NORMAL);
        long count = lines.stream()
                .filter(line -> line.getContents() instanceof TranslatableContents translated
                        && translated.getKey().equals(key))
                .count();
        helper.assertTrue(count == expectedCount,
                "registered BlockItem tooltip for " + block + " had " + count + " entries for " + key
                        + ", expected " + expectedCount);
    }

    private static boolean finalizeAndAdd(GameTestHelper helper, EntityType<? extends Mob> type,
                                         Block support, int xOffset, MobSpawnType reason) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        double x = origin.getX() + xOffset + 0.5D;
        double y = origin.getY() + 1.0D;
        double z = origin.getZ() + 3.5D;
        BlockPos forgeSupportPos = new BlockPos((int) (x - 0.6F), (int) y, (int) (z - 0.6F)).below();
        level.setBlock(forgeSupportPos, support.defaultBlockState(), 3);

        Mob mob = type.create(level);
        helper.assertTrue(mob != null, "registered mob type must create an entity: " + EntityType.getKey(type));
        mob.setNoAi(true);
        mob.moveTo(x, y, z, 0.0F, 0.0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null, null);
        boolean added = level.addFreshEntity(mob);
        if (added) {
            mob.discard();
        }
        return added;
    }
}
