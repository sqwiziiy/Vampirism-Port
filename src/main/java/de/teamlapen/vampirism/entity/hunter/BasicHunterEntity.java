package de.teamlapen.vampirism.entity.hunter;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.difficulty.Difficulty;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.hunter.IBasicHunter;
import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.api.entity.hunter.IVampirismCrossbowUser;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.effects.BadOmenEffect;
import de.teamlapen.vampirism.entity.action.ActionHandlerEntity;
import de.teamlapen.vampirism.entity.ai.goals.AttackRangedCrossbowGoal;
import de.teamlapen.vampirism.entity.ai.goals.AttackVillageGoal;
import de.teamlapen.vampirism.entity.ai.goals.DefendVillageGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.inventory.HunterBasicMenu;
import de.teamlapen.vampirism.util.HunterVillage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Basic hunter mob. Exists in {@link IBasicHunter#TYPES} texture variants and
 * up to {@link #MAX_LEVEL} levels.
 *
 * <p>Phase 10R Fabric port. Bypassed blockers:
 * <ul>
 *   <li><b>Village Capture</b> (AttackVillageGoal, DefendVillageGoal, HunterVillage):
 *       Goal registration removed. ICaptureAttributes interface stubs kept.
 *       The Forge banner roll runs before random equipment, which replaces the head item.</li>
 *   <li><b>Training GUI</b> (HunterBasicMenu, HunterLeveling): basic training opens the menu;
 *       eligible client clicks are consumed so the held item does not start use concurrently.</li>
 *   <li><b>Minion System</b> (MinionWorldData, HunterMinionEntity, PlayerMinionController):
 *       direct basic hunter binding refuses with Forge-visible parity text; hunter minion runtime
 *       remains registered for legitimate controller/debug-created entities.</li>
 *   <li><b>Advancements</b> (ModAdvancements.TRIGGER_VAMPIRE_ACTION):
 *       {@code die()} deferred — already commented in HunterBaseEntity.die().</li>
 *   <li><b>BadOmenEffect.handlePotentialBannerKill</b>:
 *       {@code die()} checks banner kills for entities not attached to a village.</li>
 *   <li><b>ForceLookEntityGoal + TaskOwner</b>: Not implemented, class does not implement
 *       {@code ForceLookEntityGoal.TaskOwner} (goal not ported).</li>
 *   <li><b>MoveThroughVillageGoal</b>: Commented out (village system deferred).</li>
 *   <li><b>IMob compatibility</b>: the paired registered Enemy type is selected by
 *       {@code getIMobTypeOpt}; minions explicitly disable this lifecycle.</li>
 * </ul>
 */
public class BasicHunterEntity extends HunterBaseEntity
        implements IBasicHunter, IVampirismCrossbowUser, IEntityActionUser {

    private static final EntityDataAccessor<Integer> LEVEL =
            SynchedEntityData.defineId(BasicHunterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WATCHED_ID =
            SynchedEntityData.defineId(BasicHunterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(BasicHunterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> IS_CHARGING_CROSSBOW =
            SynchedEntityData.defineId(BasicHunterEntity.class, EntityDataSerializers.BOOLEAN);

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");
    private static final int MAX_LEVEL = 3;
    private static final double BASE_MAX_HEALTH = 30.0D;
    private static final double MAX_HEALTH_PER_LEVEL = 4.0D;
    private static final double BASE_ATTACK_DAMAGE = 3.0D;
    private static final double ATTACK_DAMAGE_PER_LEVEL = 1.5D;
    private static final double MOVEMENT_SPEED = 0.28D;
    private static final double FOLLOW_RANGE = 32.0D;

    public static AttributeSupplier.@NotNull Builder getAttributeBuilder() {
        return HunterBaseEntity.createHunterAttributes(BASE_MAX_HEALTH, BASE_ATTACK_DAMAGE, MOVEMENT_SPEED, FOLLOW_RANGE);
    }

    @Override
    protected @NotNull EntityType<?> getIMobTypeOpt(boolean iMob) {
        return iMob ? ModEntities.HUNTER_IMOB : ModEntities.HUNTER;
    }

    public static class IMob extends BasicHunterEntity implements net.minecraft.world.entity.monster.Enemy {
        public IMob(EntityType<? extends BasicHunterEntity> type, Level level) {
            super(type, level);
        }
    }

    private final @NotNull ActionHandlerEntity<BasicHunterEntity> entityActionHandler;
    private final EntityClassType entityclass;
    private final @NotNull EntityActionTier entitytier;

    // Village capture state used by AttackVillageGoal / DefendVillageGoal.
    @Nullable
    private ICaptureAttributes villageAttributes;
    private boolean attack;
    @Nullable
    private Player trainee;

    public BasicHunterEntity(EntityType<? extends BasicHunterEntity> type, Level world) {
        super(type, world, true);
        saveHome = true;
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
        this.setDontDropEquipment();

        entitytier = EntityActionTier.Medium;
        entityclass = EntityClassType.getRandomClass(this.getRandom());
        IEntityActionUser.applyAttributes(this);
        this.entityActionHandler = new ActionHandlerEntity<>(this);
        this.enableImobConversion();
    }

    // ─── IEntityActionUser ────────────────────────────────────────────────────────

    @Override
    public @NotNull ActionHandlerEntity<?> getActionHandler() {
        return entityActionHandler;
    }

    @Override
    public EntityClassType getEntityClass() {
        return entityclass;
    }

    @Override
    public EntityActionTier getEntityTier() {
        return entitytier;
    }

    // ─── IBasicHunter / IAdjustableLevel ─────────────────────────────────────────

    @Override
    public int getMaxEntityLevel() {
        return MAX_LEVEL;
    }

    @Override
    public int getEntityLevel() {
        return getEntityData().get(LEVEL);
    }

    @Override
    public void setEntityLevel(int level) {
        if (level >= 0) {
            getEntityData().set(LEVEL, level);
            this.updateEntityAttributes();
            if (level == MAX_LEVEL) {
                this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000000, 1, false, false));
            }
        }
    }

    @Override
    public int getEntityTextureType() {
        return Math.max(0, getEntityData().get(TYPE));
    }

    @Override
    public int suggestEntityLevel(@NotNull Difficulty d) {
        return switch (this.random.nextInt(6)) {
            case 0 -> (int) (d.minPercLevel / 100F * MAX_LEVEL);
            case 1 -> (int) (d.avgPercLevel / 100F * MAX_LEVEL);
            case 2 -> (int) (d.maxPercLevel / 100F * MAX_LEVEL);
            default -> this.random.nextInt(MAX_LEVEL + 1);
        };
    }

    @Override
    public boolean isLookingForHome() {
        return getHome() == null;
    }

    @Override
    public void makeNormalHunter() {
        super.setHome(null);
        this.disableMoveTowardsRestriction();
    }

    @Override
    public void makeVillageHunter(AABB box) {
        super.setHome(box);
        this.setMoveTowardsRestriction(MOVE_TO_RESTRICT_PRIO, true);
    }

    // ─── IVillageCaptureEntity ────────────────────────────────────────────────────

    @Override
    public void attackVillage(ICaptureAttributes attributes) {
        this.villageAttributes = attributes;
        this.attack = true;
    }

    @Override
    public void defendVillage(ICaptureAttributes attributes) {
        this.villageAttributes = attributes;
        this.attack = false;
    }

    @Override
    public void stopVillageAttackDefense() {
        this.setCustomName(null);
        this.villageAttributes = null;
    }

    @Override
    public ICaptureAttributes getCaptureInfo() {
        return this.villageAttributes;
    }

    @Override
    public @Nullable AABB getTargetVillageArea() {
        return villageAttributes == null ? null : villageAttributes.getVillageArea();
    }

    @Override
    public boolean isAttackingVillage() {
        return villageAttributes != null && attack;
    }

    @Override
    public boolean isDefendingVillage() {
        return villageAttributes != null && !attack;
    }

    // ─── IVampirismCrossbowUser ───────────────────────────────────────────────────

    @Override
    public boolean isHoldingCrossbow() {
        return this.isHolding(stack -> stack.getItem() instanceof IVampirismCrossbow);
    }

    @Override
    public boolean isChargingCrossbow() {
        return this.getEntityData().get(IS_CHARGING_CROSSBOW);
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.getEntityData().set(IS_CHARGING_CROSSBOW, charging);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    /**
     * Vanilla-compatible replacement for
     * {@code ForgeHooks.getProjectile(this, stack, defaultProjectile)}.
     *
     * <p>Forge fires a {@code ProjectileEvent} to allow override of projectile
     * selection. In Fabric there is no such hook. We return
     * {@code CROSSBOW_ARROW_NORMAL} directly when the held item is a
     * {@link IVampirismCrossbow}, matching the single-type behaviour of the
     * basic hunter in the Forge version.
     */
    @Override
    public @NotNull ItemStack getProjectile(@NotNull ItemStack stack) {
        if (stack.getItem() instanceof IVampirismCrossbow) {
            return ModItems.CROSSBOW_ARROW_NORMAL.getDefaultInstance();
        }
        return super.getProjectile(stack);
    }

    @Override
    public void shootCrossbowProjectile(@NotNull LivingEntity shooter, @NotNull ItemStack crossbow,
                                        @NotNull Projectile projectile, float angle) {
        this.shootCrossbowProjectile(this, shooter, projectile, angle, 1.6f);
    }

    @Override
    public void performRangedAttack(@NotNull LivingEntity target, float pullProgress) {
        this.performCrossbowAttack(this, 1.6f);
    }

    // ─── Entity lifecycle ─────────────────────────────────────────────────────────

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.getEntityData().define(LEVEL, -1);
        this.getEntityData().define(WATCHED_ID, 0);
        this.getEntityData().define(TYPE, -1);
        this.getEntityData().define(IS_CHARGING_CROSSBOW, false);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("level", getEntityLevel());
        nbt.putBoolean("crossbow", isHoldingCrossbow());
        nbt.putBoolean("attack", attack);
        nbt.putInt("type", getEntityTextureType());
        nbt.putInt("entityclasstype", EntityClassType.getID(entityclass));
        entityActionHandler.write(nbt);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("level")) {
            setEntityLevel(nbt.getInt("level"));
        }
        if (nbt.contains("crossbow") && nbt.getBoolean("crossbow")) {
            this.setLeftHanded(true);
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.BASIC_CROSSBOW));
        } else {
            this.setLeftHanded(false);
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (nbt.contains("attack")) {
            this.attack = nbt.getBoolean("attack");
        }
        if (nbt.contains("type")) {
            int t = nbt.getInt("type");
            getEntityData().set(TYPE, t < IBasicHunter.TYPES && t >= 0 ? t : -1);
        }
        entityActionHandler.read(nbt);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            if (trainee != null && !(trainee.containerMenu instanceof HunterBasicMenu)) {
                this.trainee = null;
            }
            LivingEntity target = getTarget();
            int id = target == null ? 0 : target.getId();
            this.updateWatchedId(id);
            // Very rarely wander to a random map location.
            if (this.tickCount % 512 == 0 && this.getRandom().nextInt(500) == 0) {
                BlockPos dest = new BlockPos(
                        this.getRandom().nextInt(30000) - 15000,
                        100,
                        this.getRandom().nextInt(30000) - 15000);
                dest = this.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dest);
                this.setHomeArea(dest, 10);
            }
        }
        entityActionHandler.handle();
    }

    @Override
    public void die(@NotNull DamageSource cause) {
        if (this.villageAttributes == null) {
            BadOmenEffect.handlePotentialBannerKill(cause.getEntity(), this);
        }
        // Phase 10R DEFERRED: ModAdvancements.TRIGGER_VAMPIRE_ACTION — advancement system not ported.
        super.die(cause);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity entity) {
        boolean flag = super.doHurtTarget(entity);
        if (flag && this.getMainHandItem().isEmpty()) {
            this.swing(InteractionHand.MAIN_HAND);
        }
        return flag;
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(@NotNull ServerLevelAccessor world,
                                       @NotNull DifficultyInstance difficulty,
                                       @NotNull MobSpawnType reason,
                                       @Nullable SpawnGroupData spawnData,
                                       @Nullable CompoundTag dataTag) {
        if (!(reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.BUCKET
                || reason == MobSpawnType.CONVERSION || reason == MobSpawnType.COMMAND)
                && this.getRandom().nextInt(50) == 0) {
            this.setItemSlot(EquipmentSlot.HEAD, HunterVillage.createBanner());
        }
        getEntityData().set(TYPE, this.getRandom().nextInt(IBasicHunter.TYPES));
        randomEquipments();
        return super.finalizeSpawn(world, difficulty, reason, spawnData, dataTag);
    }

    @Override
    @NotNull
    protected InteractionResult mobInteract(@NotNull Player player, @NotNull InteractionHand hand) {
        // Cure sanguinare first (always safe).
        if (hand == InteractionHand.MAIN_HAND && tryCureSanguinare(player)) {
            return InteractionResult.SUCCESS;
        }
        if (!this.isAlive() || player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND) {
            return super.mobInteract(player, hand);
        }

        ItemStack heldItem = player.getItemInHand(hand);
        boolean usingBindingItem = heldItem.getItem() == ModItems.HUNTER_MINION_EQUIPMENT;
        if (usingBindingItem) {
            logMinionDebug("hunter_binding_attempt player={} item={} entity={} entityClass={}",
                    player.getGameProfile().getName(),
                    BuiltInRegistries.ITEM.getKey(heldItem.getItem()),
                    this.getUUID(),
                    this.getClass().getSimpleName());
        }
        int hunterLevel = FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.getCurrentLevel(VReference.HUNTER_FACTION))
                .orElse(0);
        boolean basicTrainingAvailable = HunterLeveling.getBasicHunterRequirement(hunterLevel + 1).isPresent();
        if (level().isClientSide) {
            if (usingBindingItem || BasicHunterInteractionPolicy.shouldConsumeTrainingClick(
                    this.isAlive(), player.isShiftKeyDown(), hand == InteractionHand.MAIN_HAND,
                    basicTrainingAvailable)) {
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }

        if (basicTrainingAvailable) {
            logMinionDebug("normal_hunter_dialogue branch=training player={} faction={} lordLevel={} heldItem={} target={}",
                    player.getGameProfile().getName(),
                    FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getCurrentFaction).map(faction -> faction.getID()).orElse(null),
                    hunterLevel,
                    BuiltInRegistries.ITEM.getKey(heldItem.getItem()),
                    BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()));
            if (trainee == null) {
                player.stopUsingItem();
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, menuPlayer) -> new HunterBasicMenu(id, inventory, this),
                        Component.translatable("container.hunterbasic")));
                trainee = player;
                this.getNavigation().stop();
            } else {
                player.sendSystemMessage(Component.translatable("text.vampirism.i_am_busy_right_now"));
            }
            return InteractionResult.SUCCESS;
        } else if (hunterLevel > 0) {
            return FactionPlayerHandler.getOpt(player).map(fph -> {
                int lordLevel = fph.getLordLevel();
                boolean isHunterFaction = fph.getCurrentFaction() == VReference.HUNTER_FACTION;
                boolean isHunterLord = isHunterFaction && fph.getMaxMinions() > 0;
                logMinionDebug("hunter_binding_check playerFaction={} lordLevel={} isHunterLord={}",
                        fph.getCurrentFaction() == null ? null : fph.getCurrentFaction().getID(),
                        lordLevel,
                        isHunterLord);
                if (!isHunterFaction) {
                    if (usingBindingItem) {
                        logMinionDebug("hunter_binding_refused reason=wrong_faction");
                        logMinionDebug("hunter_binding_failure_no_mutation reason=wrong_faction");
                    }
                    return InteractionResult.PASS;
                }
                if (!isHunterLord) {
                    if (usingBindingItem) {
                        player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.cannot_train_you_any_further"), false);
                        logMinionDebug("hunter_binding_refused reason=not_lord");
                        logMinionDebug("hunter_binding_failure_no_mutation reason=not_lord");
                    }
                    return InteractionResult.PASS;
                }

                boolean weakEligible = this.getEntityLevel() <= 0;
                logMinionDebug("hunter_binding_check weakEligible={} reason={}", weakEligible, weakEligible ? "entity_level_zero" : "entity_level_gt_zero");

                PlayerMinionStorage minionStorage = PlayerMinionStorage.getOrCreate(player);
                int storageCurrent = minionStorage.getMinions().size();
                int storageMax = minionStorage.getMaxMinions();
                boolean freeSlot = storageCurrent < storageMax;
                logMinionDebug("hunter_binding_check capacity current={} max={} allowed={}", storageCurrent, storageMax, freeSlot);

                if (usingBindingItem) {
                    if (!weakEligible) {
                        player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.minion.unavailable"), true);
                        logMinionDebug("hunter_binding_refused reason=not_weak");
                        logMinionDebug("hunter_binding_failure_no_mutation reason=not_weak");
                        return InteractionResult.SUCCESS;
                    }
                    if (!freeSlot) {
                        player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.minion.no_free_slot"), false);
                        logMinionDebug("hunter_binding_refused reason=full");
                        logMinionDebug("hunter_binding_failure_no_mutation reason=full");
                        return InteractionResult.SUCCESS;
                    }
                    if (this.convertWeakHunterToMinion(player, heldItem, minionStorage)) {
                        player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.minion.start_serving"), false);
                        return InteractionResult.SUCCESS;
                    }
                    player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.minion.unavailable"), true);
                    logMinionDebug("hunter_binding_failure_no_mutation reason=spawn_or_storage_failed");
                    return InteractionResult.FAIL;
                }

                if (weakEligible) {
                    player.displayClientMessage(Component.translatable("text.vampirism.basic_hunter.minion.available"), false);
                    if (freeSlot) {
                        logMinionDebug("normal_hunter_dialogue branch=require_equipment player={} faction={} lordLevel={} heldItem={} target={}",
                                player.getGameProfile().getName(),
                                fph.getCurrentFaction() == null ? null : fph.getCurrentFaction().getID(),
                                hunterLevel,
                                BuiltInRegistries.ITEM.getKey(heldItem.getItem()),
                                BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()));
                        player.displayClientMessage(Component.translatable(
                                "text.vampirism.basic_hunter.minion.require_equipment",
                                ModItems.HUNTER_MINION_EQUIPMENT.getDescription()), false);
                    }
                }
                return InteractionResult.SUCCESS;
            }).orElse(InteractionResult.PASS);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return super.removeWhenFarAway(distanceToClosestPlayer) && getHome() != null;
    }

    @Override
    public int getExperienceReward() {
        return 6 + getEntityLevel();
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    private boolean convertWeakHunterToMinion(@NotNull Player lord, @NotNull ItemStack heldItem, @NotNull PlayerMinionStorage storage) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            logMinionDebug("hunter_binding_spawn_result success=false minion=null");
            logMinionDebug("hunter_binding_failure_no_mutation reason=not_server_level");
            return false;
        }
        int storageBefore = storage.getMinions().size();
        int itemBefore = heldItem.getCount();
        UUID sourceId = this.getUUID();
        boolean sourceAliveBefore = this.isAlive() && !this.isRemoved();
        logMinionDebug("hunter_binding_storage_before count={}", storageBefore);
        logMinionDebug("hunter_binding_item_before count={}", itemBefore);
        logMinionDebug("hunter_binding_spawn_attempt source={} minionType={}", sourceId, BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.HUNTER_MINION));

        HunterMinionEntity minion = new HunterMinionEntity(ModEntities.HUNTER_MINION, serverLevel);
        minion.copyPosition(this);
        minion.setDeltaMovement(this.getDeltaMovement());
        minion.setOwnerUUID(lord.getUUID());
        CompoundTag tag = new CompoundTag();
        tag.putInt("level", Math.max(this.getEntityLevel(), 0));
        int textureType = Math.max(this.getEntityTextureType(), 0);
        tag.putInt("type", textureType);
        tag.putInt("hunter_type", textureType);
        minion.readAdditionalSaveData(tag);
        minion.setHealth(Math.min(this.getHealth(), minion.getMaxHealth()));

        if (!serverLevel.addFreshEntity(minion)) {
            logMinionDebug("hunter_binding_spawn_result success=false minion=null");
            logMinionDebug("hunter_binding_storage_after count={}", storageBefore);
            logMinionDebug("hunter_binding_item_after count={}", heldItem.getCount());
            logMinionDebug("hunter_binding_failure_no_mutation reason=spawn_failed");
            return false;
        }
        logMinionDebug("hunter_binding_spawn_result success=true minion={}", minion.getUUID());

        minion.setCommandState(MinionCommandState.STAY, "hunter_binding_default", false);
        boolean added = storage.addMinion(
                VReference.HUNTER_FACTION.getID(),
                BuiltInRegistries.ENTITY_TYPE.getKey(minion.getType()),
                minion.getUUID(),
                Math.max(this.getEntityLevel(), 0),
                minion.getCommandState(),
                "basic_hunter_binding");
        if (!added) {
            minion.discard();
            logMinionDebug("hunter_binding_storage_after count={}", storageBefore);
            logMinionDebug("hunter_binding_item_after count={}", heldItem.getCount());
            logMinionDebug("hunter_binding_failure_no_mutation reason=storage_add_failed");
            return false;
        }
        logMinionDebug("hunter_binding_storage_after count={}", storage.getMinions().size());

        if (!lord.getAbilities().instabuild) {
            heldItem.shrink(1);
        }
        logMinionDebug("hunter_binding_item_after count={}", heldItem.getCount());

        this.discard();
        boolean sourceAliveAfter = this.isAlive() && !this.isRemoved();
        logMinionDebug("hunter_binding_source_discarded sourceAliveBefore={} sourceAliveAfter={}", sourceAliveBefore, sourceAliveAfter);
        logMinionDebug("hunter_binding_success source={} minion={}", sourceId, minion.getUUID());
        return true;
    }

    private static int getStoredMinionCount(@NotNull Player player) {
        return PlayerMinionStorage.getOpt(player)
                .map(storage -> storage.getMinions().size())
                .orElse(0);
    }

    // ─── Goals ───────────────────────────────────────────────────────────────────

    @Override
    protected void registerGoals() {
        super.registerGoals(); // FloatGoal from HunterBaseEntity

        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        // Phase 10R DEFERRED: ForceLookEntityGoal — trainee look AI not ported.
        this.goalSelector.addGoal(3, new AttackRangedCrossbowGoal<>(this, 0.6, 60));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        // Phase 10R DEFERRED: MoveThroughVillageGoal — village system deferred.
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7, 50));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 13F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, VampireBaseEntity.class, 17F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, IHunterMob.class));
        this.targetSelector.addGoal(2, new AttackVillageGoal<>(this));
        this.targetSelector.addGoal(2, new DefendVillageGoal<>(this));
        this.registerFactionAllyAssistGoal(3);
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                target -> this.logHunterFactionTarget(target, vampireFactionTarget(true, false).test(target), "player")));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 5, true, false,
                target -> this.logHunterFactionTarget(target, vampireFactionTarget(false, true).test(target), "mob")) {
            @Override
            protected double getFollowDistance() {
                return super.getFollowDistance() / 2;
            }
        });
        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Zombie.class, true, true));
        this.targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, PatrollingMonster.class, 5, true, true,
                (living) -> UtilLib.isInsideStructure(living, StructureTags.VILLAGE)));
    }

    private boolean logHunterFactionTarget(@NotNull LivingEntity target, boolean result, @NotNull String scope) {
        if (TARGET_DEBUG) {
            IFaction<?> targetFaction = VampirismAPI.factionRegistry().getFaction(target);
            String reason = result ? "enemy_faction" : targetFaction == getFaction() ? "same_faction" : targetFaction == null ? "not_faction_entity" : "wrong_faction";
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_audit entity={} class={} faction={} target={} targetClass={} targetFaction={}",
                    this.getUUID(),
                    this.getClass().getSimpleName(),
                    getFaction().getID(),
                    target.getUUID(),
                    target.getClass().getSimpleName(),
                    targetFaction == null ? "null" : targetFaction.getID());
            LOGGER.info("[VAMPIRISM TARGET DEBUG] hunter_target_vampire_minion_check result={} reason={} scope={}",
                    result, reason, scope);
            LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_regression_guard case=hunter_vs_vampire_minion result={}",
                    result ? "pass" : "fail_or_not_candidate");
        }
        return result;
    }

    // ─── Attribute scaling ────────────────────────────────────────────────────────

    protected void updateEntityAttributes() {
        int l = Math.max(getEntityLevel(), 0);
        var maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(BASE_MAX_HEALTH + MAX_HEALTH_PER_LEVEL * l);
        }
        var attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(BASE_ATTACK_DAMAGE + ATTACK_DAMAGE_PER_LEVEL * l);
        }
        var movementSpeed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed != null) {
            movementSpeed.setBaseValue(MOVEMENT_SPEED);
        }
    }

    // ─── Equipment ────────────────────────────────────────────────────────────────

    protected void randomEquipments() {
        HatType[] hatTypes = HatType.values();
        HatType hat = hatTypes[this.getRandom().nextInt(hatTypes.length)];
        this.setItemSlot(EquipmentSlot.HEAD, hat.getHeadItem()); // returns ItemStack.EMPTY if hat not registered

        EquipmentType equipment = switch (random.nextInt(4)) {
            case 1 -> EquipmentType.STAKE;
            case 2 -> EquipmentType.AXE;
            case 3 -> EquipmentType.CROSSBOW;
            default -> EquipmentType.NONE;
        };
        this.setItemSlot(EquipmentSlot.MAINHAND, equipment.getMainHand());
        this.setItemSlot(EquipmentSlot.OFFHAND, equipment.getOffHand());
        this.setDontDropEquipment();
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────────

    private int getWatchedId() {
        return getEntityData().get(WATCHED_ID);
    }

    private void updateWatchedId(int id) {
        getEntityData().set(WATCHED_ID, id);
    }

    /**
     * FactionPlayerHandler access for future minion/training integration.
     * Returns the handler for {@code player} if available.
     */
    protected de.teamlapen.vampirism.entity.factions.@Nullable FactionPlayerHandler getFactionPlayerHandler(@NotNull Player player) {
        return FactionPlayerHandler.getOpt(player).orElse(null);
    }
}
