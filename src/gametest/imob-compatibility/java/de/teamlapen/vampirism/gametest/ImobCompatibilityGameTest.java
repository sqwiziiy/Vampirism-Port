package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.difficulty.IAdjustableLevel;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.converted.DefaultConvertingHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

/** Production-path checks for Forge-compatible Enemy variants and the natural spawner. */
public final class ImobCompatibilityGameTest {
    private static final Logger LOGGER = LogManager.getLogger();

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_registry", timeoutTicks = 300)
    public void allFourRegisteredPairsExposeForgeIdentityAndAttributes(GameTestHelper helper) {
        Pair[] pairs = pairs();
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        for (Pair pair : pairs) {
            EntityType<?> resolved = registry.get(new ResourceLocation("vampirism", pair.path));
            EntityType<?> resolvedImob = registry.get(new ResourceLocation("vampirism", pair.path + "_imob"));
            helper.assertTrue(resolved == pair.regular && resolvedImob == pair.imob,
                    "Forge registry IDs must resolve to the paired production types for " + pair.path);
            helper.assertTrue(pair.regular.getCategory() == pair.category && pair.imob.getCategory() == pair.category,
                    "both variants must share the original faction category for " + pair.path);
            Mob regular = pair.regular.create(helper.getLevel());
            Mob imob = pair.imob.create(helper.getLevel());
            helper.assertTrue(regular != null && !(regular instanceof Enemy),
                    "ordinary variant must remain outside Enemy for " + pair.path);
            helper.assertTrue(imob instanceof Enemy,
                    "IMob variant must implement the vanilla Enemy marker for " + pair.path);
            helper.assertTrue(regular.getAttribute(Attributes.MAX_HEALTH) != null
                            && imob.getAttribute(Attributes.MAX_HEALTH) != null
                            && regular.getMaxHealth() > 0 && imob.getMaxHealth() > 0,
                    "both registered variants must have their production attribute suppliers for " + pair.path);
            helper.assertTrue(pair.imob.is(pair.factionTag),
                    "the IMob variant must remain in its Forge faction entity tag for " + pair.path);
            regular.discard();
            imob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_spawnstate", timeoutTicks = 120)
    public void realSpawnStateCountsImobVariantsInTheirFactionBuckets(GameTestHelper helper) {
        Pair[] pairs = pairs();
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 5; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < pairs.length; i++) {
            Pair pair = pairs[i];
            Mob mob = pair.imob.create(level);
            helper.assertTrue(mob != null && mob instanceof Enemy, "registered Enemy entity must be constructible");
            mob.setNoAi(true);
            mob.setPos(floor.getX() + 2.5D + (i * 3), floor.getY() + 1.0D, floor.getZ() + 2.5D);
            mobs.add(mob);
        }

        helper.runAfterDelay(1, () -> {
            for (Mob mob : mobs) {
                helper.assertTrue(level.addFreshEntity(mob), "registered IMob must load into the live ServerLevel");
            }
            helper.runAfterDelay(2, () -> {
                NaturalSpawner.SpawnState state = createState(level, new ArrayList<Entity>(mobs));
                var counts = state.getMobCategoryCounts();
                helper.assertTrue(counts.getInt(VReference.HUNTER_CREATURE_TYPE) == 2
                                && counts.getInt(VReference.VAMPIRE_CREATURE_TYPE) == 2
                                && counts.getInt(MobCategory.MONSTER) == 0,
                        "production SpawnState must count IMob variants exactly once in their faction buckets: " + counts);
                helper.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_conversion", timeoutTicks = 300)
    public void dedicatedProductionTickConvertsAllFourPairsBothWaysAndPreservesSavedState(GameTestHelper helper) {
        Pair[] pairs = pairs();
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 5; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        VampirismConfig.Server.IMobOptions prior = VampirismConfig.SERVER.entityIMob.get();
        VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.ALWAYS_IMOB);
        List<Mob> sources = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        for (int i = 0; i < pairs.length; i++) {
            Pair pair = pairs[i];
            Mob source = pair.regular.create(level);
            helper.assertTrue(source != null, "ordinary registered source must be constructible: " + pair.path);
            Vec3 position = new Vec3(floor.getX() + 2.5D + i * 3, floor.getY() + 1.0D, floor.getZ() + 2.5D);
            source.setNoAi(true);
            source.setInvulnerable(true);
            source.setCustomName(Component.literal("saved " + pair.path));
            source.setCustomNameVisible(true);
            source.setPos(position);
            source.setYRot(37.0F);
            source.setHealth(7.5F);
            if (source instanceof IAdjustableLevel adjustable) {
                adjustable.setEntityLevel(1);
            }
            source.setItemSlot(EquipmentSlot.HEAD, namedArmor(pair.path));
            source.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1, false, false, true));
            source.tickCount = 254;
            helper.assertTrue(level.addFreshEntity(source), "ordinary source must be accepted by production entity storage");
            sources.add(source);
            positions.add(position);
        }

        helper.runAfterDelay(1, () -> {
            try {
                float[] healthAtConversion = new float[sources.size()];
                for (int i = 0; i < sources.size(); i++) {
                    Mob source = sources.get(i);
                    helper.assertTrue(!source.isRemoved() && source.getType() == pairs[i].regular,
                            "source remains unchanged before the 256th tick: " + pairs[i].path);
                    healthAtConversion[i] = source.getHealth();
                    source.tickCount = 255;
                }
                helper.runAfterDelay(2, () -> {
                    try {
                        List<Mob> converted = new ArrayList<>();
                        for (int i = 0; i < sources.size(); i++) {
                            Pair pair = pairs[i];
                            Mob source = sources.get(i);
                            Mob replacement = findOneAt(level, positions.get(i), pair.imob);
                            helper.assertTrue(source.isRemoved() && !source.isDeadOrDying(),
                                    "conversion must discard rather than kill the old incarnation: " + pair.path);
                            helper.assertTrue(replacement != null && replacement instanceof Enemy
                                            && !replacement.getUUID().equals(source.getUUID()),
                                    "the new registered Enemy incarnation must have a fresh UUID: " + pair.path);
                            helper.assertTrue(countAliveNear(level, positions.get(i)) == 1,
                                    "successful conversion must leave exactly one live incarnation: " + pair.path);
                            helper.assertTrue(Math.abs(replacement.getHealth() - healthAtConversion[i]) < 0.001F
                                            && replacement.getCustomName().equals(Component.literal("saved " + pair.path))
                                            && replacement.isCustomNameVisible()
                                            && replacement.hasEffect(MobEffects.MOVEMENT_SPEED)
                                            && replacement instanceof IAdjustableLevel adjustable
                                            && adjustable.getEntityLevel() == 1
                                            && replacement.getItemBySlot(EquipmentSlot.HEAD).getHoverName()
                                                    .equals(Component.literal("gear " + pair.path))
                                            && replacement.getItemBySlot(EquipmentSlot.HEAD).getItem() == Items.LEATHER_HELMET,
                                    "entity NBT must preserve health, name, effect, level, and named armor: " + pair.path);
                            helper.assertTrue(replacement.position().distanceToSqr(positions.get(i)) < 0.0001D,
                                    "entity NBT must preserve position: " + pair.path);
                            replacement.tickCount = 255;
                            converted.add(replacement);
                        }
                        VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.NEVER_IMOB);
                        helper.runAfterDelay(2, () -> {
                            try {
                                for (int i = 0; i < converted.size(); i++) {
                                    Pair pair = pairs[i];
                                    Mob source = converted.get(i);
                                    Mob replacement = findOneAt(level, positions.get(i), pair.regular);
                                    helper.assertTrue(source.isRemoved() && !source.isDeadOrDying(),
                                            "reverse conversion must discard the previous Enemy incarnation: " + pair.path);
                                    helper.assertTrue(replacement != null && !(replacement instanceof Enemy)
                                                    && !replacement.getUUID().equals(source.getUUID())
                                                    && countAliveNear(level, positions.get(i)) == 1,
                                            "reverse conversion must restore one ordinary registered type: " + pair.path);
                                }
                                helper.succeed();
                            } finally {
                                VampirismConfig.SERVER.entityIMob.set(prior);
                            }
                        });
                    } catch (AssertionError | RuntimeException exception) {
                        VampirismConfig.SERVER.entityIMob.set(prior);
                        throw exception;
                    }
                });
            } catch (AssertionError | RuntimeException exception) {
                VampirismConfig.SERVER.entityIMob.set(prior);
                throw exception;
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_smart_dedicated", timeoutTicks = 180)
    public void dedicatedSmartAndNonOptedInEntitiesDoNotConvert(GameTestHelper helper) {
        Pair[] pairs = pairs();
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.setDayTime(18000L);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        VampirismConfig.Server.IMobOptions prior = VampirismConfig.SERVER.entityIMob.get();
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 5; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(floor.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        Mob smartHunter = ModEntities.HUNTER.create(level);
        Mob hunterMinion = ModEntities.HUNTER_MINION.create(level);
        Mob vampireMinion = ModEntities.VAMPIRE_MINION.create(level);
        VampireBaronEntity baron = ModEntities.VAMPIRE_BARON.create(level);
        helper.assertTrue(smartHunter != null && hunterMinion instanceof HunterMinionEntity
                        && vampireMinion != null && baron instanceof VampireBaronEntity,
                "negative controls must use the real registered faction mob types");
        smartHunter.setNoAi(true);
        hunterMinion.setNoAi(true);
        vampireMinion.setNoAi(true);
        baron.setNoAi(true);
        smartHunter.setPos(floor.getX() + 2.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        hunterMinion.setPos(floor.getX() + 5.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        vampireMinion.setPos(floor.getX() + 8.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        baron.setPos(floor.getX() + 11.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        // This negative control is not a spawn-level test; avoid the real join hook's unset-level rejection.
        baron.setEntityLevel(0);
        smartHunter.tickCount = hunterMinion.tickCount = vampireMinion.tickCount = baron.tickCount = 255;
        VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.SMART);
        // The Baron caches sun exposure; prime that production state after setting this fixture to night.
        boolean baronSunDamage = baron.isGettingSundamage(level, true);
        helper.assertTrue(!baronSunDamage, "the Baron negative control must start without cached sunlight damage");
        LOGGER.info("[RC1-IMOB-GAMETEST] Baron pre-insert uuid={} pos={} difficulty={} dayTime={} sunDamage={}",
                baron.getUUID(), baron.blockPosition(), level.getDifficulty(), level.getDayTime(), baronSunDamage);
        LOGGER.info("[RC1-IMOB-GAMETEST] serverType={} dedicatedServer={}",
                level.getServer().getClass().getName(), level.getServer().isDedicatedServer());
        helper.assertTrue(level.addFreshEntity(smartHunter) && level.addFreshEntity(hunterMinion)
                        && level.addFreshEntity(vampireMinion) && level.addFreshEntity(baron),
                "all negative-control entities must enter the live server level");
        helper.runAfterDelay(2, () -> {
            try {
                LOGGER.info("[RC1-IMOB-GAMETEST] Baron post-tick uuid={} removed={} reason={} alive={} health={}/{} type={} tick={} difficulty={} dayTime={} sunDamage={}",
                        baron.getUUID(), baron.isRemoved(), baron.getRemovalReason(), baron.isAlive(),
                        baron.getHealth(), baron.getMaxHealth(), baron.getType(), baron.tickCount,
                        level.getDifficulty(), level.getDayTime(), baron.isGettingSundamage(level, true));
                helper.assertTrue(!smartHunter.isRemoved() && smartHunter.getType() == ModEntities.HUNTER,
                        "SMART must fall back to NEVER on the actual dedicated GameTest server");
                helper.assertTrue(!hunterMinion.isRemoved() && hunterMinion.getType() == ModEntities.HUNTER_MINION
                                && !vampireMinion.isRemoved() && vampireMinion.getType() == ModEntities.VAMPIRE_MINION,
                        "both minion classes must explicitly remain outside IMob conversion");
                helper.assertTrue(!baron.isRemoved() && baron.getType() == ModEntities.VAMPIRE_BARON,
                        "Baron must remain outside the supported IMob pairs; removed=" + baron.isRemoved()
                                + ", type=" + baron.getType() + ", alive=" + baron.isAlive()
                                + ", difficulty=" + level.getDifficulty() + ", dayTime=" + level.getDayTime()
                                + ", sunDamage=" + baron.isGettingSundamage(level, true));
                helper.succeed();
            } finally {
                VampirismConfig.SERVER.entityIMob.set(prior);
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_legacy_pair", timeoutTicks = 180)
    public void existingConvertedCreatureImobPairStillUsesTheSameProductionTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        VampirismConfig.Server.IMobOptions prior = VampirismConfig.SERVER.entityIMob.get();
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        Cow original = EntityType.COW.create(level);
        helper.assertTrue(original != null, "source cow control must use the vanilla registered EntityType");
        Mob source = (Mob) new DefaultConvertingHandler<Cow>(null, null).createFrom(original);
        helper.assertTrue(source != null && source.getType() == ModEntities.CONVERTED_CREATURE,
                "the production default conversion handler must create the legacy generic converted type");
        source.setNoAi(true);
        source.setPos(floor.getX() + 6.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        source.tickCount = 255;
        VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.ALWAYS_IMOB);
        helper.assertTrue(level.addFreshEntity(source), "legacy generic converted creature must load normally");
        helper.runAfterDelay(2, () -> {
            try {
                Mob imob = findOneAt(level, source.position(), ModEntities.CONVERTED_CREATURE_IMOB);
                helper.assertTrue(source.isRemoved() && imob instanceof Enemy && countAliveNear(level, source.position()) == 1,
                        "legacy generic type must convert to its existing Enemy pair without duplicates");
                imob.tickCount = 255;
                VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.NEVER_IMOB);
                helper.runAfterDelay(2, () -> {
                    try {
                        Mob ordinary = findOneAt(level, source.position(), ModEntities.CONVERTED_CREATURE);
                        helper.assertTrue(imob.isRemoved() && ordinary != null && !(ordinary instanceof Enemy)
                                        && countAliveNear(level, source.position()) == 1,
                                "the existing IMob pair must also convert back through production tick");
                        helper.succeed();
                    } finally {
                        VampirismConfig.SERVER.entityIMob.set(prior);
                    }
                });
            } catch (AssertionError | RuntimeException exception) {
                VampirismConfig.SERVER.entityIMob.set(prior);
                throw exception;
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_imob_failure", timeoutTicks = 180)
    public void rejectedReplacementCreationOrInsertionRetainsTheOriginal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        VampirismConfig.Server.IMobOptions prior = VampirismConfig.SERVER.entityIMob.get();
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        Mob createFailure = new CreateRejectedHunter(ModEntities.HUNTER, level);
        Mob insertFailure = new InsertRejectedHunter(ModEntities.HUNTER, level);
        createFailure.setNoAi(true);
        insertFailure.setNoAi(true);
        createFailure.setPos(floor.getX() + 4.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        insertFailure.setPos(floor.getX() + 9.5D, floor.getY() + 1.0D, floor.getZ() + 2.5D);
        createFailure.tickCount = insertFailure.tickCount = 255;
        VampirismConfig.SERVER.entityIMob.set(VampirismConfig.Server.IMobOptions.ALWAYS_IMOB);
        helper.assertTrue(level.addFreshEntity(createFailure) && level.addFreshEntity(insertFailure),
                "failure-injection source entities must be accepted by production entity storage");
        helper.runAfterDelay(2, () -> {
            try {
                helper.assertTrue(!createFailure.isRemoved() && createFailure.isAlive()
                                && countAliveNear(level, createFailure.position()) == 1,
                        "a failed replacement factory must leave only the original alive");
                helper.assertTrue(!insertFailure.isRemoved() && insertFailure.isAlive()
                                && countAliveNear(level, insertFailure.position()) == 1,
                        "a rejected replacement insertion must retire the candidate and retain the original");
                helper.succeed();
            } finally {
                VampirismConfig.SERVER.entityIMob.set(prior);
            }
        });
    }

    private static ItemStack namedArmor(String name) {
        ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
        stack.setHoverName(Component.literal("gear " + name));
        return stack;
    }

    private static Mob findOneAt(ServerLevel level, Vec3 position, EntityType<? extends Mob> type) {
        AABB box = AABB.ofSize(position, 2.0D, 4.0D, 2.0D);
        List<Mob> matches = level.getEntitiesOfClass(Mob.class, box,
                entity -> entity.isAlive() && entity.getType() == type);
        return matches.size() == 1 ? matches.get(0) : null;
    }

    private static int countAliveNear(ServerLevel level, Vec3 position) {
        return level.getEntitiesOfClass(Mob.class, AABB.ofSize(position, 2.0D, 4.0D, 2.0D), Entity::isAlive).size();
    }

    private static NaturalSpawner.SpawnState createState(ServerLevel level, Iterable<Entity> entities) {
        NaturalSpawner.ChunkGetter chunkGetter = (packedPosition, consumer) -> {
            ChunkPos pos = new ChunkPos(packedPosition);
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                consumer.accept(chunk);
            }
        };
        return NaturalSpawner.createState(289, entities, chunkGetter,
                new LocalMobCapCalculator(level.getChunkSource().chunkMap));
    }

    private static Pair[] pairs() {
        return new Pair[]{
                new Pair("vampire", ModEntities.VAMPIRE, ModEntities.VAMPIRE_IMOB, VReference.VAMPIRE_CREATURE_TYPE,
                        ModTags.Entities.VAMPIRE),
                new Pair("advanced_vampire", ModEntities.ADVANCED_VAMPIRE, ModEntities.ADVANCED_VAMPIRE_IMOB,
                        VReference.VAMPIRE_CREATURE_TYPE, ModTags.Entities.ADVANCED_VAMPIRE),
                new Pair("hunter", ModEntities.HUNTER, ModEntities.HUNTER_IMOB, VReference.HUNTER_CREATURE_TYPE,
                        ModTags.Entities.HUNTER),
                new Pair("advanced_hunter", ModEntities.ADVANCED_HUNTER, ModEntities.ADVANCED_HUNTER_IMOB,
                        VReference.HUNTER_CREATURE_TYPE, ModTags.Entities.ADVANCED_HUNTER)
        };
    }

    private record Pair(String path, EntityType<? extends Mob> regular, EntityType<? extends Mob> imob,
                        MobCategory category, net.minecraft.tags.TagKey<EntityType<?>> factionTag) {
    }

    private static final class CreateRejectedHunter extends BasicHunterEntity {
        private CreateRejectedHunter(EntityType<? extends BasicHunterEntity> type, ServerLevel level) {
            super(type, level);
        }

        @Override
        protected Entity createImobReplacement(@NotNull EntityType<?> type, @NotNull ServerLevel level) {
            return null;
        }
    }

    private static final class InsertRejectedHunter extends BasicHunterEntity {
        private InsertRejectedHunter(EntityType<? extends BasicHunterEntity> type, ServerLevel level) {
            super(type, level);
        }

        @Override
        protected boolean addImobReplacement(@NotNull ServerLevel level, @NotNull Entity replacement) {
            return false;
        }
    }
}
