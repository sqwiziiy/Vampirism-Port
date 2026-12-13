package de.teamlapen.vampirism.entity.minion;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.lib.HelperLib;
import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.vampirism.config.BalanceMobProps;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.ai.goals.FleeSunVampireGoal;
import de.teamlapen.vampirism.entity.ai.goals.RestrictSunVampireGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.vampire.BasicVampireEntity;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.minion.management.MinionPendingRecoveryData;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocationData;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.minion.management.MinionCombatHelper;
import de.teamlapen.vampirism.entity.minion.MinionDebugPolicy;
import de.teamlapen.vampirism.entity.minion.management.MinionInventory;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.inventory.MinionMenu;
import de.teamlapen.vampirism.items.MinionUpgradeItem;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

public class VampireMinionEntity extends BasicVampireEntity implements MinionInventoryAccess, ISyncable {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final EntityDataAccessor<Optional<UUID>> OWNER_UUID =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> COMMAND_STATE =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MINION_LEVEL =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INVENTORY_LEVEL =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HEALTH_LEVEL =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STRENGTH_LEVEL =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPEED_LEVEL =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> APPEARANCE_SKIN =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> USE_LORD_SKIN =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> INCREASED_STATS =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TASK_LOCKED =
            SynchedEntityData.defineId(VampireMinionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final boolean SOUND_DEBUG = Boolean.getBoolean("vampirism.soundDebug");
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");
    private static final ResourceLocation COLLECT_BLOOD_TASK_ID = new ResourceLocation("vampirism", "collect_blood");
    private static final String KEY_ACTIVE_TASK = "vampirism_active_task";
    private static final String KEY_TASK_COOLDOWN = "vampirism_task_cooldown";
    private static final RandomSource COLLECT_BLOOD_RNG = RandomSource.create();
    private static final int MAX_LEVEL = 6;
    private static final int MAX_LEVEL_INVENTORY = 2;
    private static final int MAX_LEVEL_HEALTH = 3;
    private static final int MAX_LEVEL_STRENGTH = 3;
    private static final int MAX_LEVEL_SPEED = 3;
    private static final float MINION_SCALE = 0.8F;
    private final MinionInventory minionInventory = new MinionInventory();
    private boolean loadingEntityNbt;
    @Nullable
    private ResourceLocation activeTaskId;
    private int activeTaskCooldown;
    private boolean deathMessageSent;
    private boolean deathStorageHandled;

    public VampireMinionEntity(@NotNull EntityType<? extends BasicVampireEntity> type, @NotNull Level world) {
        super(type, world);
        this.disableImobConversion();
        // Forge's MinionEntity opts out of VampirismEntity's Peaceful removal path.
        this.peaceful = true;
        this.setPersistenceRequired();
        this.saveHome = true;
        logMinionDebug("minion_scale_audit type=vampire forgeScale=0.8 fabricScale={} dimensions=0.48x1.56", MINION_SCALE);
    }

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return BasicVampireEntity.getAttributeBuilder();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.getEntityData().define(OWNER_UUID, Optional.empty());
        this.getEntityData().define(COMMAND_STATE, MinionCommandState.STAY.ordinal());
        this.getEntityData().define(MINION_LEVEL, 0);
        this.getEntityData().define(INVENTORY_LEVEL, 0);
        this.getEntityData().define(HEALTH_LEVEL, 0);
        this.getEntityData().define(STRENGTH_LEVEL, 0);
        this.getEntityData().define(SPEED_LEVEL, 0);
        this.getEntityData().define(APPEARANCE_SKIN, 0);
        this.getEntityData().define(USE_LORD_SKIN, false);
        this.getEntityData().define(INCREASED_STATS, false);
        this.getEntityData().define(TASK_LOCKED, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MinionFollowOwnerGoal(this, this::resolveOwner, () -> this.getCommandState().shouldFollowOwner() && this.getTarget() == null, 1.0D, 4.0F, 2.0F));
        this.targetSelector.addGoal(1, new MinionProtectOwnerGoal(this, this::resolveOwner, () -> this.getCommandState() == MinionCommandState.PROTECT_LORD));
        this.targetSelector.addGoal(2, new MinionDefendAreaGoal(this, this::getCommandState, this::getOwnerUUID));
        if (TARGET_DEBUG) {
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_target_goal_register entity={} goal={} target={}",
                    this.getClass().getSimpleName(), "MinionProtectOwnerGoal", "owner_attacker");
            LOGGER.info("[VAMPIRISM TARGET DEBUG] minion_target_goal_register entity={} goal={} target={}",
                    this.getClass().getSimpleName(), "MinionDefendAreaGoal", "hostile_faction_or_enemy");
        }
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        logMinionVerboseDebug("minion_name_entity_save entity={} custom_name_present={} name={}",
                this.getUUID(), this.getCustomName() != null, this.getMinionName());
        tag.putInt("command_state", this.getCommandState().ordinal());
        tag.putInt("minion_level", this.getMinionLevel());
        tag.putInt("minion_inventory_level", this.getInventoryLevel());
        tag.putInt("minion_health_level", this.getHealthLevel());
        tag.putInt("minion_strength_level", this.getStrengthLevel());
        tag.putInt("minion_speed_level", this.getExtraStatLevel());
        tag.putInt("vampire_type", this.getMinionSkinType());
        tag.putBoolean("use_lord_skin", this.shouldRenderLordSkin());
        tag.putBoolean("minion_stats_increased", this.hasIncreasedStats());
        tag.putBoolean("locked", this.isTaskLocked());
        if (this.activeTaskId != null) {
            tag.putString(KEY_ACTIVE_TASK, this.activeTaskId.toString());
        }
        tag.putInt(KEY_TASK_COOLDOWN, Math.max(0, this.activeTaskCooldown));
        tag.putInt("minion_inventory_size", this.minionInventory.getAvailableSize());
        tag.put("vampirism_minion_inventory", this.minionInventory.write(new ListTag()));
        this.getOwnerUUID().ifPresent(uuid -> tag.putUUID("lord", uuid));
        logMinionDebug("settings_save_nbt minion={}", this.getUUID());
        logMinionDebug("appearance_save_nbt minion={} skin={}", this.getUUID(), this.getMinionSkinType());
        logMinionDebug("minion_skin_persist_save skin={}", this.getMinionSkinType());
        logMinionDebug("minion_use_lord_skin_persist_save enabled={}", this.shouldRenderLordSkin());
        logMinionDebug("task_lock_save_nbt minion={} locked={}", this.getUUID(), this.isTaskLocked());
        logMinionDebug("minion_command_persist_save state={} anchor={}", this.getCommandState(), this.getRestrictCenter());
        logMinionDebug("save owner={} minion={} state={} level={} stats={}/{}/{}/{} invSize={} restrict={} locked={} skin={} reason=save",
                this.getOwnerUUID().orElse(null),
                this.getUUID(),
                this.getCommandState(),
                this.getMinionLevel(),
                this.getInventoryLevel(),
                this.getHealthLevel(),
                this.getStrengthLevel(),
                this.getExtraStatLevel(),
                this.minionInventory.getAvailableSize(),
                this.getRestrictCenter(),
                this.isTaskLocked(),
                this.getMinionSkinType());
        if (this.activeTaskId != null) {
            logMinionDebug("collect_blood_task_save minion={} task={} cooldown={}", this.getUUID(), this.activeTaskId, this.activeTaskCooldown);
        }
    }

    @Override
    public void writeFullUpdateToNBT(@NotNull CompoundTag nbt) {
        addAdditionalSaveData(nbt);
    }

    @Override
    public void loadUpdateFromNBT(@NotNull CompoundTag nbt) {
        readAdditionalSaveData(nbt);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        logMinionDebug("minion_name_start entity={}", this.getUUID());
        try {
            super.readAdditionalSaveData(tag);
        } catch (Exception ex) {
            logMinionDebug("minion_entity_nbt_read_fallback entity={} reason={}", this.getUUID(), ex.toString());
            CompoundTag sanitizedTag = tag.copy();
            sanitizedTag.remove("CustomName");
            sanitizedTag.remove("CustomNameVisible");
            super.readAdditionalSaveData(sanitizedTag);
        }
        logMinionDebug("minion_name_entity_read entity={} nbt_custom_name_present={} entity_custom_name_present={} name={}",
                this.getUUID(), tag.contains("CustomName", Tag.TAG_STRING), this.getCustomName() != null, this.getMinionName());
        if (tag.hasUUID("lord")) {
            this.setOwnerUUID(tag.getUUID("lord"));
        }
        MinionCommandState state = tag.contains("command_state")
                ? MinionCommandState.byOrdinal(tag.getInt("command_state"))
                : MinionCommandState.STAY;
        applyCommandState(state, false, "load");
        this.getEntityData().set(MINION_LEVEL, clamp(tag.getInt("minion_level"), 0, MAX_LEVEL));
        this.getEntityData().set(INVENTORY_LEVEL, clamp(tag.getInt("minion_inventory_level"), 0, MAX_LEVEL_INVENTORY));
        this.getEntityData().set(HEALTH_LEVEL, clamp(tag.getInt("minion_health_level"), 0, MAX_LEVEL_HEALTH));
        this.getEntityData().set(STRENGTH_LEVEL, clamp(tag.getInt("minion_strength_level"), 0, MAX_LEVEL_STRENGTH));
        this.getEntityData().set(SPEED_LEVEL, clamp(tag.getInt("minion_speed_level"), 0, MAX_LEVEL_SPEED));
        this.getEntityData().set(APPEARANCE_SKIN, clamp(tag.contains("vampire_type") ? tag.getInt("vampire_type") : tag.getInt("type"), 0, getMaxMinionSkinType()));
        this.getEntityData().set(USE_LORD_SKIN, tag.getBoolean("use_lord_skin"));
        this.getEntityData().set(INCREASED_STATS, tag.getBoolean("minion_stats_increased"));
        logMinionDebug("minion_dimensions_refresh entity={} reason=load", this.getUUID());
        this.refreshDimensions();
        this.getEntityData().set(TASK_LOCKED, tag.getBoolean("locked"));
        this.activeTaskId = tag.contains(KEY_ACTIVE_TASK) && !tag.getString(KEY_ACTIVE_TASK).isBlank()
                ? new ResourceLocation(tag.getString(KEY_ACTIVE_TASK))
                : null;
        this.activeTaskCooldown = Math.max(0, tag.getInt(KEY_TASK_COOLDOWN));
        this.minionInventory.setAvailableSize(this.getInventorySize());
        if (tag.contains("vampirism_minion_inventory", 9)) {
            this.minionInventory.read(tag.getList("vampirism_minion_inventory", 10));
        }
        updateMinionAttributes(false);
        logMinionDebug("settings_load_nbt minion={}", this.getUUID());
        logMinionDebug("appearance_load_nbt minion={} skin={}", this.getUUID(), this.getMinionSkinType());
        logMinionDebug("minion_skin_persist_load skin={}", this.getMinionSkinType());
        logMinionDebug("minion_use_lord_skin_persist_load enabled={}", this.shouldRenderLordSkin());
        logMinionDebug("task_lock_load_nbt minion={} locked={}", this.getUUID(), this.isTaskLocked());
        logMinionDebug("minion_command_persist_load state={} anchor={}", this.getCommandState(), this.getRestrictCenter());
        logMinionDebug("load owner={} minion={} state={} level={} stats={}/{}/{}/{} invSize={} restrict={} locked={} skin={} reason=load",
                this.getOwnerUUID().orElse(null),
                this.getUUID(),
                this.getCommandState(),
                this.getMinionLevel(),
                this.getInventoryLevel(),
                this.getHealthLevel(),
                this.getStrengthLevel(),
                this.getExtraStatLevel(),
                this.minionInventory.getAvailableSize(),
                this.getRestrictCenter(),
                this.isTaskLocked(),
                this.getMinionSkinType());
        if (this.activeTaskId != null) {
            logMinionDebug("collect_blood_task_load minion={} task={} cooldown={}", this.getUUID(), this.activeTaskId, this.activeTaskCooldown);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected @NotNull InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            InteractionResult result = super.mobInteract(player, hand);
            return logInteractionResult(player, hand, "pass_to_super", result);
        }
        boolean clientSide = this.level().isClientSide();
        ItemStack heldItem = player.getItemInHand(hand);
        boolean owned = this.isOwnedBy(player);
        if (!owned) {
            if (!clientSide) {
                player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
                logMinionDebug("settings_open_reject reason=not_owner");
            }
            return logInteractionResult(player, hand, "reject_not_owner", InteractionResult.sidedSuccess(clientSide));
        }
        if (!canOpenFor(player)) {
            if (!clientSide) {
                player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
                logMinionDebug("settings_open_reject reason=wrong_faction");
            }
            return logInteractionResult(player, hand, "reject_wrong_faction", InteractionResult.sidedSuccess(clientSide));
        }
        if (clientSide) {
            return logInteractionResult(player, hand, "consume_interaction", InteractionResult.SUCCESS);
        }

        reconcileStoredLevel(player, "interaction");
        if (heldItem.getItem() instanceof MinionUpgradeItem && applyLevelUpgrade(player, heldItem)) {
            return logInteractionResult(player, hand, "consume_interaction", InteractionResult.SUCCESS);
        }
        updateMinionAttributes(false);
        if (player instanceof ServerPlayer serverPlayer) {
            openMinionMenu(serverPlayer);
        }
        logMinionDebug("interaction player={} faction={} lordLevel={} heldItem={} target={} branch=open_inventory permission_result=allowed owner={} level={} remaining={}",
                player.getGameProfile().getName(),
                FactionPlayerHandler.getOpt(player).map(faction -> faction.getCurrentFaction()).map(faction -> faction.getID()).orElse(null),
                FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0),
                BuiltInRegistries.ITEM.getKey(heldItem.getItem()),
                BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()),
                this.getOwnerUUID().orElse(null),
                this.getMinionLevel(),
                this.getRemainingStatPoints());
        return logInteractionResult(player, hand, "open_inventory", InteractionResult.SUCCESS);
    }

    private @NotNull InteractionResult logInteractionResult(@NotNull Player player,
                                                            @NotNull InteractionHand hand,
                                                            @NotNull String branch,
                                                            @NotNull InteractionResult result) {
        ItemStack heldItem = player.getItemInHand(hand);
        logMinionDebug("interaction_result side={} entity={} player={} held_item={} branch={} returned InteractionResult={}",
                this.level().isClientSide() ? "client" : "server",
                BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()),
                player.getGameProfile().getName(),
                BuiltInRegistries.ITEM.getKey(heldItem.getItem()),
                branch,
                result);
        return result;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 2400;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        SoundEvent sound = super.getAmbientSound();
        if (SOUND_DEBUG && sound != null) {
            LOGGER.info("[VAMPIRISM SOUND DEBUG] entity=vampire_minion sound={} source=getAmbientSound interval={} result=played_by_vanilla_scheduler",
                    BuiltInRegistries.SOUND_EVENT.getKey(sound), getAmbientSoundInterval());
        }
        return sound;
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        if (this.level().isClientSide()) {
            super.die(cause);
            return;
        }
        if (this.deathStorageHandled) {
            return;
        }
        this.deathStorageHandled = true;
        CompoundTag deathSnapshot = this.captureRespawnSnapshot();
        logMinionDebug("minion_death_detected minion={} type={} owner={} source={}",
                this.getUUID(),
                BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()),
                this.getOwnerUUID().orElse(null),
                cause.getMsgId());
        super.die(cause);
        if (!this.deathMessageSent) {
            this.resolveOwnerPlayer().ifPresentOrElse(owner -> {
                owner.displayClientMessage(Component.translatable("text.vampirism.minion.died", this.getDisplayName()), true);
                logMinionDebug("minion_death_message_send owner={} minion={} type={} key={}",
                        owner.getUUID(), this.getUUID(), "vampire", "text.vampirism.minion.died");
                this.deathMessageSent = true;
            }, () -> logMinionDebug("minion_death_message_skip reason=owner_offline"));
        } else {
            logMinionDebug("minion_death_message_skip reason=already_sent");
        }
        this.cleanupStorage("die", deathSnapshot);
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.getEntityData().set(OWNER_UUID, Optional.ofNullable(ownerUUID));
    }

    public @NotNull Optional<UUID> getOwnerUUID() {
        return this.getEntityData().get(OWNER_UUID);
    }

    public @NotNull Optional<Player> getOwner() {
        return this.resolveOwnerPlayer();
    }

    public boolean isOwnedBy(@NotNull Player player) {
        return this.getOwnerUUID().map(player.getUUID()::equals).orElse(false);
    }

    public @NotNull MinionCommandState getCommandState() {
        return MinionCommandState.byOrdinal(this.getEntityData().get(COMMAND_STATE));
    }

    @Override
    public boolean isTaskLocked() {
        return this.getEntityData().get(TASK_LOCKED);
    }

    @Override
    public void setTaskLocked(boolean locked, @NotNull String reason) {
        boolean old = this.isTaskLocked();
        logMinionDebug("task_lock_before locked={}", old);
        this.getEntityData().set(TASK_LOCKED, locked);
        logMinionDebug("settings_before task_locked={}", old);
        logMinionDebug("settings_after task_locked={}", locked);
        logMinionDebug("task_lock_after locked={}", locked);
        syncStorageTaskLock(reason);
        syncToTrackingPlayers();
        logMinionDebug("settings_sync_sent minion={}", this.getUUID());
        logMinionDebug("task_lock_sync_sent minion={}", this.getUUID());
    }

    @Override
    public @NotNull String getMinionName() {
        return MinionInventoryAccess.readSafeCustomName(this.getCustomName());
    }

    /** Forge keeps minion names in MinionData; direct vanilla naming is not an owner rename path. */
    @Override
    public void setCustomName(@Nullable Component name) {
        if (loadingEntityNbt) {
            super.setCustomName(name);
        }
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        loadingEntityNbt = true;
        try {
            super.load(tag);
        } finally {
            loadingEntityNbt = false;
        }
    }

    @Override
    public void setMinionNameFromStorage(@Nullable String canonicalName, @NotNull String reason) {
        String safeName = MinionInventoryAccess.getSafeCustomMinionName(canonicalName);
        super.setCustomName(safeName == null ? null : Component.literal(safeName));
        this.setCustomNameVisible(safeName != null);
        logMinionDebug("minion_name_canonical_project entity={} state={} reason={}",
                this.getUUID(), safeName == null ? "unnamed" : "assigned", reason);
        syncToTrackingPlayers();
    }

    @Override
    public boolean shouldShowName() {
        logMinionDebug("minion_name_should_show entity={} result=true reason=always_visible", this.getUUID());
        return true;
    }

    @Override
    public @NotNull Component getName() {
        Component display = MinionInventoryAccess.getSafeMinionDisplayName(this.getCustomName());
        logMinionDebug("minion_name_default entity={} display={} custom={}", this.getUUID(), display.getString(), this.getCustomName() != null);
        return display;
    }

    public float getScale() {
        return MINION_SCALE;
    }

    @NotNull
    @Override
    public EntityDimensions getDimensions(@NotNull Pose pose) {
        EntityDimensions dimensions = super.getDimensions(pose);
        logMinionDebug("minion_dimensions_apply entity={} type=vampire width={} height={} eyeHeight={}",
                this.getUUID(), dimensions.width, dimensions.height, this.getStandingEyeHeight(pose, dimensions));
        logMinionDebug("minion_dimensions_restore entity={} type=vampire width={} height={} expected=0.48x1.56",
                this.getUUID(), dimensions.width, dimensions.height);
        logMinionDebug("minion_hitbox_check entity={} width={} height={} expected=0.48x1.56",
                this.getUUID(), dimensions.width, dimensions.height);
        return dimensions;
    }

    @Override
    public void applyMinionAppearance(@NotNull String name, int skinType, int flags, int hatType, @NotNull String reason) {
        String safeCustomName = MinionInventoryAccess.sanitizeMinionName(name);
        logMinionDebug("settings_before name={} skin={}", this.getMinionName(), this.getMinionSkinType());
        logMinionDebug("appearance_before name={} skin={}", this.getMinionName(), this.getMinionSkinType());
        if (safeCustomName.isBlank()) {
            this.setMinionNameFromStorage(null, reason);
            logMinionDebug("minion_name_custom_clear entity={} reason=blank_or_default_or_invalid", this.getUUID());
            logMinionDebug("minion_name_serialize entity={} storage=entity mode=vanilla value=<null>", this.getUUID());
        } else {
            this.setMinionNameFromStorage(safeCustomName, reason);
            logMinionDebug("minion_name_custom_apply entity={} name={} length={}", this.getUUID(), safeCustomName, safeCustomName.length());
            logMinionDebug("minion_name_serialize entity={} storage=entity mode=vanilla value={}", this.getUUID(), safeCustomName);
        }
        this.getEntityData().set(APPEARANCE_SKIN, clamp(skinType, 0, getMaxMinionSkinType()));
        this.getEntityData().set(USE_LORD_SKIN, (flags & 0b1) == 1);
        logMinionDebug("settings_after name={} skin={}", this.getMinionName(), this.getMinionSkinType());
        logMinionDebug("appearance_after name={} skin={}", this.getMinionName(), this.getMinionSkinType());
        logMinionDebug("minion_name_storage_sync entity={}", this.getUUID());
        syncToTrackingPlayers();
        logMinionDebug("settings_sync_sent minion={}", this.getUUID());
        logMinionDebug("appearance_sync_sent minion={}", this.getUUID());
    }

    @Override
    public void previewMinionSkinType(int skinType) {
        this.getEntityData().set(APPEARANCE_SKIN, clamp(skinType, 0, getMaxMinionSkinType()));
    }

    @Override
    public void previewUseLordSkin(boolean useLordSkin) {
        this.getEntityData().set(USE_LORD_SKIN, useLordSkin);
    }

    @Override
    public int getMinionSkinType() {
        return this.getEntityData().get(APPEARANCE_SKIN);
    }

    @Override
    public int getMinionHatType() {
        return 0;
    }

    @Override
    public boolean shouldRenderLordSkin() {
        return this.getEntityData().get(USE_LORD_SKIN);
    }

    public boolean hasIncreasedStats() {
        return this.getEntityData().get(INCREASED_STATS);
    }

    public void setIncreasedStats(boolean increasedStats) {
        if (this.hasIncreasedStats() == increasedStats) {
            return;
        }
        this.getEntityData().set(INCREASED_STATS, increasedStats);
        this.updateMinionAttributes(false);
        this.syncToTrackingPlayers();
    }

    @Override
    public int getEntityTextureType() {
        return Math.max(0, this.getMinionSkinType());
    }

    public void setCommandState(@NotNull MinionCommandState state, @NotNull String reason) {
        applyCommandState(state, true, reason);
    }

    public void setCommandState(@NotNull MinionCommandState state, @NotNull String reason, boolean syncStorage) {
        applyCommandState(state, syncStorage, reason);
    }

    @Override
    public void syncToTrackingPlayers() {
        HelperLib.sync(this);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.clearIllegalOwnerTarget();
        this.tickCollectBloodRuntime();
    }

    private @NotNull Optional<LivingEntity> resolveOwner() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        return this.getOwnerUUID().map(ownerId -> (LivingEntity) serverLevel.getPlayerByUUID(ownerId));
    }

    private @NotNull Optional<Player> resolveOwnerPlayer() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        return this.getOwnerUUID().map(ownerId -> (Player) serverLevel.getPlayerByUUID(ownerId));
    }

    private void applyCommandState(@NotNull MinionCommandState state, boolean syncStorage, @NotNull String reason) {
        MinionCommandState oldState = this.getCommandState();
        this.getEntityData().set(COMMAND_STATE, state.ordinal());
        if (state.shouldFollowOwner()) {
            this.setHome(null);
        } else {
            BlockPos center = this.getRestrictCenter();
            if (center.equals(BlockPos.ZERO)) {
                center = this.blockPosition();
            }
            this.restrictTo(center, state.restrictionRadius());
            if (state == MinionCommandState.STAY) {
                logMinionDebug("minion_command_stay_set minion={} pos=<{},{},{}>", this.getUUID(), center.getX(), center.getY(), center.getZ());
            } else if (state == MinionCommandState.DEFEND_AREA) {
                logMinionDebug("minion_command_defend_area_set minion={} anchor=<{},{},{}> radius={}",
                        this.getUUID(), center.getX(), center.getY(), center.getZ(), state.restrictionRadius());
            }
        }
        if (syncStorage) {
            this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                    storage.updateCommandStateByEntityUuid(this.getUUID(), state, reason)));
        }
        if (MinionDebugPolicy.debugEnabled()) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] state change owner={} minion={} oldState={} newState={} restrict={} reason={}",
                    this.getOwnerUUID().orElse(null), this.getUUID(), oldState, state, this.getRestrictCenter(), reason);
        }
    }

    private @NotNull CompoundTag captureRespawnSnapshot() {
        return this.saveWithoutId(new CompoundTag());
    }

    private void cleanupStorage(@NotNull String reason, @NotNull CompoundTag deathSnapshot) {
        if (this.level() instanceof ServerLevel serverLevel) {
            this.getOwnerUUID().ifPresent(ownerUuid -> MinionRecallLocationData.get(serverLevel).remove(ownerUuid, this.getUUID()));
        }
        this.resolveOwnerPlayer().ifPresentOrElse(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage -> {
            logMinionDebug("minion_death_capture_state inventory={} equipment={} stats={}/{}/{}/{} name={} skin={} lock={}",
                    this.getMinionInventory().getContainerSize(),
                    this.getMainHandItem().getItem(),
                    this.getMinionLevel(),
                    this.getInventoryLevel(),
                    this.getHealthLevel(),
                    this.getStrengthLevel(),
                    this.getMinionName(),
                    this.getMinionSkinType(),
                    this.isTaskLocked());
            boolean updated = storage.markMinionRecoveringByEntityUuid(this.getUUID(), this.getMinionName(), deathSnapshot, reason);
            if (!updated) {
                storage.removeMinionByEntityUuid(this.getUUID(), reason + "_fallback_remove");
            }
            storage.updateTaskStateByEntityUuid(this.getUUID(), this.activeTaskId, this.activeTaskCooldown, reason + "_task_state");
            logMinionDebug("minion_death_owner_offline owner={} action=saved", owner.getUUID());
        }), () -> recordPendingRecovery(deathSnapshot, reason));
    }

    private void recordPendingRecovery(@NotNull CompoundTag deathSnapshot, @NotNull String reason) {
        Optional<UUID> ownerUuid = this.getOwnerUUID();
        if (ownerUuid.isEmpty() || !(this.level() instanceof ServerLevel serverLevel)) {
            logMinionDebug("minion_death_owner_offline owner={} action=skipped reason=missing_owner_or_server_level", ownerUuid.orElse(null));
            return;
        }
        ResourceLocation entityType = BuiltInRegistries.ENTITY_TYPE.getKey(this.getType());
        MinionPendingRecoveryData.PendingRecoveryRecord record = new MinionPendingRecoveryData.PendingRecoveryRecord(
                1,
                ownerUuid.get(),
                this.getUUID(),
                entityType,
                this.getMinionFaction().getID(),
                this.getMinionName(),
                serverLevel.getGameTime(),
                deathSnapshot,
                serverLevel.dimension().location(),
                this.blockPosition(),
                this.getCommandState(),
                this.isTaskLocked(),
                this.activeTaskId,
                this.activeTaskCooldown);
        MinionPendingRecoveryData.get(serverLevel).addOrUpdate(record);
        logMinionDebug("minion_death_owner_offline owner={} action=pending_recovery_recorded entity={} type={} reason={}",
                ownerUuid.get(), this.getUUID(), entityType, reason);
    }

    public void activateCollectBloodTask(@NotNull String reason) {
        this.activeTaskId = COLLECT_BLOOD_TASK_ID;
        this.activeTaskCooldown = Math.max(0, VampirismConfig.BALANCE.miResourceCooldown.get());
        this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                storage.updateTaskStateByEntityUuid(this.getUUID(), this.activeTaskId, this.activeTaskCooldown, reason)));
        logMinionDebug("collect_blood_task_save minion={} task={} cooldown={}", this.getUUID(), this.activeTaskId, this.activeTaskCooldown);
    }

    public int getCollectBloodCooldown() {
        return this.activeTaskCooldown;
    }

    public @Nullable ResourceLocation getActiveTaskId() {
        return this.activeTaskId;
    }

    private void clearCollectTask(@NotNull String reason) {
        ResourceLocation oldTask = this.activeTaskId;
        this.activeTaskId = null;
        this.activeTaskCooldown = 0;
        this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                storage.updateTaskStateByEntityUuid(this.getUUID(), null, 0, reason)));
        logMinionDebug("collect_blood_task_clear minion={} reason={} old_task={}", this.getUUID(), reason, oldTask);
    }

    private void tickCollectBloodRuntime() {
        if (this.level().isClientSide() || !this.isAlive() || this.activeTaskId == null || !COLLECT_BLOOD_TASK_ID.equals(this.activeTaskId)) {
            return;
        }
        boolean hasInventorySpace = this.hasFreeMainInventorySlotOrMergeSpace();
        logMinionDebug("collect_blood_tick minion={} cooldown={} inventoryFree={}", this.getUUID(), this.activeTaskCooldown, hasInventorySpace);
        if (this.activeTaskCooldown > 0) {
            this.activeTaskCooldown--;
            this.syncCollectTaskState("tick_countdown");
            return;
        }
        ItemStack rolled = WeightedRandom.getRandomItem(COLLECT_BLOOD_RNG, getCollectBloodOutputs())
                .map(WeightedEntry.Wrapper::getData)
                .map(ItemStack::copy)
                .orElse(ItemStack.EMPTY);
        if (rolled.isEmpty()) {
            this.activeTaskCooldown = Math.max(0, VampirismConfig.BALANCE.miResourceCooldown.get());
            this.syncCollectTaskState("tick_empty_roll");
            return;
        }
        logMinionDebug("collect_blood_roll minion={} result={} count={}", this.getUUID(), BuiltInRegistries.ITEM.getKey(rolled.getItem()), rolled.getCount());
        logMinionDebug("collect_blood_insert_attempt minion={} item={} count={}", this.getUUID(), BuiltInRegistries.ITEM.getKey(rolled.getItem()), rolled.getCount());
        ItemStack remainder = this.minionInventory.insertItemStack(rolled);
        boolean success = remainder.isEmpty();
        this.repairRandomEquipmentForCollectTask();
        logMinionDebug("collect_blood_insert_result minion={} success={} remainder={} reason={}",
                this.getUUID(), success, remainder.getCount(), success ? "ok" : "full_inventory");
        if (!success) {
            logMinionDebug("collect_blood_no_inventory_space minion={}", this.getUUID());
            this.activeTaskCooldown = 20;
            logMinionDebug("collect_blood_cooldown_set minion={} cooldown={}", this.getUUID(), this.activeTaskCooldown);
            this.syncCollectTaskState("tick_full_inventory_retry");
            return;
        }
        this.activeTaskCooldown = Math.max(0, VampirismConfig.BALANCE.miResourceCooldown.get());
        logMinionDebug("collect_blood_cooldown_set minion={} cooldown={}", this.getUUID(), this.activeTaskCooldown);
        this.syncCollectTaskState("tick_success");
        this.syncToTrackingPlayers();
        logMinionDebug("collect_blood_sync minion={}", this.getUUID());
    }

    private boolean hasFreeMainInventorySlotOrMergeSpace() {
        int maxMainSlot = 6 + this.minionInventory.getAvailableSize();
        for (int slot = 6; slot < maxMainSlot; slot++) {
            ItemStack stack = this.minionInventory.getItem(slot);
            if (stack.isEmpty()) {
                return true;
            }
            int maxStack = Math.min(this.minionInventory.getMaxStackSize(), stack.getMaxStackSize());
            if (stack.getCount() < maxStack) {
                return true;
            }
        }
        return false;
    }

    private void syncCollectTaskState(@NotNull String reason) {
        this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                storage.updateTaskStateByEntityUuid(this.getUUID(), this.activeTaskId, this.activeTaskCooldown, reason)));
    }

    private void repairRandomEquipmentForCollectTask() {
        List<ItemStack> candidates = new java.util.ArrayList<>();
        for (ItemStack stack : this.minionInventory.getInventoryArmor()) {
            if (!stack.isEmpty()) {
                candidates.add(stack);
            }
        }
        for (ItemStack stack : this.minionInventory.getInventoryHands()) {
            if (!stack.isEmpty()) {
                candidates.add(stack);
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        ItemStack stack = candidates.get(COLLECT_BLOOD_RNG.nextInt(candidates.size()));
        if (stack.isDamageableItem() && stack.getDamageValue() > 0) {
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - VampirismConfig.BALANCE.miEquipmentRepairAmount.get()));
        }
    }

    private List<WeightedEntry.Wrapper<ItemStack>> getCollectBloodOutputs() {
        return List.of(
                WeightedEntry.wrap(de.teamlapen.vampirism.items.BloodBottleItem.getStackWithDamage(de.teamlapen.vampirism.items.BloodBottleItem.AMOUNT), 20),
                WeightedEntry.wrap(new ItemStack(ModItems.HUMAN_HEART), 5),
                WeightedEntry.wrap(new ItemStack(Items.IRON_NUGGET, 12), 12),
                WeightedEntry.wrap(new ItemStack(Items.GOLD_NUGGET, 6), 10)
        );
    }

    @Override
    public @NotNull MinionInventory getMinionInventory() {
        return minionInventory;
    }

    @Override
    public @NotNull Iterable<ItemStack> getArmorSlots() {
        return this.minionInventory.getInventoryArmor();
    }

    @Override
    public @NotNull Iterable<ItemStack> getHandSlots() {
        return this.minionInventory.getInventoryHands();
    }

    @Override
    public @NotNull ItemStack getItemBySlot(@NotNull EquipmentSlot slotIn) {
        return switch (slotIn.getType()) {
            case HAND -> this.minionInventory.getInventoryHands().get(slotIn.getIndex());
            case ARMOR -> this.minionInventory.getInventoryArmor().get(slotIn.getIndex());
        };
    }

    @Override
    public void setItemSlot(@NotNull EquipmentSlot slotIn, @NotNull ItemStack stack) {
        switch (slotIn.getType()) {
            case HAND -> this.minionInventory.getInventoryHands().set(slotIn.getIndex(), stack.copy());
            case ARMOR -> this.minionInventory.getInventoryArmor().set(slotIn.getIndex(), stack.copy());
        }
    }

    @Override
    public boolean isAlliedTo(@NotNull Entity entity) {
        return this.isIllegalOwnerRelatedEntity(entity) || super.isAlliedTo(entity);
    }

    @Override
    public void setTarget(@Nullable LivingEntity entity) {
        if (entity != null && this.isIllegalOwnerRelatedEntity(entity)) {
            logMinionDebug("reject_owner_target minion={} target={} owner={}",
                    this.getUUID(),
                    entity.getUUID(),
                    this.getOwnerUUID().orElse(null));
            return;
        }
        super.setTarget(entity);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker instanceof Player player && this.isOwnedBy(player)) {
            logMinionDebug("owner_damage_behavior minion={} owner={} damage={}",
                    this.getUUID(),
                    player.getUUID(),
                    amount);
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float knockback = (float) this.getAttributeValue(Attributes.ATTACK_KNOCKBACK);
        if (entity instanceof LivingEntity target) {
            damage += EnchantmentHelper.getDamageBonus(this.getMainHandItem(), target.getMobType());
            knockback += EnchantmentHelper.getKnockbackBonus(this);
        }

        int fireAspect = EnchantmentHelper.getFireAspect(this);
        if (fireAspect > 0) {
            entity.setSecondsOnFire(fireAspect * 4);
        }

        boolean hurt = DamageHandler.hurtModded(entity,
                sources -> sources.minion(this, this.getOwner()
                        .filter(Player::isAlive)
                        .filter(owner -> FactionPlayerHandler.getCurrentFactionPlayer(owner).isPresent())
                        .orElse(null)), damage);
        if (!hurt) {
            return false;
        }
        if (knockback > 0.0F && entity instanceof LivingEntity living) {
            living.knockback(knockback * 0.5F,
                    Mth.sin(this.getYRot() * ((float) Math.PI / 180F)),
                    -Mth.cos(this.getYRot() * ((float) Math.PI / 180F)));
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.6D, 1.0D, 0.6D));
        }
        if (entity instanceof Player player) {
            MinionCombatHelper.maybeDisableShield(this, player, this.getMainHandItem(), player.isUsingItem() ? player.getUseItem() : ItemStack.EMPTY);
        }
        if (this.level().isClientSide()) {
            return true;
        }
        if (entity instanceof LivingEntity target) {
            ItemStack stack = this.getMainHandItem();
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                int oldDamage = stack.getDamageValue();
                String itemId = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                stack.getItem().hurtEnemy(stack, target, this);
                int newDamage = stack.isEmpty() ? -1 : stack.getDamageValue();
                logMinionDebug("minion_equipment_durability_attack minion={} item={} old={} new={}",
                        this.getUUID(), itemId, oldDamage, newDamage);
                if (stack.isEmpty()) {
                    this.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    logMinionDebug("minion_equipment_broken minion={} slot={} item={}",
                            this.getUUID(), EquipmentSlot.MAINHAND.getName(), itemId);
                }
            }
        }
        this.doEnchantDamageEffects(this, entity);
        this.setLastHurtMob(entity);
        this.syncToTrackingPlayers();
        logMinionDebug("minion_equipment_sync_after_durability minion={}", this.getUUID());
        return true;
    }

    @Override
    public void hurtArmor(@NotNull DamageSource source, float damage) {
        if (damage <= 0) {
            return;
        }
        float scaled = damage / 6.0F;
        if (scaled < 1.0F && scaled >= 0.5F) {
            scaled = 1.0F;
        }
        if (scaled < 1.0F) {
            return;
        }
        int applied = (int) scaled;
        for (int i = 0; i < 4; i++) {
            EquipmentSlot slot = EquipmentSlot.byTypeAndIndex(EquipmentSlot.Type.ARMOR, i);
            ItemStack stack = this.getItemBySlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem)) {
                continue;
            }
            if (source.is(DamageTypeTags.IS_FIRE) && stack.getItem().isFireResistant()) {
                continue;
            }
            int oldDamage = stack.getDamageValue();
            String itemId = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            stack.hurtAndBreak(applied, this, e -> e.broadcastBreakEvent(slot));
            int newDamage = stack.isEmpty() ? -1 : stack.getDamageValue();
            logMinionDebug("minion_equipment_durability_hurt minion={} slot={} item={} old={} new={} damage={}",
                    this.getUUID(), slot.getName(), itemId, oldDamage, newDamage, applied);
            if (stack.isEmpty()) {
                logMinionDebug("minion_equipment_broken minion={} slot={} item={}", this.getUUID(), slot.getName(), itemId);
            }
        }
        this.syncToTrackingPlayers();
        logMinionDebug("minion_equipment_sync_after_durability minion={}", this.getUUID());
    }

    private void clearIllegalOwnerTarget() {
        LivingEntity target = this.getTarget();
        if (target != null && this.isIllegalOwnerRelatedEntity(target)) {
            logMinionDebug("clear_owner_target minion={} target={} owner={}",
                    this.getUUID(),
                    target.getUUID(),
                    this.getOwnerUUID().orElse(null));
            super.setTarget(null);
        }
    }

    private boolean isIllegalOwnerRelatedEntity(@NotNull Entity entity) {
        if (entity == this) {
            return true;
        }
        if (entity instanceof Player player && this.isOwnedBy(player)) {
            return true;
        }
        if (entity instanceof MinionInventoryAccess access) {
            return this.getOwnerUUID()
                    .flatMap(ownerId -> access.getOwnerUUID().filter(ownerId::equals))
                    .isPresent();
        }
        return false;
    }

    @Override
    public @NotNull IFaction<?> getMinionFaction() {
        return VReference.VAMPIRE_FACTION;
    }

    @Override
    public int getMinionLevel() {
        return this.getEntityData().get(MINION_LEVEL);
    }

    @Override
    public int getInventoryLevel() {
        return this.getEntityData().get(INVENTORY_LEVEL);
    }

    @Override
    public int getHealthLevel() {
        return this.getEntityData().get(HEALTH_LEVEL);
    }

    @Override
    public int getStrengthLevel() {
        return this.getEntityData().get(STRENGTH_LEVEL);
    }

    @Override
    public int getExtraStatLevel() {
        return this.getEntityData().get(SPEED_LEVEL);
    }

    @Override
    public int getRemainingStatPoints() {
        return Math.max(0, getMinionLevel() - getInventoryLevel() - getHealthLevel() - getStrengthLevel() - getExtraStatLevel());
    }

    @Override
    public int getInventorySize() {
        return switch (getInventoryLevel()) {
            case 1 -> 12;
            case 2 -> 15;
            default -> 9;
        };
    }

    @Override
    public boolean applyLevelUpgrade(@NotNull Player player, @NotNull ItemStack stack) {
        if (!(stack.getItem() instanceof MinionUpgradeItem upgrade) || upgrade.getFaction() != getMinionFaction()) {
            return false;
        }
        int displayLevel = getMinionLevel() + 1;
        if (displayLevel < upgrade.getMinLevel() || displayLevel > upgrade.getMaxLevel() || getMinionLevel() >= MAX_LEVEL) {
            player.displayClientMessage(Component.translatable("text.vampirism.vampire_minion.binding_wrong"), false);
            logMinionDebug("level upgrade rejected player={} minion={} level={} item={} reason=level_range",
                    player.getGameProfile().getName(), this.getUUID(), getMinionLevel(), BuiltInRegistries.ITEM.getKey(stack.getItem()));
            return true;
        }
        this.getEntityData().set(MINION_LEVEL, getMinionLevel() + 1);
        syncStorageLevel("level_upgrade");
        syncToTrackingPlayers();
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.displayClientMessage(Component.translatable("text.vampirism.vampire_minion.binding_upgrade"), false);
        logMinionDebug("level upgrade accepted player={} minion={} level={} remaining={} item_consumed={}",
                player.getGameProfile().getName(), this.getUUID(), getMinionLevel(), getRemainingStatPoints(), !player.getAbilities().instabuild);
        return true;
    }

    @Override
    public boolean upgradeMinionStat(int statId, @NotNull Player player) {
        boolean changed = switch (statId) {
            case -1 -> resetStats(player);
            case 0 -> getRemainingStatPoints() > 0 && incrementStat(INVENTORY_LEVEL, MAX_LEVEL_INVENTORY);
            case 1 -> getRemainingStatPoints() > 0 && incrementStat(HEALTH_LEVEL, MAX_LEVEL_HEALTH);
            case 2 -> getRemainingStatPoints() > 0 && incrementStat(STRENGTH_LEVEL, MAX_LEVEL_STRENGTH);
            case 3 -> getRemainingStatPoints() > 0 && incrementStat(SPEED_LEVEL, MAX_LEVEL_SPEED);
            default -> false;
        };
        if (changed) {
            this.minionInventory.setAvailableSize(getInventorySize());
            updateMinionAttributes(statId == 1 || statId == -1);
        }
        logMinionDebug("stat upgrade player={} minion={} stat={} changed={} level={} stats={}/{}/{}/{} remaining={}",
                player.getGameProfile().getName(), this.getUUID(), statId, changed, getMinionLevel(),
                getInventoryLevel(), getHealthLevel(), getStrengthLevel(), getExtraStatLevel(), getRemainingStatPoints());
        return changed;
    }

    @Override
    public void updateMinionAttributes(boolean healToFull) {
        float multiplier = MinionStatsMultiplier.multiplier(this.hasIncreasedStats());
        if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue((BalanceMobProps.mobProps.MINION_MAX_HEALTH + BalanceMobProps.mobProps.MINION_MAX_HEALTH_PL * getHealthLevel()) * multiplier);
        }
        if (this.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((BalanceMobProps.mobProps.MINION_ATTACK_DAMAGE + BalanceMobProps.mobProps.MINION_ATTACK_DAMAGE_PL * getStrengthLevel()) * multiplier);
        }
        if (this.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue((BalanceMobProps.mobProps.VAMPIRE_SPEED + 0.05D * getExtraStatLevel()) * multiplier);
        }
        if (healToFull) {
            this.setHealth(this.getMaxHealth());
        }
    }

    @Override
    public @NotNull Component getMinionMenuTitle() {
        return Component.translatable("text.vampirism.minion").append(": ").append(this.getDisplayName());
    }

    private void openMinionMenu(@NotNull ServerPlayer player) {
        logMinionDebug("settings_screen_open player={} minion={} type={}", player.getGameProfile().getName(), this.getUUID(), "vampire");
        player.openMenu(new ExtendedScreenHandlerFactory() {
            @Override
            public void writeScreenOpeningData(ServerPlayer serverPlayer, FriendlyByteBuf buf) {
                buf.writeVarInt(VampireMinionEntity.this.getId());
                buf.writeVarInt(VampireMinionEntity.this.minionInventory.getAvailableSize());
            }

            @Override
            public @NotNull Component getDisplayName() {
                return getMinionMenuTitle();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player menuPlayer) {
                return new MinionMenu(id, inventory, VampireMinionEntity.this);
            }
        });
    }

    private boolean canOpenFor(@NotNull Player player) {
        return FactionPlayerHandler.getOpt(player)
                .map(FactionPlayerHandler::getCurrentFaction)
                .map(faction -> faction.getID().equals(getMinionFaction().getID()))
                .orElse(false);
    }

    private boolean incrementStat(@NotNull EntityDataAccessor<Integer> accessor, int max) {
        int current = this.getEntityData().get(accessor);
        if (current >= max) return false;
        this.getEntityData().set(accessor, current + 1);
        return true;
    }

    private boolean resetStats(@NotNull Player player) {
        if (getInventoryLevel() + getHealthLevel() + getStrengthLevel() + getExtraStatLevel() <= 0) {
            return false;
        }
        ItemStack potion = findOblivionPotion();
        if (potion.isEmpty()) {
            potion = findOblivionPotion(player.getInventory());
        }
        if (potion.isEmpty()) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            potion.shrink(1);
        }
        this.getEntityData().set(INVENTORY_LEVEL, 0);
        this.getEntityData().set(HEALTH_LEVEL, 0);
        this.getEntityData().set(STRENGTH_LEVEL, 0);
        this.getEntityData().set(SPEED_LEVEL, 0);
        this.minionInventory.setAvailableSize(getInventorySize());
        return true;
    }

    private @NotNull ItemStack findOblivionPotion() {
        for (int i = 0; i < this.minionInventory.getContainerSize(); i++) {
            ItemStack stack = this.minionInventory.getItem(i);
            if (stack.is(ModItems.OBLIVION_POTION)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static @NotNull ItemStack findOblivionPotion(@NotNull Inventory inventory) {
        for (ItemStack stack : inventory.items) {
            if (stack.is(ModItems.OBLIVION_POTION)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private void syncStorageLevel(@NotNull String reason) {
        this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                storage.updateLevelByEntityUuid(this.getUUID(), this.getMinionLevel(), reason)));
    }

    private void syncStorageTaskLock(@NotNull String reason) {
        this.resolveOwnerPlayer().ifPresent(owner -> PlayerMinionStorage.getOpt(owner).ifPresent(storage ->
                storage.updateTaskLockedByEntityUuid(this.getUUID(), this.isTaskLocked(), reason)));
    }

    @Override
    public int getMaxMinionSkinType() {
        return 14;
    }

    private void reconcileStoredLevel(@NotNull Player owner, @NotNull String reason) {
        PlayerMinionStorage.getOpt(owner).flatMap(storage -> storage.getLevelByEntityUuid(this.getUUID())).ifPresent(storedLevel -> {
            int clamped = clamp(storedLevel, 0, MAX_LEVEL);
            if (clamped > this.getMinionLevel()) {
                int oldLevel = this.getMinionLevel();
                this.getEntityData().set(MINION_LEVEL, clamped);
                logMinionDebug("reconciled stored level player={} minion={} oldEntityLevel={} storedLevel={} reason={}",
                        owner.getGameProfile().getName(), this.getUUID(), oldLevel, clamped, reason);
            }
        });
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MinionDebugPolicy.debugEnabled()) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private static void logMinionVerboseDebug(@NotNull String message, Object... args) {
        if (MinionDebugPolicy.verboseEnabled()) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
