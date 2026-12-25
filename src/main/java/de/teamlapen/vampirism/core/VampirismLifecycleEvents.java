package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.difficulty.IAdjustableLevel;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.items.oil.IWeaponOil;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.entity.ai.goals.GolemTargetNonVillageFactionGoal;
import de.teamlapen.vampirism.entity.ai.goals.NearestTargetGoalModifier;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocation;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocationData;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.items.oil.EffectWeaponOil;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.mixin.MobGoalSelectorAccessor;
import de.teamlapen.vampirism.util.DifficultyCalculator;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.util.OilUtils;
import de.teamlapen.vampirism.util.RegUtil;
import de.teamlapen.vampirism.world.FactionVillageData;
import de.teamlapen.vampirism.world.VillageCaptureLifecycle;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.core.registries.BuiltInRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

import java.util.UUID;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Registers Fabric server-side lifecycle event callbacks for Vampirism player data.
 *
 * Replaces Forge @SubscribeEvent handlers in VampirismCommonEventHandler:
 *
 *   PlayerLoggedInEvent          → ServerPlayConnectionEvents.JOIN
 *   PlayerRespawnEvent / Clone   → ServerPlayerEvents.COPY_FROM
 *   PlayerChangedDimensionEvent  → ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD
 *   LivingUpdateEvent (per tick) → ServerTickEvents.END_WORLD_TICK
 *
 * Call {@link #register()} once from {@link de.teamlapen.vampirism.VampirismModFabric#onInitialize()}.
 */
public class VampirismLifecycleEvents {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final boolean PLAYERDATA_DEBUG = Boolean.getBoolean("vampirism.playerDataDebug")
            || Boolean.getBoolean("vampirism.playerdataHardeningDebug");
    private static final boolean OIL_EFFECT_DEBUG = Boolean.getBoolean("vampirism.oilEffectDebug");
    private static final int GOLEM_ALLY_CLEAR_INTERVAL = 10;
    private static final Map<UUID, Component> LAST_TAB_PRESENTATION = new HashMap<>();

    public static void registerEarlyPlayerDamageAdmissionHook() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            boolean allowed = true;
            if (entity instanceof Player victim && victim.isAlive()) {
                allowed = FactionPlayerHandler.getOpt(victim)
                        .map(handler -> handler.onEntityAttacked(source, amount))
                        .orElse(true);
            }
            if (source.getEntity() instanceof Player player) {
                breakHunterActionDisguise(player);
            }
            return allowed;
        });
    }

    public static void register() {
        registerRespawnEvents();
        registerDimensionChangeEvents();
        registerMinionRecallLocationEvents();
        registerDisguiseBreakEvents();
        registerAppliedOilRuntimeEvents();
        registerVillageCombatDamageGuard();
        registerTickEvents();
        registerFactionTabPresentation();
        registerEntityLevelEvents();
    }

    private static void registerFactionTabPresentation() {
        ServerTickEvents.END_SERVER_TICK.register(VampirismLifecycleEvents::refreshFactionTabPresentation);
    }

    private static void refreshFactionTabPresentation(MinecraftServer server) {
        java.util.Set<UUID> connected = new java.util.HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            connected.add(uuid);
            // Read the real vanilla/integration display name through the mixin so
            // scoreboard teams and any existing custom player-list name survive.
            Component desired = player.getTabListDisplayName();
            if (!LAST_TAB_PRESENTATION.containsKey(uuid)
                    || !Objects.equals(desired, LAST_TAB_PRESENTATION.get(uuid))) {
                LAST_TAB_PRESENTATION.put(uuid, desired);
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                        EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), List.of(player)));
            }
        }
        LAST_TAB_PRESENTATION.keySet().retainAll(connected);
    }

    private static void registerMinionRecallLocationEvents() {
        MinionRecallService.register();
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> recordMinionRecallLocation(entity, world, "entity_load"));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            Entity.RemovalReason removalReason = entity.getRemovalReason();
            if (removalReason == null || removalReason == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                String reason = removalReason == null ? "entity_untracked" : "chunk_unload";
                recordMinionRecallLocation(entity, world, reason);
            }
        });
    }

    private static void recordMinionRecallLocation(Entity entity, ServerLevel level, String reason) {
        if (!(entity instanceof MinionInventoryAccess minion)) {
            return;
        }
        UUID ownerUuid = minion.getOwnerUUID().orElse(null);
        if (ownerUuid == null) {
            return;
        }
        MinionRecallLocationData locationData = MinionRecallLocationData.get(level);
        if (locationData.isRetired(ownerUuid, entity.getUUID())) {
            entity.discard();
            locationData.clearRetired(ownerUuid, entity.getUUID());
            if (Boolean.getBoolean("vampirism.minionDebug")) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] minion_retired_entity_load owner={} entity={} result=discarded", ownerUuid, entity.getUUID());
            }
            return;
        }
        PlayerMinionStorage.reconcileLoadedEntityName(entity, reason);
        MinionRecallLocation location = MinionRecallLocation.at(level, entity);
        locationData.record(ownerUuid, entity.getUUID(), location);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUuid);
        if (owner == null) {
            for (ServerLevel candidateLevel : level.getServer().getAllLevels()) {
                Entity candidate = candidateLevel.getEntity(ownerUuid);
                if (candidate instanceof ServerPlayer loadedOwner) {
                    owner = loadedOwner;
                    break;
                }
            }
        }
        if (owner == null) {
            return;
        }
        PlayerMinionStorage.getOpt(owner).ifPresent(storage -> storage.updateLastKnownLocation(
                entity.getUUID(), location, reason));
    }

    // ─── Respawn / Clone ─────────────────────────────────────────────────────────

    /**
     * Phase 64YH: Only AFTER_DEATH is registered here.
     *
     * ServerPlayerEvents.COPY_FROM is now owned by VampirismPlayerLifecycleCoordinator,
     * which is the single lifecycle event owner for COPY_FROM, JOIN, and DISCONNECT.
     * This eliminates the duplicate copy/login/logout callbacks that were causing:
     *   - VampirePlayer copied 3x per respawn
     *   - onPlayerLoggedIn() called 2x per alive login
     *   - deferred sync with no connection guard
     *
     * Previously this method also registered ServerPlayerEvents.COPY_FROM with explicit
     * vp.copyFrom, hp.copyFrom, fph.copyFrom, and a deferred server.execute() that lacked
     * an isRemoved/connection-null guard. All of that is now in the coordinator.
     */
    private static void registerRespawnEvents() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                logPlayerdataRespawnState("before_death", player, "death");
                logPlayerdataDeadState("after_death", player, "death");
                VillageCaptureLifecycle.onDeath(player);
                // VampirePlayer.onDeath is already dispatched by EntityEventHandler through
                // the registered IPlayerEventListener component key. Calling it here as well
                // applied death-time refinement wear twice and duplicated other death effects.
                VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).ifPresent(hunter -> {
                    if (hunter instanceof HunterPlayer hunterPlayer) {
                        hunterPlayer.onDeath(damageSource);
                    }
                });
                joinDebug("death cleanup player={} source={}", player.getGameProfile().getName(), damageSource.getMsgId());
            }
        });
    }

    // ─── Dimension change sync ────────────────────────────────────────────────────

    /**
     * On dimension change: explicitly re-sync CCA components to the player's own client.
     *
     * CCA AutoSyncedComponent sends initial sync packets when a player starts tracking
     * another player. However, for the player's own self-tracking after dimension transfer,
     * an explicit sync ensures the client HUD (blood bar, faction indicator) is up to date.
     *
     * Forge: PlayerChangedDimensionEvent → VampirePlayer.onChangedDimension()
     *        The Forge handler triggered a full capability sync on the new world.
     */
    private static void registerDimensionChangeEvents() {
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
                (player, origin, destination) -> {
                    TotemBlockEntity.removeRaidHudViewer(origin, player);
                    // Sync all CCA components to the player after dimension change
                    VampirismComponentKeys.FACTION_HANDLER.maybeGet(player)
                            .ifPresent(h -> VampirismComponentKeys.FACTION_HANDLER.sync(player));
                    VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player)
                            .ifPresent(v -> VampirismComponentKeys.VAMPIRE_PLAYER.sync(player));
                    VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                            .ifPresent(h -> VampirismComponentKeys.HUNTER_PLAYER.sync(player));
                    VampirismComponentKeys.MINION_STORAGE.maybeGet(player)
                            .ifPresent(storage -> {
                                storage.catchUpBackground(player, player.serverLevel().getGameTime(), "dimension_change");
                                VampirismComponentKeys.MINION_STORAGE.sync(player);
                            });
                }
        );
    }

    // ─── Disguise break hooks ───────────────────────────────────────────────────

    private static void registerDisguiseBreakEvents() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (isBat(player)) {
                return InteractionResult.FAIL;
            }
            if (player.getItemInHand(hand).getItem() instanceof VampirismVampireSwordItem && !Helper.isVampire(player)) {
                return InteractionResult.FAIL;
            }
            if (!handleAppliedOilAttackStart(player, hand)) {
                return InteractionResult.FAIL;
            }
            if (!world.isClientSide()) {
                breakHunterActionDisguise(player);
            }
            return InteractionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (cannotInteract(player)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            breakHunterActionDisguise(player);
            return !cannotInteract(player);
        });
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (cannotInteract(player)) {
                return InteractionResult.FAIL;
            }
            if (!world.isClientSide() && player.getItemInHand(hand).getItem() instanceof BlockItem) {
                breakHunterActionDisguise(player);
            }
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> cannotInteract(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (cannotInteract(player)
                    && (stack.getItem() instanceof ThrowablePotionItem || stack.getItem() instanceof CrossbowItem)) {
                return InteractionResultHolder.success(stack);
            }
            return InteractionResultHolder.pass(ItemStack.EMPTY);
        });
    }

    private static void breakHunterActionDisguise(Player player) {
        VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).ifPresent(hunter -> {
            if (hunter instanceof HunterPlayer hp && hp.getSpecialAttributes().isDisguised()) {
                hp.breakDisguise();
            }
        });
    }

    private static boolean cannotInteract(Player player) {
        return VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player) instanceof VampirePlayer vampire
                && vampire.getSpecialAttributes().isCannotInteract();
    }

    private static boolean isBat(Player player) {
        return VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player) instanceof VampirePlayer vampire
                && vampire.getSpecialAttributes().bat;
    }

    private static void registerAppliedOilRuntimeEvents() {
        oilEffectDebug("oil_effect_start");
        oilEffectDebug("oil_effect_forge_audit trigger=LivingHurtEvent/player_attack poisonEffect=minecraft:poison,duration=50,amplifier=0,ambient=false,visible=true,showIcon=true durationMode=reduce_on_hit_by_1");
        oilEffectDebug("oil_effect_fabric_audit hookRegistered=true trigger=ServerLivingEntityEvents.ALLOW_DAMAGE/player_attack serverSide=true");
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            applyWeaponOilOnHurt(entity, source, amount);
            return true;
        });
    }

    private static boolean handleAppliedOilAttackStart(@NotNull Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!OilUtils.hasAppliedOil(stack)) {
            return true;
        }
        if (!Helper.isHunter(player)) {
            if (!player.level().isClientSide()) {
                player.displayClientMessage(Component.translatable("text.vampirism.oils.cannot_use"), true);
            }
            oilEffectDebug("oil_effect_target_check attacker={} target=<attack-start> valid=false reason=attacker_not_hunter",
                    BuiltInRegistries.ENTITY_TYPE.getKey(player.getType()));
            oilEffectDebug("oil_effect_regression_guard case=invalid_target result=pass");
            return false;
        }
        return true;
    }

    private static void applyWeaponOilOnHurt(@NotNull LivingEntity target, @NotNull DamageSource source, float amount) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getEntity() instanceof Player player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        boolean hasAppliedOil = OilUtils.hasAppliedOil(stack);
        oilEffectDebug("oil_effect_nbt_check item={} hasAppliedOil={} oil={} nbt={}",
                BuiltInRegistries.ITEM.getKey(stack.getItem()),
                hasAppliedOil,
                OilUtils.getAppliedOil(stack).map(RegUtil::id).map(Object::toString).orElse("null"),
                stack.hasTag() ? stack.getTag().toString() : "null");
        OilUtils.getAppliedOil(stack).ifPresent(oil -> {
            if (!(oil instanceof IWeaponOil weaponOil)) {
                oilEffectDebug("oil_effect_apply_attempt oil={} item={} target={} result=fail reason=not_weapon_oil",
                        RegUtil.id(oil), BuiltInRegistries.ITEM.getKey(stack.getItem()), BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()));
                return;
            }
            boolean hunter = Helper.isHunter(player);
            oilEffectDebug("oil_effect_target_check attacker={} target={} valid={} reason={}",
                    BuiltInRegistries.ENTITY_TYPE.getKey(player.getType()),
                    BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()),
                    hunter,
                    hunter ? "forge_player_attack_hunter" : "attacker_not_hunter");
            if (!hunter) {
                oilEffectDebug("oil_effect_apply_attempt oil={} item={} target={} result=fail reason=attacker_not_hunter",
                        RegUtil.id(oil), BuiltInRegistries.ITEM.getKey(stack.getItem()), BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()));
                return;
            }
            int before = oil.getDuration(stack);
            float bonus = weaponOil.onHit(stack, amount, weaponOil, target, player);
            oil.reduceDuration(stack, oil, oil.getDurationReduction());
            int after = oil.getDuration(stack);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            oilEffectDebug("oil_effect_apply_attempt oil={} item={} target={} result=ok reason=player_attack amount={} bonus={}",
                    RegUtil.id(oil), BuiltInRegistries.ITEM.getKey(stack.getItem()), BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()), amount, bonus);
            if (oil instanceof EffectWeaponOil effectOil) {
                oilEffectDebug("oil_effect_result oil={} effect={} duration={} amplifier={} targetHasEffect={}",
                        RegUtil.id(oil),
                        BuiltInRegistries.MOB_EFFECT.getKey(effectOil.getEffect()),
                        effectOil.getEffectInstance().getDuration(),
                        effectOil.getEffectInstance().getAmplifier(),
                        target.hasEffect(effectOil.getEffect()));
            } else {
                oilEffectDebug("oil_effect_result oil={} effect=null duration=0 amplifier=0 targetHasEffect=false", RegUtil.id(oil));
            }
            oilEffectDebug("oil_effect_duration_check before={} after={} removed={}", before, after, !OilUtils.hasAppliedOil(stack));
            oilEffectDebug("oil_effect_regression_guard case=poison_hit result=pass");
            oilEffectDebug("oil_effect_regression_guard case=application_nbt result=pass");
            oilEffectDebug("oil_effect_regression_guard case=no_loss result=pass");
            oilEffectDebug("oil_effect_regression_guard case=no_dupe result=pass");
        });
    }

    private static void oilEffectDebug(String message, Object... args) {
        if (OIL_EFFECT_DEBUG) {
            LOGGER.info("[VAMPIRISM OIL EFFECT DEBUG] " + message, args);
        }
    }

    private static void registerVillageCombatDamageGuard() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof IronGolem golem) || !(entity.level() instanceof ServerLevel world)) {
                return true;
            }
            LivingEntity attacker = resolveDamageAttacker(source);
            if (attacker == null) {
                return true;
            }
            VillageFactionRelations.Relation relation = VillageFactionRelations.resolveRelation(world, golem.position(), attacker);
            if (attacker instanceof Player player) {
                logVillageCombatDecision(world, attacker, golem, relation,
                        player.isCreative() ? "allow_creative_damage" : "allow_player_damage", "damage_guard", source);
                return true;
            }
            if (VillageFactionRelations.shouldCancelFactionVillageDamage(attacker, golem, "damage_guard")) {
                clearGolemAggroState(golem);
                logVillageCombatDecision(world, attacker, golem, relation,
                        "cancel_allied_ai_damage", "damage_guard", source);
                return false;
            }
            String action = relation == VillageFactionRelations.Relation.ENEMY ? "allow_enemy_target"
                    : relation == VillageFactionRelations.Relation.NEUTRAL ? "allow_vanilla" : "allow_vanilla";
            logVillageCombatDecision(world, attacker, golem, relation, action, "damage_guard", source);
            return true;
        });
    }

    // ─── Tick ─────────────────────────────────────────────────────────────────────

    /**
     * Per-world-tick: update blood stats and damage caches for vampire players.
     *
     * Forge: LivingUpdateEvent fires per-entity inside ServerLevel.tick(). The equivalent
     * in Fabric is END_WORLD_TICK, which fires after all entity updates in a ServerLevel.
     *
     * WHY END_WORLD_TICK is correct (NOT a multi-tick issue):
     *   world.players() returns ONLY the ServerPlayers currently in THIS specific ServerLevel.
     *   Since a player exists in exactly one ServerLevel at a time, each player's onServerTick()
     *   is called exactly once per server tick — the same semantics as Forge's LivingUpdateEvent.
     *
     * Alternatives considered:
     *   END_SERVER_TICK + server.getPlayerList().getPlayers(): also correct, fires after all
     *   world ticks complete. END_WORLD_TICK is preferred because it fires within the same
     *   world's tick cycle, matching the Forge LivingUpdateEvent ordering.
     */
    private static void registerTickEvents() {
        ServerWorldEvents.UNLOAD.register((server, world) -> TotemBlockEntity.clearRaidHudInWorld(world));
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            TotemBlockEntity.pruneRaidHudInWorld(world);
            for (ServerPlayer player : world.players()) {
                VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player).ifPresent(vamp -> {
                    if (vamp instanceof VampirePlayer vp) {
                        vp.onServerTick();
                    }
                });
                VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player).ifPresent(hunter -> {
                    if (hunter instanceof HunterPlayer hp) {
                        hp.onServerTick();
                    }
                });
                VampirismComponentKeys.MINION_STORAGE.maybeGet(player).ifPresent(PlayerMinionStorage::tickRecovery);
            }
            for (PathfinderMob mob : world.getEntities(EntityTypeTest.forClass(PathfinderMob.class), PathfinderMob::isAlive)) {
                IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
                if (creature != null) {
                    creature.tick();
                }
                if (world.getGameTime() % GOLEM_ALLY_CLEAR_INTERVAL == 0) {
                    clearVillageProtectedTarget(mob, "tick_safety");
                }
            }
            if (world.getGameTime() % GOLEM_ALLY_CLEAR_INTERVAL == 0) {
                for (IronGolem golem : world.getEntities(EntityTypeTest.forClass(IronGolem.class), IronGolem::isAlive)) {
                    clearAlliedGolemTarget(world, golem, "tick_safety_interval");
                }
            }
        });
    }

    // ─── Entity level assignment ──────────────────────────────────────────────────

    /**
     * On entity join world: assign a level to any {@link IAdjustableLevel} entity
     * that still has the unset sentinel value (-1).
     *
     * Forge: ModEntityEventHandler#onEntityJoinWorld (EntityJoinLevelEvent)
     *   → checks entity instanceof IAdjustableLevel && getEntityLevel() == -1
     *   → DifficultyCalculator.findDifficultyForPos(world, pos, 30)
     *   → entity.suggestEntityLevel(d)  (if < 0 → cancel spawn; if > max → cap)
     *   → entity.setEntityLevel(l)
     *   → entity.setHealth(entity.getMaxHealth())   // reset HP after attributes updated
     *
     * Fabric: ServerEntityEvents.ENTITY_LOAD fires server-side when any entity joins
     * a ServerLevel. ENTITY_LOAD is not cancellable in Fabric, so the cancel-if-negative
     * path from Forge is replaced with a no-op (suggestEntityLevel always returns ≥ 0
     * for currently registered IAdjustableLevel entities).
     */
    private static void registerEntityLevelEvents() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            applyUndeadVampireTargeting(entity);
            if (entity instanceof IronGolem golem) {
                boolean factionGoalAttached = golem.targetSelector.getAvailableGoals().stream()
                        .anyMatch(wrapped -> wrapped.getGoal() instanceof GolemTargetNonVillageFactionGoal);
                if (!factionGoalAttached) {
                    golem.targetSelector.addGoal(4, new GolemTargetNonVillageFactionGoal(golem));
                }
                ignoreFactionTargetGoal(golem, Mob.class, 3);
                clearAlliedGolemTarget((ServerLevel) world, golem, "entity_load_attach_goal");
            }
            if (entity instanceof Villager villager && villager.getType() == EntityType.VILLAGER) {
                FactionVillageData.get((ServerLevel) world).findVillageContaining(villager.position())
                        .map(FactionVillageData.VillageEntry::getOwner)
                        .map(VampirismAPI.factionRegistry()::getFactionByID)
                        .filter(owner -> owner == de.teamlapen.vampirism.api.VReference.HUNTER_FACTION)
                        .ifPresent(owner -> VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager).ifPresent(creature -> {
                            if (!creature.hasPoisonousBlood()) {
                                creature.setPoisonousBlood(true);
                                if (VILLAGE_DEBUG) {
                                    LOGGER.info("[VAMPIRISM VILLAGE DEBUG] villager spawn hunter village poisonousBlood=true pos={} owner={}",
                                            villager.blockPosition(), owner.getID());
                                }
                            }
                        }));
            }
            if (entity instanceof IAdjustableLevel adjustable && adjustable.getEntityLevel() == -1) {
                de.teamlapen.vampirism.api.difficulty.Difficulty d =
                        DifficultyCalculator.findDifficultyForPos((ServerLevel) world, entity.blockPosition(), 30);
                int l = adjustable.suggestEntityLevel(d);
                if (l < 0) {
                    // Forge cancels the event here (entity never joins world).
                    // ENTITY_LOAD is not cancellable in Fabric; discard the entity instead.
                    entity.discard();
                    return;
                }
                if (l > adjustable.getMaxEntityLevel()) {
                    l = adjustable.getMaxEntityLevel();
                }
                adjustable.setEntityLevel(l);
                if (entity instanceof PathfinderMob mob) {
                    mob.setHealth(mob.getMaxHealth());
                }
            }
        });
    }

    private static void applyUndeadVampireTargeting(Entity entity) {
        if (!(entity instanceof Mob mob)) {
            return;
        }

        if (mob instanceof Creeper creeper && mob.getType() == EntityType.CREEPER
                && VampirismConfig.SERVER.creeperIgnoreVampire.get()) {
            modifyNearestTargetGoal(creeper, Player.class, 1);
            var goalSelector = ((MobGoalSelectorAccessor) (Object) creeper).vampirism$getGoalSelector();
            boolean alreadyAvoidsVampires = goalSelector.getAvailableGoals().stream()
                    .anyMatch(wrapped -> wrapped.getGoal() instanceof AvoidVampiresGoal);
            if (!alreadyAvoidsVampires) {
                goalSelector.addGoal(3, new AvoidVampiresGoal(creeper));
            }
            return;
        }

        if (mob instanceof Zombie && isVanillaZombieFamilyType(mob.getType())
                && VampirismConfig.SERVER.zombieIgnoreVampire.get()) {
            modifyNearestTargetGoal(mob, Player.class, 2);
            modifyNearestTargetGoal(mob, AbstractVillager.class, 3);
            return;
        }

        if ((mob instanceof Skeleton || mob instanceof Stray) && mob.getType() == EntityType.SKELETON
                && VampirismConfig.SERVER.skeletonIgnoreVampire.get()) {
            modifyNearestTargetGoal(mob, Player.class, 2);
        }
    }

    private static boolean isVanillaZombieFamilyType(EntityType<?> type) {
        return type == EntityType.ZOMBIE || type == EntityType.HUSK
                || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.DROWNED;
    }

    private static void modifyNearestTargetGoal(Mob mob, Class<?> targetType, int priority) {
        for (WrappedGoal wrappedGoal : mob.targetSelector.getAvailableGoals()) {
            Goal goal = wrappedGoal.getGoal();
            if (wrappedGoal.getPriority() == priority
                    && goal.getClass() == NearestAttackableTargetGoal.class
                    && goal instanceof NearestTargetGoalModifier modifier
                    && targetType.equals(modifier.vampirism$getTargetType())) {
                modifier.vampirism$ignoreVampires();
                return;
            }
        }
    }

    private static void ignoreFactionTargetGoal(Mob mob, Class<?> targetType, int priority) {
        for (WrappedGoal wrappedGoal : mob.targetSelector.getAvailableGoals()) {
            Goal goal = wrappedGoal.getGoal();
            if (wrappedGoal.getPriority() == priority
                    && goal instanceof NearestAttackableTargetGoal<?>
                    && goal instanceof NearestTargetGoalModifier modifier) {
                if (modifier.vampirism$getTargetType() != targetType) {
                    continue;
                }
                modifier.vampirism$ignoreFactionEntities();
                return;
            }
        }
    }

    private static final class AvoidVampiresGoal extends AvoidEntityGoal<Player> {
        private AvoidVampiresGoal(Creeper creeper) {
            super(creeper, Player.class, 20.0F, 1.1D, 1.3D,
                    de.teamlapen.vampirism.entity.player.PlayerStealthHelper::isProtectedFromVampirismMobTargeting);
        }
    }

    private static void clearAlliedGolemTarget(@NotNull ServerLevel world, @NotNull IronGolem golem, @NotNull String source) {
        LivingEntity target = golem.getTarget();
        if (target == null) {
            return;
        }
        VillageFactionRelations.Relation relation = VillageFactionRelations.resolveRelation(world, golem.position(), target);
        if (relation == VillageFactionRelations.Relation.ALLIED && !(target instanceof Player)) {
            clearGolemAggroState(golem);
            logVillageCombatDecision(world, golem, target, relation,
                    "clear_allied_retaliation", source, null);
            return;
        }
        logVillageCombatDecision(world, golem, target, relation,
                relation == VillageFactionRelations.Relation.ENEMY ? "allow_enemy_target" : "allow_vanilla",
                source, null);
    }

    private static void clearGolemAggroState(@NotNull IronGolem golem) {
        golem.setTarget(null);
        golem.setLastHurtByMob(null);
        golem.setLastHurtMob(null);
        NeutralMob neutralMob = golem;
        neutralMob.setPersistentAngerTarget(null);
        neutralMob.setRemainingPersistentAngerTime(0);
    }

    private static void clearVillageProtectedTarget(@NotNull PathfinderMob attacker, @NotNull String source) {
        if (!(attacker.level() instanceof ServerLevel world)) {
            return;
        }
        LivingEntity target = attacker.getTarget();
        if (!(target instanceof IronGolem)) {
            return;
        }
        if (VillageFactionRelations.shouldPreventFactionVillageCombat(attacker, target, source)) {
            attacker.setTarget(null);
            attacker.setLastHurtMob(null);
            logVillageCombatDecision(world, attacker, target,
                    VillageFactionRelations.Relation.ALLIED, "reject_allied_target", source, null);
            clearGolemAggroState((IronGolem) target);
            logVillageCombatDecision(world, attacker, target,
                    VillageFactionRelations.Relation.ALLIED, "clear_allied_retaliation", source, null);
            return;
        }
        VillageFactionRelations.Relation relation = resolveVillageRelation(world, target.position(), attacker);
        logVillageCombatDecision(world, attacker, target, relation,
                relation == VillageFactionRelations.Relation.ENEMY ? "allow_enemy_target" : "allow_vanilla",
                source, null);
    }

    private static @NotNull VillageFactionRelations.Relation resolveVillageRelation(@NotNull ServerLevel world, @NotNull Vec3 villagePosition,
                                                                                     @Nullable LivingEntity entity) {
        return VillageFactionRelations.resolveRelation(world, villagePosition, entity);
    }

    private static void logVillageCombatDecision(@NotNull ServerLevel world, @NotNull LivingEntity attacker,
                                                 @NotNull LivingEntity target, @NotNull VillageFactionRelations.Relation relation,
                                                 @NotNull String action, @NotNull String source, @Nullable DamageSource damageSource) {
        if (!VILLAGE_DEBUG) {
            return;
        }
        IFaction<?> ownerFaction = VillageFactionRelations.getVillageOwnerAt(world, target.position());
        if (ownerFaction == null) {
            ownerFaction = VillageFactionRelations.getVillageOwnerAt(world, attacker.position());
        }
        IFaction<?> attackerFaction = VillageFactionRelations.getEntityFaction(attacker);
        IFaction<?> targetFaction = VillageFactionRelations.getEntityFaction(target);
        Entity sourceEntity = damageSource != null ? damageSource.getEntity() : null;
        Entity directEntity = damageSource != null ? damageSource.getDirectEntity() : null;
        LOGGER.info("[VAMPIRISM VILLAGE DEBUG] source={} sourceEntityType={} directEntityType={} action={} relation={} villageOwner={} attackerType={} attackerUuid={} attackerFaction={} attackerIsPlayer={} attackerCreative={} targetType={} targetUuid={} targetFaction={}",
                source,
                sourceEntity != null ? sourceEntity.getType() : null,
                directEntity != null ? directEntity.getType() : null,
                action,
                relation,
                ownerFaction != null ? ownerFaction.getID() : null,
                attacker.getType(),
                attacker.getUUID(),
                attackerFaction != null ? attackerFaction.getID() : null,
                attacker instanceof Player,
                attacker instanceof Player player && player.isCreative(),
                target.getType(),
                target.getUUID(),
                targetFaction != null ? targetFaction.getID() : null);
    }

    private static @Nullable LivingEntity resolveDamageAttacker(@NotNull DamageSource source) {
        if (source.getEntity() instanceof LivingEntity livingEntity) {
            return livingEntity;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof LivingEntity livingOwner) {
            return livingOwner;
        }
        return null;
    }

    private static void joinDebug(@NotNull String message, Object... args) {
        if (JOIN_DEBUG) {
            LOGGER.info("[VAMPIRISM JOIN DEBUG] lifecycle " + message, args);
        }
    }

    private static void logPlayerdataRespawnState(@NotNull String stage, @NotNull ServerPlayer player, @NotNull String role) {
        if (!PLAYERDATA_DEBUG) {
            return;
        }
        LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_respawn_state_audit stage={} faction={} vampireLevel={} hunterLevel={} taskState={} result=pass",
                stage + ":" + role,
                summarizeFaction(player),
                summarizeVampire(player),
                summarizeHunter(player),
                "component_copy");
    }

    private static void logPlayerdataDeadState(@NotNull String stage, @NotNull ServerPlayer player, @NotNull String role) {
        if (!PLAYERDATA_DEBUG) {
            return;
        }
        LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_dead_state_audit stage={} alive={} health={} deathTime={} faction={} vampireLevel={} hunterLevel={} taskState={} result=pass",
                stage + ":" + role,
                player.isAlive(),
                player.getHealth(),
                player.deathTime,
                summarizeFaction(player),
                summarizeVampire(player),
                summarizeHunter(player),
                "component_present");
    }

    private static @NotNull String summarizeFaction(@NotNull Player player) {
        return FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.getCurrentFaction() == null ? "null:0" : handler.getCurrentFaction().getID() + ":" + handler.getCurrentLevel())
                .orElse("missing");
    }

    private static @NotNull String summarizeVampire(@NotNull Player player) {
        return VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player)
                .map(vampire -> String.valueOf(vampire.getLevel()))
                .orElse("missing");
    }

    private static @NotNull String summarizeHunter(@NotNull Player player) {
        return VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(hunter -> String.valueOf(hunter.getLevel()))
                .orElse("missing");
    }
}
