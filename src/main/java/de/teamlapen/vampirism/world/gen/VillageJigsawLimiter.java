package de.teamlapen.vampirism.world.gen;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.apache.logging.log4j.LogManager;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class VillageJigsawLimiter {

    private static final boolean DEBUG = Boolean.getBoolean("vampirism.worldgenDebug");
    private static final Set<String> LIMITED_SINGLE_PIECES = ConcurrentHashMap.newKeySet();

    static {
        replaceSingleInstanceStructures(List.of(
                new ResourceLocation("vampirism", "village/snowy/houses/hunter_trainer"),
                new ResourceLocation("vampirism", "village/plains/houses/hunter_trainer"),
                new ResourceLocation("vampirism", "village/taiga/houses/hunter_trainer"),
                new ResourceLocation("vampirism", "village/desert/houses/hunter_trainer"),
                new ResourceLocation("vampirism", "village/savanna/houses/hunter_trainer"),
                new ResourceLocation("vampirism", "village/totem")
        ));
    }

    private VillageJigsawLimiter() {
    }

    public static void replaceSingleInstanceStructures(@NotNull List<ResourceLocation> structures) {
        LIMITED_SINGLE_PIECES.clear();
        LIMITED_SINGLE_PIECES.addAll(structures.stream()
                .map(VillageJigsawLimiter::singleJigsawString)
                .collect(Collectors.toSet()));
        debug("loaded limiter entries count={} entries={}", LIMITED_SINGLE_PIECES.size(), LIMITED_SINGLE_PIECES);
    }

    public static boolean shouldSkip(@NotNull List<? super PoolElementStructurePiece> pieces,
                                     @NotNull StructurePoolElement candidate) {
        String candidateString = candidate.toString();
        if (!LIMITED_SINGLE_PIECES.contains(candidateString)) {
            return false;
        }

        for (Object structurePiece : pieces) {
            if (structurePiece instanceof PoolElementStructurePiece poolPiece) {
                String existing = poolPiece.getElement().toString();
                if (LIMITED_SINGLE_PIECES.contains(existing)) {
                    debug("limited skip candidate={} existing={}", candidateString, existing);
                    return true;
                }
            }
        }
        debug("limited allow candidate={} placedLimitedCount=0", candidateString);
        return false;
    }

    private static @NotNull String singleJigsawString(@NotNull ResourceLocation resourceLocation) {
        return "Single[Left[" + resourceLocation + "]]";
    }

    private static void debug(@NotNull String message, Object... args) {
        if (DEBUG) {
            LogManager.getLogger().info("[VAMPIRISM WORLDGEN DEBUG] " + message, args);
        }
    }
}
