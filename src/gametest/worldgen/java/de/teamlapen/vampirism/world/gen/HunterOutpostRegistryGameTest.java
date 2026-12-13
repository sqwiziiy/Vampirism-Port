package de.teamlapen.vampirism.world.gen;

import de.teamlapen.vampirism.mixin.StructureTemplatePoolAccessor;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.List;

/** Confirms the new outpost datapack definitions load through Minecraft's live registries. */
public final class HunterOutpostRegistryGameTest {
    private static final List<String> VARIANTS = List.of("plains", "desert", "badlands", "vampire_forest");

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f48_hunter_outpost_registry", timeoutTicks = 120)
    public void allOutpostDefinitionsResolveFromLiveWorldgenRegistries(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().getServer().registryAccess();
        Registry<Structure> structures = access.registryOrThrow(Registries.STRUCTURE);
        Registry<StructureSet> sets = access.registryOrThrow(Registries.STRUCTURE_SET);
        Registry<StructureTemplatePool> pools = access.registryOrThrow(Registries.TEMPLATE_POOL);
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);

        boolean passed = true;
        for (String variant : VARIANTS) {
            passed &= structures.get(new ResourceLocation("vampirism:hunter_outpost_" + variant)) != null;
            StructureTemplatePool start = pools.get(new ResourceLocation("vampirism:hunter_outpost/" + variant + "/plate"));
            passed &= start != null;
            for (String suffix : List.of("plate/plate_1/side_1", "plate/plate_1/side_2", "plate/plate_1/side_3", "plate/plate_1/side_4",
                    "plate/plate_2/side_1", "plate/plate_2/side_2", "plate/plate_2/side_3", "plate/plate_2/side_4",
                    "plate/plate_3/side_1", "plate/plate_3/side_2", "plate/plate_3/side_3", "plate/plate_3/side_4",
                    "wall/corner", "wall/gate", "wall/straight", "wall/straight_long")) {
                StructureTemplatePool pool = pools.get(new ResourceLocation("vampirism:hunter_outpost/" + variant + "/" + suffix));
                passed &= pool != null;
                if (pool != null) {
                    StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor) pool;
                    passed &= accessor.vampirism$getTemplates().size() == 1;
                    passed &= accessor.vampirism$getRawTemplates().stream().allMatch(entry -> entry.getSecond() == 1);
                }
            }
        }

        StructureSet set = sets.get(new ResourceLocation("vampirism:hunter_outpost"));
        passed &= set != null && set.structures().size() == 4;
        if (set != null) {
            List<String> actual = set.structures().stream()
                    .map(entry -> access.registryOrThrow(Registries.STRUCTURE).getKey(entry.structure().value()).toString())
                    .sorted().toList();
            passed &= actual.equals(VARIANTS.stream().map(variant -> "vampirism:hunter_outpost_" + variant).sorted().toList());
        }
        passed &= hasBiome(biomes, "outpost/plains", "minecraft:plains");
        passed &= hasBiome(biomes, "outpost/plains", "minecraft:forest");
        passed &= !hasBiome(biomes, "outpost/plains", "minecraft:desert");
        passed &= hasBiome(biomes, "outpost/desert", "minecraft:desert");
        passed &= !hasBiome(biomes, "outpost/desert", "minecraft:plains");
        passed &= hasBiome(biomes, "outpost/badlands", "minecraft:badlands");
        passed &= !hasBiome(biomes, "outpost/badlands", "minecraft:desert");
        passed &= hasBiome(biomes, "outpost/vampire_forest", "vampirism:vampire_forest");

        TagKey<Structure> outpostTag = TagKey.create(Registries.STRUCTURE, new ResourceLocation("vampirism:hunter_outpost"));
        HolderSet.Named<Structure> taggedOutposts = structures.getTag(outpostTag).orElse(null);
        passed &= taggedOutposts != null;
        if (taggedOutposts != null) {
            for (String variant : VARIANTS) {
                Holder<Structure> holder = structures.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE,
                        new ResourceLocation("vampirism:hunter_outpost_" + variant)));
                passed &= taggedOutposts.contains(holder);
            }
        }

        helper.assertTrue(passed,
                "All four Hunter Outposts and their start/side/wall pools must be decoded from the live datapack registries; structures="
                        + structures.keySet().stream().filter(id -> id.getPath().startsWith("hunter_outpost_")).toList()
                        + ", structureSet=" + (set == null ? "missing" : set.structures())
                        + ", pools=" + pools.keySet().stream().filter(id -> id.getPath().startsWith("hunter_outpost/")).count()
                        + ", biomeTags=[plains=" + hasBiome(biomes, "outpost/plains", "minecraft:plains")
                        + "/forest=" + hasBiome(biomes, "outpost/plains", "minecraft:forest")
                        + ", desert=" + hasBiome(biomes, "outpost/desert", "minecraft:desert")
                        + ", badlands=" + hasBiome(biomes, "outpost/badlands", "minecraft:badlands") + ']');
        helper.succeed();
    }

    private static boolean hasBiome(Registry<Biome> biomes, String tagPath, String biomeId) {
        TagKey<Biome> tag = TagKey.create(Registries.BIOME, new ResourceLocation("vampirism:has_structure/" + tagPath));
        HolderSet.Named<Biome> holders = biomes.getTag(tag).orElse(null);
        Holder<Biome> biome = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, new ResourceLocation(biomeId)));
        return holders != null && holders.contains(biome);
    }
}
