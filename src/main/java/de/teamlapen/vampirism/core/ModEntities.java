package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.entity.BlindingBatEntity;
import de.teamlapen.vampirism.entity.AreaParticleCloudEntity;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import de.teamlapen.vampirism.entity.GhostEntity;
import de.teamlapen.vampirism.entity.RemainsDefenderEntity;
import de.teamlapen.vampirism.entity.SoulOrbEntity;
import de.teamlapen.vampirism.entity.ThrowableItemEntity;
import de.teamlapen.vampirism.entity.VulnerableRemainsDummyEntity;
import de.teamlapen.vampirism.entity.VampirismBoatEntity;
import de.teamlapen.vampirism.entity.VampirismChestBoatEntity;
import de.teamlapen.vampirism.entity.VampirismEntitySpawnRestrictions;
import de.teamlapen.vampirism.entity.converted.ConvertedCowEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedDonkeyEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedFoxEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedGoatEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedHorseEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedMuleEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedSheepEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedVillagerEntity;
import de.teamlapen.vampirism.entity.hunter.AggressiveVillagerEntity;
import de.teamlapen.vampirism.entity.hunter.AdvancedHunterEntity;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.hunter.HunterBaseEntity;
import de.teamlapen.vampirism.entity.hunter.HunterTaskMasterEntity;
import de.teamlapen.vampirism.entity.hunter.DummyHunterTrainerEntity;
import de.teamlapen.vampirism.entity.hunter.HunterTrainerEntity;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.vampire.AdvancedVampireEntity;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.entity.vampire.DummyBittenAnimalEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.entity.vampire.VampireTaskMasterEntity;
import de.teamlapen.vampirism.sit.SitEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.levelgen.Heightmap;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ModEntities {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean RENDER_DEBUG = Boolean.getBoolean("vampirism.renderDebug");

    public static EntityType<BlindingBatEntity> BLINDING_BAT;
    public static EntityType<DarkBloodProjectileEntity> DARK_BLOOD_PROJECTILE;
    public static EntityType<BasicVampireEntity> VAMPIRE;
    public static EntityType<BasicVampireEntity.IMob> VAMPIRE_IMOB;
    public static EntityType<AdvancedVampireEntity> ADVANCED_VAMPIRE;
    public static EntityType<AdvancedVampireEntity.IMob> ADVANCED_VAMPIRE_IMOB;
    public static EntityType<VampireBaronEntity> VAMPIRE_BARON;
    public static EntityType<BasicHunterEntity> HUNTER;
    public static EntityType<BasicHunterEntity.IMob> HUNTER_IMOB;
    public static EntityType<AdvancedHunterEntity> ADVANCED_HUNTER;
    public static EntityType<AdvancedHunterEntity.IMob> ADVANCED_HUNTER_IMOB;
    public static EntityType<HunterMinionEntity> HUNTER_MINION;
    public static EntityType<HunterTrainerEntity> HUNTER_TRAINER;
    public static EntityType<DummyHunterTrainerEntity> HUNTER_TRAINER_DUMMY;
    public static EntityType<SitEntity> SIT;
    public static EntityType<AreaParticleCloudEntity> PARTICLE_CLOUD;
    public static EntityType<HunterTaskMasterEntity> TASK_MASTER_HUNTER;
    public static EntityType<VampireTaskMasterEntity> TASK_MASTER_VAMPIRE;
    public static EntityType<AggressiveVillagerEntity> VILLAGER_ANGRY;
    public static EntityType<ConvertedCreatureEntity<?>> CONVERTED_CREATURE;
    public static EntityType<ConvertedCreatureEntity.IMob<?>> CONVERTED_CREATURE_IMOB;
    public static EntityType<ConvertedCowEntity> CONVERTED_COW;
    public static EntityType<ConvertedSheepEntity> CONVERTED_SHEEP;
    public static EntityType<ConvertedHorseEntity> CONVERTED_HORSE;
    public static EntityType<ConvertedDonkeyEntity> CONVERTED_DONKEY;
    public static EntityType<ConvertedMuleEntity> CONVERTED_MULE;
    public static EntityType<ConvertedFoxEntity> CONVERTED_FOX;
    public static EntityType<ConvertedGoatEntity> CONVERTED_GOAT;
    public static EntityType<ConvertedVillagerEntity> VILLAGER_CONVERTED;
    public static EntityType<DummyBittenAnimalEntity> DUMMY_CREATURE;
    public static EntityType<CrossbowArrowEntity> CROSSBOW_ARROW;
    public static EntityType<SoulOrbEntity> SOUL_ORB;
    public static EntityType<ThrowableItemEntity> THROWABLE_ITEM;
    public static EntityType<VampirismBoatEntity> BOAT;
    public static EntityType<VampirismChestBoatEntity> CHEST_BOAT;
    public static EntityType<VampireMinionEntity> VAMPIRE_MINION;
    public static EntityType<VulnerableRemainsDummyEntity> VULNERABLE_REMAINS_DUMMY;
    public static EntityType<GhostEntity> GHOST;
    public static EntityType<RemainsDefenderEntity> REMAINS_DEFENDER;

    private ModEntities() {
    }

    public static void register() {
        BLINDING_BAT = register("blinding_bat",
                FabricEntityTypeBuilder.create(MobCategory.AMBIENT, BlindingBatEntity::new)
                        .dimensions(EntityDimensions.scalable(0.5F, 0.9F))
                        .trackable(80, 3)
                        .build());

        DARK_BLOOD_PROJECTILE = register("dark_blood_projectile",
                FabricEntityTypeBuilder.<DarkBloodProjectileEntity>create(MobCategory.MISC,
                                (entityType, level) -> new DarkBloodProjectileEntity((EntityType<? extends DarkBloodProjectileEntity>) entityType, level))
                        .dimensions(EntityDimensions.scalable(0.6F, 0.6F))
                        .trackable(8, 1, true)
                        .fireImmune()
                        .build());

        VAMPIRE = register("vampire",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, BasicVampireEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        VAMPIRE_IMOB = register("vampire_imob",
                FabricEntityTypeBuilder.<BasicVampireEntity.IMob>create(VReference.VAMPIRE_CREATURE_TYPE, BasicVampireEntity.IMob::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .disableSummon()
                        .build());

        GHOST = register("ghost",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, GhostEntity::new)
                        .dimensions(EntityDimensions.fixed(0.35F, 0.5F))
                        .trackable(80, 1)
                        .fireImmune()
                        .build());

        REMAINS_DEFENDER = register("remains_defender",
                FabricEntityTypeBuilder.create(MobCategory.MISC, RemainsDefenderEntity::new)
                        .dimensions(EntityDimensions.fixed(0.3F, 0.3F))
                        .trackable(10, 20)
                        .build());

        ADVANCED_VAMPIRE = register("advanced_vampire",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, AdvancedVampireEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        ADVANCED_VAMPIRE_IMOB = register("advanced_vampire_imob",
                FabricEntityTypeBuilder.<AdvancedVampireEntity.IMob>create(VReference.VAMPIRE_CREATURE_TYPE, AdvancedVampireEntity.IMob::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .disableSummon()
                        .build());

        VAMPIRE_BARON = register("vampire_baron",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, VampireBaronEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        HUNTER = register("hunter",
                FabricEntityTypeBuilder.create(VReference.HUNTER_CREATURE_TYPE, BasicHunterEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        HUNTER_IMOB = register("hunter_imob",
                FabricEntityTypeBuilder.<BasicHunterEntity.IMob>create(VReference.HUNTER_CREATURE_TYPE, BasicHunterEntity.IMob::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .disableSummon()
                        .build());

        ADVANCED_HUNTER = register("advanced_hunter",
                FabricEntityTypeBuilder.create(VReference.HUNTER_CREATURE_TYPE, AdvancedHunterEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        ADVANCED_HUNTER_IMOB = register("advanced_hunter_imob",
                FabricEntityTypeBuilder.<AdvancedHunterEntity.IMob>create(VReference.HUNTER_CREATURE_TYPE, AdvancedHunterEntity.IMob::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .disableSummon()
                        .build());

        HUNTER_MINION = register("hunter_minion",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, HunterMinionEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        HUNTER_TRAINER = register("hunter_trainer",
                FabricEntityTypeBuilder.create(VReference.HUNTER_CREATURE_TYPE, HunterTrainerEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        HUNTER_TRAINER_DUMMY = register("hunter_trainer_dummy",
                FabricEntityTypeBuilder.create(MobCategory.MISC, DummyHunterTrainerEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackRangeChunks(80)
                        .trackedUpdateRate(1)
                        .build());

        SIT = register("dummy_sit_entity",
                FabricEntityTypeBuilder.create(MobCategory.MISC, SitEntity::new)
                        .dimensions(EntityDimensions.fixed(0.0001F, 0.0001F))
                        .trackRangeChunks(80)
                        .trackedUpdateRate(1)
                        .disableSummon()
                        .build());

        PARTICLE_CLOUD = register("particle_cloud",
                FabricEntityTypeBuilder.create(MobCategory.MISC, AreaParticleCloudEntity::new)
                        .dimensions(EntityDimensions.scalable(6.0F, 0.5F))
                        .trackRangeChunks(80)
                        .trackedUpdateRate(1)
                        .fireImmune()
                        .disableSummon()
                        .build());

        TASK_MASTER_HUNTER = register("task_master_hunter",
                FabricEntityTypeBuilder.create(VReference.HUNTER_CREATURE_TYPE, HunterTaskMasterEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        TASK_MASTER_VAMPIRE = register("task_master_vampire",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, VampireTaskMasterEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        VAMPIRE_MINION = register("vampire_minion",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, VampireMinionEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        VILLAGER_ANGRY = register("villager_angry",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, AggressiveVillagerEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        CONVERTED_CREATURE = register("converted_creature",
                FabricEntityTypeBuilder.<ConvertedCreatureEntity<?>>create(MobCategory.CREATURE, ConvertedCreatureEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        CONVERTED_CREATURE_IMOB = register("converted_creature_imob",
                FabricEntityTypeBuilder.<ConvertedCreatureEntity.IMob<?>>create(MobCategory.CREATURE, ConvertedCreatureEntity.IMob::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        CONVERTED_COW = register("converted_cow",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedCowEntity::new)
                        .dimensions(EntityDimensions.scalable(0.9F, 1.4F))
                        .trackable(80, 3)
                        .build());

        CONVERTED_SHEEP = register("converted_sheep",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedSheepEntity::new)
                        .dimensions(EntityDimensions.scalable(0.9F, 1.3F))
                        .trackable(80, 3)
                        .build());

        CONVERTED_HORSE = register("converted_horse",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedHorseEntity::new)
                        .dimensions(EntityDimensions.scalable(1.3964844F, 1.6F))
                        .trackable(80, 1, true)
                        .build());

        CONVERTED_DONKEY = register("converted_donkey",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedDonkeyEntity::new)
                        .dimensions(EntityDimensions.scalable(1.3964844F, 1.5F))
                        .trackable(80, 1, true)
                        .build());

        CONVERTED_MULE = register("converted_mule",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedMuleEntity::new)
                        .dimensions(EntityDimensions.scalable(1.3964844F, 1.5F))
                        .trackable(80, 1, true)
                        .build());

        CONVERTED_FOX = register("converted_fox",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedFoxEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 0.7F))
                        .trackable(80, 1, true)
                        .build());

        CONVERTED_GOAT = register("converted_goat",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, ConvertedGoatEntity::new)
                        .dimensions(EntityDimensions.scalable(0.9F, 1.3F))
                        .trackable(80, 1, true)
                        .build());

        VILLAGER_CONVERTED = register("villager_converted",
                FabricEntityTypeBuilder.create(VReference.VAMPIRE_CREATURE_TYPE, ConvertedVillagerEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        DUMMY_CREATURE = register("dummy_creature",
                FabricEntityTypeBuilder.create(MobCategory.CREATURE, DummyBittenAnimalEntity::new)
                        .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                        .trackable(80, 3)
                        .build());

        CROSSBOW_ARROW = register("crossbow_arrow",
                FabricEntityTypeBuilder.<CrossbowArrowEntity>create(MobCategory.MISC, CrossbowArrowEntity::new)
                        .dimensions(EntityDimensions.fixed(0.5F, 0.5F))
                        .trackRangeChunks(4) // vanilla arrow tracking distance; trackable(...) takes blocks
                        .trackedUpdateRate(20)
                        .forceTrackedVelocityUpdates(true)
                        .build());

        SOUL_ORB = register("soul_orb",
                FabricEntityTypeBuilder.<SoulOrbEntity>create(MobCategory.MISC, SoulOrbEntity::new)
                        .dimensions(EntityDimensions.fixed(0.25F, 0.25F))
                        .trackable(5, 3, true)
                        .fireImmune()
                        .build());

        THROWABLE_ITEM = register("throwable_item",
                FabricEntityTypeBuilder.<ThrowableItemEntity>create(MobCategory.MISC, ThrowableItemEntity::new)
                        .dimensions(EntityDimensions.fixed(0.25F, 0.25F))
                        .trackable(4, 20, true)
                        .build());

        VULNERABLE_REMAINS_DUMMY = register("vulnerable_remains_dummy",
                FabricEntityTypeBuilder.create(MobCategory.MISC, VulnerableRemainsDummyEntity::new)
                        .dimensions(EntityDimensions.fixed(1.02F, 1.02F))
                        .trackable(10, 20)
                        .build());

        BOAT = register("boat",
                FabricEntityTypeBuilder.<VampirismBoatEntity>create(MobCategory.MISC, VampirismBoatEntity::new)
                        .dimensions(EntityDimensions.fixed(1.375F, 0.5625F))
                        .trackable(10, 3, true)
                        .build());

        CHEST_BOAT = register("chest_boat",
                FabricEntityTypeBuilder.<VampirismChestBoatEntity>create(MobCategory.MISC, VampirismChestBoatEntity::new)
                        .dimensions(EntityDimensions.fixed(1.375F, 0.5625F))
                        .trackable(10, 3, true)
                        .build());

        FabricDefaultAttributeRegistry.register(BLINDING_BAT, Bat.createAttributes());
        FabricDefaultAttributeRegistry.register(VAMPIRE, BasicVampireEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(VAMPIRE_IMOB, BasicVampireEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(GHOST, GhostEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(REMAINS_DEFENDER, RemainsDefenderEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ADVANCED_VAMPIRE, AdvancedVampireEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(ADVANCED_VAMPIRE_IMOB, AdvancedVampireEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(VAMPIRE_BARON, VampireBaronEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(HUNTER, BasicHunterEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(HUNTER_IMOB, BasicHunterEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(ADVANCED_HUNTER, AdvancedHunterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ADVANCED_HUNTER_IMOB, AdvancedHunterEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(HUNTER_MINION, HunterMinionEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(HUNTER_TRAINER, HunterTrainerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(HUNTER_TRAINER_DUMMY, HunterTrainerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TASK_MASTER_HUNTER, HunterTaskMasterEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(TASK_MASTER_VAMPIRE, VampireTaskMasterEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(VILLAGER_ANGRY, AggressiveVillagerEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(CONVERTED_CREATURE, ConvertedCreatureEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CONVERTED_CREATURE_IMOB, ConvertedCreatureEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CONVERTED_COW, ConvertedCowEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CONVERTED_SHEEP, ConvertedSheepEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CONVERTED_HORSE, ConvertedHorseEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(CONVERTED_DONKEY, ConvertedDonkeyEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(CONVERTED_MULE, ConvertedMuleEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(CONVERTED_FOX, ConvertedFoxEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CONVERTED_GOAT, ConvertedGoatEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(VILLAGER_CONVERTED, ConvertedVillagerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DUMMY_CREATURE, DummyBittenAnimalEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(VAMPIRE_MINION, VampireMinionEntity.getAttributeBuilder());
        FabricDefaultAttributeRegistry.register(VULNERABLE_REMAINS_DUMMY, VulnerableRemainsDummyEntity.createAttributes());

        SpawnPlacements.register(VAMPIRE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, VampirismEntitySpawnRestrictions::canVampireSpawn);
        SpawnPlacements.register(BLINDING_BAT, SpawnPlacements.Type.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlindingBatEntity::spawnPredicate);
        SpawnPlacements.register(ADVANCED_VAMPIRE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, VampirismEntitySpawnRestrictions::canVampireSpawn);
        SpawnPlacements.register(VAMPIRE_BARON, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, VampirismEntitySpawnRestrictions::canVampireBaronSpawn);
        SpawnPlacements.register(HUNTER, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, HunterBaseEntity::spawnPredicateHunter);
        SpawnPlacements.register(ADVANCED_HUNTER, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, HunterBaseEntity::spawnPredicateHunter);
        SpawnPlacements.register(VILLAGER_ANGRY, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules);
        SpawnPlacements.register(DUMMY_CREATURE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, DummyBittenAnimalEntity::spawnPredicate);
        SpawnPlacements.register(CONVERTED_CREATURE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedCreatureEntity::spawnPredicate);
        SpawnPlacements.register(CONVERTED_CREATURE_IMOB, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedCreatureEntity::spawnPredicate);
        SpawnPlacements.register(CONVERTED_COW, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedCowEntity::checkConvertedCowSpawnRules);
        SpawnPlacements.register(CONVERTED_SHEEP, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedSheepEntity::checkConvertedSheepSpawnRules);
        SpawnPlacements.register(CONVERTED_HORSE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedHorseEntity::checkConvertedHorseSpawnRules);
        SpawnPlacements.register(CONVERTED_DONKEY, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedDonkeyEntity::checkConvertedDonkeySpawnRules);
        SpawnPlacements.register(CONVERTED_MULE, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedMuleEntity::checkConvertedMuleSpawnRules);
        SpawnPlacements.register(CONVERTED_FOX, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedFoxEntity::checkConvertedFoxSpawnRules);
        SpawnPlacements.register(CONVERTED_GOAT, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ConvertedGoatEntity::checkConvertedGoatSpawnRules);
        SpawnPlacements.register(VILLAGER_CONVERTED, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules);
        if (RENDER_DEBUG) {
            logRenderAudit(VAMPIRE);
            logRenderAudit(ADVANCED_VAMPIRE);
            logRenderAudit(HUNTER);
            logRenderAudit(HUNTER_MINION);
            logRenderAudit(VAMPIRE_MINION);
            logRenderAudit(CONVERTED_CREATURE);
            logRenderAudit(CONVERTED_CREATURE_IMOB);
            logRenderAudit(CONVERTED_COW);
            logRenderAudit(CONVERTED_SHEEP);
            logRenderAudit(CONVERTED_HORSE);
            logRenderAudit(CONVERTED_DONKEY);
            logRenderAudit(CONVERTED_MULE);
            logRenderAudit(CONVERTED_FOX);
            logRenderAudit(CONVERTED_GOAT);
            logRenderAudit(VILLAGER_CONVERTED);
        }
    }

    private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, id(path), type);
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }

    private static void logRenderAudit(EntityType<?> type) {
        LOGGER.info("[VAMPIRISM RENDER DEBUG] entity_render_audit entity={} trackingRange={} dimensions={} renderer=<client_registered>",
                BuiltInRegistries.ENTITY_TYPE.getKey(type),
                type.clientTrackingRange(),
                type.getDimensions());
    }
}
