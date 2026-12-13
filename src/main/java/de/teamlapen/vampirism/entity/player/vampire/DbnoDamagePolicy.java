package de.teamlapen.vampirism.entity.player.vampire;

import java.util.Collection;

/** Pure decisions shared by DBNO runtime handling and its unit tests. */
final class DbnoDamagePolicy {
    private DbnoDamagePolicy() {
    }

    static boolean canKillVampires(boolean bypassesInvulnerability,
                                   String damageMessageId,
                                   Collection<String> downableDamageMessageIds,
                                   boolean directHunterOrStake,
                                   boolean directVampireKillerArrow) {
        if (bypassesInvulnerability) {
            return true;
        }
        if (damageMessageId == null || !downableDamageMessageIds.contains(damageMessageId)) {
            return true;
        }
        return directHunterOrStake || directVampireKillerArrow;
    }

    static boolean shouldEnterDbno(int vampireLevel, boolean neonatal, boolean sourceCanKill) {
        return vampireLevel > 0 && !neonatal && !sourceCanKill;
    }

    static int initialTimer(int durationTicks, int previouslyDownTicks) {
        return Math.max(1, durationTicks - previouslyDownTicks);
    }

    static int tickTimer(int timer) {
        return timer > 0 ? timer - 1 : timer;
    }

    static boolean canResurrect(int timer) {
        return timer == 0;
    }
}
