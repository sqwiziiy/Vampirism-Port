package de.teamlapen.vampirism.entity.player;

import com.google.common.collect.Maps;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.*;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.core.ModTasks;
import de.teamlapen.vampirism.entity.player.tasks.TaskInstance;
import de.teamlapen.vampirism.entity.player.tasks.req.ItemRequirement;
import de.teamlapen.vampirism.inventory.TaskBoardMenu;
import de.teamlapen.vampirism.inventory.TaskMenu;
import de.teamlapen.vampirism.inventory.VampirismMenu;
import de.teamlapen.vampirism.network.ClientboundTaskPacket;
import de.teamlapen.vampirism.network.ClientboundTaskStatusPacket;
import de.teamlapen.vampirism.network.ServerboundTaskActionPacket;
import de.teamlapen.vampirism.util.CodecUtil;
import de.teamlapen.vampirism.util.OilUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

public class TaskManager implements ITaskManager {
    private static final Logger LOGGER = LogManager.getLogger(TaskManager.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    private static final UUID UNIQUE_TASKS = UUID.fromString("e2c6068a-8f0e-4d5b-822a-38ad6ecf98c9");

    @NotNull
    private final IPlayableFaction<?> faction;
    @NotNull
    private final ServerPlayer player;
    @NotNull
    private final IFactionPlayer<?> factionPlayer;
    @NotNull
    private final Set<ResourceKey<Task>> completedTasks = new HashSet<>();
    @NotNull
    private final Map<UUID, TaskWrapper> taskWrapperMap = new HashMap<>();

    private final Registry<Task> registry;

    public TaskManager(@NotNull ServerPlayer player, @NotNull IFactionPlayer<?> factionPlayer, @NotNull IPlayableFaction<?> faction) {
        this.faction = faction;
        this.player = player;
        this.factionPlayer = factionPlayer;
        this.registry = player.level().registryAccess().registryOrThrow(VampirismRegistries.TASK_ID);
        debug("created player={} faction={} registrySize={}", playerName(player), faction.getID(), this.registry.size());
        debugTaskRegistryPresence();
    }

    // interface -------------------------------------------------------------------------------------------------------

    @Override
    public void abortTask(UUID taskBoardId, @NotNull UUID taskInstance, boolean remove) {
        debug("abort/remove player={} board={} taskInstance={} remove={}", playerName(player), taskBoardId, taskInstance, remove);
        this.taskWrapperMap.get(taskBoardId).removeTask(taskInstance, remove);
    }


    @Override
    public void acceptTask(UUID taskBoardId, @NotNull UUID taskInstance) {
        TaskWrapper wrapper = this.taskWrapperMap.get(taskBoardId);
        ITaskInstance offered = wrapper == null ? null : wrapper.getTaskInstance(taskInstance);
        if (offered == null || offered.isAccepted() || offered.isCompleted()
                || !isTaskUnlocked(offered.getTask())
                || (offered.isUnique(this.registry) && this.completedTasks.contains(offered.getTask()))) {
            return;
        }
        ITaskInstance ins = wrapper.acceptTask(taskInstance, this.player.level().getGameTime() + getTaskTimeConfig() * 1200L);
        this.player.awardStat(ModStats.tasks_accepted);
        debug("accepted player={} board={} taskInstance={} task={} duration={} expires={}",
                playerName(player), taskBoardId, taskInstance, ins.getTask().location(),
                ins.getTaskDuration(), ins.getTaskTimeStamp());
        this.updateStats(ins);
    }

    /**
     * Handle a task action message that was sent from client to server
     */
    public void handleTaskActionMessage(@NotNull ServerboundTaskActionPacket msg) {
        debug("action packet player={} board={} taskInstance={} action={}",
                playerName(player), msg.entityId(), msg.task(), msg.action());
        TaskBoardMenu boardMenu = player.containerMenu instanceof TaskBoardMenu menu ? menu : null;
        UUID activeBoardId = null;
        if (boardMenu != null) {
            activeBoardId = boardMenu.getTaskBoardId();
            if (activeBoardId == null || !boardMenu.isValidServerBoard(player, activeBoardId)) {
                return;
            }
            if (!activeBoardId.equals(msg.entityId()) && !UNIQUE_TASKS.equals(msg.entityId())) {
                openTaskMasterScreen(activeBoardId);
                return;
            }
        } else if (!(player.containerMenu instanceof VampirismMenu)) {
            return;
        }

        TaskWrapper wrapper = this.taskWrapperMap.get(msg.entityId());
        ITaskInstance task = wrapper == null ? null : wrapper.getTaskInstance(msg.task());
        if (msg.action() != null && task != null && !task.isCompleted()
                && msg.entityId().equals(task.getTaskBoard())) {
            switch (msg.action()) {
                case COMPLETE -> {
                    if (task.isAccepted()) completeTask(msg.entityId(), msg.task());
                }
                case ACCEPT -> acceptTask(msg.entityId(), msg.task());
                case ABORT -> {
                    if (task.isAccepted()) abortTask(msg.entityId(), msg.task(), false);
                }
                case REMOVE -> {
                    if (task.isAccepted() && !task.isUnique(this.registry)
                            && player.level().getGameTime() > task.getTaskTimeStamp()) {
                        abortTask(msg.entityId(), msg.task(), true);
                    }
                }
            }
        }

        if (boardMenu != null) {
            openTaskMasterScreen(activeBoardId);
        } else {
            sendVampirismMenuStatus();
        }
    }

    /**
     * applies the reward of the given taskInstance
     */
    public void applyRewards(@NotNull ITaskInstance taskInstance) {
        int beforeLord = de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(player)
                .map(de.teamlapen.vampirism.entity.factions.FactionPlayerHandler::getLordLevel)
                .orElse(0);
        debug("reward apply player={} task={} reward={} lordBefore={}",
                playerName(player), taskInstance.getTask().location(),
                taskInstance.getReward().getClass().getSimpleName(), beforeLord);
        taskInstance.getReward().applyReward(this.factionPlayer);
        int afterLord = de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(player)
                .map(de.teamlapen.vampirism.entity.factions.FactionPlayerHandler::getLordLevel)
                .orElse(0);
        debug("reward applied player={} task={} lordAfter={}",
                playerName(player), taskInstance.getTask().location(), afterLord);
    }

    /**
     * @param taskInstance the taskInstance that should be checked
     * @return whether the taskInstance can be completed or not
     */
    public boolean canCompleteTask(@NotNull ITaskInstance taskInstance) {
        if (!isTaskUnlocked(taskInstance.getTask())) return false;
        if (!isTimeEnough(taskInstance, this.player.level().getGameTime())) return false;
        for (TaskRequirement.Requirement<?> requirement : getTask(taskInstance.getTask()).getRequirement().getAll()) {
            if (!checkStat(taskInstance, requirement)) {
                return false;
            }
        }
        return true;
    }

    private Task getTask(ResourceKey<Task> key) {
        return this.registry.get(key.location());
    }

    @Override
    public void completeTask(UUID taskBoardId, @NotNull UUID taskInstance) {
        TaskWrapper wrapper = this.taskWrapperMap.get(taskBoardId);
        ITaskInstance ins = wrapper == null ? null : wrapper.getTaskInstance(taskInstance);
        if (ins == null || !ins.isAccepted() || ins.isCompleted() || !canCompleteTask(ins)) {
            debug("complete rejected player={} board={} taskInstance={} task={} accepted={} completed={}",
                    playerName(player), taskBoardId, taskInstance,
                    ins == null ? null : ins.getTask().location(), ins != null && ins.isAccepted(), ins != null && ins.isCompleted());
            return;
        }
        this.completedTasks.add(ins.getTask());
        wrapper.removeTask(ins, true);
        if (!ins.isUnique(this.registry)) {
            ++wrapper.lessTasks;
        }
        this.removeRequirements(ins);
        this.applyRewards(ins);
        this.player.awardStat(ModStats.tasks_completed);
        debug("completed player={} board={} taskInstance={} task={} completedCount={}",
                playerName(player), taskBoardId, taskInstance, ins.getTask().location(), completedTasks.size());
    }

    /**
     * returns all completed task requirements for the given taskInstances for the specific task board
     *
     * @param taskInstances the task for which the requirements are needed
     * @return map of completed requirement per task
     */
    @NotNull
    public Map<UUID, Map<ResourceLocation, Integer>> getCompletedRequirements(@NotNull Collection<ITaskInstance> taskInstances) {
        Map<UUID, Map<ResourceLocation, Integer>> completedRequirements = Maps.newHashMap();
        taskInstances.forEach(task -> {
            Map<ResourceLocation, Integer> completed = getCompletedRequirements(task);
            if (!completed.isEmpty()) {
                completedRequirements.put(task.getId(), completed);
            }
        });
        return completedRequirements;
    }

    public int getTaskTimeConfig() {
        if (this.player.getServer().isDedicatedServer()) {
            return VampirismConfig.BALANCE.taskDurationDedicatedServer.get();
        }
        return VampirismConfig.BALANCE.taskDurationSinglePlayer.get();
    }

    // task filter -----------------------------------------------------------------------------------------------------

    @Override
    public boolean hasAvailableTasks(@NotNull UUID taskBoardId) {
        return !(getTasks(taskBoardId).isEmpty() && getUniqueTasks().isEmpty());
    }

    public int getVisibleTaskCount(@NotNull UUID taskBoardId) {
        return getTasks(taskBoardId).size() + getUniqueTasks().size();
    }

    public int getAcceptedTaskCount() {
        return taskWrapperMap.values().stream().mapToInt(wrapper -> wrapper.getAcceptedTasks().size()).sum();
    }

    /**
     * @param task the task that should be checked
     * @return whether the task is unlocked my the player or not
     */
    public boolean isTaskUnlocked(@NotNull ResourceKey<Task> task) {
        if (!matchesFaction(task)) return false;
        for (TaskUnlocker taskUnlocker : getTask(task).getUnlocker()) {
            if (!taskUnlocker.isUnlocked(this.factionPlayer)) {
                return false;
            }
        }
        return true;
    }

    public boolean isTaskUnlocked(@NotNull Holder<Task> task) {
        if (!matchesFaction(task)) return false;
        for (TaskUnlocker taskUnlocker : task.value().getUnlocker()) {
            if (!taskUnlocker.isUnlocked(this.factionPlayer)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void openTaskMasterScreen(@NotNull UUID taskBoardId) {
        if (player.containerMenu instanceof TaskBoardMenu) {
            ((TaskBoardMenu) player.containerMenu).setServerTaskBoardId(taskBoardId);
            debugTaskRegistryAudit();
            TaskWrapper wrapper = this.taskWrapperMap.computeIfAbsent(taskBoardId, TaskWrapper::new);
            Set<ITaskInstance> selectedTasks = new HashSet<>(getTasks(taskBoardId));
            selectedTasks.addAll(getUniqueTasks());
            ClientboundTaskStatusPacket.send(player, new ClientboundTaskStatusPacket(selectedTasks, this.getCompletableTasks(selectedTasks), getCompletedRequirements(selectedTasks), player.containerMenu.containerId, taskBoardId));
            debug("sent task screen player={} board={} visible={} completable={} container={} tasks={}",
                    playerName(player), taskBoardId, selectedTasks.size(), getCompletableTasks(selectedTasks).size(),
                    player.containerMenu.containerId, selectedTasks.stream()
                            .map(task -> task.getTask().location().toString())
                            .sorted()
                            .collect(Collectors.joining(",")));
            wrapper.lastSeenPos = this.player.blockPosition();
        }
    }

    @Override
    public void openVampirismMenu() {
        if (!player.isAlive()) return;
        player.openMenu(new SimpleMenuProvider((i, inventory, player) -> new VampirismMenu(i, inventory), Component.empty()));
        sendVampirismMenuStatus();
    }

    private void sendVampirismMenuStatus() {
        if (player.containerMenu instanceof TaskMenu) {
            ClientboundTaskPacket.send(player, new ClientboundTaskPacket(player.containerMenu.containerId, this.taskWrapperMap, this.taskWrapperMap.entrySet().stream().map(entry -> Pair.of(entry.getKey(), getCompletableTasks(entry.getValue().getAcceptedTasks()))).collect(Collectors.toMap(Pair::getKey, Pair::getValue)), this.taskWrapperMap.values().stream().map(wrapper -> Pair.of(wrapper.id, getCompletedRequirements(wrapper.tasks.values()))).collect(Collectors.toMap(Pair::getKey, Pair::getValue))));
        }
    }

    public void readNBT(@NotNull CompoundTag compoundNBT) {
        if (compoundNBT.contains("taskWrapper")) {
            ListTag infos = compoundNBT.getList("taskWrapper", 10);
            for (int i = 0; i < infos.size(); i++) {
                CompoundTag nbt = infos.getCompound(i);
                var decode = TaskWrapper.CODEC.decode(NbtOps.INSTANCE, nbt).map(com.mojang.datafixers.util.Pair::getFirst).result();
                if (decode.isEmpty()) {
                    try {
                        TaskWrapper w = TaskWrapper.readLegacy(nbt);
                        decode = Optional.of(w);
                    } catch (Exception e) {
                        // [64Y-hotfix2] Log invalid task wrapper during deserialization
                        LogManager.getLogger().error("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_taskmanager_guard stage=read invalidTask=codec_error action=skip_invalid_task result=fail player={} error={}",
                                playerName(player), e.getMessage());
                    }
                }
                decode.ifPresent(wrapper -> this.taskWrapperMap.put(wrapper.id, wrapper));
            }
        }
        //completed tasks
        if (compoundNBT.contains("completedTasks")) {
            compoundNBT.getCompound("completedTasks").getAllKeys().forEach(taskId -> {
                var key = ResourceKey.create(VampirismRegistries.TASK_ID, new ResourceLocation(taskId));
                if (this.registry.containsKey(key)) {
                    this.completedTasks.add(key);
                } else {
                    // [64Y-hotfix2] Skip invalid task IDs on load
                    if (Boolean.getBoolean("vampirism.playerDataDebug")) {
                        LogManager.getLogger().warn("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_taskmanager_guard stage=read invalidTask={} action=skip_invalid_task result=sanitized player={}",
                                taskId, playerName(player));
                    }
                }
            });
        }
        if (Boolean.getBoolean("vampirism.playerDataDebug")) {
            LogManager.getLogger().info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_transition_audit stage=taskmanager_read_complete tasks={} completed={} player={}",
                    taskWrapperMap.size(), completedTasks.size(), playerName(player));
        }
        debug("read nbt player={} wrappers={} completed={}", playerName(player), taskWrapperMap.size(), completedTasks.size());
    }

    // task actions ----------------------------------------------------------------------------------------------------

    /**
     * remove the taskInstance's requirements from the player
     */
    public void removeRequirements(@NotNull ITaskInstance taskInstance) {
        getTask(taskInstance.getTask()).getRequirement().removeRequirement(this.factionPlayer);
    }

    @Override
    public void reset() {
        this.completedTasks.clear();
        this.taskWrapperMap.values().forEach(wrapper -> {
            wrapper.lessTasks = 0;
            wrapper.tasks.clear();
        });
    }

    /**
     * Get the total number of active task wrappers (for debugging/validation).
     * [64Y-hotfix2] Used for playerdata state validation after transitions.
     */
    public int getActiveTaskCount() {
        return this.taskWrapperMap.size();
    }

    // general ---------------------------------------------------------------------------------------------------------

    @Override
    public void resetTaskLists() {
        this.taskWrapperMap.values().forEach(TaskWrapper::reset);
        this.updateTaskLists();
    }

    @Override
    public void resetUniqueTask(@NotNull ResourceKey<Task> id) {
        this.registry.getHolder(id).filter(a -> a.is(ModTags.Tasks.IS_UNIQUE)).ifPresent(task -> {
            this.completedTasks.remove(task.key());
            TaskWrapper wrapper = this.taskWrapperMap.get(UNIQUE_TASKS);
            if (wrapper != null) {
                wrapper.tasks.values().removeIf(ins -> task.is(ins.getTask()));
            }
        });

    }

    /**
     * updates the task list once per day ({@link #updateTaskLists()}
     */
    public void tick() {
        if (this.player.getCommandSenderWorld().getGameTime() % 24000 == 0) {
            this.updateTaskLists();
        }
    }

    @Override
    public void updateTaskLists() {
        for (TaskWrapper value : this.taskWrapperMap.values()) {
            if (value.id == UNIQUE_TASKS) continue;
            if (value.getAcceptedTasks().isEmpty()) {
                value.tasks.clear();
                continue;
            }
            value.tasks.values().removeIf(task -> !value.getAcceptedTasks().contains(task));
        }
    }

    @Override
    public boolean wasTaskCompleted(@NotNull ResourceKey<Task> task) {
        return this.completedTasks.contains(task);
    }

    // task methods ----------------------------------------------------------------------------------------------------

    public void writeNBT(@NotNull CompoundTag compoundNBT) {
        //completed tasks
        if (!this.completedTasks.isEmpty()) {
            CompoundTag tasksNBT = new CompoundTag();
            this.completedTasks.forEach(key -> {
                tasksNBT.putBoolean(key.location().toString(), true);
            });
            compoundNBT.put("completedTasks", tasksNBT);
        }


        if (!this.taskWrapperMap.isEmpty()) {
            ListTag infos = new ListTag();
            this.taskWrapperMap.forEach((a, b) -> {
                DataResult<Tag> result = TaskWrapper.CODEC.encodeStart(NbtOps.INSTANCE, b);
                // [64Y-hotfix1] Use resultOrPartial instead of getOrThrow to prevent RuntimeException
                // propagation through CCA writeToNbt → player save failure → "Invalid Player Data".
                result.resultOrPartial(error -> LogManager.getLogger().error(
                        "TaskWrapper encode error for player={}: {}",
                        playerName(player), error)).ifPresent(infos::add);
            });
            compoundNBT.put("taskWrapper", infos);
        }
        debug("wrote nbt player={} wrappers={} completed={}", playerName(player), taskWrapperMap.size(), completedTasks.size());
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] task " + message, args);
        }
    }

    private void debugTaskRegistryAudit() {
        if (!LORD_DEBUG) return;
        debug("registry audit player={} faction={} level={} lordLevel={} registrySize={} vampire_lord1={} hunter_lord1={} lordTasks={} vampireTag={} hunterTag={} lordTag={}",
                playerName(player), faction.getID(), factionPlayer.getLevel(),
                de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(player)
                        .map(de.teamlapen.vampirism.entity.factions.FactionPlayerHandler::getLordLevel)
                        .orElse(0),
                this.registry.size(),
                this.registry.containsKey(ModTasks.VAMPIRE_LORD_1),
                this.registry.containsKey(ModTasks.HUNTER_LORD_1),
                taskIdsMatching("lord"),
                tagIds(ModTags.Tasks.IS_VAMPIRE),
                tagIds(ModTags.Tasks.IS_HUNTER),
                tagIds(ModTags.Tasks.AWARDS_LORD_LEVEL));
    }

    private void debugTaskRegistryPresence() {
        if (!LORD_DEBUG) return;
        debug("registry presence faction={} registrySize={} vampire_lord1={} hunter_lord1={} lordTasks={} vampireTag={} hunterTag={} lordTag={}",
                faction.getID(),
                this.registry.size(),
                this.registry.containsKey(ModTasks.VAMPIRE_LORD_1),
                this.registry.containsKey(ModTasks.HUNTER_LORD_1),
                taskIdsMatching("lord"),
                tagIds(ModTags.Tasks.IS_VAMPIRE),
                tagIds(ModTags.Tasks.IS_HUNTER),
                tagIds(ModTags.Tasks.AWARDS_LORD_LEVEL));
    }

    private void debugCandidateTasks(@NotNull String pool, @NotNull Collection<Holder.Reference<Task>> tasks) {
        if (!LORD_DEBUG) return;
        for (Holder.Reference<Task> task : tasks.stream().sorted(Comparator.comparing(task -> task.key().location().toString())).toList()) {
            boolean isUnique = task.is(ModTags.Tasks.IS_UNIQUE);
            if ("normal".equals(pool) && isUnique && !task.key().location().getPath().contains("lord")) {
                continue;
            }
            boolean matchesFaction = matchesFaction(task);
            boolean unlocked = matchesFaction && isTaskUnlocked(task);
            boolean completed = this.completedTasks.contains(task.key());
            debug("visible candidate pool={} task={} title='{}' playerFaction={} level={} lordLevel={} hasFactionTag={} vampireTag={} hunterTag={} lordTag={} unique={} matchesFaction={} unlockerResult={} accepted={} completed={} completable={} reward={} hidden reason={}",
                    pool,
                    task.key().location(),
                    task.value().getTitle().getString(),
                    this.faction.getID(),
                    this.factionPlayer.getLevel(),
                    de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(player)
                            .map(de.teamlapen.vampirism.entity.factions.FactionPlayerHandler::getLordLevel)
                            .orElse(0),
                    task.is(ModTags.Tasks.HAS_FACTION),
                    task.is(ModTags.Tasks.IS_VAMPIRE),
                    task.is(ModTags.Tasks.IS_HUNTER),
                    task.is(ModTags.Tasks.AWARDS_LORD_LEVEL),
                    isUnique,
                    matchesFaction,
                    unlocked,
                    false,
                    completed,
                    false,
                    task.value().getReward().getClass().getSimpleName(),
                    hiddenReason(task, completed));
        }
    }

    @NotNull
    private String hiddenReason(@NotNull Holder<Task> task, boolean completed) {
        if (!matchesFaction(task)) {
            return task.is(ModTags.Tasks.HAS_FACTION) ? "wrong faction or missing faction task tag wiring" : "unknown faction mismatch";
        }
        if (task.is(ModTags.Tasks.IS_UNIQUE) && completed) {
            return "already completed";
        }
        for (TaskUnlocker taskUnlocker : task.value().getUnlocker()) {
            if (!taskUnlocker.isUnlocked(this.factionPlayer)) {
                return "unlocker rejected: " + taskUnlocker.getDescription().getString();
            }
        }
        return "visible candidate";
    }

    @NotNull
    private String tagIds(@NotNull TagKey<Task> tag) {
        return java.util.stream.StreamSupport.stream(this.registry.getTagOrEmpty(tag).spliterator(), false)
                .map(holder -> holder.unwrapKey().map(key -> key.location().toString()).orElse("<unbound>"))
                .sorted()
                .collect(Collectors.joining(","));
    }

    @NotNull
    private String taskIdsMatching(@NotNull String needle) {
        return this.registry.holders()
                .map(holder -> holder.key().location())
                .filter(id -> id.getPath().contains(needle))
                .map(ResourceLocation::toString)
                .sorted()
                .collect(Collectors.joining(","));
    }

    @NotNull
    private static String playerName(@NotNull ServerPlayer player) {
        return player.getGameProfile() != null ? player.getGameProfile().getName() : player.getStringUUID();
    }

    /**
     * checks if the requirement is completed
     *
     * @param taskInstance the taskInstance of the requirement
     * @param requirement  the requirement to check
     * @return if the requirement is completed
     */
    private boolean checkStat(@NotNull ITaskInstance taskInstance, @NotNull TaskRequirement.Requirement<?> requirement) {
        return getStat(taskInstance, requirement) >= requirement.getAmount(this.factionPlayer);
    }

    /**
     * removes all completable taskInstances from the given task set and returns the removed taskInstances
     *
     * @param taskInstances the taskInstances to be filtered
     * @return all completable taskInstances from the given task set
     */
    private @NotNull Set<UUID> getCompletableTasks(@NotNull Set<ITaskInstance> taskInstances) {
        return taskInstances.stream().filter(this::canCompleteTask).map(ITaskInstance::getId).collect(Collectors.toSet());
    }

    /**
     * returns all completed taskInstance requirements for the given taskInstance for the specific taskInstance board
     *
     * @param taskInstance the taskInstance to be checked
     * @return a list of all taskInstance requirements
     */
    private @NotNull Map<ResourceLocation, Integer> getCompletedRequirements(@NotNull ITaskInstance taskInstance) {
        Map<ResourceLocation, Integer> completed = new HashMap<>();
        for (TaskRequirement.Requirement<?> requirement : getTask(taskInstance.getTask()).getRequirement().getAll()) {
            completed.put(requirement.id(), getStat(taskInstance, requirement));
        }
        return completed;
    }

    private int getStat(@NotNull ITaskInstance taskInstance, @NotNull TaskRequirement.Requirement<?> requirement) {
        Map<ResourceLocation, Integer> stats = taskInstance.getStats();
        if (!taskInstance.isAccepted()) return 0;
        int neededStat = 0;
        int actualStat = 0;
        switch (requirement.getType()) {
            case STATS -> {
                actualStat = this.player.getStats().getValue(Stats.CUSTOM.get((ResourceLocation) requirement.getStat(this.factionPlayer)));
                neededStat = stats.get(requirement.id()) + requirement.getAmount(this.factionPlayer);
            }
            case ENTITY -> {
                actualStat = this.player.getStats().getValue(Stats.ENTITY_KILLED.get((EntityType<?>) requirement.getStat(this.factionPlayer)));
                neededStat = stats.get(requirement.id()) + requirement.getAmount(this.factionPlayer);
            }
            case ENTITY_TAG -> {
                //noinspection unchecked
                Registry<EntityType<?>> entityRegistry = this.player.level().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
                for (Holder<EntityType<?>> holder : entityRegistry.getTagOrEmpty((TagKey<EntityType<?>>) requirement.getStat(this.factionPlayer))) {
                    actualStat += this.player.getStats().getValue(Stats.ENTITY_KILLED.get(holder.value()));
                }
                neededStat = stats.get(requirement.id()) + requirement.getAmount(this.factionPlayer);
            }
            case ITEMS -> {
                ItemStack stack = ((ItemRequirement) requirement).getItemStack();
                neededStat = stack.getCount();
                actualStat = countItem(this.player.getInventory(), stack);
            }
            case BOOLEAN -> {
                if (!(Boolean) requirement.getStat(this.factionPlayer)) return 0;
                return 1;
            }
        }
        return Math.min(requirement.getAmount(this.factionPlayer) - (neededStat - actualStat), requirement.getAmount(this.factionPlayer));
    }

    /**
     * gets all visible tasks for a task board
     * <p>
     * locks task that are no longer unlocked
     * if there are fewer tasks already chosen, add new task
     *
     * @param taskBoardId the id of the task board
     * @return all visible tasks for the task board
     */
    private @NotNull Collection<ITaskInstance> getTasks(@NotNull UUID taskBoardId) {
        TaskWrapper wrapper = this.taskWrapperMap.computeIfAbsent(taskBoardId, TaskWrapper::new);
        if (!wrapper.tasks.isEmpty()) {
            this.removeLockedTasks(wrapper.getTaskInstances());
        }
        wrapper.taskAmount = wrapper.taskAmount < 0 ? player.getRandom().nextInt(VampirismConfig.BALANCE.taskMasterMaxTaskAmount.get()) + 1 - wrapper.lessTasks : wrapper.taskAmount;
        if (wrapper.tasks.size() < wrapper.taskAmount) {
            List<Holder.Reference<Task>> tasks = this.registry.holders().collect(Collectors.toList());
            Collections.shuffle(tasks);
            debugCandidateTasks("normal", tasks);
            wrapper.tasks.putAll(tasks.stream().filter(this::matchesFaction).filter(task -> !task.is(ModTags.Tasks.IS_UNIQUE)).filter(this::isTaskUnlocked).limit(wrapper.taskAmount - wrapper.tasks.size()).map(task -> new TaskInstance(task, taskBoardId, this.factionPlayer, this.getTaskTimeConfig() * 1200L)).collect(Collectors.toMap(TaskInstance::getId, t -> t)));
        }
        this.updateStats(wrapper.getTaskInstances());
        return wrapper.getTaskInstances();
    }

    /**
     * gets all visible unique tasks
     * <p>
     * locks task that are no longer unlocked
     *
     * @return all visible unique tasks
     */
    private @NotNull Collection<ITaskInstance> getUniqueTasks() {
        TaskWrapper wrapper = this.taskWrapperMap.computeIfAbsent(UNIQUE_TASKS, TaskWrapper::new);
        Map<UUID, ITaskInstance> uniqueTasks = wrapper.tasks;
        if (!uniqueTasks.isEmpty()) {
            this.removeLockedTasks(uniqueTasks.values());
        }
        Collection<ResourceKey<Task>> tasks = uniqueTasks.values().stream().map(ITaskInstance::getTask).collect(Collectors.toSet());
        debugCandidateTasks("unique", this.registry.holders().collect(Collectors.toList()));
        uniqueTasks.putAll(this.registry.holders().filter(this::matchesFaction).filter(t -> t.is(ModTags.Tasks.IS_UNIQUE)).filter(task -> !tasks.contains(task.key())).filter(task -> !this.completedTasks.contains(task.key())).filter(this::isTaskUnlocked).map(task -> new TaskInstance(task, UNIQUE_TASKS, this.factionPlayer, 0)).collect(Collectors.toMap(TaskInstance::getId, a -> a)));
        wrapper.tasks.putAll(uniqueTasks);
        this.updateStats(uniqueTasks.values());
        return uniqueTasks.values();
    }

    private boolean isTimeEnough(@NotNull ITaskInstance taskInstance, long gameTime) {
        if (!taskInstance.isUnique(this.registry)) {
            return taskInstance.getTaskTimeStamp() >= gameTime;
        }
        return true;
    }

    /**
     * @param task the task that should be checked
     * @return whether the task's faction is applicant to the taskManager's {@link #faction}
     */
    private boolean matchesFaction(@NotNull ResourceKey<Task> task) {
        return this.registry.getHolder(task).map(this::matchesFaction).orElse(false);
    }

    private boolean matchesFaction(@NotNull Holder<Task> task) {
        return !task.is(ModTags.Tasks.HAS_FACTION) || this.faction.getTag(VampirismRegistries.TASK_ID).map(task::is).orElse(false);
    }

    /**
     * removes all no longer unlocked task from the specific task board
     *
     * @param taskInstances the task to be checked
     */
    private void removeLockedTasks(@NotNull Collection<ITaskInstance> taskInstances) {
        taskInstances.removeIf(task -> {
            if (!this.isTaskUnlocked(task.getTask())) {
                task.aboardTask();
                return true;
            }
            return false;
        });
    }

    private static int countItem(Inventory inventory, ItemStack stack) {
        int i = 0;

        for(int j = 0; j < inventory.getContainerSize(); ++j) {
            ItemStack itemstack = inventory.getItem(j);
            if (ItemStack.isSameItem(itemstack, stack) && checkPotionEqual(itemstack, stack) && checkOilEqual(itemstack, stack)) {
                i += itemstack.getCount();
            }
        }

        return i;
    }

    public static boolean checkPotionEqual(ItemStack stack1, ItemStack stack2) {
        return PotionUtils.getPotion(stack1) == PotionUtils.getPotion(stack2);
    }

    public static boolean checkOilEqual(ItemStack stack1, ItemStack stack2) {
        return OilUtils.getOil(stack1) == OilUtils.getOil(stack2);
    }

    // save/load -------------------------------------------------------------------------------------------------------

    /**
     * updated the saved stat target for the taskInstances of the task board
     *
     * @param taskInstances the taskInstances to be updated
     */
    private void updateStats(@NotNull Collection<ITaskInstance> taskInstances) {
        taskInstances.forEach(this::updateStats);
    }

    /**
     * updated the saved stat target for the taskInstance of the taskInstance board
     *
     * @param taskInstance the taskInstance to be updated
     */
    private void updateStats(@NotNull ITaskInstance taskInstance) {
        if (!taskInstance.isAccepted()) return;
        Task task = getTask(taskInstance.getTask());
        if (!task.getRequirement().isHasStatBasedReq()) return;
        Map<ResourceLocation, Integer> reqStats = taskInstance.getStats();
        Registry<EntityType<?>> entityRegistry = this.player.level().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        for (TaskRequirement.Requirement<?> requirement : task.getRequirement().getAll()) {
            switch (requirement.getType()) {
                case STATS -> reqStats.putIfAbsent(requirement.id(), this.player.getStats().getValue(Stats.CUSTOM.get((ResourceLocation) requirement.getStat(this.factionPlayer))));
                case ENTITY -> reqStats.putIfAbsent(requirement.id(), this.player.getStats().getValue(Stats.ENTITY_KILLED.get((EntityType<?>) requirement.getStat(this.factionPlayer))));
                case ENTITY_TAG -> {
                    int amount = 0;
                    //noinspection unchecked
                    for (Holder<EntityType<?>> holder : entityRegistry.getTagOrEmpty((TagKey<EntityType<?>>) requirement.getStat(this.factionPlayer))) {
                        amount += this.player.getStats().getValue(Stats.ENTITY_KILLED.get(holder.value()));
                    }
                    reqStats.putIfAbsent(requirement.id(), amount);
                }
                default -> {
                }
            }
        }
    }

    public static class TaskWrapper {

        public static final Codec<TaskWrapper> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
                CodecUtil.UUID.fieldOf("id").forGetter(i -> i.id),
                Codec.INT.fieldOf("lessTasks").forGetter(i -> i.lessTasks),
                Codec.INT.fieldOf("taskAmount").forGetter(i -> i.taskAmount),
                Codec.unboundedMap(CodecUtil.UUID, TaskInstance.CODEC).fieldOf("tasksSize").forGetter(i -> (Map<UUID, TaskInstance>) (Object) i.tasks),
                BlockPos.CODEC.optionalFieldOf("lastSeenPos").forGetter(i -> Optional.ofNullable(i.lastSeenPos))
        ).apply(instance, TaskWrapper::new));

        /**
         * used for backwards compatibility
         */
        @Deprecated
        public static @NotNull TaskWrapper readLegacy(@NotNull CompoundTag nbt) {
            UUID id = nbt.getUUID("id");
            int lessTasks = nbt.getInt("lessTasks");
            int taskAmount = nbt.getInt("taskAmount");
            Map<UUID, TaskInstance> tasks = new HashMap<>();
            BlockPos taskBoardInfo = null;
            if (nbt.contains("pos")) {
                ListTag pos = nbt.getList("pos", 6);
                taskBoardInfo = new BlockPos((int) pos.getDouble(0), (int) pos.getDouble(1), (int) pos.getDouble(2));
            }

            int taskSize = nbt.getInt("tasksSize");
            ListTag tasksNBT = nbt.getList("tasks", 10);
            for (int i = 0; i < taskSize; i++) {
                TaskInstance ins = TaskInstance.readLegacy(tasksNBT.getCompound(i));
                tasks.put(ins.getId(), ins);
            }
            return new TaskWrapper(id, lessTasks, taskAmount, tasks, Optional.ofNullable(taskBoardInfo));
        }

        private final UUID id;
        @NotNull
        private final Map<UUID, ITaskInstance> tasks;
        private int lessTasks;
        private int taskAmount;
        @Nullable
        private BlockPos lastSeenPos;

        public TaskWrapper(UUID id) {
            this.id = id;
            this.lessTasks = 0;
            this.taskAmount = -1;
            this.tasks = new HashMap<>();
            this.lastSeenPos = null;
        }

        @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
        private TaskWrapper(UUID id, int lessTasks, int taskAmount, @NotNull Map<UUID, TaskInstance> tasks, @Nullable Optional<BlockPos> lastSeenPos) {
            this.id = id;
            this.lessTasks = lessTasks;
            this.taskAmount = taskAmount;
            this.tasks = new HashMap<>((Map<UUID, ITaskInstance>) (Object) tasks);
            this.lastSeenPos = lastSeenPos.orElse(null);
        }

        public @NotNull ITaskInstance acceptTask(UUID taskInstance, long timeStamp) {
            ITaskInstance ins = this.tasks.get(taskInstance);
            ins.startTask(timeStamp);
            return ins;
        }

        public void encode(@NotNull FriendlyByteBuf buffer) {
            buffer.writeUUID(this.id);
            buffer.writeVarInt(this.lessTasks);
            buffer.writeVarInt(this.taskAmount);
            buffer.writeBoolean(this.lastSeenPos != null);
            if (this.lastSeenPos != null) {
                buffer.writeBlockPos(this.lastSeenPos);
            }
            buffer.writeVarInt(this.tasks.size());
            this.tasks.values().forEach(taskInstance -> taskInstance.encode(buffer));
        }

        /**
         * This returns a {@link Map#keySet()}, which means that adding elements is not supported.
         */
        @NotNull
        public Set<ITaskInstance> getAcceptedTasks() {
            return this.tasks.values().stream().filter(ITaskInstance::isAccepted).collect(Collectors.toSet());
        }

        public UUID getId() {
            return id;
        }

        @NotNull
        public Optional<BlockPos> getLastSeenPos() {
            return Optional.ofNullable(lastSeenPos);
        }

        public ITaskInstance getTaskInstance(UUID taskInstance) {
            return this.tasks.get(taskInstance);
        }

        @NotNull
        public Collection<ITaskInstance> getTaskInstances() {
            return tasks.values();
        }

        public void removeTask(@NotNull ITaskInstance taskInstance, boolean delete) {
            if (delete) {
                this.tasks.remove(taskInstance.getId());
            }
            taskInstance.aboardTask();
        }

        public void removeTask(UUID taskInstance, boolean delete) {
            this.removeTask(this.tasks.get(taskInstance), delete);
        }

        private void reset() {
            this.tasks.clear();
            this.lessTasks = 0;
            this.taskAmount = -1;
        }
    }

}
