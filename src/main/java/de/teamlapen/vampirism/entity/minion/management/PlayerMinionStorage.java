package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.MinionDebugPolicy;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.lord.skills.LordSkills;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Phase 59A: foundational lord minion ownership storage.
 *
 * <p>Stores minion ownership as player-scoped component data (CCA), preserving
 * Forge semantics that minion ownership is server-authoritative and persisted.
 * This phase intentionally does not restore full MinionEntity runtime.</p>
 */
public class PlayerMinionStorage implements AutoSyncedComponent {
    private static final Logger LOGGER = LogManager.getLogger(PlayerMinionStorage.class);
    private static final String KEY_MINIONS = "minions";
    private static final String KEY_MINION_ID = "minion_id";
    private static final String KEY_OWNER = "owner";
    private static final String KEY_FACTION = "faction";
    private static final String KEY_ENTITY_TYPE = "entity_type";
    private static final String KEY_ENTITY_UUID = "entity_uuid";
    private static final String KEY_MINION_LEVEL = "minion_level";
    private static final String KEY_CREATED_AT = "created_at";
    private static final String KEY_COMMAND_STATE = "command_state";
    private static final String KEY_TASK_LOCKED = "task_locked";
    private static final String KEY_LIFECYCLE = "lifecycle";
    private static final String KEY_RECOVERY_TICKS = "recovery_ticks";
    private static final String KEY_RECOVERING_NAME = "recovering_name";
    private static final String KEY_RESPAWN_SNAPSHOT = "respawn_snapshot";
    private static final String KEY_ACTIVE_TASK = "active_task";
    private static final String KEY_TASK_COOLDOWN = "task_cooldown";
    private static final String KEY_LAST_BACKGROUND_GAME_TIME = "last_background_game_time";
    private static final String KEY_MINION_NAME_SCHEMA = "minion_name_schema";
    private static final String KEY_MINION_NAME_STATE = "minion_name_state";
    private static final String KEY_CANONICAL_MINION_NAME = "canonical_minion_name";
    private static final int MINION_NAME_SCHEMA = 1;
    private static final ResourceLocation COLLECT_BLOOD_TASK_ID = new ResourceLocation("vampirism", "collect_blood");
    private static final ResourceLocation COLLECT_HUNTER_ITEMS_TASK_ID = new ResourceLocation("vampirism", "collect_hunter_items");
    private static final RandomSource COLLECTING_RNG = RandomSource.create();
    private static boolean BACKGROUND_AUDIT_LOGGED = false;

    private final Player player;
    private final List<MinionEntry> minions = new ArrayList<>();
    private long lastBackgroundGameTime = -1L;

    public PlayerMinionStorage(Player player) {
        this.player = player;
    }

    /** Minion slot state is private to its owner; observers receive public entity tracking only. */
    @Override
    public boolean shouldSyncWith(@NotNull ServerPlayer recipient) {
        return player.getUUID().equals(recipient.getUUID());
    }

    public @NotNull Optional<MinionEntry> getMinionById(@NotNull UUID minionId) {
        return minions.stream().filter(entry -> entry.minionId.equals(minionId)).findFirst();
    }

    public @NotNull Optional<MinionEntry> getMinionByEntityUuid(@NotNull UUID entityUuid) {
        return minions.stream().filter(entry -> entityUuid.equals(entry.entityUuid())).findFirst();
    }

    /** Update only a matching ACTIVE owner record; the location is a hint, never a replacement snapshot. */
    public boolean updateLastKnownLocation(@NotNull UUID entityUuid,
                                           @NotNull MinionRecallLocation location,
                                           @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!entityUuid.equals(entry.entityUuid()) || entry.lifecycle() != MinionLifecycle.ACTIVE
                    || !player.getUUID().equals(entry.owner())) {
                continue;
            }
            if (location.equals(entry.lastKnownLocation())) {
                return true;
            }
            MinionEntry updated = entry.withLastKnownLocation(location);
            minions.set(i, updated);
            syncMinions();
            debug("minion_location_update owner={} entity={} dimension={} chunk={},{} reason={}",
                    entry.owner(), entityUuid, location.dimension(), location.chunkX(), location.chunkZ(), reason);
            return true;
        }
        return false;
    }

    /** Commit the post-recall entity reference and location without changing logical minion identity. */
    public boolean completeRecall(@NotNull UUID minionId,
                                  @NotNull UUID expectedEntityUuid,
                                  @NotNull UUID actualEntityUuid,
                                  @NotNull MinionRecallLocation location,
                                  @NotNull String reason) {
        if (!canCompleteRecall(minionId, expectedEntityUuid, actualEntityUuid)) {
            debug("minion_recall_storage_reject entry={} entity={} reason=claim_precondition_failed", minionId, actualEntityUuid);
            return false;
        }
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!minionId.equals(entry.minionId())) {
                continue;
            }
            MinionEntry updated = entry.withEntityUuid(actualEntityUuid).withLastKnownLocation(location);
            minions.set(i, updated);
            syncMinions();
            debug("minion_recall_storage_commit entry={} oldEntity={} newEntity={} dimension={} chunk={},{} reason={}",
                    minionId, expectedEntityUuid, actualEntityUuid, location.dimension(), location.chunkX(), location.chunkZ(), reason);
            return true;
        }
        return false;
    }

    /** Check the owner-slot claim before any entity movement with no storage side effects. */
    public boolean canCompleteRecall(@NotNull UUID minionId,
                                     @NotNull UUID expectedEntityUuid,
                                     @NotNull UUID actualEntityUuid) {
        if (!expectedEntityUuid.equals(actualEntityUuid)) {
            return false;
        }
        MinionEntry match = minions.stream().filter(entry -> minionId.equals(entry.minionId())).findFirst().orElse(null);
        if (match == null || !player.getUUID().equals(match.owner())
                || match.lifecycle() != MinionLifecycle.ACTIVE
                || !expectedEntityUuid.equals(match.entityUuid())) {
            return false;
        }
        return minions.stream().noneMatch(other -> !other.minionId().equals(minionId)
                && actualEntityUuid.equals(other.entityUuid()));
    }

    public static @NotNull Optional<PlayerMinionStorage> getOpt(@NotNull Player player) {
        return VampirismComponentKeys.MINION_STORAGE.maybeGet(player)
                .filter(PlayerMinionStorage.class::isInstance)
                .map(PlayerMinionStorage.class::cast);
    }

    private static @NotNull List<WeightedEntry.Wrapper<ItemStack>> getCollectBloodOutputs() {
        return List.of(
                WeightedEntry.wrap(de.teamlapen.vampirism.items.BloodBottleItem.getStackWithDamage(de.teamlapen.vampirism.items.BloodBottleItem.AMOUNT), 20),
                WeightedEntry.wrap(new ItemStack(ModItems.HUMAN_HEART), 5),
                WeightedEntry.wrap(new ItemStack(Items.IRON_NUGGET, 12), 12),
                WeightedEntry.wrap(new ItemStack(Items.GOLD_NUGGET, 6), 10)
        );
    }

    private static @NotNull List<WeightedEntry.Wrapper<ItemStack>> getCollectHunterItemsOutputs() {
        return List.of(
                WeightedEntry.wrap(new ItemStack(ModItems.GARLIC_BREAD), 10),
                WeightedEntry.wrap(new ItemStack(Items.IRON_NUGGET, 19), 25),
                WeightedEntry.wrap(new ItemStack(Items.GOLD_NUGGET, 7), 10),
                WeightedEntry.wrap(new ItemStack(ModItems.ITEM_GARLIC, 2), 15),
                WeightedEntry.wrap(new ItemStack(Items.COAL, 5), 20)
        );
    }

    private static boolean hasFreeMainInventorySlotOrMergeSpace(@NotNull CompoundTag snapshot) {
        MinionInventory inv = new MinionInventory();
        int availableSize = Math.max(0, snapshot.getInt("minion_inventory_size"));
        inv.setAvailableSize(availableSize);
        if (snapshot.contains("vampirism_minion_inventory", Tag.TAG_LIST)) {
            inv.read(snapshot.getList("vampirism_minion_inventory", Tag.TAG_COMPOUND));
        }
        int maxMainSlot = 6 + inv.getAvailableSize();
        for (int slot = 6; slot < maxMainSlot; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) {
                return true;
            }
            int maxStack = Math.min(inv.getMaxStackSize(), stack.getMaxStackSize());
            if (stack.getCount() < maxStack) {
                return true;
            }
        }
        return false;
    }

    private static @NotNull ItemStack insertIntoSnapshotInventory(@NotNull CompoundTag snapshot, @NotNull ItemStack stack) {
        MinionInventory inv = new MinionInventory();
        int availableSize = Math.max(0, snapshot.getInt("minion_inventory_size"));
        inv.setAvailableSize(availableSize);
        if (snapshot.contains("vampirism_minion_inventory", Tag.TAG_LIST)) {
            inv.read(snapshot.getList("vampirism_minion_inventory", Tag.TAG_COMPOUND));
        }
        ItemStack remainder = inv.insertItemStack(stack.copy());
        snapshot.putInt("minion_inventory_size", inv.getAvailableSize());
        snapshot.put("vampirism_minion_inventory", inv.write(new ListTag()));
        return remainder;
    }

    private static void repairRandomEquipmentInSnapshot(@NotNull CompoundTag snapshot, @NotNull UUID minionId) {
        List<RepairTarget> targets = new ArrayList<>();
        addRepairTargets(snapshot.getList("ArmorItems", Tag.TAG_COMPOUND), true, targets);
        addRepairTargets(snapshot.getList("HandItems", Tag.TAG_COMPOUND), false, targets);
        if (targets.isEmpty()) {
            return;
        }
        RepairTarget target = targets.get(COLLECTING_RNG.nextInt(targets.size()));
        ItemStack stack = target.stack();
        if (!stack.isDamageableItem() || stack.getDamageValue() <= 0) {
            return;
        }
        int repairAmount = Math.max(0, VampirismConfig.BALANCE.miEquipmentRepairAmount.get());
        stack.setDamageValue(Math.max(0, stack.getDamageValue() - repairAmount));
        target.parent().set(target.index(), stack.save(new CompoundTag()));
        debug("collect_blood_background_repair entry={} itemSlot={} amount={}", minionId, target.slotLabel(), repairAmount);
    }

    private static void addRepairTargets(@NotNull ListTag list, boolean armor, @NotNull List<RepairTarget> targets) {
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof CompoundTag itemTag)) {
                continue;
            }
            ItemStack stack = ItemStack.of(itemTag);
            if (!stack.isEmpty()) {
                targets.add(new RepairTarget(list, i, stack, armor ? "armor_" + i : "hand_" + i));
            }
        }
    }

    private record RepairTarget(@NotNull ListTag parent, int index, @NotNull ItemStack stack, @NotNull String slotLabel) {
    }

    public static @NotNull PlayerMinionStorage getOrCreate(@NotNull Player player) {
        return VampirismComponentKeys.MINION_STORAGE.get(player);
    }

    public @NotNull List<MinionEntry> getMinions() {
        return Collections.unmodifiableList(minions);
    }

    public int getMaxMinions() {
        int lordLevel = FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0);
        int perLordLevel = Math.max(0, VampirismConfig.BALANCE.miMinionPerLordLevel.get());
        return Math.max(0, lordLevel * perLordLevel);
    }

    /**
     * Reconcile faction and lord capacity against the owner's existing logical slots. Overflow
     * is removed from the newest end of the list, mirroring Forge's tail-slot truncation. Same-
     * faction slots are retained at zero capacity so a temporary lord loss cannot destroy their
     * data; a faction removal/change still retires slots from the old faction. Unloaded entity
     * incarnations get a persistent marker so their chunk-load callback discards them.
     */
    public int reconcileCapacity(@Nullable IPlayableFaction<?> faction, int max, @NotNull String reason) {
        if (player.level().isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return 0;
        }
        if (MinionRecallService.hasPendingForOwner(serverPlayer.server, player.getUUID())) {
            debug("minion_capacity_reconcile_skip player={} faction={} max={} reason={} result=preserve_slots",
                    player.getUUID(), faction == null ? null : faction.getID(), max,
                    "recall_revalidation_pending");
            return 0;
        }

        ResourceLocation factionId = faction == null ? null : faction.getID();
        List<MinionEntry> removedEntries = new ArrayList<>();
        if (factionId == null) {
            removedEntries.addAll(minions);
        } else {
            for (MinionEntry entry : minions) {
                if (!factionId.equals(entry.faction())) {
                    removedEntries.add(entry);
                }
            }
            int remaining = minions.size() - removedEntries.size();
            int targetCapacity = Math.max(0, max);
            if (targetCapacity > 0) {
                for (int i = minions.size() - 1; remaining > targetCapacity && i >= 0; i--) {
                    MinionEntry entry = minions.get(i);
                    if (!removedEntries.contains(entry)) {
                        removedEntries.add(entry);
                        remaining--;
                    }
                }
            }
        }

        if (removedEntries.isEmpty()) {
            return 0;
        }
        for (MinionEntry entry : removedEntries) {
            if (entry.entityUuid() != null) {
                retireAndDiscardEntity(serverPlayer, entry.owner(), entry.entityUuid(), reason);
            }
        }
        java.util.Set<UUID> removedIds = removedEntries.stream().map(MinionEntry::minionId).collect(java.util.stream.Collectors.toSet());
        minions.removeIf(entry -> removedIds.contains(entry.minionId()));
        syncMinions();
        debug("minion_capacity_reconcile player={} faction={} max={} removed={} remaining={} reason={}",
                player.getUUID(), factionId, max, removedEntries.size(), minions.size(), reason);
        return removedEntries.size();
    }

    public boolean hasMinion(@NotNull UUID minionId) {
        return minions.stream().anyMatch(entry -> entry.minionId.equals(minionId));
    }

    public boolean addMinion(@NotNull ResourceLocation factionId, @NotNull ResourceLocation entityType, @Nullable UUID entityUuid, int minionLevel, @NotNull String reason) {
        return addMinion(factionId, entityType, entityUuid, minionLevel, MinionCommandState.STAY, reason);
    }

    public boolean addMinion(@NotNull ResourceLocation factionId,
                             @NotNull ResourceLocation entityType,
                             @Nullable UUID entityUuid,
                             int minionLevel,
                             @NotNull MinionCommandState commandState,
                             @NotNull String reason) {
        if (player.level().isClientSide()) {
            debug("rejected addMinion player={} reason=client_side", player.getGameProfile().getName());
            return false;
        }

        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        if (handler == null) {
            debug("rejected addMinion player={} reason=no_faction_handler", player.getGameProfile().getName());
            return false;
        }
        IPlayableFaction<?> currentFaction = handler.getCurrentFaction();
        if (currentFaction == null) {
            debug("rejected addMinion player={} reason=no_faction", player.getGameProfile().getName());
            return false;
        }
        if (!Objects.equals(currentFaction.getID(), factionId)) {
            debug("rejected addMinion player={} reason=wrong_faction expected={} actual={}",
                    player.getGameProfile().getName(), factionId, currentFaction.getID());
            return false;
        }

        int max = getMaxMinions();
        int lordLevel = handler.getLordLevel();
        if (max <= 0) {
            debug("rejected addMinion player={} faction={} lordLevel={} minions={} max={} reason=max_zero",
                    player.getGameProfile().getName(), factionId, lordLevel, minions.size(), max);
            return false;
        }
        if (minions.size() >= max) {
            debug("rejected addMinion player={} faction={} lordLevel={} minions={} max={} reason=max_reached",
                    player.getGameProfile().getName(), factionId, lordLevel, minions.size(), max);
            return false;
        }
        if (entityUuid != null && minions.stream().anyMatch(entry -> entityUuid.equals(entry.entityUuid))) {
            debug("rejected addMinion player={} faction={} entity={} reason=duplicate_entity_uuid",
                    player.getGameProfile().getName(), factionId, entityUuid);
            return false;
        }

        MinionNameValue initialName = readMatchingLoadedName(entityUuid, player.getUUID(), factionId, entityType);
        MinionEntry entry = new MinionEntry(
                UUID.randomUUID(),
                player.getUUID(),
                factionId,
                entityType,
                entityUuid,
                Math.max(0, minionLevel),
                commandState,
                false,
                System.currentTimeMillis(),
                MinionLifecycle.ACTIVE,
                0,
                null,
                null,
                null,
                0,
                null,
                initialName.state(),
                initialName.name()
        );
        minions.add(entry);
        syncMinions();
        debug("addMinion player={} faction={} lordLevel={} minions={} max={} entityType={} entityUuid={} state={} result=ok reason={}",
                player.getGameProfile().getName(), factionId, lordLevel, minions.size(), max, entityType, entityUuid, commandState, reason);
        return true;
    }

    /** Persist an authorized rename on the logical owner slot before projecting it to the entity. */
    public boolean updateCanonicalMinionName(@NotNull MinionInventoryAccess minion,
                                             @Nullable String requestedName,
                                             @NotNull String reason) {
        Entity entity = minion.asLivingEntity();
        String safeName = MinionInventoryAccess.getSafeCustomMinionName(requestedName);
        MinionNameState nextState = safeName == null ? MinionNameState.UNNAMED : MinionNameState.ASSIGNED;
        UUID entityUuid = entity.getUUID();
        ResourceLocation actualType = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        ResourceLocation actualFaction = minion.getMinionFaction().getID();
        UUID actualOwner = minion.getOwnerUUID().orElse(null);
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        IPlayableFaction<?> currentFaction = handler == null ? null : handler.getCurrentFaction();
        if (entity.level().isClientSide() || !(player instanceof ServerPlayer)
                || !(entity.level() instanceof ServerLevel serverLevel) || actualOwner == null
                || !player.getUUID().equals(actualOwner) || currentFaction == null
                || !actualFaction.equals(currentFaction.getID())
                || serverLevel.getEntity(entityUuid) != entity
                || minions.stream().filter(entry -> entityUuid.equals(entry.entityUuid())).count() != 1) {
            debug("minion_name_update_reject entity={} reason=owner_or_faction_mismatch detail={}", entityUuid, reason);
            return false;
        }
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!entityUuid.equals(entry.entityUuid()) || entry.lifecycle() != MinionLifecycle.ACTIVE
                    || !player.getUUID().equals(entry.owner()) || !actualFaction.equals(entry.faction())
                    || !actualType.equals(entry.entityType())) {
                continue;
            }
            MinionEntry updated = entry.withCanonicalName(nextState, safeName);
            minions.set(i, updated);
            syncMinions();
            debug("minion_name_update_commit entry={} entity={} state={} name={} reason={}",
                    entry.minionId(), entityUuid, updated.canonicalNameState(), updated.canonicalName(), reason);
            return true;
        }
        debug("minion_name_update_reject entity={} reason=active_slot_not_found detail={}", entityUuid, reason);
        return false;
    }

    /** Reconcile only a loaded, incarnation-matching minion. Unknown owners remain untouched until login. */
    public boolean reconcileMinionName(@NotNull MinionInventoryAccess minion, @NotNull String reason) {
        Entity entity = minion.asLivingEntity();
        UUID entityUuid = entity.getUUID();
        UUID actualOwner = minion.getOwnerUUID().orElse(null);
        ResourceLocation actualType = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        ResourceLocation actualFaction = minion.getMinionFaction().getID();
        if (entity.level().isClientSide() || actualOwner == null || !player.getUUID().equals(actualOwner)
                || !actualFaction.equals(FactionPlayerHandler.getOpt(player)
                .map(FactionPlayerHandler::getCurrentFaction).map(IPlayableFaction::getID).orElse(null))
                || minions.stream().filter(entry -> entityUuid.equals(entry.entityUuid())).count() != 1) {
            return false;
        }
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!entityUuid.equals(entry.entityUuid()) || entry.lifecycle() != MinionLifecycle.ACTIVE
                    || !player.getUUID().equals(entry.owner()) || !actualFaction.equals(entry.faction())
                    || !actualType.equals(entry.entityType())) {
                continue;
            }
            if (entry.canonicalNameState() == MinionNameState.UNKNOWN) {
                String legacyName = MinionInventoryAccess.getSafeCustomMinionName(minion.getMinionName());
                if (legacyName == null) {
                    return true;
                }
                MinionEntry migrated = entry.withCanonicalName(MinionNameState.ASSIGNED, legacyName);
                minions.set(i, migrated);
                syncMinions();
                debug("minion_name_legacy_migrate entry={} entity={} result=assigned source=matching_active_entity reason={}",
                        entry.minionId(), entityUuid, reason);
                return true;
            }
            String desired = entry.canonicalNameState() == MinionNameState.ASSIGNED ? entry.canonicalName() : null;
            if (!Objects.equals(desired, MinionInventoryAccess.getSafeCustomMinionName(minion.getMinionName()))) {
                minion.setMinionNameFromStorage(desired, reason);
                debug("minion_name_reconcile entry={} entity={} state={} reason={}",
                        entry.minionId(), entityUuid, entry.canonicalNameState(), reason);
            }
            return true;
        }
        return false;
    }

    /** Resolve the name state for one already-loaded entity; this never requests a chunk load. */
    public static boolean reconcileLoadedEntityName(@NotNull Entity entity, @NotNull String reason) {
        if (!(entity instanceof MinionInventoryAccess minion) || !(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        UUID ownerUuid = minion.getOwnerUUID().orElse(null);
        if (ownerUuid == null) {
            return false;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUuid);
        if (owner == null) {
            return false;
        }
        return getOpt(owner).map(storage -> storage.reconcileMinionName(minion, reason)).orElse(false);
    }

    /** One login-time pass over entities already loaded in server levels; never loads chunks. */
    public int reconcileLoadedMinionNames(@NotNull String reason) {
        if (!(player instanceof ServerPlayer owner)) {
            return 0;
        }
        int reconciled = 0;
        for (ServerLevel level : owner.server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof MinionInventoryAccess minion
                        && minion.getOwnerUUID().filter(owner.getUUID()::equals).isPresent()
                        && reconcileMinionName(minion, reason)) {
                    reconciled++;
                }
            }
        }
        return reconciled;
    }

    /** Applies known canonical state to a reconstruction snapshot; UNKNOWN preserves legacy evidence. */
    public static void projectCanonicalNameToSnapshot(@NotNull MinionEntry entry, @NotNull CompoundTag snapshot) {
        if (entry.canonicalNameState() == MinionNameState.ASSIGNED) {
            snapshot.putString("CustomName", Component.Serializer.toJson(Component.literal(entry.canonicalName())));
            snapshot.putBoolean("CustomNameVisible", true);
        } else if (entry.canonicalNameState() == MinionNameState.UNNAMED) {
            snapshot.remove("CustomName");
            snapshot.remove("CustomNameVisible");
        }
    }

    private @NotNull MinionNameValue readMatchingLoadedName(@Nullable UUID entityUuid,
                                                            @NotNull UUID ownerUuid,
                                                            @NotNull ResourceLocation faction,
                                                            @NotNull ResourceLocation entityType) {
        if (entityUuid == null || !(player instanceof ServerPlayer serverPlayer)) {
            return MinionNameValue.UNKNOWN;
        }
        for (ServerLevel level : serverPlayer.server.getAllLevels()) {
            Entity entity = level.getEntity(entityUuid);
            if (!(entity instanceof MinionInventoryAccess minion)
                    || !minion.getOwnerUUID().filter(ownerUuid::equals).isPresent()
                    || !faction.equals(minion.getMinionFaction().getID())
                    || !entityType.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
                continue;
            }
            String name = MinionInventoryAccess.getSafeCustomMinionName(minion.getMinionName());
            if (name != null) {
                return new MinionNameValue(MinionNameState.ASSIGNED, name);
            }
        }
        return MinionNameValue.UNKNOWN;
    }

    public boolean updateCommandStateByEntityUuid(@NotNull UUID entityUuid, @NotNull MinionCommandState commandState, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                MinionEntry updated = entry.withCommandState(commandState);
                minions.set(i, updated);
                syncMinions();
                debug("updateCommandState player={} entityUuid={} oldState={} newState={} reason={}",
                        player.getGameProfile().getName(), entityUuid, entry.commandState(), commandState, reason);
                return true;
            }
        }
        debug("updateCommandState player={} entityUuid={} state={} reason={} result=missing",
                player.getGameProfile().getName(), entityUuid, commandState, reason);
        return false;
    }

    public boolean updateLevelByEntityUuid(@NotNull UUID entityUuid, int minionLevel, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                MinionEntry updated = entry.withMinionLevel(Math.max(0, minionLevel));
                minions.set(i, updated);
                syncMinions();
                debug("updateLevel player={} entityUuid={} oldLevel={} newLevel={} reason={}",
                        player.getGameProfile().getName(), entityUuid, entry.minionLevel(), updated.minionLevel(), reason);
                return true;
            }
        }
        debug("updateLevel player={} entityUuid={} level={} reason={} result=missing",
                player.getGameProfile().getName(), entityUuid, minionLevel, reason);
        return false;
    }

    public @NotNull Optional<Integer> getLevelByEntityUuid(@NotNull UUID entityUuid) {
        return minions.stream()
                .filter(entry -> entityUuid.equals(entry.entityUuid()))
                .map(MinionEntry::minionLevel)
                .findFirst();
    }

    public boolean updateTaskLockedByEntityUuid(@NotNull UUID entityUuid, boolean taskLocked, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                MinionEntry updated = entry.withTaskLocked(taskLocked);
                minions.set(i, updated);
                syncMinions();
                debug("updateTaskLocked player={} entityUuid={} oldLocked={} newLocked={} reason={}",
                        player.getGameProfile().getName(), entityUuid, entry.taskLocked(), updated.taskLocked(), reason);
                return true;
            }
        }
        debug("updateTaskLocked player={} entityUuid={} locked={} reason={} result=missing",
                player.getGameProfile().getName(), entityUuid, taskLocked, reason);
        return false;
    }

    public boolean updateTaskStateByEntityUuid(@NotNull UUID entityUuid, @Nullable ResourceLocation activeTask, int cooldown, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                MinionEntry updated = entry.withTaskState(activeTask, Math.max(0, cooldown));
                minions.set(i, updated);
                syncMinions();
                debug("collect_blood_task_save minion={} task={} cooldown={} reason={}",
                        entityUuid, activeTask, Math.max(0, cooldown), reason);
                return true;
            }
        }
        debug("collect_blood_task_save minion={} task={} cooldown={} reason={} result=missing",
                entityUuid, activeTask, Math.max(0, cooldown), reason);
        return false;
    }

    public boolean markMinionCollectingByEntityUuid(@NotNull UUID entityUuid,
                                                    @NotNull ResourceLocation taskId,
                                                    int cooldown,
                                                    @NotNull CompoundTag snapshot,
                                                    @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!entityUuid.equals(entry.entityUuid())) {
                continue;
            }
            if (entry.lifecycle() != MinionLifecycle.ACTIVE || !player.getUUID().equals(entry.owner())) {
                return false;
            }
            forgetMinionLocation(entry.owner(), entityUuid);
            MinionNameValue nameValue = entry.canonicalNameState() == MinionNameState.UNKNOWN
                    ? nameFromSnapshot(snapshot)
                    : new MinionNameValue(entry.canonicalNameState(), entry.canonicalName());
            CompoundTag namedSnapshot = snapshot.copy();
            MinionEntry updated = entry
                    .withCanonicalName(nameValue.state(), nameValue.name())
                    .withLifecycle(MinionLifecycle.COLLECTING, 0, null)
                    .withEntityUuid(null)
                    .withLastKnownLocation(null)
                    .withTaskState(taskId, Math.max(0, cooldown))
                    .withRespawnSnapshot(namedSnapshot);
            projectCanonicalNameToSnapshot(updated, namedSnapshot);
            updated = updated.withRespawnSnapshot(namedSnapshot);
            minions.set(i, updated);
            syncMinions();
            debug("collect_blood_release_storage_after lifecycle=collecting task={} cooldown={} reason={} minion={}",
                    taskId, Math.max(0, cooldown), reason, entry.minionId());
            return true;
        }
        debug("collect_blood_release_failure_no_mutation reason={} entity={} result=missing_storage_entry", reason, entityUuid);
        return false;
    }

    public boolean markMinionRecalledFromCollecting(@NotNull UUID minionId, @NotNull UUID entityUuid, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (!minionId.equals(entry.minionId())) {
                continue;
            }
            if (entry.lifecycle() != MinionLifecycle.COLLECTING || !player.getUUID().equals(entry.owner())) {
                return false;
            }
            MinionEntry updated = entry.withEntityUuid(entityUuid)
                    .withLifecycle(MinionLifecycle.ACTIVE, 0, null)
                    .withLastKnownLocation(null)
                    .withRespawnSnapshot(null)
                    .withTaskState(null, 0);
            minions.set(i, updated);
            syncMinions();
            debug("collect_blood_recall_storage_update entry={} lifecycle=active reason={}", minionId, reason);
            return true;
        }
        return false;
    }

    public boolean markMinionRecoveringByEntityUuid(@NotNull UUID entityUuid,
                                                    @NotNull String recoveringName,
                                                    @Nullable CompoundTag respawnSnapshot,
                                                    @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                if (entry.lifecycle() != MinionLifecycle.ACTIVE || !player.getUUID().equals(entry.owner())) {
                    return false;
                }
                forgetMinionLocation(entry.owner(), entityUuid);
                applyRecoveryEntry(i, entry, recoveringName, respawnSnapshot, calculateBaseRecoveryTicks(), reason);
                return true;
            }
        }
        return false;
    }

    public boolean markMinionRecoveringByEntityUuid(@NotNull UUID entityUuid, @NotNull String recoveringName, @NotNull String reason) {
        return markMinionRecoveringByEntityUuid(entityUuid, recoveringName, null, reason);
    }

    public @NotNull PendingRecoveryApplyResult applyPendingRecoveryByEntityUuid(@NotNull UUID entityUuid,
                                                                                @NotNull String recoveringName,
                                                                                @Nullable CompoundTag respawnSnapshot,
                                                                                long deathGameTime,
                                                                                long currentGameTime,
                                                                                @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (entityUuid.equals(entry.entityUuid())) {
                if (entry.lifecycle() != MinionLifecycle.ACTIVE || !player.getUUID().equals(entry.owner())) {
                    return PendingRecoveryApplyResult.ALREADY_APPLIED;
                }
                forgetMinionLocation(entry.owner(), entityUuid);
                int recoveryTicks = calculatePendingRecoveryTicks(deathGameTime, currentGameTime);
                applyRecoveryEntry(i, entry, recoveringName, respawnSnapshot, recoveryTicks, reason);
                return PendingRecoveryApplyResult.APPLIED;
            }
        }
        for (MinionEntry entry : minions) {
            if ((entry.lifecycle() == MinionLifecycle.RECOVERING || entry.lifecycle() == MinionLifecycle.DEAD_READY)
                    && respawnSnapshotMatches(entry, respawnSnapshot)) {
                debug("pending_recovery_apply player={} entityUuid={} entry={} reason={} result=already_applied",
                        player.getGameProfile().getName(), entityUuid, entry.minionId(), reason);
                return PendingRecoveryApplyResult.ALREADY_APPLIED;
            }
        }
        debug("pending_recovery_apply player={} entityUuid={} reason={} result=missing_matching_active_entry",
                player.getGameProfile().getName(), entityUuid, reason);
        return PendingRecoveryApplyResult.RETRY_LATER;
    }

    private boolean respawnSnapshotMatches(@NotNull MinionEntry entry, @Nullable CompoundTag respawnSnapshot) {
        if (entry.respawnSnapshot() == null || respawnSnapshot == null) {
            return false;
        }
        CompoundTag safePendingSnapshot = sanitizeRespawnSnapshot(respawnSnapshot, entry.minionId(), "pending_recovery");
        return safePendingSnapshot != null && entry.respawnSnapshot().equals(safePendingSnapshot);
    }

    private void applyRecoveryEntry(int index,
                                    @NotNull MinionEntry entry,
                                    @NotNull String recoveringName,
                                    @Nullable CompoundTag respawnSnapshot,
                                    int recoveryTicks,
                                    @NotNull String reason) {
        MinionLifecycle lifecycle = recoveryTicks > 0 ? MinionLifecycle.RECOVERING : MinionLifecycle.DEAD_READY;
        String safeRecoveringName = MinionInventoryAccess.getSafeCustomMinionName(recoveringName);
        CompoundTag safeSnapshot = sanitizeRespawnSnapshot(respawnSnapshot, entry.minionId(), "storage");
        MinionNameValue nameValue = entry.canonicalNameState() == MinionNameState.UNKNOWN
                ? (safeRecoveringName == null ? nameFromSnapshot(safeSnapshot)
                : new MinionNameValue(MinionNameState.ASSIGNED, safeRecoveringName))
                : new MinionNameValue(entry.canonicalNameState(), entry.canonicalName());
        MinionEntry updated = entry.withCanonicalName(nameValue.state(), nameValue.name())
                .withLifecycle(lifecycle, recoveryTicks, safeRecoveringName)
                .withEntityUuid(null)
                .withLastKnownLocation(null)
                .withRespawnSnapshot(safeSnapshot);
        if (safeSnapshot != null) {
            projectCanonicalNameToSnapshot(updated, safeSnapshot);
            updated = updated.withRespawnSnapshot(safeSnapshot);
        }
        debug("minion_death_storage_before count={} entry={}", minions.size(), entry.minionId());
        debug("minion_name_serialize entity={} storage=storage mode=plain value={}", entry.minionId(), safeRecoveringName == null ? "<null>" : safeRecoveringName);
        minions.set(index, updated);
        syncMinions();
        debug("minion_name_storage_sync entity={}", entry.minionId());
        debug("minion_death_storage_after count={} state={} recoveryUntil={} reason={}",
                minions.size(), updated.lifecycle(), updated.recoveryTicks(), reason);
    }

    private int calculateBaseRecoveryTicks() {
        int recoveryTicks = Math.max(0, 20 * Math.max(0, VampirismConfig.BALANCE.miDeathRecoveryTime.get()));
        boolean hasRecoverySkill = FactionPlayerHandler.getOpt(player)
                .flatMap(FactionPlayerHandler::getCurrentFactionPlayer)
                .map(factionPlayer -> factionPlayer.getSkillHandler().isSkillEnabled(LordSkills.MINION_RECOVERY))
                .orElse(false);
        if (hasRecoverySkill) {
            recoveryTicks = Math.max(0, (int) Math.floor(recoveryTicks * 0.8D));
        }
        return recoveryTicks;
    }

    private int calculatePendingRecoveryTicks(long deathGameTime, long currentGameTime) {
        int baseRecoveryTicks = calculateBaseRecoveryTicks();
        if (baseRecoveryTicks <= 0) {
            return 0;
        }
        long elapsedSinceDeath = Math.max(0L, currentGameTime - deathGameTime);
        if (elapsedSinceDeath >= baseRecoveryTicks) {
            return 0;
        }
        if (lastBackgroundGameTime >= 0L) {
            long immediateCatchUpElapsed = Math.max(0L, currentGameTime - lastBackgroundGameTime);
            long compensatedTicks = (long) baseRecoveryTicks - elapsedSinceDeath + immediateCatchUpElapsed;
            return Math.max(0, Math.min(Integer.MAX_VALUE, (int) Math.min(Integer.MAX_VALUE, compensatedTicks)));
        }
        return Math.max(0, (int) Math.min(Integer.MAX_VALUE, (long) baseRecoveryTicks - elapsedSinceDeath));
    }

    public boolean markMinionRespawned(@NotNull UUID minionId, @NotNull UUID entityUuid, @NotNull String reason) {
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            if (minionId.equals(entry.minionId())) {
                if (entry.lifecycle() != MinionLifecycle.DEAD_READY || entry.entityUuid() != null
                        || !player.getUUID().equals(entry.owner())) {
                    debug("markRespawned player={} minionId={} entityUuid={} reason={} result=claim_precondition_failed",
                            player.getGameProfile().getName(), minionId, entityUuid, reason);
                    return false;
                }
                MinionEntry updated = entry.withEntityUuid(entityUuid)
                        .withLifecycle(MinionLifecycle.ACTIVE, 0, null)
                        .withLastKnownLocation(null)
                        .withRespawnSnapshot(null);
                minions.set(i, updated);
                syncMinions();
                debug("markRespawned player={} minionId={} oldState={} newState={} entityUuid={} reason={}",
                        player.getGameProfile().getName(), minionId, entry.lifecycle(), updated.lifecycle(), entityUuid, reason);
                return true;
            }
        }
        debug("markRespawned player={} minionId={} entityUuid={} reason={} result=missing",
                player.getGameProfile().getName(), minionId, entityUuid, reason);
        return false;
    }

    public @NotNull List<Component> getRecoveringMinionNames() {
        List<Component> names = new ArrayList<>();
        for (MinionEntry entry : minions) {
            if (entry.lifecycle() == MinionLifecycle.RECOVERING) {
                names.add(getRecoveringMinionDisplayName(entry));
            }
        }
        return names;
    }

    private static @NotNull Component getRecoveringMinionDisplayName(@NotNull MinionEntry entry) {
        if (entry.canonicalNameState() == MinionNameState.ASSIGNED && entry.canonicalName() != null) {
            return Component.literal(entry.canonicalName());
        }
        if (entry.canonicalNameState() == MinionNameState.UNNAMED) {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(entry.entityType())
                    .<Component>map(type -> Component.translatable(type.getDescriptionId()))
                    .orElseGet(() -> Component.translatable("text.vampirism.minion"));
        }
        String recoveringName = MinionInventoryAccess.getSafeCustomMinionName(entry.recoveringName());
        if (recoveringName != null) {
            return Component.literal(recoveringName);
        }

        // Older recovery records may have the name only in the saved entity snapshot.
        CompoundTag snapshot = entry.respawnSnapshot();
        if (snapshot != null && snapshot.contains("CustomName", Tag.TAG_STRING)) {
            try {
                Component customName = Component.Serializer.fromJson(snapshot.getString("CustomName"));
                String snapshotName = MinionInventoryAccess.getSafeCustomMinionName(
                        customName == null ? null : customName.getString());
                if (snapshotName != null) {
                    return Component.literal(snapshotName);
                }
            } catch (RuntimeException ignored) {
                // A malformed legacy name falls back to the registered minion type below.
            }
        }

        return BuiltInRegistries.ENTITY_TYPE.getOptional(entry.entityType())
                .<Component>map(type -> Component.translatable(type.getDescriptionId()))
                .orElseGet(() -> Component.translatable("text.vampirism.minion"));
    }

    public void tickRecovery() {
        if (player.level().isClientSide()) {
            verboseDebug("minion_background_tick_skip reason=client_side");
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            verboseDebug("minion_background_tick_skip reason=no_owner");
            return;
        }
        tickBackground(serverPlayer, serverPlayer.serverLevel().getGameTime(), "player_tick", true);
    }

    public void catchUpBackground(@NotNull ServerPlayer owner, long currentGameTime, @NotNull String reason) {
        if (player.level().isClientSide()) {
            verboseDebug("minion_background_tick_skip reason=client_side");
            return;
        }
        boolean ownerOnlineForReset = !"login".equals(reason);
        tickBackground(owner, currentGameTime, reason, ownerOnlineForReset);
    }

    private void tickBackground(@NotNull ServerPlayer owner, long currentGameTime, @NotNull String reason, boolean ownerOnlineForReset) {
        if (!BACKGROUND_AUDIT_LOGGED) {
            BACKGROUND_AUDIT_LOGGED = true;
            debug("minion_background_audit forgeOffline=true timeSource=game_time");
        }
        verboseDebug("minion_background_tick_start player={} reason={} current={} last={} elapsed={}",
                owner.getGameProfile().getName(),
                reason,
                currentGameTime,
                lastBackgroundGameTime,
                Math.max(0L, currentGameTime - lastBackgroundGameTime));
        if (lastBackgroundGameTime < 0L) {
            lastBackgroundGameTime = currentGameTime;
            for (MinionEntry entry : minions) {
                debug("minion_background_migration entry={} initializedLastTick={} reason=old_save_no_catchup", entry.minionId(), currentGameTime);
            }
            verboseDebug("minion_background_tick_skip reason=missing_last_tick");
            return;
        }
        long elapsed = currentGameTime - lastBackgroundGameTime;
        if (elapsed <= 0L) {
            for (MinionEntry entry : minions) {
                if (entry.lifecycle() == MinionLifecycle.COLLECTING || entry.lifecycle() == MinionLifecycle.RECOVERING) {
                    verboseDebug("minion_background_duplicate_guard entry={} processedAt={}", entry.minionId(), lastBackgroundGameTime);
                }
            }
            verboseDebug("minion_background_tick_skip reason={}", currentGameTime == lastBackgroundGameTime ? "already_processed" : "no_elapsed");
            return;
        }

        boolean changed = false;
        for (int i = 0; i < minions.size(); i++) {
            MinionEntry entry = minions.get(i);
            MinionEntry updated = entry;

            if (entry.lifecycle() == MinionLifecycle.RECOVERING && entry.recoveryTicks() > 0) {
                int oldTicks = entry.recoveryTicks();
                int newTicks = reduceTicks(entry.recoveryTicks(), elapsed);
                MinionLifecycle nextLifecycle = newTicks <= 0 ? MinionLifecycle.DEAD_READY : MinionLifecycle.RECOVERING;
                updated = updated.withLifecycle(nextLifecycle, Math.max(0, newTicks), updated.recoveringName());
                debug("minion_background_recovery entry={} old={} new={} lifecycle={}", entry.minionId(), oldTicks, Math.max(0, newTicks), nextLifecycle.name().toLowerCase());
                if (nextLifecycle == MinionLifecycle.DEAD_READY) {
                    debug("minion_background_recovery_ready entry={}", entry.minionId());
                    owner.displayClientMessage(Component.translatable("text.vampirism.minion.can_respawn",
                            getRecoveringMinionDisplayName(updated)), true);
                }
            }

            if (updated.lifecycle() == MinionLifecycle.COLLECTING
                    && updated.respawnSnapshot() != null
                    && isCollectingTask(updated.activeTaskId())) {
                ResourceLocation taskId = updated.activeTaskId();
                CompoundTag snapshot = updated.respawnSnapshot().copy();
                int oldCooldown = Math.max(0, updated.taskCooldown());
                int newCooldown = oldCooldown;
                long remainingElapsed = elapsed;
                int rollIndex = 0;

                while (remainingElapsed > 0L) {
                    long ticksUntilRoll = newCooldown > 0 ? newCooldown : 1L;
                    if (remainingElapsed < ticksUntilRoll) {
                        newCooldown -= (int) remainingElapsed;
                        remainingElapsed = 0L;
                        break;
                    }

                    remainingElapsed -= ticksUntilRoll;
                    rollIndex++;
                    ItemStack rolled = WeightedRandom.getRandomItem(COLLECTING_RNG, getOutputs(taskId))
                            .map(WeightedEntry.Wrapper::getData)
                            .map(ItemStack::copy)
                            .orElse(ItemStack.EMPTY);
                    if (!rolled.isEmpty()) {
                        verboseDebug("minion_background_roll entry={} task={} item={} count={} rollIndex={}",
                                updated.minionId(),
                                taskId,
                                BuiltInRegistries.ITEM.getKey(rolled.getItem()),
                                rolled.getCount(),
                                rollIndex);
                        ItemStack remainder = insertIntoSnapshotInventory(snapshot, rolled);
                        boolean success = remainder.isEmpty();
                        verboseDebug("minion_background_insert entry={} task={} success={} remainder={}",
                                updated.minionId(), taskId, success, remainder.getCount());
                        repairRandomEquipmentInSnapshot(snapshot, updated.minionId());
                        newCooldown = success
                                ? resetCooldown(taskId, snapshot, ownerOnlineForReset)
                                : 20;
                    } else {
                        newCooldown = resetCooldown(taskId, snapshot, ownerOnlineForReset);
                    }
                    verboseDebug("minion_background_cooldown_reset entry={} task={} cooldown={}", updated.minionId(), taskId, newCooldown);
                }

                debug("minion_background_collect entry={} task={} elapsed={} oldCooldown={} newCooldown={}",
                        updated.minionId(), taskId, elapsed, oldCooldown, Math.max(0, newCooldown));
                updated = updated.withTaskState(taskId, Math.max(0, newCooldown)).withRespawnSnapshot(snapshot);
            }

            if (!updated.equals(entry)) {
                minions.set(i, updated);
                changed = true;
            }
        }

        lastBackgroundGameTime = currentGameTime;
        if (changed || !"player_tick".equals(reason)) {
            syncMinions();
        }
        verboseDebug("minion_background_sync player={} changed={}", owner.getGameProfile().getName(), changed);
    }

    private static int reduceTicks(int current, long elapsed) {
        if (current <= 0) {
            return 0;
        }
        if (elapsed >= Integer.MAX_VALUE) {
            return 0;
        }
        return Math.max(0, current - (int) elapsed);
    }

    private static boolean isCollectingTask(@Nullable ResourceLocation taskId) {
        return COLLECT_BLOOD_TASK_ID.equals(taskId) || COLLECT_HUNTER_ITEMS_TASK_ID.equals(taskId);
    }

    private static @NotNull List<WeightedEntry.Wrapper<ItemStack>> getOutputs(@Nullable ResourceLocation taskId) {
        if (COLLECT_HUNTER_ITEMS_TASK_ID.equals(taskId)) {
            return getCollectHunterItemsOutputs();
        }
        return getCollectBloodOutputs();
    }

    private static int resetCooldown(@Nullable ResourceLocation taskId, @NotNull CompoundTag snapshot, boolean ownerOnline) {
        int cooldown = Math.max(0, VampirismConfig.BALANCE.miResourceCooldown.get());
        if (COLLECT_HUNTER_ITEMS_TASK_ID.equals(taskId)) {
            int resourceLevel = Math.max(0, Math.min(2, snapshot.getInt("minion_resource_level")));
            cooldown = Math.max(0, (int) (cooldown * (1.0F - resourceLevel / 2.0F * 0.4F)));
        }
        if (!ownerOnline) {
            cooldown = Math.max(0, (int) (cooldown * VampirismConfig.BALANCE.miResourceCooldownOfflineMult.get()));
        }
        return cooldown;
    }

    private static void debugCollecting(@Nullable ResourceLocation taskId, @NotNull String message, Object... args) {
        String prefix = COLLECT_HUNTER_ITEMS_TASK_ID.equals(taskId) ? "collect_hunter_items" : "collect_blood";
        Object[] prefixedArgs = new Object[args.length + 1];
        prefixedArgs[0] = prefix;
        System.arraycopy(args, 0, prefixedArgs, 1, args.length);
        debug(message, prefixedArgs);
    }

    public boolean removeMinion(@NotNull UUID minionId, @NotNull String reason) {
        int before = minions.size();
        List<MinionEntry> removedEntries = minions.stream().filter(entry -> entry.minionId().equals(minionId)).toList();
        removedEntries.forEach(entry -> retireEntryEntity(entry, reason));
        boolean removed = minions.removeIf(entry -> entry.minionId.equals(minionId));
        if (removed) {
            syncMinions();
        }
        debug("removeMinion player={} minionId={} before={} after={} result={} reason={}",
                player.getGameProfile().getName(), minionId, before, minions.size(), removed ? "ok" : "missing", reason);
        return removed;
    }

    public int removeMinionByEntityUuid(@NotNull UUID entityUuid, @NotNull String reason) {
        int before = minions.size();
        minions.stream().filter(entry -> entityUuid.equals(entry.entityUuid())).forEach(entry -> retireEntryEntity(entry, reason));
        minions.removeIf(entry -> entityUuid.equals(entry.entityUuid));
        int removed = before - minions.size();
        if (removed > 0) {
            syncMinions();
        }
        debug("removeMinion player={} entityUuid={} before={} after={} removed={} reason={}",
                player.getGameProfile().getName(), entityUuid, before, minions.size(), removed, reason);
        return removed;
    }

    public void clearMinions(@NotNull String reason) {
        int before = minions.size();
        minions.forEach(entry -> retireEntryEntity(entry, reason));
        minions.clear();
        syncMinions();
        debug("clearMinions player={} before={} after=0 reason={}",
                player.getGameProfile().getName(), before, reason);
    }

    private void retireEntryEntity(@NotNull MinionEntry entry, @NotNull String reason) {
        if (entry.entityUuid() != null && player instanceof ServerPlayer serverPlayer) {
            retireAndDiscardEntity(serverPlayer, entry.owner(), entry.entityUuid(), reason);
        }
    }

    private void retireAndDiscardEntity(@NotNull ServerPlayer serverPlayer,
                                        @NotNull UUID ownerUuid,
                                        @NotNull UUID entityUuid,
                                        @NotNull String reason) {
        MinionRecallLocationData locationData = MinionRecallLocationData.get(serverPlayer.serverLevel());
        locationData.retire(ownerUuid, entityUuid);
        for (ServerLevel level : serverPlayer.server.getAllLevels()) {
            Entity entity = level.getEntity(entityUuid);
            if (entity == null) {
                continue;
            }
            if (entity instanceof MinionInventoryAccess minion
                    && minion.getOwnerUUID().filter(ownerUuid::equals).isPresent()) {
                entity.discard();
                locationData.clearRetired(ownerUuid, entityUuid);
                debug("minion_slot_entity_discard owner={} entity={} reason={}", ownerUuid, entityUuid, reason);
            } else {
                debug("minion_slot_entity_discard_skip owner={} entity={} reason=uuid_owned_by_other_entity", ownerUuid, entityUuid);
            }
            return;
        }
        debug("minion_slot_entity_retired owner={} entity={} reason={} result=await_chunk_load", ownerUuid, entityUuid, reason);
    }

    private void forgetMinionLocation(@NotNull UUID ownerUuid, @NotNull UUID entityUuid) {
        if (player instanceof ServerPlayer serverPlayer) {
            MinionRecallLocationData.get(serverPlayer.serverLevel()).remove(ownerUuid, entityUuid);
        }
    }

    public void syncMinions() {
        if (!player.level().isClientSide()) {
            VampirismComponentKeys.MINION_STORAGE.sync(player);
            debug("sync minions player={} faction={} lordLevel={} minions={} max={} result=ok",
                    player.getGameProfile().getName(),
                    FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getCurrentFaction).map(IPlayableFaction::getID).orElse(null),
                    FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0),
                    minions.size(),
                    getMaxMinions());
        }
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag nbt) {
        minions.clear();
        ListTag list = nbt.getList(KEY_MINIONS, Tag.TAG_COMPOUND);
        for (Tag tag : list) {
            if (!(tag instanceof CompoundTag entryTag)) {
                continue;
            }
            try {
                UUID minionId = entryTag.hasUUID(KEY_MINION_ID) ? entryTag.getUUID(KEY_MINION_ID) : UUID.randomUUID();
                UUID owner = entryTag.hasUUID(KEY_OWNER) ? entryTag.getUUID(KEY_OWNER) : player.getUUID();
                ResourceLocation faction = new ResourceLocation(entryTag.getString(KEY_FACTION));
                ResourceLocation entityType = new ResourceLocation(entryTag.getString(KEY_ENTITY_TYPE));
                UUID entityUuid = entryTag.hasUUID(KEY_ENTITY_UUID) ? entryTag.getUUID(KEY_ENTITY_UUID) : null;
                int minionLevel = Math.max(0, entryTag.getInt(KEY_MINION_LEVEL));
                MinionCommandState commandState = MinionCommandState.byName(entryTag.getString(KEY_COMMAND_STATE));
                boolean taskLocked = entryTag.getBoolean(KEY_TASK_LOCKED);
                long createdAt = entryTag.getLong(KEY_CREATED_AT);
                MinionLifecycle lifecycle = MinionLifecycle.byName(entryTag.getString(KEY_LIFECYCLE));
                int recoveryTicks = Math.max(0, entryTag.getInt(KEY_RECOVERY_TICKS));
                String recoveringName = entryTag.contains(KEY_RECOVERING_NAME, Tag.TAG_STRING)
                        ? MinionInventoryAccess.getSafeCustomMinionName(entryTag.getString(KEY_RECOVERING_NAME))
                        : null;
                CompoundTag respawnSnapshot = entryTag.contains(KEY_RESPAWN_SNAPSHOT, Tag.TAG_COMPOUND)
                        ? sanitizeRespawnSnapshot(entryTag.getCompound(KEY_RESPAWN_SNAPSHOT), minionId, "storage")
                        : null;
                ResourceLocation activeTask = entryTag.contains(KEY_ACTIVE_TASK, Tag.TAG_STRING) && !entryTag.getString(KEY_ACTIVE_TASK).isBlank()
                        ? new ResourceLocation(entryTag.getString(KEY_ACTIVE_TASK))
                        : null;
                int taskCooldown = Math.max(0, entryTag.getInt(KEY_TASK_COOLDOWN));
                MinionRecallLocation lastKnownLocation = MinionRecallLocation.read(entryTag).orElse(null);
                MinionNameValue nameValue;
                if (entryTag.contains(KEY_MINION_NAME_SCHEMA, Tag.TAG_INT)) {
                    nameValue = readCanonicalName(entryTag);
                    if (nameValue.state() == MinionNameState.UNKNOWN && lifecycle != MinionLifecycle.ACTIVE) {
                        String legacyName = MinionInventoryAccess.getSafeCustomMinionName(recoveringName);
                        nameValue = legacyName == null ? nameFromSnapshot(respawnSnapshot)
                                : new MinionNameValue(MinionNameState.ASSIGNED, legacyName);
                    }
                } else if (lifecycle != MinionLifecycle.ACTIVE) {
                    String legacyName = MinionInventoryAccess.getSafeCustomMinionName(recoveringName);
                    nameValue = legacyName == null ? nameFromSnapshot(respawnSnapshot)
                            : new MinionNameValue(MinionNameState.ASSIGNED, legacyName);
                } else {
                    nameValue = MinionNameValue.UNKNOWN;
                }
                if (lastKnownLocation != null && entityUuid != null && owner.equals(player.getUUID())
                        && player instanceof ServerPlayer serverPlayer) {
                    MinionRecallLocationData.get(serverPlayer.serverLevel())
                            .recordIfAbsent(owner, entityUuid, lastKnownLocation);
                }
                minions.add(new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel,
                        commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName,
                        respawnSnapshot, activeTask, taskCooldown, lastKnownLocation,
                        nameValue.state(), nameValue.name()));
                debug("minion_name_deserialize entity={} storage=storage result=ok reason=entry_loaded", minionId);
                debug("minion_storage_load entry={} state={}", minionId, lifecycle.name().toLowerCase());
                if (activeTask != null) {
                    debug("collect_blood_task_load minion={} task={} cooldown={}", minionId, activeTask, taskCooldown);
                    if (player.level().isClientSide() && COLLECT_BLOOD_TASK_ID.equals(activeTask)) {
                        debug("collect_blood_countdown_sync_received entry={} remaining={}", minionId, taskCooldown);
                    }
                }
            } catch (Exception ex) {
                LOGGER.warn("[VAMPIRISM MINION DEBUG] skipping invalid minion entry for player={} reason={}",
                        player.getGameProfile().getName(), ex.toString());
            }
        }
        lastBackgroundGameTime = nbt.contains(KEY_LAST_BACKGROUND_GAME_TIME, Tag.TAG_LONG)
                ? nbt.getLong(KEY_LAST_BACKGROUND_GAME_TIME)
                : -1L;
        debug("load result player={} faction={} lordLevel={} minions={} max={} states={}",
                player.getGameProfile().getName(),
                FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getCurrentFaction).map(IPlayableFaction::getID).orElse(null),
                FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0),
                minions.size(),
                getMaxMinions(),
                minions.stream().map(entry -> entry.lifecycle().name()).collect(java.util.stream.Collectors.joining(",")));
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag nbt) {
        ListTag list = new ListTag();
        for (MinionEntry entry : minions) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID(KEY_MINION_ID, entry.minionId);
            entryTag.putUUID(KEY_OWNER, entry.owner);
            entryTag.putString(KEY_FACTION, entry.faction.toString());
            entryTag.putString(KEY_ENTITY_TYPE, entry.entityType.toString());
            if (entry.entityUuid != null) {
                entryTag.putUUID(KEY_ENTITY_UUID, entry.entityUuid);
            }
            // Location now belongs to MinionRecallLocationData. Read old component keys above as
            // a one-way migration source; new player-component saves no longer duplicate the index.
            entryTag.putInt(KEY_MINION_LEVEL, entry.minionLevel);
            entryTag.putString(KEY_COMMAND_STATE, entry.commandState.name());
            entryTag.putBoolean(KEY_TASK_LOCKED, entry.taskLocked);
            entryTag.putLong(KEY_CREATED_AT, entry.createdAt);
            entryTag.putString(KEY_LIFECYCLE, entry.lifecycle.name());
            entryTag.putInt(KEY_RECOVERY_TICKS, Math.max(0, entry.recoveryTicks));
            entryTag.putInt(KEY_MINION_NAME_SCHEMA, MINION_NAME_SCHEMA);
            entryTag.putString(KEY_MINION_NAME_STATE, entry.canonicalNameState().name());
            if (entry.canonicalNameState() == MinionNameState.ASSIGNED && entry.canonicalName() != null) {
                entryTag.putString(KEY_CANONICAL_MINION_NAME, entry.canonicalName());
            }
            String safeRecoveringName = MinionInventoryAccess.getSafeCustomMinionName(entry.recoveringName);
            if (safeRecoveringName != null && !safeRecoveringName.isBlank()) {
                entryTag.putString(KEY_RECOVERING_NAME, safeRecoveringName);
            }
            if (entry.respawnSnapshot != null) {
                CompoundTag safeSnapshot = sanitizeRespawnSnapshot(entry.respawnSnapshot, entry.minionId, "storage");
                if (safeSnapshot != null) {
                    entryTag.put(KEY_RESPAWN_SNAPSHOT, safeSnapshot);
                }
            }
            if (entry.activeTaskId != null) {
                entryTag.putString(KEY_ACTIVE_TASK, entry.activeTaskId.toString());
            }
            entryTag.putInt(KEY_TASK_COOLDOWN, Math.max(0, entry.taskCooldown));
            list.add(entryTag);
            verboseDebug("minion_name_serialize entity={} storage=storage mode=plain value={}", entry.minionId, safeRecoveringName == null ? "<null>" : safeRecoveringName);
            verboseDebug("minion_storage_save entry={} state={}", entry.minionId(), entry.lifecycle().name().toLowerCase());
            if (entry.activeTaskId != null) {
                debug("collect_blood_task_save minion={} task={} cooldown={}", entry.minionId(), entry.activeTaskId, entry.taskCooldown);
            }
        }
        nbt.put(KEY_MINIONS, list);
        nbt.putLong(KEY_LAST_BACKGROUND_GAME_TIME, Math.max(-1L, lastBackgroundGameTime));
        debug("save result player={} faction={} lordLevel={} minions={} max={} states={}",
                player.getGameProfile().getName(),
                FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getCurrentFaction).map(IPlayableFaction::getID).orElse(null),
                FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0),
                minions.size(),
                getMaxMinions(),
                minions.stream().map(entry -> entry.lifecycle().name()).collect(java.util.stream.Collectors.joining(",")));
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MinionDebugPolicy.debugEnabled()) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private static void verboseDebug(@NotNull String message, Object... args) {
        if (MinionDebugPolicy.verboseEnabled()) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private @Nullable CompoundTag sanitizeRespawnSnapshot(@Nullable CompoundTag snapshot, @NotNull UUID minionId, @NotNull String source) {
        if (snapshot == null) {
            return null;
        }
        CompoundTag copy = snapshot.copy();
        if (copy.contains("CustomName", Tag.TAG_STRING)) {
            String raw = copy.getString("CustomName");
            try {
                Component.Serializer.fromJson(raw);
                debug("minion_name_deserialize entity={} storage={} result=ok reason=custom_name_json", minionId, source);
            } catch (Exception ex) {
                copy.remove("CustomName");
                copy.remove("CustomNameVisible");
                debug("minion_name_invalid_data_guard source={} reason={}", source, ex.toString());
                debug("minion_name_custom_clear entity={} reason=invalid_snapshot_custom_name_json", minionId);
                debug("minion_name_deserialize entity={} storage={} result=cleared reason=invalid_custom_name_json", minionId, source);
            }
        }
        return copy;
    }

    private static @NotNull MinionNameValue readCanonicalName(@NotNull CompoundTag entryTag) {
        if (entryTag.getInt(KEY_MINION_NAME_SCHEMA) != MINION_NAME_SCHEMA) {
            return MinionNameValue.UNKNOWN;
        }
        MinionNameState state = MinionNameState.byName(entryTag.getString(KEY_MINION_NAME_STATE));
        if (state == MinionNameState.ASSIGNED) {
            String name = entryTag.contains(KEY_CANONICAL_MINION_NAME, Tag.TAG_STRING)
                    ? MinionInventoryAccess.getSafeCustomMinionName(entryTag.getString(KEY_CANONICAL_MINION_NAME))
                    : null;
            return name == null ? MinionNameValue.UNKNOWN : new MinionNameValue(state, name);
        }
        if (state == MinionNameState.UNNAMED) {
            return new MinionNameValue(state, null);
        }
        return MinionNameValue.UNKNOWN;
    }

    private static @NotNull MinionNameValue nameFromSnapshot(@Nullable CompoundTag snapshot) {
        if (snapshot == null || !snapshot.contains("CustomName", Tag.TAG_STRING)) {
            return MinionNameValue.UNKNOWN;
        }
        try {
            Component name = Component.Serializer.fromJson(snapshot.getString("CustomName"));
            if (name == null || name.getContents() instanceof TranslatableContents) {
                return MinionNameValue.UNKNOWN;
            }
            String safeName = MinionInventoryAccess.getSafeCustomMinionName(name.getString());
            return safeName == null ? MinionNameValue.UNKNOWN
                    : new MinionNameValue(MinionNameState.ASSIGNED, safeName);
        } catch (RuntimeException ignored) {
            return MinionNameValue.UNKNOWN;
        }
    }

    public record MinionEntry(
            @NotNull UUID minionId,
            @NotNull UUID owner,
            @NotNull ResourceLocation faction,
            @NotNull ResourceLocation entityType,
            @Nullable UUID entityUuid,
            int minionLevel,
            @NotNull MinionCommandState commandState,
            boolean taskLocked,
            long createdAt,
            @NotNull MinionLifecycle lifecycle,
            int recoveryTicks,
            @Nullable String recoveringName,
            @Nullable CompoundTag respawnSnapshot,
            @Nullable ResourceLocation activeTaskId,
            int taskCooldown,
            @Nullable MinionRecallLocation lastKnownLocation,
            @NotNull MinionNameState canonicalNameState,
            @Nullable String canonicalName
    ) {
        public MinionEntry {
            canonicalNameState = canonicalNameState == null ? MinionNameState.UNKNOWN : canonicalNameState;
            if (canonicalNameState == MinionNameState.ASSIGNED) {
                canonicalName = MinionInventoryAccess.getSafeCustomMinionName(canonicalName);
                if (canonicalName == null) {
                    canonicalNameState = MinionNameState.UNKNOWN;
                }
            } else {
                canonicalName = null;
            }
        }

        public @NotNull MinionEntry withEntityUuid(@Nullable UUID newEntityUuid) {
            return new MinionEntry(minionId, owner, faction, entityType, newEntityUuid, minionLevel, commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withLastKnownLocation(@Nullable MinionRecallLocation newLocation) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, activeTaskId, taskCooldown, newLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withCommandState(@NotNull MinionCommandState newState) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, newState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withMinionLevel(int newLevel) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, newLevel, commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withTaskLocked(boolean newTaskLocked) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState, newTaskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withLifecycle(@NotNull MinionLifecycle newLifecycle, int newRecoveryTicks, @Nullable String newRecoveringName) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState, taskLocked, createdAt, newLifecycle, Math.max(0, newRecoveryTicks), newRecoveringName, respawnSnapshot, activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withRespawnSnapshot(@Nullable CompoundTag newRespawnSnapshot) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, newRespawnSnapshot == null ? null : newRespawnSnapshot.copy(), activeTaskId, taskCooldown, lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withTaskState(@Nullable ResourceLocation newTaskId, int newTaskCooldown) {
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState, taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot, newTaskId, Math.max(0, newTaskCooldown), lastKnownLocation, canonicalNameState, canonicalName);
        }

        public @NotNull MinionEntry withCanonicalName(@NotNull MinionNameState state, @Nullable String name) {
            String safeName = state == MinionNameState.ASSIGNED
                    ? MinionInventoryAccess.getSafeCustomMinionName(name)
                    : null;
            MinionNameState safeState = state == MinionNameState.ASSIGNED && safeName == null
                    ? MinionNameState.UNKNOWN : state;
            return new MinionEntry(minionId, owner, faction, entityType, entityUuid, minionLevel, commandState,
                    taskLocked, createdAt, lifecycle, recoveryTicks, recoveringName, respawnSnapshot,
                    activeTaskId, taskCooldown, lastKnownLocation, safeState, safeName);
        }
    }

    public enum MinionNameState {
        UNKNOWN,
        UNNAMED,
        ASSIGNED;

        public static @NotNull MinionNameState byName(@Nullable String name) {
            if (name != null) {
                for (MinionNameState state : values()) {
                    if (state.name().equalsIgnoreCase(name)) {
                        return state;
                    }
                }
            }
            return UNKNOWN;
        }
    }

    private record MinionNameValue(@NotNull MinionNameState state, @Nullable String name) {
        private static final MinionNameValue UNKNOWN = new MinionNameValue(MinionNameState.UNKNOWN, null);
    }

    public enum MinionLifecycle {
        ACTIVE,
        COLLECTING,
        RECOVERING,
        DEAD_READY;

        public static @NotNull MinionLifecycle byName(@Nullable String name) {
            for (MinionLifecycle lifecycle : values()) {
                if (lifecycle.name().equalsIgnoreCase(name)) {
                    return lifecycle;
                }
            }
            return ACTIVE;
        }
    }

    public enum PendingRecoveryApplyResult {
        APPLIED(true),
        ALREADY_APPLIED(true),
        RETRY_LATER(false);

        private final boolean removePendingRecord;

        PendingRecoveryApplyResult(boolean removePendingRecord) {
            this.removePendingRecord = removePendingRecord;
        }

        public boolean removePendingRecord() {
            return removePendingRecord;
        }
    }
}
