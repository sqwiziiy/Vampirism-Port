package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.oil.IOil;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class RegUtil {

    private RegUtil() {}

    public static @Nullable IAction<?> getAction(@NotNull ResourceLocation id) {
        return VampirismRegistries.ACTIONS.get().get(id);
    }

    public static @Nullable IEntityAction getEntityAction(@NotNull ResourceLocation id) {
        return VampirismRegistries.ENTITY_ACTIONS.get().get(id);
    }

    public static @Nullable IMinionTask<?, ?> getMinionTask(@NotNull ResourceLocation id) {
        return VampirismRegistries.MINION_TASKS.get().get(id);
    }

    public static @Nullable ISkill<?> getSkill(@NotNull ResourceLocation id) {
        return VampirismRegistries.SKILLS.get().get(id);
    }

    public static @Nullable IRefinement getRefinement(@NotNull ResourceLocation id) {
        return VampirismRegistries.REFINEMENTS.get().get(id);
    }

    public static @Nullable IRefinementSet getRefinementSet(@NotNull ResourceLocation id) {
        return VampirismRegistries.REFINEMENT_SETS.get().get(id);
    }

    public static @Nullable IOil getOil(@NotNull ResourceLocation id) {
        return VampirismRegistries.OILS.get().get(id);
    }

    public static @NotNull ResourceLocation id(@NotNull IAction<?> action) {
        ResourceLocation id = VampirismRegistries.ACTIONS.get().getKey(action);
        if (id == null) throw new IllegalArgumentException("Action is not registered: " + action);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull IEntityAction action) {
        ResourceLocation id = VampirismRegistries.ENTITY_ACTIONS.get().getKey(action);
        if (id == null) throw new IllegalArgumentException("Entity action is not registered: " + action);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull IMinionTask<?, ?> task) {
        ResourceLocation id = VampirismRegistries.MINION_TASKS.get().getKey(task);
        if (id == null) throw new IllegalArgumentException("Minion task is not registered: " + task);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull ISkill<?> skill) {
        ResourceLocation id = VampirismRegistries.SKILLS.get().getKey(skill);
        if (id == null) throw new IllegalArgumentException("Skill is not registered: " + skill);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull IOil oil) {
        ResourceLocation id = VampirismRegistries.OILS.get().getKey(oil);
        if (id == null) throw new IllegalArgumentException("Oil is not registered: " + oil);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull IRefinement refinement) {
        ResourceLocation id = VampirismRegistries.REFINEMENTS.get().getKey(refinement);
        if (id == null) throw new IllegalArgumentException("Refinement is not registered: " + refinement);
        return id;
    }

    public static @NotNull ResourceLocation id(@NotNull IRefinementSet refinementSet) {
        ResourceLocation id = VampirismRegistries.REFINEMENT_SETS.get().getKey(refinementSet);
        if (id == null) throw new IllegalArgumentException("RefinementSet is not registered: " + refinementSet);
        return id;
    }

    public static boolean has(@NotNull IAction<?> action) {
        return VampirismRegistries.ACTIONS.get().getKey(action) != null;
    }

    public static boolean has(@NotNull IEntityAction action) {
        return VampirismRegistries.ENTITY_ACTIONS.get().getKey(action) != null;
    }

    public static boolean has(@NotNull ISkill<?> skill) {
        return VampirismRegistries.SKILLS.get().getKey(skill) != null;
    }

    public static Optional<ResourceKey<IAction<?>>> key(@NotNull IAction<?> action) {
        Registry<IAction<?>> registry = VampirismRegistries.ACTIONS.get();
        ResourceLocation id = registry.getKey(action);
        if (id == null) {
            return Optional.empty();
        }
        return registry.getResourceKey(action);
    }
}
