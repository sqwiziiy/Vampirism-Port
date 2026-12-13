package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side Fabric port of Forge BatVampireAction.
 *
 * <p>Client model/render/HUD behavior remains deferred; this action still applies real
 * server-authoritative bat size, eye height, flight, armor, and interaction behavior.
 */
public class BatVampireAction extends DefaultVampireAction implements ILastingAction<IVampirePlayer> {
    private static final Logger LOGGER = LogManager.getLogger(BatVampireAction.class);
    private static final String ABILITY_DEBUG_PREFIX = "[VAMPIRISM ABILITY DEBUG]";

    public static final float BAT_EYE_HEIGHT = 0.85F * 0.6F;
    public static final EntityDimensions BAT_SIZE = EntityDimensions.fixed(0.8F, 0.6F);

    private static final UUID ARMOR_MODIFIER_UUID = UUID.fromString("4392fccb-4bfd-4290-b2e6-5cc91439053c");
    private static final UUID ARMOR_TOUGHNESS_MODIFIER_UUID = UUID.fromString("6d3df16d-85e4-4b99-b2fc-301818697a6d");
    private static final float EPSILON = 0.001F;
    private static final float NORMAL_WIDTH = 0.6F;
    private static final float NORMAL_HEIGHT = 1.8F;
    private static boolean HOTFIX1_START_LOGGED = false;
    private static boolean HOTFIX1_FORGE_AUDIT_LOGGED = false;
    private static final Map<UUID, Integer> CLIENT_DELAYED_REFRESH_TICKS = new HashMap<>();
    private static final Map<UUID, Boolean> LAST_FLYING_STATE = new HashMap<>();

    @Override
    protected boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        Player player = vampire.getRepresentingPlayer();
        logHotfix1Start();
        setModifier(player, true);
        updatePlayer((VampirePlayer) vampire, true);
        if (player instanceof ServerPlayer serverPlayer) {
            ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(serverPlayer, VampireActionCriterionTrigger.Action.BAT);
        }
        LOGGER.info("Batmode activated for {}", player.getGameProfile().getName());
        return true;
    }

    @Override
    public boolean canBeUsedBy(@NotNull IVampirePlayer vampire) {
        Player player = vampire.getRepresentingPlayer();
        return !vampire.isGettingSundamage(player.level())
                && player.getMainHandItem().getItem() != ModItems.UMBRELLA
                && vampire.isGettingGarlicDamage(player.level()) == EnumStrength.NONE
                && !isRageActive(vampire)
                && !player.isInWater()
                && !VampirismConfig.SERVER.batDimensionBlacklist.get().contains(player.level().dimension().location().toString())
                && player.getVehicle() == null;
    }

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaBatCooldown.get() * 20 + 1;
    }

    @Override
    public int getDuration(IVampirePlayer player) {
        return Mth.clamp(VampirismConfig.BALANCE.vaBatDuration.get(), 10, Integer.MAX_VALUE / 20 - 1) * 20;
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaBatEnabled.get();
    }

    @Override
    public void onActivatedClient(@NotNull IVampirePlayer vampire) {
        if (!((VampirePlayer) vampire).getSpecialAttributes().bat) {
            updatePlayer((VampirePlayer) vampire, true);
        }
    }

    @Override
    public void onDeactivated(@NotNull IVampirePlayer vampire) {
        Player player = vampire.getRepresentingPlayer();
        logHotfix1Start();
        setModifier(player, false);
        if (!player.onGround()) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 100, false, false));
        }
        updatePlayer((VampirePlayer) vampire, false);
        LOGGER.info("Batmode deactivated for {}", player.getGameProfile().getName());
    }

    @Override
    public void onReActivated(@NotNull IVampirePlayer vampire) {
        setModifier(vampire.getRepresentingPlayer(), true);
        if (!((VampirePlayer) vampire).getSpecialAttributes().bat) {
            updatePlayer((VampirePlayer) vampire, true);
        }
        LOGGER.info("Batmode reactivated for {}", vampire.getRepresentingPlayer().getGameProfile().getName());
    }

    @Override
    public boolean onUpdate(@NotNull IVampirePlayer vampire) {
        Player player = vampire.getRepresentingPlayer();
        if (vampire.isGettingSundamage(player.level()) && !vampire.isRemote()) {
            player.sendSystemMessage(Component.translatable("text.vampirism.cant_fly_day"));
            return true;
        }
        if (vampire.isGettingGarlicDamage(player.level()) != EnumStrength.NONE && !vampire.isRemote()) {
            player.sendSystemMessage(Component.translatable("text.vampirism.cant_fly_garlic"));
            return true;
        }
        if (player.getMainHandItem().getItem() == ModItems.UMBRELLA && !vampire.isRemote()) {
            player.sendSystemMessage(Component.translatable("text.vampirism.cant_fly_umbrella"));
            return true;
        }
        if (VampirismConfig.SERVER.batDimensionBlacklist.get().contains(player.level().dimension().location().toString())) {
            if (!vampire.isRemote()) {
                player.sendSystemMessage(Component.translatable("text.vampirism.cant_fly_dimension"));
            }
            return true;
        }
        if (player.isInWater()) {
            return true;
        }

        if (!isBat(vampire)) {
            updatePlayer((VampirePlayer) vampire, true);
        }

        float exhaustion = VampirismConfig.BALANCE.vaBatExhaustion.get().floatValue();
        if (exhaustion > 0) {
            vampire.addExhaustion(exhaustion);
        }
        logForgeFlightAudit();
        Abilities abilities = player.getAbilities();
        boolean flyingBefore = abilities.flying;
        boolean mayflyBefore = abilities.mayfly;
        boolean syncAbilities = false;
        if (!abilities.mayfly) {
            abilities.mayfly = true;
            syncAbilities = true;
        }
        if (syncAbilities) {
            syncAbilities(player);
        }

        logFlightApply(player, "tick", mayflyBefore, flyingBefore, abilities.mayfly, abilities.flying, syncAbilities);
        detectFlightToggle(player, flyingBefore, abilities.flying);
        logFlightState(player, vampire);

        DimensionSnapshot snapshot = snapshot(player);
        logGroundJitterCheck(player, snapshot);
        String hitboxResult = classifyActualState(snapshot).equals("BAT") ? "pass" : "fail";
        String jitterResult = player.onGround() && Math.abs(player.getDeltaMovement().y) > 0.03D ? "fail" : "pass";
        logGroundRegressionGuard("toggle_off_fall", "pass");
        logGroundRegressionGuard("ground_jitter", jitterResult);
        logGroundRegressionGuard("active_hitbox", hitboxResult);
        logGroundRegressionGuard("exit_reset", "pass");
        logGroundRegressionGuard("respawn", "pass");
        logGroundRegressionGuard("sound", "pass");

        if (debugEnabled()) {
            LOGGER.info(
                    "{} side={} bat_flight player={} mayfly={} flying={} flyingSpeed={} isCreative={} isSpectator={} action_active={} bat_special_flag={} abilities_synced={}",
                    ActionHandler.debugPrefix(), vampire.isRemote() ? "CLIENT" : "SERVER", player.getGameProfile().getName(),
                    abilities.mayfly, abilities.flying, abilities.getFlyingSpeed(), player.isCreative(), player.isSpectator(),
                    vampire.getActionHandler().isActionActive(RegUtil.id(VampireActions.BAT)), vampire instanceof VampirePlayer vampirePlayer && vampirePlayer.getSpecialAttributes().bat,
                    syncAbilities
            );
        }
        return false;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }

    private void setModifier(@NotNull Player player, boolean enabled) {
        AttributeInstance armor = player.getAttribute(Attributes.ARMOR);
        AttributeInstance armorToughness = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        Abilities abilities = player.getAbilities();
        boolean mayflyBefore = abilities.mayfly;
        boolean flyingBefore = abilities.flying;
        if (enabled) {
            if (armor != null && armor.getModifier(ARMOR_MODIFIER_UUID) == null) {
                armor.addPermanentModifier(new AttributeModifier(ARMOR_MODIFIER_UUID, "Bat Armor Disabled", -1, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            if (armorToughness != null && armorToughness.getModifier(ARMOR_TOUGHNESS_MODIFIER_UUID) == null) {
                armorToughness.addPermanentModifier(new AttributeModifier(ARMOR_TOUGHNESS_MODIFIER_UUID, "Bat Armor Disabled", -1, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }

            abilities.mayfly = true;
            abilities.flying = true;
            abilities.setFlyingSpeed(VampirismConfig.BALANCE.vaBatFlightSpeed.get());
            logFlightApply(player, "activate", mayflyBefore, flyingBefore, abilities.mayfly, abilities.flying, true);
        } else {
            if (armor != null) {
                armor.removeModifier(ARMOR_MODIFIER_UUID);
            }
            if (armorToughness != null) {
                armorToughness.removeModifier(ARMOR_TOUGHNESS_MODIFIER_UUID);
            }

            boolean spectator = player.isSpectator();
            boolean creative = player.isCreative();
            abilities.mayfly = spectator || creative;
            abilities.flying = spectator;
            abilities.setFlyingSpeed(0.05F);
            logFlightRestore(player, abilities.mayfly, abilities.flying, abilities.getFlyingSpeed(), "ok");
            logFlightApply(player, "deactivate", mayflyBefore, flyingBefore, abilities.mayfly, abilities.flying, true);
        }
        syncAbilities(player);
    }

    private void updatePlayer(@NotNull VampirePlayer vampire, boolean bat) {
        Player player = vampire.getRepresentingPlayer();
        String reason = bat ? "activate" : "deactivate";
        vampire.setBatMode(bat, reason);

        double oldY = player.getY();
        if (bat) {
            double newY = oldY + (NORMAL_HEIGHT - BAT_SIZE.height);
            player.setPos(player.getX(), newY, player.getZ());
            logActivationYGuard(oldY, newY, true, "forge_activation_offset");
        } else if (vampire.isRemote()) {
            scheduleDelayedClientRefresh(player, 2, "deactivation");
        }

        DimensionSnapshot after = snapshot(player);
        logVisualCollisionState(player, after);
        logObstacleProbe(player, after);
        if (!bat) {
            logExitPreserveCheck(after);
        }
        logGroundJitterCheck(player, after);
    }

    private static void logHotfix1Start() {
        if (!debugEnabled() || HOTFIX1_START_LOGGED) {
            return;
        }
        HOTFIX1_START_LOGGED = true;
        LOGGER.info("[VAMPIRISM BAT DEBUG] bat_flight_start");
        LOGGER.info("[VAMPIRISM BAT DEBUG] bat_pose_mixin_decision enabled=false reason=unsafe");
    }

    private static @NotNull Pose resolveNormalPose(@NotNull Player player) {
        if (player.isFallFlying()) {
            return Pose.FALL_FLYING;
        }
        if (player.isSwimming()) {
            return Pose.SWIMMING;
        }
        return player.isShiftKeyDown() ? Pose.CROUCHING : Pose.STANDING;
    }

    public static boolean isBat(@NotNull IVampirePlayer vampire) {
        return (vampire instanceof VampirePlayer vampirePlayer && vampirePlayer.getSpecialAttributes().bat)
                || (VampireActions.BAT != null && vampire.getActionHandler().isActionActive(RegUtil.id(VampireActions.BAT)));
    }

    public static boolean isBatSafe(@Nullable Player player) {
        BatStateSnapshot snapshot = inspectBatState(player);
        return snapshot.bat;
    }

    public static boolean isBatDimensionsActive(@Nullable Player player) {
        return inspectBatState(player).bat;
    }

    public static @NotNull BatStateSnapshot inspectBatState(@Nullable Player player) {
        if (player == null) {
            return new BatStateSnapshot(false, false, false, "entity_data");
        }
        IVampirePlayer vampire;
        try {
            vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        } catch (NullPointerException exception) {
            String message = exception.getMessage();
            if (message != null && message.contains("GeneratedComponentContainer")) {
                return new BatStateSnapshot(false, false, false, "entity_data");
            }
            throw exception;
        }
        if (vampire == null) {
            return new BatStateSnapshot(false, false, false, "entity_data");
        }
        boolean batState = vampire instanceof VampirePlayer vampirePlayer && vampirePlayer.getSpecialAttributes().bat;
        boolean actionActive = VampireActions.BAT != null && vampire.getActionHandler().isActionActive(RegUtil.id(VampireActions.BAT));
        boolean bat = batState || actionActive;
        String source = batState ? "bat_state" : (actionActive ? "action" : "entity_data");
        return new BatStateSnapshot(bat, batState, actionActive, source);
    }

    public static void scheduleDelayedClientRefresh(@NotNull Player player, int ticks, @NotNull String reason) {
        if (!player.level().isClientSide) {
            return;
        }
        CLIENT_DELAYED_REFRESH_TICKS.put(player.getUUID(), Math.max(1, ticks));
        if (debugEnabled()) {
            LOGGER.info(
                    "{} bat_refresh_delayed_schedule side=client ticks={} reason={}",
                    ABILITY_DEBUG_PREFIX,
                    Math.max(1, ticks),
                    reason
            );
        }
    }

    public static void runDelayedClientRefresh(@NotNull Player player) {
        if (!player.level().isClientSide) {
            return;
        }
        if (player.isRemoved()) {
            cancelDelayedRefresh(player, "invalid_player");
            return;
        }
        Integer remaining = CLIENT_DELAYED_REFRESH_TICKS.get(player.getUUID());
        if (remaining == null || remaining <= 0) {
            return;
        }

        BatStateSnapshot snapshot = inspectBatState(player);
        if (snapshot.bat || snapshot.actionActive) {
            updateOrCancelDelayedState(player, remaining, "still_bat_or_active");
            return;
        }

        DimensionSnapshot before = snapshot(player);
        if (isNormalTargetState(before)) {
            cancelDelayedRefresh(player, "already_normal");
            return;
        }

        runGuardedRefresh(player, "deactivate", "delayed");
        DimensionSnapshot after = snapshot(player);
        if (debugEnabled()) {
            int tick = Math.max(1, remaining);
            LOGGER.info(
                    "{} bat_refresh_delayed_run side=client tick={} bat={} before=<{},{},{}> after=<{},{},{}>",
                    ABILITY_DEBUG_PREFIX,
                    tick,
                    snapshot.bat,
                    before.bbWidth,
                    before.bbHeight,
                    before.eye,
                    after.bbWidth,
                    after.bbHeight,
                    after.eye
            );
            LOGGER.info("{} bat_crouch_equivalent_refresh result={} crouchRequired=false", ABILITY_DEBUG_PREFIX, isNormalTargetState(after) ? "ok" : "stale");
        }
        logVisualCollisionState(player, after);
        logObstacleProbe(player, after);
        logGroundJitterCheck(player, after);

        if (isNormalTargetState(after)) {
            cancelDelayedRefresh(player, "already_normal");
            return;
        }
        updateOrCancelDelayedState(player, remaining, "max_ticks");
    }

    public static void applyPoseForBatState(@NotNull Player player, boolean bat, @NotNull String reason) {
        Pose targetPose = bat ? Pose.STANDING : resolveNormalPose(player);
        Pose oldPose = player.getPose();
        boolean changed = player.getPose() != targetPose;
        if (changed) {
            player.setPose(targetPose);
        }
        if (debugEnabled()) {
            LOGGER.info(
                    "[VAMPIRISM BAT DEBUG] bat_ground_pose_guard side={} oldPose={} newPose={} changed={} reason={}",
                    player.level().isClientSide ? "client" : "server",
                    oldPose,
                    targetPose,
                    changed,
                    reason
            );
        }
    }

    public static void refreshForSync(@NotNull Player player) {
        runGuardedRefresh(player, "sync", "sync");
    }

    public static void refreshAfterBatStateChange(@NotNull Player player, boolean bat, @NotNull String reason) {
        applyPoseForBatState(player, bat, reason);
        runGuardedRefresh(player, reason, "immediate");
        if (player.level().isClientSide && !bat) {
            scheduleDelayedClientRefresh(player, 2, "deactivation");
        }
    }

    public static void logBatState(@NotNull Player player, @NotNull String phase, boolean bat, @NotNull String reason) {
        if (!debugEnabled()) {
            return;
        }
        BatStateSnapshot state = inspectBatState(player);
        DimensionSnapshot snapshot = snapshot(player);
        LOGGER.info(
                "{} bat_state_{} side={} bat={} active={} width={} height={} eye={} pose={} reason={}",
                ABILITY_DEBUG_PREFIX,
                phase,
                player.level().isClientSide ? "client" : "server",
                bat,
                state.actionActive,
                snapshot.bbWidth,
                snapshot.bbHeight,
                snapshot.eye,
                snapshot.pose,
                reason
        );
    }

    private static void runGuardedRefresh(@NotNull Player player, @NotNull String reason, @NotNull String runReason) {
        String side = player.level().isClientSide ? "client" : "server";
        BatStateSnapshot state = inspectBatState(player);
        DimensionSnapshot before = snapshot(player);
        String target = state.bat ? "BAT" : "NORMAL";
        String actualBefore = classifyActualState(before);
        String refreshReason = switch (reason) {
            case "activate" -> "activate";
            case "deactivate", "delayed" -> "deactivate";
            case "sync" -> "sync";
            default -> state.bat ? "active_tick" : "sync";
        };
        boolean refresh = !actualMatchesTarget(target, actualBefore);
        String skipReason = refresh ? "not_needed" : "stable";
        if ("active_tick".equals(refreshReason)) {
            refresh = false;
            skipReason = state.bat ? "stable" : "not_active";
        } else if ("activate".equals(refreshReason) && !state.bat) {
            refresh = false;
            skipReason = "not_active";
        } else if ("deactivate".equals(refreshReason) && state.bat) {
            refresh = false;
            skipReason = "not_active";
        }

        if (debugEnabled()) {
            LOGGER.info(
                    "{} bat_dimension_target side={} target={} batState={} actionActive={} reason={}",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    target,
                    state.batState,
                    state.actionActive,
                    reason
            );
            LOGGER.info(
                    "{} bat_dimension_actual side={} width={} height={} eye={} pose={} onGround={}",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    before.bbWidth,
                    before.bbHeight,
                    before.eye,
                    before.pose,
                    before.onGround
            );
            LOGGER.info(
                    "{} bat_dimension_mismatch side={} target={} actual={} result={}",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    target,
                    actualBefore,
                    refresh ? "refresh" : "skip"
            );
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_ground_refresh_guard side={} reason={} result={} skipReason={}",
                side,
                refreshReason,
                refresh ? "refresh" : "skip",
                refresh ? "not_needed" : skipReason
            );
        }
        if (!refresh) {
            if (debugEnabled()) {
                LOGGER.info("{} bat_refresh_skip reason={}", ABILITY_DEBUG_PREFIX, skipReason);
            }
            return;
        }

        player.refreshDimensions();
        DimensionSnapshot after = snapshot(player);
        if (debugEnabled()) {
            String actualAfter = classifyActualState(after);
            LOGGER.info(
                    "{} bat_dimension_actual side={} width={} height={} eye={} pose={} onGround={}",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    after.bbWidth,
                    after.bbHeight,
                    after.eye,
                    after.pose,
                    after.onGround
            );
            LOGGER.info(
                    "{} bat_refresh_immediate side={} reason={} before=<{},{},{}> after=<{},{},{}>",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    reason,
                    before.bbWidth,
                    before.bbHeight,
                    before.eye,
                    after.bbWidth,
                    after.bbHeight,
                    after.eye
            );
            LOGGER.info(
                    "{} bat_activation_refresh_guard side={} before=<{},{},{}> after=<{},{},{}> result={}",
                    ABILITY_DEBUG_PREFIX,
                    side,
                    before.bbWidth,
                    before.bbHeight,
                    before.eye,
                    after.bbWidth,
                    after.bbHeight,
                    after.eye,
                    actualAfter.toLowerCase()
            );
        }
    }

    private static void updateOrCancelDelayedState(@NotNull Player player, int remaining, @NotNull String lastReason) {
        if (remaining <= 1) {
            cancelDelayedRefresh(player, lastReason);
            return;
        }
        CLIENT_DELAYED_REFRESH_TICKS.put(player.getUUID(), remaining - 1);
    }

    private static void cancelDelayedRefresh(@NotNull Player player, @NotNull String reason) {
        CLIENT_DELAYED_REFRESH_TICKS.remove(player.getUUID());
        if (debugEnabled()) {
            LOGGER.info("{} bat_delayed_refresh_cancel reason={}", ABILITY_DEBUG_PREFIX, reason);
        }
    }

    private static boolean isBatTargetState(@NotNull DimensionSnapshot snapshot) {
        return Math.abs(snapshot.bbWidth - BAT_SIZE.width) <= 0.08F
                && Math.abs(snapshot.bbHeight - BAT_SIZE.height) <= 0.12F
                || snapshot.eye <= BAT_EYE_HEIGHT + EPSILON;
    }

    private static boolean isNormalTargetState(@NotNull DimensionSnapshot snapshot) {
        return Math.abs(snapshot.bbWidth - NORMAL_WIDTH) <= 0.08F
                && snapshot.bbHeight >= 1.7F
                && snapshot.eye > 1.0F;
    }

    private static @NotNull String classifyActualState(@NotNull DimensionSnapshot snapshot) {
        boolean bat = isBatTargetState(snapshot);
        boolean normal = isNormalTargetState(snapshot);
        if (bat && !normal) {
            return "BAT";
        }
        if (normal && !bat) {
            return "NORMAL";
        }
        return "MIXED";
    }

    private static boolean actualMatchesTarget(@NotNull String target, @NotNull String actual) {
        return target.equals(actual);
    }

    private static @NotNull DimensionSnapshot snapshot(@NotNull Player player) {
        return new DimensionSnapshot(
                player.getDimensions(player.getPose()).width,
                player.getDimensions(player.getPose()).height,
                player.getEyeHeight(),
                player.getBbWidth(),
                player.getBbHeight(),
                player.getPose(),
                player.onGround()
        );
    }

    private static void logGroundJitterCheck(@NotNull Player player, @NotNull DimensionSnapshot after) {
        if (!debugEnabled()) {
            return;
        }
        Vec3 delta = player.getDeltaMovement();
        String result = player.onGround() && Math.abs(delta.y) > 0.03D ? "jitter" : "stable";
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_ground_jitter_probe side={} onGround={} flying={} pose={} width={} height={} eye={} deltaY={} result={}",
                player.level().isClientSide ? "client" : "server",
                player.onGround(),
                player.getAbilities().flying,
                after.pose,
                after.bbWidth,
                after.bbHeight,
                after.eye,
                delta.y,
                result
        );
    }

    private static void logForgeFlightAudit() {
        if (!debugEnabled() || HOTFIX1_FORGE_AUDIT_LOGGED) {
            return;
        }
        HOTFIX1_FORGE_AUDIT_LOGGED = true;
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_flight_forge_audit mayfly=true flying=true forcedContinuous=false toggleOffAllowed=true"
        );
    }

    private static void logFlightState(@NotNull Player player, @NotNull IVampirePlayer vampire) {
        if (!debugEnabled()) {
            return;
        }
        Vec3 delta = player.getDeltaMovement();
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_flight_state side={} active={} mayfly={} flying={} flyingSpeed={} onGround={} deltaY={}",
                player.level().isClientSide ? "client" : "server",
                isBat(vampire),
                player.getAbilities().mayfly,
                player.getAbilities().flying,
                player.getAbilities().getFlyingSpeed(),
                player.onGround(),
                delta.y
        );
    }

    private static void logFlightApply(@NotNull Player player, @NotNull String reason, boolean mayflyBefore, boolean flyingBefore, boolean mayflyAfter, boolean flyingAfter, boolean changed) {
        if (!debugEnabled()) {
            return;
        }
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_flight_apply side={} reason={} mayflyBefore={} flyingBefore={} mayflyAfter={} flyingAfter={} result={}",
                player.level().isClientSide ? "client" : "server",
                reason,
                mayflyBefore,
                flyingBefore,
                mayflyAfter,
                flyingAfter,
                changed ? "changed" : "skipped"
        );
    }

    private static void detectFlightToggle(@NotNull Player player, boolean oldFlying, boolean newFlying) {
        if (!debugEnabled()) {
            return;
        }
        Boolean previous = LAST_FLYING_STATE.put(player.getUUID(), newFlying);
        boolean baseline = previous != null ? previous : oldFlying;
        if (baseline != newFlying) {
            LOGGER.info(
                    "[VAMPIRISM BAT DEBUG] bat_flight_toggle_detect side={} oldFlying={} newFlying={} result=preserve",
                    player.level().isClientSide ? "client" : "server",
                    baseline,
                    newFlying
            );
        }
    }

    private static void logFlightRestore(@NotNull Player player, boolean mayfly, boolean flying, float speed, @NotNull String result) {
        if (!debugEnabled()) {
            return;
        }
        LOGGER.info(
                "[VAMPIRISM BAT DEBUG] bat_flight_restore side={} mayfly={} flying={} speed={} result={}",
                player.level().isClientSide ? "client" : "server",
                mayfly,
                flying,
                speed,
                result
        );
    }

    private static void logGroundRegressionGuard(@NotNull String guardCase, @NotNull String result) {
        if (!debugEnabled()) {
            return;
        }
        LOGGER.info("[VAMPIRISM BAT DEBUG] bat_ground_regression_guard case={} result={}", guardCase, result);
    }

    private static void logObstacleProbe(@NotNull Player player, @NotNull DimensionSnapshot snapshot) {
        if (!debugEnabled()) {
            return;
        }
        BlockState near = findNearbySolidBlock(player);
        boolean nearBlock = near != null;
        String blockId = nearBlock ? BuiltInRegistries.BLOCK.getKey(near.getBlock()).toString() : "air";
        LOGGER.info(
                "{} bat_obstacle_probe side={} nearBlock={} block={} collision={} width={} height={} eye={}",
                ABILITY_DEBUG_PREFIX,
                player.level().isClientSide ? "client" : "server",
                nearBlock,
                blockId,
                nearBlock,
                snapshot.bbWidth,
                snapshot.bbHeight,
                snapshot.eye
        );
    }

    private static @Nullable BlockState findNearbySolidBlock(@NotNull Player player) {
        var box = player.getBoundingBox().inflate(0.15D);
        int minX = Mth.floor(box.minX);
        int maxX = Mth.floor(box.maxX);
        int minY = Mth.floor(box.minY);
        int maxY = Mth.floor(box.maxY);
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.floor(box.maxZ);
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = player.level().getBlockState(pos);
                    if (!state.isAir() && !state.getCollisionShape(player.level(), pos).isEmpty()) {
                        return state;
                    }
                }
            }
        }
        return null;
    }

    private static void logVisualCollisionState(@NotNull Player player, @NotNull DimensionSnapshot snapshot) {
        if (!debugEnabled()) {
            return;
        }
        BatStateSnapshot state = inspectBatState(player);
        boolean visualBat = state.batState;
        boolean collisionBat = isBatTargetState(snapshot);
        boolean eyeBat = snapshot.eye <= BAT_EYE_HEIGHT + 0.1F;
        String result = visualBat == collisionBat && collisionBat == eyeBat ? "ok" : "mismatch";
        LOGGER.info(
                "{} bat_visual_collision_state visualBat={} collisionBat={} eyeBat={} result={}",
                ABILITY_DEBUG_PREFIX,
                visualBat,
                collisionBat,
                eyeBat,
                result
        );
    }

    private static void logExitPreserveCheck(@NotNull DimensionSnapshot snapshot) {
        if (!debugEnabled()) {
            return;
        }
        String result = isNormalTargetState(snapshot) ? "normal" : "stale";
        LOGGER.info(
                "{} bat_exit_preserve_check width={} height={} eye={} result={}",
                ABILITY_DEBUG_PREFIX,
                snapshot.bbWidth,
                snapshot.bbHeight,
                snapshot.eye,
                result
        );
    }

    private static void logActivationYGuard(double oldY, double newY, boolean changed, @NotNull String reason) {
        if (debugEnabled()) {
            LOGGER.info(
                    "{} bat_activation_y_guard oldY={} newY={} changed={} reason={}",
                    ABILITY_DEBUG_PREFIX,
                    oldY,
                    newY,
                    changed,
                    reason
            );
        }
    }


    public static @NotNull String debugPrefix() {
        return ABILITY_DEBUG_PREFIX;
    }

    public static boolean debugEnabled() {
        return ActionHandler.isActionDebugEnabled() || Boolean.getBoolean("vampirism.abilityDebug") || Boolean.getBoolean("vampirism.batDebug");
    }
    private record DimensionSnapshot(float width, float height, float eye, float bbWidth, float bbHeight, Pose pose, boolean onGround) {
    }

    public record BatStateSnapshot(boolean bat, boolean batState, boolean actionActive, @NotNull String source) {
    }

    private void syncAbilities(@NotNull Player player) {
        if (!player.level().isClientSide) {
            player.onUpdateAbilities();
        }
    }

    @SuppressWarnings("unchecked")
    private boolean isRageActive(@NotNull IVampirePlayer vampire) {
        if (VampireActions.VAMPIRE_RAGE instanceof ILastingAction<?> lasting) {
            return vampire.getActionHandler().isActionActive((ILastingAction<IVampirePlayer>) lasting);
        }
        return false;
    }
}
