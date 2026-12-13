package de.teamlapen.vampirism.entity.minion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;

/** Shared Forge-compatible multiplier for the minion-stats skill. */
public final class MinionStatsPolicy {
    private MinionStatsPolicy() {
    }

    /** Applies the Forge skill toggle to every currently loaded minion owned by this player. */
    public static void updateOwnedMinions(ServerPlayer player, boolean increasedStats) {
        if (player.level().isClientSide()) {
            return;
        }
        for (ServerLevel level : player.server.getAllLevels()) {
            for (VampireMinionEntity minion : level.getEntities(
                    EntityTypeTest.forClass(VampireMinionEntity.class), entity -> entity.isOwnedBy(player))) {
                minion.setIncreasedStats(increasedStats);
            }
            for (HunterMinionEntity minion : level.getEntities(
                    EntityTypeTest.forClass(HunterMinionEntity.class), entity -> entity.isOwnedBy(player))) {
                minion.setIncreasedStats(increasedStats);
            }
        }
    }
}
