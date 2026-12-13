package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.advancements.trigger.CuredVampireVillagerCriterionTrigger;
import de.teamlapen.vampirism.advancements.trigger.HunterActionCriterionTrigger;
import de.teamlapen.vampirism.advancements.trigger.FactionCriterionTrigger;
import de.teamlapen.vampirism.advancements.trigger.MinionTaskCriterionTrigger;
import de.teamlapen.vampirism.advancements.trigger.MotherWinTrigger;
import de.teamlapen.vampirism.advancements.trigger.SkillUnlockedCriterionTrigger;
import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.mixin.PlayerAdvancementsAccessor;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.CriterionTriggerInstance;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;

/** Common/server advancement criterion bootstrap. */
public final class ModAdvancements {
    public static final MotherWinTrigger TRIGGER_MOTHER_WIN = new MotherWinTrigger();
    public static final FactionCriterionTrigger TRIGGER_FACTION = new FactionCriterionTrigger();
    public static final VampireActionCriterionTrigger TRIGGER_VAMPIRE_ACTION = new VampireActionCriterionTrigger();
    public static final HunterActionCriterionTrigger TRIGGER_HUNTER_ACTION = new HunterActionCriterionTrigger();
    public static final SkillUnlockedCriterionTrigger TRIGGER_SKILL_UNLOCKED = new SkillUnlockedCriterionTrigger();
    public static final MinionTaskCriterionTrigger TRIGGER_MINION_ACTION = new MinionTaskCriterionTrigger();
    public static final CuredVampireVillagerCriterionTrigger TRIGGER_CURED_VAMPIRE_VILLAGER = new CuredVampireVillagerCriterionTrigger();
    private static boolean registered;

    private ModAdvancements() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        CriteriaTriggers.register(TRIGGER_MOTHER_WIN);
        CriteriaTriggers.register(TRIGGER_FACTION);
        CriteriaTriggers.register(TRIGGER_VAMPIRE_ACTION);
        CriteriaTriggers.register(TRIGGER_HUNTER_ACTION);
        CriteriaTriggers.register(TRIGGER_SKILL_UNLOCKED);
        CriteriaTriggers.register(TRIGGER_MINION_ACTION);
        CriteriaTriggers.register(TRIGGER_CURED_VAMPIRE_VILLAGER);
        registered = true;
    }

    public static void revoke(ResourceLocation triggerId, ServerPlayer player) {
        PlayerAdvancements advancements = player.getAdvancements();
        ((PlayerAdvancementsAccessor) advancements).getProgress().entrySet().stream()
                .filter(entry -> !entry.getValue().isDone())
                .forEach(entry -> {
                    boolean hasMatchingCriterion = entry.getKey().getCriteria().values().stream().anyMatch(criterion -> {
                        CriterionTriggerInstance trigger = criterion.getTrigger();
                        return trigger != null && triggerId.equals(trigger.getCriterion());
                    });
                    if (hasMatchingCriterion) {
                        Advancement advancement = entry.getKey();
                        entry.getValue().getCompletedCriteria().forEach(criterion ->
                                advancements.revoke(advancement, criterion));
                    }
                });
    }
}
