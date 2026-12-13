package de.teamlapen.vampirism.world.gen;

import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModFeatures;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.world.gen.feature.VampireDungeonFeature;
import de.teamlapen.vampirism.world.gen.structure.vampirehut.VampireHutStructure;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/** Focused live-registry and production-feature checks for restored vampire worldgen. */
public final class WorldgenParityGameTest {
    private static final ResourceLocation HUT = new ResourceLocation("vampirism:vampire_hut");
    private static final ResourceLocation CRYPT = new ResourceLocation("vampirism:crypt");
    private static final ResourceLocation DUNGEON = new ResourceLocation("vampirism:vampire_dungeon");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_worldgen_registry", timeoutTicks = 120)
    public void vampireHutAndCryptResolveFromLiveRegistries(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().getServer().registryAccess();
        Registry<Structure> structures = access.registryOrThrow(Registries.STRUCTURE);
        Registry<StructureSet> sets = access.registryOrThrow(Registries.STRUCTURE_SET);
        Registry<StructureTemplatePool> pools = access.registryOrThrow(Registries.TEMPLATE_POOL);
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);

        Structure hut = structures.get(HUT);
        Structure crypt = structures.get(CRYPT);
        StructureSet hutSet = sets.get(HUT);
        StructureSet cryptSet = sets.get(CRYPT);
        RandomSpreadStructurePlacement hutPlacement = hutSet == null ? null
                : hutSet.placement() instanceof RandomSpreadStructurePlacement spread ? spread : null;
        RandomSpreadStructurePlacement cryptPlacement = cryptSet == null ? null
                : cryptSet.placement() instanceof RandomSpreadStructurePlacement spread ? spread : null;

        boolean passed = hut instanceof VampireHutStructure
                && hut.type() == de.teamlapen.vampirism.core.ModStructures.VAMPIRE_HUT_TYPE
                && crypt instanceof JigsawStructure
                && hutSet != null && hutSet.structures().size() == 1
                && cryptSet != null && cryptSet.structures().size() == 1
                && hutPlacement != null && hutPlacement.spacing() == 32 && hutPlacement.separation() == 10
                && cryptPlacement != null && cryptPlacement.spacing() == 32 && cryptPlacement.separation() == 8;

        List<String> cryptPools = List.of("church", "end", "stairs1", "stairs2", "stairs_base", "structures");
        for (String pool : cryptPools) {
            passed &= pools.get(new ResourceLocation("vampirism:crypt/" + pool)) != null;
        }
        for (String template : List.of(
                "vampirism:vampire_hut",
                "vampirism:crypt/church",
                "vampirism:crypt/stairs1",
                "vampirism:crypt/stairs2",
                "vampirism:crypt/stairs_base",
                "vampirism:crypt/corridor/corner_1",
                "vampirism:crypt/corridor/cross_1",
                "vampirism:crypt/corridor/cross_2",
                "vampirism:crypt/corridor/end",
                "vampirism:crypt/corridor/room_1",
                "vampirism:crypt/corridor/room_2",
                "vampirism:crypt/corridor/room_3",
                "vampirism:crypt/corridor/room_4",
                "vampirism:crypt/corridor/stairs_1",
                "vampirism:crypt/corridor/straight_1",
                "vampirism:crypt/corridor/straight_2")) {
            passed &= helper.getLevel().getServer().getStructureManager().get(new ResourceLocation(template)).isPresent();
        }

        Holder.Reference<Biome> vampireForest = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME,
                new ResourceLocation("vampirism:vampire_forest")));
        passed &= vampireForest.is(ModTags.Biomes.HasStructure.VAMPIRE_HUT)
                && vampireForest.is(ModTags.Biomes.HasStructure.CRYPT);

        helper.assertTrue(passed,
                "Vampire Hut/Crypt live registries or source template closure mismatch; hut=" + hut
                        + ", crypt=" + crypt + ", hutSet=" + hutSet + ", cryptSet=" + cryptSet
                        + ", hutSpread=" + hutPlacement + ", cryptSpread=" + cryptPlacement
                        + ", missingPools=" + cryptPools.stream().filter(pool -> pools.get(new ResourceLocation("vampirism:crypt/" + pool)) == null).toList());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_worldgen_registry", timeoutTicks = 120)
    public void vampireDungeonFeatureIsRegisteredInOverworldUndergroundStage(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().getServer().registryAccess();
        Registry<ConfiguredFeature<?, ?>> configuredFeatures = access.registryOrThrow(Registries.CONFIGURED_FEATURE);
        Registry<PlacedFeature> placedFeatures = access.registryOrThrow(Registries.PLACED_FEATURE);
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);

        ConfiguredFeature<?, ?> configured = configuredFeatures.get(DUNGEON);
        PlacedFeature placed = placedFeatures.get(DUNGEON);
        boolean passed = net.minecraft.core.registries.BuiltInRegistries.FEATURE.get(DUNGEON) instanceof VampireDungeonFeature
                && configured != null && configured.feature() instanceof VampireDungeonFeature
                && placed != null;

        Holder.Reference<Biome> plains = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME,
                new ResourceLocation("minecraft:plains")));
        Holder.Reference<Biome> nether = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME,
                new ResourceLocation("minecraft:crimson_forest")));
        List<Holder<PlacedFeature>> underground = plains.value().getGenerationSettings().features()
                .get(GenerationStep.Decoration.UNDERGROUND_STRUCTURES.ordinal()).stream().toList();
        passed &= plains.is(ModTags.Biomes.HasStructure.VAMPIRE_DUNGEON)
                && !nether.is(ModTags.Biomes.HasStructure.VAMPIRE_DUNGEON)
                && placed != null && underground.stream().anyMatch(holder -> holder.value() == placed);

        helper.assertTrue(passed,
                "Vampire Dungeon feature/placement registration mismatch; feature="
                        + net.minecraft.core.registries.BuiltInRegistries.FEATURE.getKey(
                                net.minecraft.core.registries.BuiltInRegistries.FEATURE.get(DUNGEON))
                        + ", configured=" + configured + ", placed=" + placed
                        + ", plainsUndergroundHasFeature=" + (placed != null && underground.stream().anyMatch(holder -> holder.value() == placed)));
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_worldgen_registry", timeoutTicks = 120)
    public void vampireHutForgeBloodContainersLoadAndPersistTemplateFluid(GameTestHelper helper) {
        StructureTemplate template = helper.getLevel().getServer().getStructureManager()
                .get(HUT).orElse(null);
        List<StructureTemplate.StructureBlockInfo> entries = template == null ? List.of()
                : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), ModBlocks.BLOOD_CONTAINER);
        List<String> observations = new java.util.ArrayList<>();
        boolean passed = entries.size() == 2;

        for (StructureTemplate.StructureBlockInfo entry : entries) {
            CompoundTag templateNbt = entry.nbt();
            BlockEntity loaded = templateNbt == null ? null
                    : ModBlockEntities.BLOOD_CONTAINER.create(entry.pos(), entry.state());
            boolean firstLoadMatches = loaded instanceof BloodContainerBlockEntity blood
                    && blood.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD))
                    && blood.getBloodAmount() == BloodContainerBlockEntity.CAPACITY;
            if (loaded instanceof BloodContainerBlockEntity blood && templateNbt != null) {
                blood.load(templateNbt.copy());
                firstLoadMatches = blood.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD))
                        && blood.getBloodAmount() == BloodContainerBlockEntity.CAPACITY;
                blood.load(templateNbt.copy());
                boolean repeatedLoadStable = blood.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD))
                        && blood.getBloodAmount() == BloodContainerBlockEntity.CAPACITY;

                CompoundTag saved = blood.saveWithoutMetadata();
                BlockEntity reloaded = ModBlockEntities.BLOOD_CONTAINER.create(entry.pos(), entry.state());
                if (reloaded != null) {
                    reloaded.load(saved.copy());
                }
                boolean roundTripStable = reloaded instanceof BloodContainerBlockEntity restored
                        && restored.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD))
                        && restored.getBloodAmount() == BloodContainerBlockEntity.CAPACITY
                        && saved.contains("fluid_storage", Tag.TAG_COMPOUND);
                passed &= repeatedLoadStable && roundTripStable;
                observations.add(entry.pos() + " template=" + templateNbt + " loaded="
                        + blood.getStoredFluidVariant() + "/" + blood.getBloodAmount()
                        + " repeated=" + repeatedLoadStable + " roundTrip=" + roundTripStable);
            } else {
                observations.add(entry.pos() + " template=" + templateNbt + " registeredBlockEntity=" + loaded);
            }
            passed &= firstLoadMatches;
        }

        // The same root Forge tank format must preserve impure blood identity and
        // clamp amounts to the registered container capacity.
        CompoundTag impureForgeTank = new CompoundTag();
        impureForgeTank.putString("FluidName", "vampirism:impure_blood");
        impureForgeTank.putInt("Amount", 900);
        BloodContainerBlockEntity impure = ModBlockEntities.BLOOD_CONTAINER.create(
                BlockPos.ZERO, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        impure.load(impureForgeTank);
        boolean impurePreserved = impure.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.IMPURE_BLOOD))
                && impure.getBloodAmount() == 900;

        CompoundTag oversizedForgeTank = new CompoundTag();
        oversizedForgeTank.putString("FluidName", "vampirism:blood");
        oversizedForgeTank.putInt("Amount", BloodContainerBlockEntity.CAPACITY + 1);
        BloodContainerBlockEntity oversized = ModBlockEntities.BLOOD_CONTAINER.create(
                BlockPos.ZERO, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        oversized.load(oversizedForgeTank);
        boolean amountClamped = oversized.getStoredFluidVariant().equals(FluidVariant.of(ModFluids.BLOOD))
                && oversized.getBloodAmount() == BloodContainerBlockEntity.CAPACITY;

        CompoundTag unsupportedForgeTank = new CompoundTag();
        unsupportedForgeTank.putString("FluidName", "minecraft:water");
        unsupportedForgeTank.putInt("Amount", 900);
        BloodContainerBlockEntity unsupported = ModBlockEntities.BLOOD_CONTAINER.create(
                BlockPos.ZERO, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        unsupported.load(unsupportedForgeTank);
        boolean unsupportedRejected = unsupported.getStoredFluidVariant().isBlank()
                && unsupported.getBloodAmount() == 0;

        BloodContainerBlockEntity fabricFormatSource = ModBlockEntities.BLOOD_CONTAINER.create(
                BlockPos.ZERO, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        fabricFormatSource.setStoredFluid(FluidVariant.of(ModFluids.BLOOD), 1_800);
        CompoundTag fabricFormatWithConflictingRoot = fabricFormatSource.saveWithoutMetadata();
        fabricFormatWithConflictingRoot.putString("FluidName", "vampirism:impure_blood");
        fabricFormatWithConflictingRoot.putInt("Amount", 900);
        BloodContainerBlockEntity fabricFormatReloaded = ModBlockEntities.BLOOD_CONTAINER.create(
                BlockPos.ZERO, ModBlocks.BLOOD_CONTAINER.defaultBlockState());
        fabricFormatReloaded.load(fabricFormatWithConflictingRoot);
        boolean fabricFormatTakesPrecedence = fabricFormatReloaded.getStoredFluidVariant()
                .equals(FluidVariant.of(ModFluids.BLOOD)) && fabricFormatReloaded.getBloodAmount() == 1_800;

        helper.assertTrue(passed && impurePreserved && amountClamped && unsupportedRejected
                        && fabricFormatTakesPrecedence,
                "Vampire Hut Forge tank import mismatch; entries=" + entries.size() + ", observations=" + observations
                        + ", impure=" + impure.getStoredFluidVariant() + "/" + impure.getBloodAmount()
                        + ", clamped=" + oversized.getStoredFluidVariant() + "/" + oversized.getBloodAmount()
                        + ", unsupportedRejected=" + unsupportedRejected
                        + ", fabricFormatTakesPrecedence=" + fabricFormatTakesPrecedence);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "rc1_worldgen_feature", timeoutTicks = 120)
    public void vampireDungeonFeatureUsesProductionPlacementAndRejectsUnsupportedCavity(GameTestHelper helper) {
        var level = helper.getLevel();
        ConfiguredFeature<?, ?> dungeon = level.getServer().registryAccess()
                .registryOrThrow(Registries.CONFIGURED_FEATURE).get(DUNGEON);
        helper.assertTrue(dungeon != null, "Registered configured Vampire Dungeon feature is required");

        BlockPos invalidOrigin = helper.absolutePos(new BlockPos(3, 110, 3));
        BlockState untouched = level.getBlockState(invalidOrigin);
        boolean rejected = !dungeon.place(level, level.getChunkSource().getGenerator(), RandomSource.create(41L), invalidOrigin);
        boolean noMutation = level.getBlockState(invalidOrigin).equals(untouched)
                && !(level.getBlockEntity(invalidOrigin) instanceof SpawnerBlockEntity);

        BlockPos origin = helper.absolutePos(new BlockPos(11, 110, 11));
        buildValidRoomShell(level, origin);
        boolean placed = dungeon.place(level, level.getChunkSource().getGenerator(), RandomSource.create(20261207L), origin);
        BlockEntity blockEntity = level.getBlockEntity(origin);
        String spawnerEntityId = blockEntity instanceof SpawnerBlockEntity spawner
                ? spawner.getSpawner().save(new CompoundTag()).getCompound("SpawnData")
                        .getCompound("entity").getString("id")
                : "missing";
        boolean vampireSpawner = placed && level.getBlockState(origin).is(Blocks.SPAWNER)
                && spawnerEntityId.equals("vampirism:vampire");

        int lootChests = 0;
        List<String> chestLootTables = new java.util.ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = 0; y <= 3; y++) {
                    BlockEntity candidate = level.getBlockEntity(origin.offset(x, y, z));
                    if (candidate instanceof RandomizableContainerBlockEntity container) {
                        CompoundTag saved = container.saveWithFullMetadata();
                        String lootTable = saved.getString("LootTable");
                        chestLootTables.add(lootTable);
                        if (lootTable.equals("vampirism:chests/dungeon/vampire_dungeon")) {
                            lootChests++;
                        }
                    }
                }
            }
        }

        helper.assertTrue(rejected && noMutation && vampireSpawner && lootChests == 1,
                "Production dungeon placement mismatch; rejected=" + rejected + ", noMutation=" + noMutation
                        + ", placed=" + placed + ", spawner=" + blockEntity + ", spawnerEntityId=" + spawnerEntityId
                        + ", lootChests=" + lootChests + ", chestLootTables=" + chestLootTables);
        helper.succeed();
    }

    private static void buildValidRoomShell(net.minecraft.server.level.ServerLevel level, BlockPos origin) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(origin.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        for (int size : List.of(3, 4)) {
            for (int y = 0; y <= 3; y++) {
                for (int offset = -size; offset <= size; offset++) {
                    level.setBlock(origin.offset(-size, y, offset), Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(origin.offset(size, y, offset), Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(origin.offset(offset, y, -size), Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(origin.offset(offset, y, size), Blocks.STONE.defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(origin.offset(-3, 0, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(origin.offset(-3, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(origin.offset(-4, 0, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(origin.offset(-4, 1, 0), Blocks.AIR.defaultBlockState(), 3);
    }
}
