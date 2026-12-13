package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import net.minecraft.server.level.ServerPlayer;

/** Replays skill criteria whose NBT load happened before the player's recipe book was connected. */
public final class WeaponTableRecipeBookSync {

    private WeaponTableRecipeBookSync() {
    }

    public static int replayUnlockedHunterSkills(ServerPlayer player) {
        if (player.connection == null || !WeaponTableRecipeBookPolicy.isHunterFactionPlayer(player)) {
            return 0;
        }
        IHunterPlayer hunter = VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).orElse(null);
        if (hunter == null) {
            return 0;
        }

        int replayed = 0;
        for (var skill : VampirismAPI.skillManager().getSkillsForFaction(VReference.HUNTER_FACTION)) {
            if (hunter.getSkillHandler().isSkillEnabled(skill)) {
                ModAdvancements.TRIGGER_SKILL_UNLOCKED.trigger(player, skill);
                replayed++;
            }
        }
        return replayed;
    }
}
