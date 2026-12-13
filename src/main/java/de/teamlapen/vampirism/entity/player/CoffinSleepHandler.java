package de.teamlapen.vampirism.entity.player;

import de.teamlapen.vampirism.blocks.CoffinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * Server-side coffin sleep helpers.
 *
 * <p>Forge uses SleepingTimeCheckEvent and SleepFinishedTimeEvent. Fabric has
 * matching start-sleep predicates, but the final time adjustment needs a small
 * server-level hook so coffin sleep advances daylight to dusk instead of dawn.
 */
public final class CoffinSleepHandler {

    public static final long NIGHT_WAKE_TIME = 13000L;
    private static final long DAY_LENGTH = 24000L;

    private CoffinSleepHandler() {
    }

    public static boolean isCoffinAt(@NotNull Level level, @NotNull BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CoffinBlock;
    }

    public static boolean isSleepingInCoffin(@NotNull ServerPlayer player) {
        return player.isSleeping()
                && player.getSleepingPos()
                        .map(pos -> isCoffinAt(player.serverLevel(), pos))
                        .orElse(false);
    }

    public static void trySkipToNight(@NotNull ServerLevel level) {
        if (!isBeforeDusk(level.getDayTime()) || !level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            return;
        }
        int activePlayers = 0;
        int deepCoffinSleepers = 0;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            activePlayers++;
            if (isSleepingInCoffin(player) && player.getSleepTimer() >= 100) {
                deepCoffinSleepers++;
            }
        }
        if (activePlayers <= 0 || deepCoffinSleepers < sleepersNeeded(level, activePlayers)) {
            return;
        }

        long dayTime = level.getDayTime();
        level.setDayTime(getNextNightTime(dayTime));
        for (ServerPlayer player : level.players()) {
            if (isSleepingInCoffin(player)) {
                player.stopSleepInBed(false, false);
            }
        }
        level.updateSleepingPlayerList();
    }

    private static int sleepersNeeded(@NotNull ServerLevel level, int activePlayers) {
        int sleepingPercentage = level.getGameRules().getInt(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE);
        return Math.max(1, Mth.ceil(activePlayers * sleepingPercentage / 100.0F));
    }

    private static boolean isBeforeDusk(long dayTime) {
        return Math.floorMod(dayTime, DAY_LENGTH) < NIGHT_WAKE_TIME;
    }

    private static long getNextNightTime(long dayTime) {
        long relative = Math.floorMod(dayTime, DAY_LENGTH);
        long startOfDay = dayTime - relative;
        long target = startOfDay + NIGHT_WAKE_TIME;
        return target > dayTime ? target : target + DAY_LENGTH;
    }

    public static boolean isCoffinState(@NotNull BlockState state) {
        return state.getBlock() instanceof CoffinBlock;
    }
}
