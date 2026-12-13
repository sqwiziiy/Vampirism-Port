package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.gametest.mixin.NaturalSpawnerAccessors;
import de.teamlapen.vampirism.gametest.mixin.SpawnStateAccessors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Production-path checks for enum registration, SpawnState accounting, caps, and decoded data keys. */
public final class FactionSpawnCategoryGameTest {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final ResourceLocation[] OUTPOSTS = {
            new ResourceLocation("vampirism", "hunter_outpost_plains"),
            new ResourceLocation("vampirism", "hunter_outpost_desert"),
            new ResourceLocation("vampirism", "hunter_outpost_badlands"),
            new ResourceLocation("vampirism", "hunter_outpost_vampire_forest")
    };

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void registeredCategoriesAndNaturalSpawnerPassesMatchForge(GameTestHelper helper) {
        MobCategory hunter = VReference.HUNTER_CREATURE_TYPE;
        MobCategory vampire = VReference.VAMPIRE_CREATURE_TYPE;
        MobCategory[] values = MobCategory.values();
        MobCategory[] passes = NaturalSpawnerAccessors.vampirism$getSpawningCategories();
        helper.assertTrue(hunter != vampire && hunter != MobCategory.MONSTER && vampire != MobCategory.MONSTER,
                "the faction categories must be distinct from each other and vanilla MONSTER");
        helper.assertTrue(values.length == 10 && values[8] == hunter && values[9] == vampire,
                "Loader enum extension must append two distinct values without changing vanilla order");
        helper.assertTrue(hunter.name().equals("VAMPIRISM_PORT_HUNTER") && hunter.getName().equals("vampirism_hunter")
                        && hunter.getMaxInstancesPerChunk() == 15 && !hunter.isFriendly() && !hunter.isPersistent()
                        && hunter.getNoDespawnDistance() == 32 && hunter.getDespawnDistance() == 128,
                "Hunter enum value must match Forge category flags and distances");
        helper.assertTrue(vampire.name().equals("VAMPIRISM_PORT_VAMPIRE") && vampire.getName().equals("vampirism_vampire")
                        && vampire.getMaxInstancesPerChunk() == 30 && !vampire.isFriendly() && !vampire.isPersistent()
                        && vampire.getNoDespawnDistance() == 32 && vampire.getDespawnDistance() == 128,
                "Vampire enum value must match Forge category flags and distances");
        MobCategory[] vanillaOrder = {
                MobCategory.MONSTER,
                MobCategory.CREATURE,
                MobCategory.AMBIENT,
                MobCategory.AXOLOTLS,
                MobCategory.UNDERGROUND_WATER_CREATURE,
                MobCategory.WATER_CREATURE,
                MobCategory.WATER_AMBIENT,
                MobCategory.MISC
        };
        helper.assertTrue(Arrays.equals(Arrays.copyOf(values, vanillaOrder.length), vanillaOrder)
                        && MobCategory.MONSTER.ordinal() == 0 && MobCategory.MONSTER.getMaxInstancesPerChunk() == 70
                        && MobCategory.CREATURE.ordinal() == 1 && MobCategory.CREATURE.getMaxInstancesPerChunk() == 10,
                "vanilla categories and their ordinals/caps must remain unchanged");
        helper.assertTrue(passes.length == 9 && Arrays.asList(passes).contains(hunter) && Arrays.asList(passes).contains(vampire)
                        && !Arrays.asList(passes).contains(MobCategory.MISC),
                "NaturalSpawner must build its normal category pass list from all values except MISC");

        LOGGER.info("[F54R-CATEGORY-REGISTRY] values={} spawnPasses={} hunter={} vampire={}",
                Arrays.toString(values), Arrays.toString(passes), describe(hunter), describe(vampire));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void actualSpawnStateCountsVanillaHunterAndVampireSeparately(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = prepareFloor(helper);

        Mob monster = EntityType.ZOMBIE.create(level);
        Mob hunter = ModEntities.HUNTER.create(level);
        Mob vampire = ModEntities.VAMPIRE.create(level);
        helper.assertTrue(monster != null && hunter != null && vampire != null,
                "all accounting controls must use real registered EntityTypes");
        place(monster, floor, 2, 2);
        place(hunter, floor, 5, 2);
        place(vampire, floor, 8, 2);

        helper.runAfterDelay(1, () -> {
            NaturalSpawner.SpawnState before = level.getChunkSource().getLastSpawnState();
            helper.assertTrue(before != null, "server must have constructed its real pre-insertion SpawnState");
            int beforeMonster = before.getMobCategoryCounts().getInt(MobCategory.MONSTER);
            int beforeHunter = before.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE);
            int beforeVampire = before.getMobCategoryCounts().getInt(VReference.VAMPIRE_CREATURE_TYPE);
            helper.assertTrue(level.addFreshEntity(monster), "vanilla zombie control must load");
            helper.assertTrue(level.addFreshEntity(hunter), "registered Hunter must load");
            helper.assertTrue(level.addFreshEntity(vampire), "registered Vampire must load");

            helper.runAfterDelay(2, () -> {
                NaturalSpawner.SpawnState after = level.getChunkSource().getLastSpawnState();
                helper.assertTrue(after != null, "server must rebuild SpawnState after the registered entities load");
                int monsterDelta = after.getMobCategoryCounts().getInt(MobCategory.MONSTER) - beforeMonster;
                int hunterDelta = after.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE) - beforeHunter;
                int vampireDelta = after.getMobCategoryCounts().getInt(VReference.VAMPIRE_CREATURE_TYPE) - beforeVampire;
                helper.assertTrue(monsterDelta == 1 && hunterDelta == 1 && vampireDelta == 1,
                        "production SpawnState must count one entity in each category exactly once; deltas="
                                + monsterDelta + "/" + hunterDelta + "/" + vampireDelta);
                LOGGER.info("[F54R-SPAWNSTATE-DELTA] dimension={} deltas=monster:{},hunter:{},vampire:{} totals={}",
                        level.dimension().location(), monsterDelta, hunterDelta, vampireDelta,
                        after.getMobCategoryCounts());
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 300)
    public void engineCategoryCapsAreIndependentAtForgeBoundary(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = prepareFloor(helper);
        ServerPlayer testPlayer = placeSpawnAccountingPlayer(helper, floor);
        List<Mob> monsters = addMobs(level, EntityType.ZOMBIE, 70, floor, 0);
        List<Mob> hunters = addMobs(level, ModEntities.HUNTER, 15, floor, monsters.size());
        List<Mob> vampires = addMobs(level, ModEntities.VAMPIRE, 30, floor, monsters.size() + hunters.size());

        NaturalSpawner.SpawnState full = createState(level, 289, entities(monsters, hunters, vampires));
        SpawnStateAccessors fullAccess = (SpawnStateAccessors) (Object) full;
        ChunkPos chunk = new ChunkPos(floor);
        helper.assertTrue(level.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunk).contains(testPlayer),
                "the cap decision must use a real ServerPlayer registered near the candidate chunk");
        helper.assertTrue(full.getMobCategoryCounts().getInt(MobCategory.MONSTER) == 70
                        && full.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE) == 15
                        && full.getMobCategoryCounts().getInt(VReference.VAMPIRE_CREATURE_TYPE) == 30,
                "real registered entities must populate three independent engine count buckets: " + full.getMobCategoryCounts());
        helper.assertTrue(!fullAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && !fullAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && !fullAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "each category must close its own NaturalSpawner budget at its exact 289-chunk boundary");

        discard(monsters);
        NaturalSpawner.SpawnState noMonster = createState(level, 289, entities(monsters, hunters, vampires));
        SpawnStateAccessors noMonsterAccess = (SpawnStateAccessors) (Object) noMonster;
        helper.assertTrue(noMonsterAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && !noMonsterAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && !noMonsterAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "full Hunter/Vampire caps must not block vanilla MONSTER admission");

        discard(hunters);
        NaturalSpawner.SpawnState noFactionHunters = createState(level, 289, entities(monsters, hunters, vampires));
        SpawnStateAccessors noHunterAccess = (SpawnStateAccessors) (Object) noFactionHunters;
        helper.assertTrue(noHunterAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && noHunterAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && !noHunterAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "full Vampire cap must not block vanilla or Hunter admission");

        discard(vampires);
        NaturalSpawner.SpawnState empty = createState(level, 289, entities(monsters, hunters, vampires));
        SpawnStateAccessors emptyAccess = (SpawnStateAccessors) (Object) empty;
        helper.assertTrue(emptyAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && emptyAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && emptyAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "releasing one category's entities must reopen only its own engine budget");
        LOGGER.info("[F54R-CAP-BOUNDARY] chunks=289 limits=70/15/30 observed=70/15/30 independent=true");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 180)
    public void engineCategoryCapsScaleByEligibleChunkCount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = prepareFloor(helper);
        ServerPlayer testPlayer = placeSpawnAccountingPlayer(helper, floor);
        List<Mob> monsters = addMobs(level, EntityType.ZOMBIE, 34, floor, 0);
        List<Mob> hunters = addMobs(level, ModEntities.HUNTER, 6, floor, monsters.size());
        List<Mob> vampires = addMobs(level, ModEntities.VAMPIRE, 14, floor, monsters.size() + hunters.size());

        NaturalSpawner.SpawnState below = createState(level, 145, entities(monsters, hunters, vampires));
        SpawnStateAccessors belowAccess = (SpawnStateAccessors) (Object) below;
        ChunkPos chunk = new ChunkPos(floor);
        helper.assertTrue(level.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunk).contains(testPlayer),
                "scaled cap decisions must use a real ServerPlayer registered near the candidate chunk");
        helper.assertTrue(below.getSpawnableChunkCount() == 145
                        && below.getMobCategoryCounts().getInt(MobCategory.MONSTER) == 34
                        && below.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE) == 6
                        && below.getMobCategoryCounts().getInt(VReference.VAMPIRE_CREATURE_TYPE) == 14,
                "controlled SpawnState must retain the real category counts and configured chunk denominator");
        helper.assertTrue(belowAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && belowAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && belowAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "one below floor(max * 145 / 289) must remain admissible for 35/7/15 limits");

        monsters.addAll(addMobs(level, EntityType.ZOMBIE, 1, floor, 100));
        hunters.addAll(addMobs(level, ModEntities.HUNTER, 1, floor, 101));
        vampires.addAll(addMobs(level, ModEntities.VAMPIRE, 1, floor, 102));
        NaturalSpawner.SpawnState atBoundary = createState(level, 145, entities(monsters, hunters, vampires));
        SpawnStateAccessors boundaryAccess = (SpawnStateAccessors) (Object) atBoundary;
        helper.assertTrue(!boundaryAccess.vampirism$canSpawnForCategory(MobCategory.MONSTER, chunk)
                        && !boundaryAccess.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunk)
                        && !boundaryAccess.vampirism$canSpawnForCategory(VReference.VAMPIRE_CREATURE_TYPE, chunk),
                "the engine must close each budget at floor(70/15/30 * 145 / 289)=35/7/15");
        LOGGER.info("[F54R-CAP-SCALING] chunks=145 limits=35/7/15 observed=35/7/15");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 300)
    public void localCategoryCapsFollowOverlappingAndDisjointPlayers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floorA = prepareFloor(helper);
        ChunkPos chunkA = new ChunkPos(floorA);
        ChunkPos chunkB = new ChunkPos(chunkA.x + 20, chunkA.z);
        BlockPos floorB = new BlockPos(chunkB.getMinBlockX(), floorA.getY(), chunkB.getMinBlockZ());
        level.getChunkSource().getChunk(chunkB.x, chunkB.z, net.minecraft.world.level.chunk.ChunkStatus.FULL, true);
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 15; z++) {
                level.setBlock(floorB.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        ServerPlayer playerA = helper.makeMockServerPlayerInLevel();
        ServerPlayer playerB = helper.makeMockServerPlayerInLevel();
        moveSpawnAccountingPlayer(level, playerA, floorA);
        moveSpawnAccountingPlayer(level, playerB, floorA);
        List<Mob> hunters = addMobs(level, ModEntities.HUNTER, 15, floorA, 0);

        helper.runAfterDelay(2, () -> {
            List<ServerPlayer> overlappingPlayers = level.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunkA);
            helper.assertTrue(overlappingPlayers.contains(playerA) && overlappingPlayers.contains(playerB),
                    "both real players must be eligible near the overlapping candidate chunk");
            NaturalSpawner.SpawnState overlapping = createState(level, 578, entities(hunters));
            boolean overlappingAdmission = ((SpawnStateAccessors) (Object) overlapping)
                    .vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunkA);
            helper.assertTrue(!overlappingAdmission,
                    "overlapping players at their full Hunter local cap must both deny the category");

            moveSpawnAccountingPlayer(level, playerB, floorB);
            helper.runAfterDelay(2, () -> {
                List<ServerPlayer> playersNearA = level.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunkA);
                List<ServerPlayer> playersNearB = level.getChunkSource().chunkMap.getPlayersCloseForSpawning(chunkB);
                helper.assertTrue(playersNearA.contains(playerA) && !playersNearA.contains(playerB)
                                && playersNearB.contains(playerB) && !playersNearB.contains(playerA),
                        "disjoint candidate chunks must resolve to their own eligible players");
                NaturalSpawner.SpawnState disjoint = createState(level, 578, entities(hunters));
                SpawnStateAccessors access = (SpawnStateAccessors) (Object) disjoint;
                boolean admissionNearFullPlayer = access.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunkA);
                boolean admissionNearEmptyPlayer = access.vampirism$canSpawnForCategory(VReference.HUNTER_CREATURE_TYPE, chunkB);
                helper.assertTrue(!admissionNearFullPlayer && admissionNearEmptyPlayer,
                        "Forge local-cap semantics deny a saturated player area while allowing a disjoint player's area");
                LOGGER.info("[F54R-LOCAL-CAP] overlapping={} disjoint={} hunters={} playersNearA={} playersNearB={}",
                        overlappingAdmission, admissionNearFullPlayer + "/" + admissionNearEmptyPlayer,
                        disjoint.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE),
                        playersNearA.size(), playersNearB.size());
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void entityAssignmentsMatchForgeInsteadOfFactionNameHeuristics(GameTestHelper helper) {
        helper.assertTrue(ModEntities.HUNTER.getCategory() == VReference.HUNTER_CREATURE_TYPE
                        && ModEntities.ADVANCED_HUNTER.getCategory() == VReference.HUNTER_CREATURE_TYPE
                        && ModEntities.HUNTER_TRAINER.getCategory() == VReference.HUNTER_CREATURE_TYPE
                        && ModEntities.TASK_MASTER_HUNTER.getCategory() == VReference.HUNTER_CREATURE_TYPE
                        && ModEntities.HUNTER_IMOB.getCategory() == VReference.HUNTER_CREATURE_TYPE
                        && ModEntities.ADVANCED_HUNTER_IMOB.getCategory() == VReference.HUNTER_CREATURE_TYPE,
                "registered Hunter and IMob types must use the Forge Hunter category");
        helper.assertTrue(ModEntities.VAMPIRE.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.ADVANCED_VAMPIRE.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.VAMPIRE_BARON.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.TASK_MASTER_VAMPIRE.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.VILLAGER_CONVERTED.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.VAMPIRE_IMOB.getCategory() == VReference.VAMPIRE_CREATURE_TYPE
                        && ModEntities.ADVANCED_VAMPIRE_IMOB.getCategory() == VReference.VAMPIRE_CREATURE_TYPE,
                "registered Vampire types, IMob variants, and converted villagers must use the Forge Vampire category");
        helper.assertTrue(ModEntities.CONVERTED_CREATURE.getCategory() == MobCategory.CREATURE
                        && ModEntities.CONVERTED_CREATURE_IMOB.getCategory() == MobCategory.CREATURE
                        && ModEntities.HUNTER_MINION.getCategory() == MobCategory.CREATURE
                        && ModEntities.VAMPIRE_MINION.getCategory() == MobCategory.CREATURE
                        && ModEntities.BLINDING_BAT.getCategory() == MobCategory.AMBIENT,
                "generic conversions, minions, and bats retain their non-faction categories");

        Map<ResourceLocation, MobCategory> expected = Map.ofEntries(
                Map.entry(id("blinding_bat"), MobCategory.AMBIENT),
                Map.entry(id("dark_blood_projectile"), MobCategory.MISC),
                Map.entry(id("vampire"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("vampire_imob"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("ghost"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("remains_defender"), MobCategory.MISC),
                Map.entry(id("advanced_vampire"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("advanced_vampire_imob"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("vampire_baron"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("hunter"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("hunter_imob"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("advanced_hunter"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("advanced_hunter_imob"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("hunter_minion"), MobCategory.CREATURE),
                Map.entry(id("hunter_trainer"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("hunter_trainer_dummy"), MobCategory.MISC),
                Map.entry(id("dummy_sit_entity"), MobCategory.MISC),
                Map.entry(id("particle_cloud"), MobCategory.MISC),
                Map.entry(id("task_master_hunter"), VReference.HUNTER_CREATURE_TYPE),
                Map.entry(id("task_master_vampire"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("vampire_minion"), MobCategory.CREATURE),
                Map.entry(id("villager_angry"), MobCategory.CREATURE),
                Map.entry(id("converted_creature"), MobCategory.CREATURE),
                Map.entry(id("converted_creature_imob"), MobCategory.CREATURE),
                Map.entry(id("converted_cow"), MobCategory.CREATURE),
                Map.entry(id("converted_sheep"), MobCategory.CREATURE),
                Map.entry(id("converted_horse"), MobCategory.CREATURE),
                Map.entry(id("converted_donkey"), MobCategory.CREATURE),
                Map.entry(id("converted_mule"), MobCategory.CREATURE),
                Map.entry(id("converted_fox"), MobCategory.CREATURE),
                Map.entry(id("converted_goat"), MobCategory.CREATURE),
                Map.entry(id("villager_converted"), VReference.VAMPIRE_CREATURE_TYPE),
                Map.entry(id("dummy_creature"), MobCategory.CREATURE),
                Map.entry(id("crossbow_arrow"), MobCategory.MISC),
                Map.entry(id("soul_orb"), MobCategory.MISC),
                Map.entry(id("throwable_item"), MobCategory.MISC),
                Map.entry(id("vulnerable_remains_dummy"), MobCategory.MISC),
                Map.entry(id("boat"), MobCategory.MISC),
                Map.entry(id("chest_boat"), MobCategory.MISC)
        );
        var entityRegistry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        Set<ResourceLocation> actualIds = new TreeSet<>(entityRegistry.keySet().stream()
                .filter(key -> "vampirism".equals(key.getNamespace()))
                .toList());
        helper.assertTrue(actualIds.equals(expected.keySet()),
                "the complete live Vampirism EntityType census must match the pinned registration set; expected="
                        + new TreeSet<>(expected.keySet()) + " actual=" + actualIds);
        for (Map.Entry<ResourceLocation, MobCategory> entry : expected.entrySet()) {
            EntityType<?> type = entityRegistry.get(entry.getKey());
            helper.assertTrue(type != null && type.getCategory() == entry.getValue(),
                    "Forge MobCategory mismatch for " + entry.getKey() + ": expected=" + entry.getValue()
                            + " actual=" + (type == null ? null : type.getCategory()));
        }
        LOGGER.info("[F54R-ENTITY-CATEGORIES] liveRegistry={} hunter=6 vampire=8 creature=13 ambient=1 misc=11",
                actualIds.size());
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation("vampirism", path);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void hunterOutpostOverridesDecodeUnderDedicatedCategory(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (ResourceLocation id : OUTPOSTS) {
            Structure structure = registry.get(id);
            helper.assertTrue(structure != null, "structure datapack entry must load: " + id);
            StructureSpawnOverride hunterOverride = structure.spawnOverrides().get(VReference.HUNTER_CREATURE_TYPE);
            helper.assertTrue(hunterOverride != null && !structure.spawnOverrides().containsKey(MobCategory.MONSTER)
                            && structure.spawnOverrides().size() == 1,
                    "structure spawn override must decode only under the Hunter category: " + id + " -> " + structure.spawnOverrides().keySet());
            helper.assertTrue(hunterOverride.spawns().unwrap().size() == 2,
                    "both Forge Hunter and Advanced Hunter candidates must remain in " + id);
        }
        LOGGER.info("[F54R-OUTPOST-OVERRIDES] decoded={} category={} vanillaMonsterOverride=false", OUTPOSTS.length, VReference.HUNTER_CREATURE_TYPE.getName());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void vampireForestSpawnersDecodeUnderDedicatedCategory(GameTestHelper helper) {
        Biome forest = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME)
                .get(new ResourceLocation("vampirism", "vampire_forest"));
        helper.assertTrue(forest != null, "custom Vampire Forest biome must load from the production datapack");
        MobSpawnSettings settings = forest.getMobSettings();
        List<MobSpawnSettings.SpawnerData> vampires = settings.getMobs(VReference.VAMPIRE_CREATURE_TYPE).unwrap();
        helper.assertTrue(vampires.size() == 2 && settings.getMobs(MobCategory.MONSTER).unwrap().isEmpty(),
                "Vampire and Baron biome entries must be decoded in the dedicated Vampire category, not MONSTER");
        helper.assertTrue(vampires.get(0).type == ModEntities.VAMPIRE
                        && vampires.get(0).getWeight().asInt() == 80 && vampires.get(0).minCount == 1 && vampires.get(0).maxCount == 3
                        && vampires.get(1).type == ModEntities.VAMPIRE_BARON
                        && vampires.get(1).getWeight().asInt() == 27 && vampires.get(1).minCount == 1 && vampires.get(1).maxCount == 1,
                "Vampire Forest's existing weights and group sizes must remain unchanged");
        LOGGER.info("[F54R-VAMPIRE-FOREST] entries={} category={} weight/group=80/1-3,27/1-1", vampires.size(), VReference.VAMPIRE_CREATURE_TYPE.getName());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f54r_spawn_categories", timeoutTicks = 120)
    public void successfulSpawnStateCallbackIncrementsOnlyTheMobCategory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = prepareFloor(helper);
        Mob hunter = ModEntities.HUNTER.create(level);
        helper.assertTrue(hunter != null, "callback control must use the registered Hunter EntityType");
        place(hunter, floor, 5, 5);
        helper.assertTrue(level.addFreshEntity(hunter), "registered Hunter must be loaded before callback");
        LevelChunk chunk = level.getChunkSource().getChunkNow(new ChunkPos(floor).x, new ChunkPos(floor).z);
        helper.assertTrue(chunk != null, "callback fixture chunk must be loaded");
        NaturalSpawner.SpawnState state = createState(level, 289, List.of());
        helper.assertTrue(state.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE) == 0,
                "new state starts without any category count");
        ((SpawnStateAccessors) (Object) state).vampirism$afterSpawn(hunter, chunk);
        helper.assertTrue(state.getMobCategoryCounts().getInt(VReference.HUNTER_CREATURE_TYPE) == 1
                        && state.getMobCategoryCounts().getInt(MobCategory.MONSTER) == 0,
                "the production afterSpawn callback must increment exactly the entity's custom category");
        LOGGER.info("[F54R-AFTER-SPAWN-CALLBACK] category={} delta=1 monsterDelta=0", hunter.getType().getCategory().getName());
        helper.succeed();
    }

    private static BlockPos prepareFloor(GameTestHelper helper) {
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 15; z++) {
                helper.getLevel().setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        return floor;
    }

    private static ServerPlayer placeSpawnAccountingPlayer(GameTestHelper helper, BlockPos floor) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        moveSpawnAccountingPlayer(helper.getLevel(), player, floor);
        return player;
    }

    private static void moveSpawnAccountingPlayer(ServerLevel level, ServerPlayer player, BlockPos floor) {
        player.setPos(floor.getX() + 8.5D, floor.getY() + 1.0D, floor.getZ() + 8.5D);
        level.getChunkSource().move(player);
    }

    private static void place(Mob mob, BlockPos floor, int x, int z) {
        mob.setNoAi(true);
        mob.setPos(floor.getX() + x + 0.5D, floor.getY() + 1.0D, floor.getZ() + z + 0.5D);
    }

    private static List<Mob> addMobs(ServerLevel level, EntityType<? extends Mob> type, int count, BlockPos floor, int startIndex) {
        List<Mob> mobs = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            Mob mob = type.create(level);
            if (mob == null) throw new IllegalStateException("Registered test entity could not be created: " + type);
            int position = startIndex + index;
            place(mob, floor, 1 + position % 14, 1 + position / 14);
            if (!level.addFreshEntity(mob)) throw new IllegalStateException("Registered test entity could not be inserted: " + type + " index=" + index);
            mobs.add(mob);
        }
        return mobs;
    }

    @SafeVarargs
    private static List<Entity> entities(List<Mob>... groups) {
        List<Entity> entities = new ArrayList<>();
        for (List<Mob> group : groups) {
            for (Mob mob : group) if (mob.isAlive()) entities.add(mob);
        }
        return entities;
    }

    private static void discard(List<Mob> mobs) {
        for (Mob mob : mobs) if (mob.isAlive()) mob.discard();
    }

    private static NaturalSpawner.SpawnState createState(ServerLevel level, int spawnableChunks, Iterable<Entity> entities) {
        NaturalSpawner.ChunkGetter chunkGetter = (packedPosition, consumer) -> {
            ChunkPos pos = new ChunkPos(packedPosition);
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) consumer.accept(chunk);
        };
        return NaturalSpawner.createState(spawnableChunks, entities, chunkGetter,
                new LocalMobCapCalculator(level.getChunkSource().chunkMap));
    }

    private static String describe(MobCategory category) {
        return category.name() + "/" + category.getName() + "/max=" + category.getMaxInstancesPerChunk()
                + "/friendly=" + category.isFriendly() + "/persistent=" + category.isPersistent()
                + "/noDespawn=" + category.getNoDespawnDistance() + "/despawn=" + category.getDespawnDistance()
                + "/ordinal=" + category.ordinal();
    }
}
