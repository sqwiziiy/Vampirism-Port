package de.teamlapen.vampirism.util;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Calculates a (local) difficulty based on the player faction levels.
 *
 * Fabric port of de.teamlapen.vampirism.util.DifficultyCalculator from Forge.
 * All logic is identical; Forge-specific APIs (LazyOptional, ServerLifecycleHooks,
 * EffectiveSide) are replaced with their Fabric / vanilla equivalents.
 *
 * NOTE: All methods except {@link #getGlobalDifficulty(MinecraftServer)} are safe to
 * call from the server side. getGlobalDifficulty requires an explicit MinecraftServer
 * reference instead of the Forge ServerLifecycleHooks static accessor.
 */
public class DifficultyCalculator {

    /**
     * Can be null if no alive players are found.
     *
     * @return a difficulty level based on the given player list's faction levels
     */
    @Nullable
    private static Difficulty calculateDifficulty(@Nullable List<? extends Player> playerList) {
        if (playerList == null || playerList.isEmpty()) return null;
        int min = Integer.MAX_VALUE;
        int max = 0;
        int sum = 0;
        int playerCount = 0;
        for (Player p : playerList) {
            if (!p.isAlive()) continue;
            playerCount++;
            var handlerOpt = FactionPlayerHandler.getOpt(p);
            int pLevel = handlerOpt.map(FactionPlayerHandler::getCurrentLevel).orElse(0);
            if (pLevel == 0) {
                min = 0;
                continue;
            }
            var faction = handlerOpt.map(FactionPlayerHandler::getCurrentFaction).orElse(null);
            int highestReachable = faction != null ? faction.getHighestReachableLevel() : pLevel;
            int level = Math.round(pLevel / (float) Math.max(highestReachable, 1) * 100F);
            if (level < min) min = level;
            if (level > max) max = level;
            sum += max;
        }
        // Careful: if no player was alive, min is still Integer.MAX_VALUE and playerCount == 0
        if (playerCount == 0) return null;
        return new Difficulty(min, max, Math.round(sum / (float) playerCount));
    }

    /**
     * Can be null if no players are found.
     *
     * @return A difficulty level based on the world's player's faction levels
     */
    @Nullable
    public static Difficulty getWorldDifficulty(@NotNull Level world) {
        return calculateDifficulty(world.players());
    }

    /**
     * Can be null if no players are found.
     *
     * @return A difficulty level based on the faction level of all players in the specified area
     */
    @Nullable
    public static Difficulty getLocalDifficulty(@NotNull Level world, @NotNull BlockPos center, int radius) {
        List<Player> list = world.getEntitiesOfClass(Player.class, UtilLib.createBB(center, radius, true));
        return calculateDifficulty(list);
    }

    /**
     * Can be null if no players are found.
     * ONLY CALL THIS SERVER SIDE.
     *
     * @return A difficulty level based on all players on the server
     */
    @Nullable
    public static Difficulty getGlobalDifficulty(@NotNull MinecraftServer server) {
        return calculateDifficulty(server.getPlayerList().getPlayers());
    }

    /**
     * Tries to find a difficulty for the given position, by checking local area,
     * then world, then server. If none found, returns a zero difficulty.
     * ONLY CALL THIS SERVER SIDE.
     */
    @NotNull
    public static Difficulty findDifficultyForPos(@NotNull Level world, @NotNull BlockPos pos, int radius) {
        Difficulty d = getLocalDifficulty(world, pos, radius);
        if (d == null) {
            d = getWorldDifficulty(world);
            if (d == null) {
                MinecraftServer server = world.getServer();
                d = server != null ? getGlobalDifficulty(server) : null;
            }
            if (d == null) {
                d = new Difficulty(0, 0, 0);
            }
        }
        return d;
    }
}
