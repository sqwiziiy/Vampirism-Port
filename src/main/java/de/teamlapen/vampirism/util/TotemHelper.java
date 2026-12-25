package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.world.FactionVillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.List;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

/** Source-grounded lookup for totems associated with nearby registered village POIs. */
public final class TotemHelper {
    private static final int BAD_OMEN_POI_RADIUS = 25;
    public static final int MIN_HOMES = 4;
    public static final int MIN_WORKSTATIONS = 2;
    public static final int MIN_VILLAGER = 4;

    private TotemHelper() {
    }

    @NotNull
    public static Optional<TotemBlockEntity> getTotemNearPos(@NotNull ServerLevel world,
                                                              @NotNull BlockPos source,
                                                              boolean mustBeLoaded) {
        return getTotemNearPos(world, source, mustBeLoaded, false);
    }

    /** Forge-compatible test command lookup: visit nearby POIs in nearest-first order. */
    public static Optional<TotemBlockEntity> getTotemNearPosForCommand(@NotNull ServerLevel world,
                                                                        @NotNull BlockPos source,
                                                                        boolean mustBeLoaded) {
        return getTotemNearPos(world, source, mustBeLoaded, true);
    }

    private static Optional<TotemBlockEntity> getTotemNearPos(@NotNull ServerLevel world,
                                                               @NotNull BlockPos source,
                                                               boolean mustBeLoaded,
                                                               boolean nearestPoiFirst) {
        var nearbyPointStream = world.getPoiManager()
                .getInRange(type -> true, source, BAD_OMEN_POI_RADIUS, PoiManager.Occupancy.ANY);
        if (nearestPoiFirst) {
            nearbyPointStream = nearbyPointStream.sorted(Comparator.comparingDouble(point -> point.getPos().distSqr(source)));
        }
        List<PoiRecord> nearbyPoints = nearbyPointStream.toList();
        if (nearbyPoints.isEmpty()) {
            return Optional.empty();
        }

        FactionVillageData data = FactionVillageData.get(world);
        List<FactionVillageData.VillageEntry> entries = data.getEntriesSnapshot();
        for (PoiRecord poi : nearbyPoints) {
            Vec3 poiPosition = Vec3.atCenterOf(poi.getPos());
            for (FactionVillageData.VillageEntry entry : entries) {
                if (!entry.getArea().contains(poiPosition)) {
                    continue;
                }
                BlockPos totemPosition = entry.getPos();
                if (mustBeLoaded && !world.isPositionEntityTicking(totemPosition)) {
                    continue;
                }
                BlockEntity blockEntity = world.getBlockEntity(totemPosition);
                if (!(blockEntity instanceof TotemBlockEntity totem)
                        || !totem.hasVillagePoiSnapshot()
                        || !totem.isEligibleBadOmenTarget()
                        || (!totemPosition.equals(poi.getPos()) && !totem.hasVillagePoi(world, poi.getPos()))) {
                    continue;
                }
                return Optional.of(totem);
            }
        }
        return Optional.empty();
    }

    /** Resolve the struck bell's registered village, not a remote player's nearest village. */
    public static void ringBell(@NotNull ServerLevel world, @NotNull BlockPos bellPosition, @NotNull Player player) {
        getTotemNearPosForCommand(world, bellPosition, true)
                .filter(totem -> totem.getVillageArea().contains(Vec3.atCenterOf(bellPosition)))
                .ifPresent(totem -> totem.ringBell(player));
    }

    /** Forces village ownership as a developer test operation; it does not start a raid. */
    public static @NotNull Component forceFactionCommand(@NotNull IFaction<?> faction,
                                                          @NotNull ServerPlayer player) {
        Optional<TotemBlockEntity> totem = getTotemNearPosForCommand(player.serverLevel(), player.blockPosition(), true);
        if (totem.isEmpty() || !totem.get().setForcedFaction(faction)) {
            return Component.translatable("command.vampirism.test.village.no_village");
        }
        return Component.translatable("command.vampirism.test.village.success", faction.getName());
    }

    public static @NotNull Map<Integer, Integer> getVillageStats(@NotNull Set<PoiRecord> pointOfInterests,
                                                                  @NotNull Level world) {
        int homes = (int) pointOfInterests.stream()
                .filter(point -> point.getPoiType().is(PoiTypes.HOME))
                .count();
        int workstations = pointOfInterests.size() - homes;
        AABB area = pointOfInterests.stream()
                .map(point -> new AABB(point.getPos()).inflate(25.0D))
                .reduce(AABB::minmax)
                .orElse(null);
        int villagers = area == null ? 0 : world.getEntitiesOfClass(Villager.class, area).size();
        return Map.of(1, homes, 2, workstations, 4, villagers);
    }

    public static int isVillage(@NotNull Map<Integer, Integer> stats, boolean hasInteraction) {
        int status = 0;
        if (stats.getOrDefault(1, 0) >= MIN_HOMES) {
            status |= 1;
        }
        if (stats.getOrDefault(2, 0) >= MIN_WORKSTATIONS) {
            status |= 2;
        }
        if (hasInteraction || stats.getOrDefault(4, 0) >= MIN_VILLAGER) {
            status |= 4;
        }
        return status;
    }
}
