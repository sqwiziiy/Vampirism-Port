package de.teamlapen.vampirism.world.gen;

import com.mojang.datafixers.util.Pair;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.mixin.StructureTemplatePoolAccessor;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.List;
import java.util.Map;

/** Verifies Forge's configurable church-altar temple replacement on real loaded pools. */
public final class VillageTemplePoolGameTest {
    private static final Map<String, List<String>> EXPECTED = Map.ofEntries(
            Map.entry("minecraft:village/plains/houses", List.of(
                    "vampirism:village/plains/houses/plains_temple_3",
                    "vampirism:village/plains/houses/plains_temple_4")),
            Map.entry("minecraft:village/desert/houses", List.of(
                    "vampirism:village/desert/houses/desert_temple_1",
                    "vampirism:village/desert/houses/desert_temple_2")),
            Map.entry("minecraft:village/savanna/houses", List.of(
                    "vampirism:village/savanna/houses/savanna_temple_1",
                    "vampirism:village/savanna/houses/savanna_temple_2")),
            Map.entry("minecraft:village/taiga/houses", List.of(
                    "vampirism:village/taiga/houses/taiga_temple_1")),
            Map.entry("minecraft:village/snowy/houses", List.of(
                    "vampirism:village/snowy/houses/snowy_temple_1")),
            Map.entry("minecraft:village/plains/zombie/houses", List.of(
                    "vampirism:village/plains/houses/plains_temple_3",
                    "vampirism:village/plains/houses/plains_temple_4")),
            Map.entry("minecraft:village/desert/zombie/houses", List.of(
                    "vampirism:village/desert/houses/desert_temple_1",
                    "vampirism:village/desert/houses/desert_temple_2")),
            Map.entry("minecraft:village/savanna/zombie/houses", List.of(
                    "vampirism:village/savanna/houses/savanna_temple_1",
                    "vampirism:village/savanna/houses/savanna_temple_2")),
            Map.entry("minecraft:village/taiga/zombie/houses", List.of(
                    "vampirism:village/taiga/houses/taiga_temple_1")),
            Map.entry("minecraft:village/snowy/zombie/houses", List.of(
                    "vampirism:village/snowy/houses/snowy_temple_1"))
    );

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "f42_village_temple_pools", timeoutTicks = 120)
    public void altarTempleVariantsAppearInVanillaPoolsAndInjectionIsIdempotent(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().getServer().registryAccess();
        Registry<StructureTemplatePool> pools = access.registryOrThrow(Registries.TEMPLATE_POOL);
        boolean passed = VampirismConfig.COMMON.villageReplaceTemples.get()
                && containsAllExpectedVariants(pools);

        List<String> before = poolSizes(pools);
        VillageStructurePoolInjection.inject(access);
        List<String> after = poolSizes(pools);

        helper.assertTrue(passed && before.equals(after),
                "Forge temple variants must be present in all 10 normal/zombie village pools with matching original weights and repeat injection must not duplicate entries; config="
                        + VampirismConfig.COMMON.villageReplaceTemples.get() + ", before=" + before
                        + ", after=" + after + ", details=" + diagnostics(pools));
        helper.succeed();
    }

    private static boolean containsAllExpectedVariants(Registry<StructureTemplatePool> pools) {
        for (Map.Entry<String, List<String>> poolEntry : EXPECTED.entrySet()) {
            StructureTemplatePool pool = pools.get(new ResourceLocation(poolEntry.getKey()));
            if (pool == null) {
                return false;
            }
            StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor) pool;
            List<StructurePoolElement> templates = accessor.vampirism$getTemplates();
            List<Pair<StructurePoolElement, Integer>> weighted = accessor.vampirism$getRawTemplates();
            for (String target : poolEntry.getValue()) {
                String original = originalTemplate(poolEntry.getKey(), target);
                String originalElement = "LegacySingle[Left[" + original + "]]";
                int targetCount = countContaining(templates, target);
                int originalCount = countExact(templates, originalElement);
                int targetWeight = weighted.stream()
                        .filter(entry -> entry.getFirst().toString().contains(target))
                        .mapToInt(Pair::getSecond)
                        .sum();
                int originalWeight = weighted.stream()
                        .filter(entry -> entry.getFirst().toString().equals(originalElement))
                        .mapToInt(Pair::getSecond)
                        .sum();
                if (targetCount <= 0 || targetCount != originalCount
                        || targetWeight <= 0 || targetWeight != originalWeight) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int countContaining(List<StructurePoolElement> elements, String value) {
        return (int) elements.stream().filter(element -> element.toString().contains(value)).count();
    }

    private static int countExact(List<StructurePoolElement> elements, String value) {
        return (int) elements.stream().filter(element -> element.toString().equals(value)).count();
    }

    private static String originalTemplate(String poolId, String target) {
        if (poolId.equals("minecraft:village/taiga/zombie/houses")) {
            return "minecraft:village/taiga/zombie/houses/taiga_temple_1";
        }
        return target.replace("vampirism:", "minecraft:");
    }

    private static List<String> poolSizes(Registry<StructureTemplatePool> pools) {
        return EXPECTED.keySet().stream().sorted().map(id -> {
            StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor)
                    pools.get(new ResourceLocation(id));
            return id + ':' + accessor.vampirism$getTemplates().size() + ':'
                    + accessor.vampirism$getRawTemplates().size();
        }).toList();
    }

    private static List<String> diagnostics(Registry<StructureTemplatePool> pools) {
        return EXPECTED.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(poolEntry -> {
            StructureTemplatePool pool = pools.get(new ResourceLocation(poolEntry.getKey()));
            if (pool == null) {
                return poolEntry.getKey() + "=missing_pool";
            }
            StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor) pool;
            List<StructurePoolElement> templates = accessor.vampirism$getTemplates();
            List<Pair<StructurePoolElement, Integer>> weighted = accessor.vampirism$getRawTemplates();
            return poolEntry.getKey() + "=" + poolEntry.getValue().stream().map(target -> {
                String original = originalTemplate(poolEntry.getKey(), target);
                String originalElement = "LegacySingle[Left[" + original + "]]";
                return target.substring(target.lastIndexOf('/') + 1) + "{target="
                        + templates.stream().filter(piece -> piece.toString().contains(target)).count()
                        + ", original=" + templates.stream().filter(piece -> piece.toString().equals(originalElement)).count()
                        + ", raw=" + weighted.stream().filter(entry -> entry.getFirst().toString().contains(target)).toList()
                        + ", rawOriginal=" + weighted.stream().filter(entry -> entry.getFirst().toString().equals(originalElement)).toList()
                        + '}';
            }).toList();
        }).toList();
    }
}
