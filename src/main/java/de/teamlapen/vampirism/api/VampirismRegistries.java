package de.teamlapen.vampirism.api;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.api.entity.convertible.Converter;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.task.*;
import de.teamlapen.vampirism.api.items.oil.IOil;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Registry keys for all Vampirism registries and registry access for api usages.
 * TODO Phase 4: Wire SKILLS/ACTIONS/etc. suppliers to actual Fabric custom registries via FabricRegistryBuilder.
 */
@SuppressWarnings("unused")
public class VampirismRegistries {

    public static final ResourceKey<Registry<ISkill<?>>> SKILLS_ID = key("vampirism:skills");
    public static final ResourceKey<Registry<IAction<?>>> ACTIONS_ID = key("vampirism:actions");
    public static final ResourceKey<Registry<IEntityAction>> ENTITY_ACTIONS_ID = key("vampirism:entityactions");
    public static final ResourceKey<Registry<IMinionTask<?, ?>>> MINION_TASKS_ID = key("vampirism:miniontasks");
    public static final ResourceKey<Registry<IRefinement>> REFINEMENT_ID = key("vampirism:refinement");
    public static final ResourceKey<Registry<IRefinementSet>> REFINEMENT_SET_ID = key("vampirism:refinement_set");
    public static final ResourceKey<Registry<IOil>> OILS_ID = key("vampirism:oil");
    public static final ResourceKey<Registry<Codec<? extends TaskReward>>> TASK_REWARD_ID = key("vampirism:task_reward");
    public static final ResourceKey<Registry<Codec<? extends TaskUnlocker>>> TASK_UNLOCKER_ID = key("vampirism:task_unlocker");
    public static final ResourceKey<Registry<Codec<? extends TaskRequirement.Requirement<?>>>> TASK_REQUIREMENT_ID = key("vampirism:task_requirement");
    public static final ResourceKey<Registry<Codec<? extends ITaskRewardInstance>>> TASK_REWARD_INSTANCE_ID = key("vampirism:task_reward_instance");
    public static final ResourceKey<Registry<Codec<? extends Converter>>> ENTITY_CONVERTER_ID = key("vampirism:converting_handler");

    // data pack registries
    public static final ResourceKey<Registry<Task>> TASK_ID = key("vampirism:tasks");

    // TODO Phase 4: replace with actual Fabric custom registry lookups
    public static java.util.function.Supplier<Registry<ISkill<?>>> SKILLS;
    public static java.util.function.Supplier<Registry<IAction<?>>> ACTIONS;
    public static java.util.function.Supplier<Registry<IEntityAction>> ENTITY_ACTIONS;
    public static java.util.function.Supplier<Registry<IMinionTask<?, ?>>> MINION_TASKS;
    public static java.util.function.Supplier<Registry<IRefinement>> REFINEMENTS;
    public static java.util.function.Supplier<Registry<IRefinementSet>> REFINEMENT_SETS;
    public static java.util.function.Supplier<Registry<IOil>> OILS;
    public static java.util.function.Supplier<Registry<Codec<? extends TaskReward>>> TASK_REWARDS;
    public static java.util.function.Supplier<Registry<Codec<? extends TaskUnlocker>>> TASK_UNLOCKER;
    public static java.util.function.Supplier<Registry<Codec<? extends TaskRequirement.Requirement<?>>>> TASK_REQUIREMENTS;
    public static java.util.function.Supplier<Registry<Codec<? extends ITaskRewardInstance>>> TASK_REWARD_INSTANCES;
    public static java.util.function.Supplier<Registry<Codec<? extends Converter>>> ENTITY_CONVERTER;

    private static <T> @NotNull ResourceKey<Registry<T>> key(@NotNull String name) {
        return ResourceKey.createRegistryKey(new ResourceLocation(name));
    }
}
