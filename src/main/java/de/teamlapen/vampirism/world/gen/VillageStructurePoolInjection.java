package de.teamlapen.vampirism.world.gen;

import com.mojang.datafixers.util.Pair;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.mixin.StructureTemplatePoolAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.ProcessorLists;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Fabric equivalent of Forge village template-pool modification.
 */
public final class VillageStructurePoolInjection {

    private static final boolean DEBUG = Boolean.getBoolean("vampirism.worldgenDebug");
    private static final ResourceKey<StructureProcessorList> TOTEM_FACTION_PROCESSOR = ResourceKey.create(
            Registries.PROCESSOR_LIST,
            new ResourceLocation("vampirism", "totem_faction")
    );
    private static final List<VillagePool> VANILLA_POOLS = List.of(
            new VillagePool(new ResourceLocation("minecraft", "village/plains/houses"), "plains"),
            new VillagePool(new ResourceLocation("minecraft", "village/desert/houses"), "desert"),
            new VillagePool(new ResourceLocation("minecraft", "village/savanna/houses"), "savanna"),
            new VillagePool(new ResourceLocation("minecraft", "village/snowy/houses"), "snowy"),
            new VillagePool(new ResourceLocation("minecraft", "village/taiga/houses"), "taiga")
    );
    private static final List<TempleReplacement> TEMPLE_REPLACEMENTS = List.of(
            temple("village/plains/houses", "village/plains/houses", "plains_temple_3", ProcessorLists.MOSSIFY_10_PERCENT),
            temple("village/plains/houses", "village/plains/houses", "plains_temple_4", ProcessorLists.MOSSIFY_10_PERCENT),
            temple("village/desert/houses", "village/desert/houses", "desert_temple_1", ProcessorLists.EMPTY),
            temple("village/desert/houses", "village/desert/houses", "desert_temple_2", ProcessorLists.EMPTY),
            temple("village/savanna/houses", "village/savanna/houses", "savanna_temple_1", ProcessorLists.EMPTY),
            temple("village/savanna/houses", "village/savanna/houses", "savanna_temple_2", ProcessorLists.EMPTY),
            temple("village/taiga/houses", "village/taiga/houses", "taiga_temple_1", ProcessorLists.MOSSIFY_10_PERCENT),
            temple("village/snowy/houses", "village/snowy/houses", "snowy_temple_1", ProcessorLists.EMPTY),
            temple("village/plains/zombie/houses", "village/plains/houses", "plains_temple_3", ProcessorLists.ZOMBIE_PLAINS),
            temple("village/plains/zombie/houses", "village/plains/houses", "plains_temple_4", ProcessorLists.ZOMBIE_PLAINS),
            temple("village/desert/zombie/houses", "village/desert/houses", "desert_temple_1", ProcessorLists.ZOMBIE_DESERT),
            temple("village/desert/zombie/houses", "village/desert/houses", "desert_temple_2", ProcessorLists.ZOMBIE_DESERT),
            temple("village/savanna/zombie/houses", "village/savanna/houses", "savanna_temple_1", ProcessorLists.ZOMBIE_SAVANNA),
            temple("village/savanna/zombie/houses", "village/savanna/houses", "savanna_temple_2", ProcessorLists.ZOMBIE_SAVANNA),
            temple("village/taiga/zombie/houses", "village/taiga/zombie/houses", "taiga_temple_1", ProcessorLists.ZOMBIE_TAIGA),
            temple("village/snowy/zombie/houses", "village/snowy/houses", "snowy_temple_1", ProcessorLists.ZOMBIE_SNOWY)
    );

    private static boolean registered;

    private VillageStructurePoolInjection() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ServerLifecycleEvents.SERVER_STARTING.register(VillageStructurePoolInjection::inject);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                inject(server);
            }
        });
    }

    private static void inject(@NotNull MinecraftServer server) {
        inject(server.registryAccess());
    }

    static void inject(@NotNull RegistryAccess access) {
        access.registry(Registries.TEMPLATE_POOL).ifPresentOrElse(templatePools -> {
            HolderGetter<StructureProcessorList> processorLists = access.lookupOrThrow(Registries.PROCESSOR_LIST);
            Holder<StructureProcessorList> empty = processorLists.getOrThrow(ProcessorLists.EMPTY);
            Holder<StructureProcessorList> totemFaction = processorLists.getOrThrow(TOTEM_FACTION_PROCESSOR);

            for (VillagePool villagePool : VANILLA_POOLS) {
                StructurePoolElement trainer = StructurePoolElement
                        .single("vampirism:village/" + villagePool.typePath() + "/houses/hunter_trainer", empty)
                        .apply(StructureTemplatePool.Projection.RIGID);
                add(templatePools, villagePool.poolId(), trainer,
                        VampirismConfig.COMMON.villageHunterTrainerWeight.get(),
                        "hunter_trainer");

                StructurePoolElement totem = StructurePoolElement
                        .single("vampirism:village/totem", totemFaction)
                        .apply(StructureTemplatePool.Projection.RIGID);
                add(templatePools, villagePool.poolId(), totem,
                        VampirismConfig.COMMON.villageTotemWeight.get(),
                        "totem");
            }
            replaceTemples(templatePools, processorLists);
            debug("hunter outpost template pools loaded alias=vampirism:hunter_outpost/ten source=vampirism:hunter_outpost/tents count={}",
                    VANILLA_POOLS.size());
        }, () -> debug("template pool registry unavailable"));
    }

    private static void replaceTemples(@NotNull Registry<StructureTemplatePool> templatePools,
                                       @NotNull HolderGetter<StructureProcessorList> processorLists) {
        if (!VampirismConfig.COMMON.villageReplaceTemples.get()) {
            debug("skip church altar temple replacement reason=config_disabled");
            return;
        }

        for (TempleReplacement replacement : TEMPLE_REPLACEMENTS) {
            templatePools.getOptional(replacement.poolId()).ifPresentOrElse(pool -> {
                StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor) pool;
                List<StructurePoolElement> templates = accessor.vampirism$getTemplates();
                String targetPath = replacement.targetTemplate().toString();
                if (templates.stream().anyMatch(piece -> piece.toString().contains(targetPath))) {
                    debug("skip temple replacement pool={} target={} reason=already_present",
                            replacement.poolId(), targetPath);
                    return;
                }

                String original = legacyElement(replacement.originalTemplate());
                List<StructurePoolElement> oldPieces = new ArrayList<>();
                templates.removeIf(piece -> {
                    if (piece.toString().equals(original)) {
                        oldPieces.add(piece);
                        return true;
                    }
                    return false;
                });
                if (oldPieces.isEmpty()) {
                    debug("skip temple replacement pool={} original={} reason=source_missing",
                            replacement.poolId(), original);
                    return;
                }

                int replacementCount = oldPieces.size();
                if (replacementCount > 1) {
                    replacementCount = (int) (replacementCount * 0.6D);
                }
                final int targetCount = replacementCount;
                StructurePoolElement replacementPiece = StructurePoolElement
                        .single(targetPath, processorLists.getOrThrow(replacement.processors()))
                        .apply(StructureTemplatePool.Projection.RIGID);
                for (int i = 0; i < targetCount; i++) {
                    templates.add(replacementPiece);
                    templates.add(oldPieces.get(i));
                }

                List<Pair<StructurePoolElement, Integer>> weighted =
                        new ArrayList<>(accessor.vampirism$getRawTemplates());
                Optional<Pair<StructurePoolElement, Integer>> sourceWeight = weighted.stream()
                        .filter(entry -> entry.getFirst().toString().equals(original))
                        .findAny();
                sourceWeight.ifPresent(entry -> {
                    weighted.remove(entry);
                    weighted.add(Pair.of(entry.getFirst(), targetCount));
                    weighted.add(Pair.of(replacementPiece, targetCount));
                });
                accessor.vampirism$setRawTemplates(weighted);
                debug("replaced village temple pool={} original={} target={} count={} rawSourceFound={}",
                        replacement.poolId(), original, targetPath, targetCount, sourceWeight.isPresent());
            }, () -> debug("skip temple replacement pool={} target={} reason=pool_missing",
                    replacement.poolId(), replacement.targetTemplate()));
        }
    }

    private static TempleReplacement temple(String poolPath, String originalPoolPath, String templateName,
                                             ResourceKey<StructureProcessorList> processors) {
        ResourceLocation pool = new ResourceLocation("minecraft", poolPath);
        ResourceLocation original = new ResourceLocation("minecraft", originalPoolPath + "/" + templateName);
        ResourceLocation replacement = new ResourceLocation("vampirism", originalPoolPath.replace("/zombie", "") + "/" + templateName);
        return new TempleReplacement(pool, original, replacement, processors);
    }

    private static String legacyElement(ResourceLocation template) {
        return "LegacySingle[Left[" + template + "]]";
    }

    private static void add(@NotNull Registry<StructureTemplatePool> templatePools,
                            @NotNull ResourceLocation poolId,
                            @NotNull StructurePoolElement element,
                            int weight,
                            @NotNull String label) {
        if (weight <= 0) {
            debug("skip pool={} element={} weight={}", poolId, label, weight);
            return;
        }

        templatePools.getOptional(poolId).ifPresentOrElse(pool -> {
            StructureTemplatePoolAccessor accessor = (StructureTemplatePoolAccessor) pool;
            String elementString = element.toString();
            long rawMatches = accessor.vampirism$getRawTemplates().stream()
                    .map(Pair::getFirst)
                    .map(StructurePoolElement::toString)
                    .filter(elementString::equals)
                    .count();
            long templateMatches = accessor.vampirism$getTemplates().stream()
                    .map(StructurePoolElement::toString)
                    .filter(elementString::equals)
                    .count();
            int rawSizeBefore = accessor.vampirism$getRawTemplates().size();
            int templateSizeBefore = accessor.vampirism$getTemplates().size();
            if (rawMatches > 0 || templateMatches > 0) {
                debug("already exists pool={} element={} elementId={} weight={} rawMatches={} templateMatches={} rawSize={} templateSize={}",
                        poolId, label, elementString, weight, rawMatches, templateMatches, rawSizeBefore, templateSizeBefore);
                return;
            }

            for (int i = 0; i < weight; i++) {
                accessor.vampirism$getTemplates().add(element);
            }
            List<Pair<StructurePoolElement, Integer>> rawTemplates = new ArrayList<>(accessor.vampirism$getRawTemplates());
            rawTemplates.add(Pair.of(element, weight));
            accessor.vampirism$setRawTemplates(rawTemplates);
            debug("injected pool={} element={} elementId={} weight={} rawMatchesBefore={} templateMatchesBefore={} rawSizeBefore={} rawSizeAfter={} templateSizeBefore={} templateSizeAfter={}",
                    poolId, label, elementString, weight, rawMatches, templateMatches, rawSizeBefore,
                    rawTemplates.size(), templateSizeBefore, accessor.vampirism$getTemplates().size());
        }, () -> debug("missing pool={} element={} weight={}", poolId, label, weight));
    }

    private static void debug(@NotNull String message, Object... args) {
        if (DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger()
                    .info("[VAMPIRISM WORLDGEN DEBUG] " + message, args);
        }
    }

    private record VillagePool(@NotNull ResourceLocation poolId, @NotNull String typePath) {
    }

    private record TempleReplacement(@NotNull ResourceLocation poolId,
                                     @NotNull ResourceLocation originalTemplate,
                                     @NotNull ResourceLocation targetTemplate,
                                     @NotNull ResourceKey<StructureProcessorList> processors) {
    }
}
