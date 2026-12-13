package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEntities;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;

/** Observes the current production SpawnState bucket for vanilla and faction mob types. */
public final class SpawnCategoryAccountingGameTest {
    private static final Logger LOGGER = LogManager.getLogger();

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54_spawn_category_accounting", timeoutTicks = 120)
    public void factionMobsUseIndependentNaturalSpawnerBuckets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());

        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 5; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        Mob vanillaMonster = EntityType.ZOMBIE.create(level);
        Mob hunter = ModEntities.HUNTER.create(level);
        Mob vampire = ModEntities.VAMPIRE.create(level);
        helper.assertTrue(vanillaMonster != null && hunter != null && vampire != null,
                "the control and both faction entities must be real registered entity types");

        vanillaMonster.setNoAi(true);
        hunter.setNoAi(true);
        vampire.setNoAi(true);
        vanillaMonster.setPos(floor.getX() + 2.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        hunter.setPos(floor.getX() + 5.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        vampire.setPos(floor.getX() + 8.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(level.addFreshEntity(vanillaMonster), "the vanilla monster control must load");
            helper.assertTrue(level.addFreshEntity(hunter), "the registered Hunter entity must load");
            helper.assertTrue(level.addFreshEntity(vampire), "the registered Vampire entity must load");

            helper.runAfterDelay(2, () -> {
                MobCategory hunterCategory = VReference.HUNTER_CREATURE_TYPE;
                MobCategory vampireCategory = VReference.VAMPIRE_CREATURE_TYPE;
                NaturalSpawner.SpawnState empty = createState(level, List.of());
                NaturalSpawner.SpawnState zombieOnly = createState(level, List.of(vanillaMonster));
                NaturalSpawner.SpawnState hunterOnly = createState(level, List.of(hunter));
                NaturalSpawner.SpawnState vampireOnly = createState(level, List.of(vampire));
                NaturalSpawner.SpawnState combined = createState(level, List.of(vanillaMonster, hunter, vampire));

                int zombieDelta = zombieOnly.getMobCategoryCounts().getInt(MobCategory.MONSTER)
                        - empty.getMobCategoryCounts().getInt(MobCategory.MONSTER);
                int hunterDelta = hunterOnly.getMobCategoryCounts().getInt(hunterCategory)
                        - empty.getMobCategoryCounts().getInt(hunterCategory);
                int vampireDelta = vampireOnly.getMobCategoryCounts().getInt(vampireCategory)
                        - empty.getMobCategoryCounts().getInt(vampireCategory);
                var counts = combined.getMobCategoryCounts();

                helper.assertTrue(hunterCategory != vampireCategory
                                && hunterCategory != MobCategory.MONSTER
                                && vampireCategory != MobCategory.MONSTER,
                        "Hunter, Vampire and vanilla MONSTER must be three distinct category identities");
                helper.assertTrue(hunterCategory.getName().equals("vampirism_hunter")
                                && vampireCategory.getName().equals("vampirism_vampire")
                                && MobCategory.MONSTER.getName().equals("monster"),
                        "serialized category names must match the pinned Forge names");
                helper.assertTrue(MobCategory.MONSTER.getMaxInstancesPerChunk() == 70
                                && hunterCategory.getMaxInstancesPerChunk() == 15
                                && vampireCategory.getMaxInstancesPerChunk() == 30,
                        "vanilla/Hunter/Vampire base caps must remain 70/15/30");
                helper.assertTrue(vanillaMonster.getType().getCategory() == MobCategory.MONSTER
                                && hunter.getType().getCategory() == hunterCategory
                                && vampire.getType().getCategory() == vampireCategory,
                        "each registered test entity must be assigned to its exact production category");
                helper.assertTrue(zombieDelta == 1
                                && hunterDelta == 1
                                && vampireDelta == 1
                                && counts.getInt(MobCategory.MONSTER) == 1
                                && counts.getInt(hunterCategory) == 1
                                && counts.getInt(vampireCategory) == 1,
                        "NaturalSpawner.createState must count each registered type in its own bucket only; deltas="
                                + zombieDelta + "/" + hunterDelta + "/" + vampireDelta + " combined=" + counts);

                LOGGER.info("[F54R-REPLACED-ACCOUNTING] dimension={} deltas=monster:{},hunter:{},vampire:{} serialized={}/{}/{} caps=70/15/30",
                        level.dimension().location(), zombieDelta, hunterDelta, vampireDelta,
                        MobCategory.MONSTER.getName(), hunterCategory.getName(), vampireCategory.getName());
                helper.succeed();
            });
        });
    }

    private static NaturalSpawner.SpawnState createState(ServerLevel level, Iterable<Entity> entities) {
        NaturalSpawner.ChunkGetter chunkGetter = (packedPosition, consumer) -> {
            ChunkPos pos = new ChunkPos(packedPosition);
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) consumer.accept(chunk);
        };
        return NaturalSpawner.createState(289, entities, chunkGetter,
                new net.minecraft.world.level.LocalMobCapCalculator(level.getChunkSource().chunkMap));
    }
}
