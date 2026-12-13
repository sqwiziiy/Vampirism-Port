package de.teamlapen.vampirism.entity.player.skills;

import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import de.teamlapen.vampirism.api.entity.player.skills.SkillType;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Simple skill that unlocks one action
 */
public class ActionSkill<T extends IFactionPlayer<T>> extends VampirismSkill<T> {
    private final Supplier<? extends IAction<T>> action;
    private final ISkillType type;

    public ActionSkill(Supplier<? extends IAction<T>> action) {
        this(action, 2);
    }

    public ActionSkill(Supplier<? extends IAction<T>> action, int skillPointCost) {
        this(action, skillPointCost, false);
    }

    public ActionSkill(Supplier<? extends IAction<T>> action, boolean customDescription) {
        this(action, 2, customDescription);
    }

    public ActionSkill(Supplier<? extends IAction<T>> action, int skillPointCost, boolean customDescription) {
        this(action, SkillType.LEVEL, skillPointCost, customDescription);
    }

    /**
     * @param action            The corresponding action
     * @param customDescription If false a generic "unlocks action" string is used
     */
    public ActionSkill(Supplier<? extends IAction<T>> action, ISkillType type, int skillPointCost, boolean customDescription) {
        super(skillPointCost, customDescription);
        this.action = action;
        this.type = type;
        if (!customDescription) {
            this.setDescription(() -> Component.translatable("text.vampirism.skill.unlocks_action"));
        }
    }

    public ResourceLocation getActionID() {
        IAction<T> act = action.get();
        if (act == null) {
            throw new IllegalStateException("ActionSkill references null action - action not yet ported");
        }
        return RegUtil.id(act);
    }

    @NotNull
    @Override
    public Optional<IPlayableFaction<?>> getFaction() {
        IAction<T> act = action.get();
        if (act == null) {
            // Deferred action - return empty to prevent NPE during skill registration
            return Optional.empty();
        }
        return act.getFaction();
    }

    @Override
    public Component getName() {
        IAction<T> act = action.get();
        if (act == null) {
            // Deferred action - return placeholder name
            return Component.literal("[Deferred Action]");
        }
        return act.getName();
    }

    @Deprecated
    @Override
    public String getTranslationKey() {
        IAction<T> act = action.get();
        if (act == null) {
            return "skill.vampirism.deferred_action";
        }
        return act.getTranslationKey();
    }

    @Override
    protected void getActions(@NotNull Collection<IAction<T>> list) {
        IAction<T> act = action.get();
        if (act != null) {
            list.add(act);
        }
        // If null, don't add - skill will have no actions but won't crash
    }

    @Override
    public ISkillType getType() {
        return this.type;
    }
}
