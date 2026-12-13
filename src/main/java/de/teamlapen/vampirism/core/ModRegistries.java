package de.teamlapen.vampirism.core;

import com.mojang.serialization.Codec;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VampirismCapabilities;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.api.entity.convertible.Converter;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinement;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.task.*;
import de.teamlapen.vampirism.api.items.oil.IOil;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.minecraft.core.Registry;
import org.jetbrains.annotations.ApiStatus;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Creates and registers all Vampirism custom registries using the Fabric Registry API.
 * Replaces the Forge ModRegistries DeferredRegister pattern.
 *
 * Must be called during {@link net.fabricmc.api.ModInitializer#onInitialize()} before
 * any content registration.
 */
@ApiStatus.Internal
@SuppressWarnings({"unchecked", "rawtypes"})
public class ModRegistries {

    /**
     * Registers all custom Vampirism registries and wires the static supplier fields
     * in {@link VampirismRegistries} so that API consumers can look up entries.
     */
    public static void init() {
        Registry<ISkill<?>> skills = (Registry<ISkill<?>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.SKILLS_ID).buildAndRegister();
        VampirismRegistries.SKILLS = () -> skills;

        Registry<IAction<?>> actions = (Registry<IAction<?>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.ACTIONS_ID).buildAndRegister();
        VampirismRegistries.ACTIONS = () -> actions;

        Registry<IEntityAction> entityActions =
                FabricRegistryBuilder.createSimple(VampirismRegistries.ENTITY_ACTIONS_ID).buildAndRegister();
        VampirismRegistries.ENTITY_ACTIONS = () -> entityActions;

        Registry<IMinionTask<?, ?>> minionTasks = (Registry<IMinionTask<?, ?>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.MINION_TASKS_ID).buildAndRegister();
        VampirismRegistries.MINION_TASKS = () -> minionTasks;

        Registry<IRefinement> refinements =
                FabricRegistryBuilder.createSimple(VampirismRegistries.REFINEMENT_ID).buildAndRegister();
        VampirismRegistries.REFINEMENTS = () -> refinements;

        Registry<IRefinementSet> refinementSets =
                FabricRegistryBuilder.createSimple(VampirismRegistries.REFINEMENT_SET_ID).buildAndRegister();
        VampirismRegistries.REFINEMENT_SETS = () -> refinementSets;

        Registry<IOil> oils =
                FabricRegistryBuilder.createSimple(VampirismRegistries.OILS_ID).buildAndRegister();
        VampirismRegistries.OILS = () -> oils;

        Registry<Codec<? extends TaskReward>> taskRewards = (Registry<Codec<? extends TaskReward>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.TASK_REWARD_ID).buildAndRegister();
        VampirismRegistries.TASK_REWARDS = () -> taskRewards;

        Registry<Codec<? extends TaskUnlocker>> taskUnlockers = (Registry<Codec<? extends TaskUnlocker>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.TASK_UNLOCKER_ID).buildAndRegister();
        VampirismRegistries.TASK_UNLOCKER = () -> taskUnlockers;

        Registry<Codec<? extends TaskRequirement.Requirement<?>>> taskRequirements =
                (Registry<Codec<? extends TaskRequirement.Requirement<?>>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.TASK_REQUIREMENT_ID).buildAndRegister();
        VampirismRegistries.TASK_REQUIREMENTS = () -> taskRequirements;

        Registry<Codec<? extends ITaskRewardInstance>> taskRewardInstances =
                (Registry<Codec<? extends ITaskRewardInstance>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.TASK_REWARD_INSTANCE_ID).buildAndRegister();
        VampirismRegistries.TASK_REWARD_INSTANCES = () -> taskRewardInstances;

        Registry<Codec<? extends Converter>> entityConverter = (Registry<Codec<? extends Converter>>) (Registry)
                FabricRegistryBuilder.createSimple(VampirismRegistries.ENTITY_CONVERTER_ID).buildAndRegister();
        VampirismRegistries.ENTITY_CONVERTER = () -> entityConverter;

        // ─── Wire VampirismCapabilities API keys to CCA component keys ───────────────
        VampirismCapabilities.init();

        // ─── Wire VampirismAPI lookup hooks to CCA component keys ─────────────────
        // All calls must happen after component registration (CCA entrypoints fire first)
        VampirismAPI.FACTION_HANDLER_LOOKUP = player ->
                java.util.Optional.ofNullable(VampirismComponentKeys.FACTION_HANDLER.getNullable(player));
        VampirismAPI.VAMPIRE_PLAYER_LOOKUP = player ->
                java.util.Optional.ofNullable(VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player));
        VampirismAPI.HUNTER_PLAYER_LOOKUP = player ->
                java.util.Optional.ofNullable(VampirismComponentKeys.HUNTER_PLAYER.getNullable(player));
        VampirismAPI.EXTENDED_CREATURE_LOOKUP = creature ->
                java.util.Optional.ofNullable(VampirismComponentKeys.EXTENDED_CREATURE.getNullable(creature));
        VampirismAPI.VAMPIRISM_WORLD_LOOKUP = level ->
                java.util.Optional.ofNullable(VampirismComponentKeys.VAMPIRISM_WORLD.getNullable(level));
    }
}
