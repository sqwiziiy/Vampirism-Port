package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.lib.VampLib;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.IBiteableEntity;
import de.teamlapen.vampirism.api.entity.ISundamageRegistry;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillHandler;
import de.teamlapen.vampirism.api.entity.player.task.ITaskManager;
import de.teamlapen.vampirism.api.entity.player.vampire.*;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.player.LevelAttributeModifier;
import de.teamlapen.vampirism.entity.player.TaskManager;
import de.teamlapen.vampirism.entity.player.PlayerComponentSyncPayload;
import de.teamlapen.vampirism.entity.minion.MinionStatsPolicy;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import de.teamlapen.vampirism.items.UmbrellaItem;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import de.teamlapen.vampirism.items.StakeItem;
import de.teamlapen.vampirism.entity.CrossbowArrowEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.actions.BatVampireAction;
import de.teamlapen.vampirism.util.RegUtil;
import de.teamlapen.vampirism.fluids.BloodHelper;
import de.teamlapen.vampirism.items.VampirismHunterArmorItem;
import de.teamlapen.vampirism.network.ClientboundBiteParticlePacket;
import de.teamlapen.vampirism.particle.FlyingBloodEntityParticleOptions;
import de.teamlapen.vampirism.util.DamageHandler;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.world.ModDamageSources;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.lib.lib.entity.IPlayerEventListener;
import de.teamlapen.lib.util.ISoundReference;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.entity.player.tasks.UnavailableTaskManager;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import java.util.Collections;

/**
 * CCA component for vampire player data. Attached to all players.
 *
 * Replaces Forge capability VAMPIRE_PLAYER / REFERENCE.VAMPIRE_PLAYER_KEY.
 *
 * NBT keys (same as Forge):
 *   Visual:  "eye_type", "fang_type", "glowing_eyes"
 *   Bite:    "bite_particle", "feed_victim"
 *   DBNO:    "dbno", "dbno_msg", "wasDBNO"
 *   Blood:   "bloodLevel", "bloodTimer", "bloodSaturation", "bloodExhaustion", "maxBlood"
 *   Vision:  "vision" (compound) — TODO Phase 6+
 *
 * Remaining stubs (later gameplay phases): Vision and selected natural-armor parity details.
 */
public class VampirePlayer implements IVampirePlayer, AutoSyncedComponent, IPlayerEventListener {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean BLOOD_DEBUG = Boolean.getBoolean("vampirism.bloodDebug");
    private static boolean BLOOD_HOTFIX_START_LOGGED = false;
    private static boolean PLAYERDATA_HOTFIX3_START_LOGGED = false;
    private static final boolean SOUND_DEBUG = Boolean.getBoolean("vampirism.soundDebug");
    private static final UUID LEVEL_DAMAGE_UUID = UUID.fromString("9314d3f4-f73f-458f-86ae-139f5714cee7");
    private static final UUID NATURAL_ARMOR_UUID = UUID.fromString("17dcf6d2-30ac-4730-b16a-528353d0abe5");
    private static final Set<UUID> ARMOR_ITEM_MODIFIER_UUIDS = Set.of(
            UUID.fromString("2AD3F246-FEE1-4E67-B886-69FD380BB150"),
            UUID.fromString("9F3D476D-C118-4544-8365-64846904B48E"),
            UUID.fromString("D8499B04-0E66-4726-AB29-64469D734E0D"),
            UUID.fromString("845DB27C-C624-495F-8C9F-6020A9A58B6B")
    );

    /** Convenience accessor — returns Optional of the VampirePlayer for the given player, or empty. */
    public static java.util.Optional<VampirePlayer> getOpt(@NotNull Player player) {
        return java.util.Optional.ofNullable(VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player))
                .filter(v -> v instanceof VampirePlayer)
                .map(v -> (VampirePlayer) v);
    }

    // NBT keys — must match Forge exactly for save compatibility
    private static final String KEY_EYE    = "eye_type";
    private static final String KEY_FANGS  = "fang_type";
    private static final String KEY_GLOW   = "glowing_eyes";
    private static final String KEY_DBNO   = "dbno";
    private static final String KEY_DBNO_MSG = "dbno_msg";
    private static final String KEY_WAS_DBNO = "wasDBNO";
    private static final String KEY_VISION = "vision";
    private static final String KEY_BAT = "bat";
    private static final String KEY_INVISIBLE = "invisible";
    private static final String KEY_DISGUISED = "disguised";
    private static final String KEY_TICKS_IN_SUN = "ticks_in_sun";

    private final Player player;
    private boolean forceNaturalArmorUpdate;
    private boolean armorRegenerationPendingAfterDeath;
    private double lastNaturalArmorItemValue = Double.NaN;
    private double lastNaturalArmorToughnessItemValue = Double.NaN;

    /** Blood subsystem — handles levels, exhaustion, regeneration, NBT. */
    final BloodStats bloodStats;
    private final ActionHandler<IVampirePlayer> actionHandler;
    private final SkillHandler<IVampirePlayer> skillHandler;
    /**
     * {@code @NotNull} on server, otherwise {@code @Nullable}
     */
    private final @Nullable TaskManager taskManager;
    private final VisionStatus vision = new VisionStatus();
    private static final int REFRESH_SUNDAMAGE_TICKS = 8;
    private static final int REFRESH_GARLIC_TICKS = 40;
    
    /** Special attributes activated by skills/actions */
    private final VampirePlayerSpecialAttributes specialAttributes = new VampirePlayerSpecialAttributes();

    // Visual (persisted)
    private int eyeType = 0;
    private int fangType = 0;
    private boolean glowingEyes = false;

    // DBNO (persisted) — -1 = alive, >=0 = counting down to resurrection
    private int dbnoTimer = -1;
    private boolean wasDBNO = false;
    private @Nullable Component dbnoMessage;
    private boolean forcingDbnoDeath;
    private long dbnoOwnerSyncSequence;
    private final DbnoResurrectionReadiness dbnoResurrectionReadiness = new DbnoResurrectionReadiness();

    // Bite/feed state (runtime, NOT persisted — cleared on endFeeding)
    private static final int FEED_TIMER = 20;
    /** Forge 1.20.1 uses BLOCK_REACH's 4.5 default plus one block in both feeding checks. */
    private static final double MAX_FEEDING_DISTANCE = 5.5D;
    private static final String KEY_FEED_VICTIM_ID = "feed_victim";
    /** Entity ID of the victim being fed on, or -1 if not feeding. */
    private int feed_victim = -1;
    /** Bite type for the current victim. */
    private @Nullable BITE_TYPE feed_victim_bite_type = null;
    /** Tick counter tracking progress toward next blood drain tick. */
    private int feedBiteTickCounter = 0;
    private @Nullable ISoundReference feedingSoundReference = null;

    // Sun/garlic damage caches (runtime, NOT persisted)
    private boolean sundamageCache = false;
    private @NotNull EnumStrength garlicCache = EnumStrength.NONE;
    private int ticksInSun = 0;

    public VampirePlayer(Player player) {
        this.player = player;
        this.bloodStats = new BloodStats(player);
        this.actionHandler = new ActionHandler<>(this);
        this.skillHandler = new SkillHandler<>(this, VReference.VAMPIRE_FACTION);
        // Only create TaskManager on server side
        if (player instanceof ServerPlayer) {
            this.taskManager = new TaskManager((ServerPlayer) player, this, VReference.VAMPIRE_FACTION);
        } else {
            this.taskManager = null;
        }
    }
    
    /**
     * Gets special attributes that can be activated by skills or actions.
     */
    @NotNull
    public VampirePlayerSpecialAttributes getSpecialAttributes() {
        return specialAttributes;
    }

    /**
     * Authoritative bat visual/collision state transition.
     *
     * <p>The bat flag must be visible before refreshing dimensions because the
     * Fabric mixins read this field when deciding player size and eye height.
     */
    public void setBatMode(boolean bat, @NotNull String reason) {
        BatVampireAction.logBatState(player, "before", specialAttributes.bat, reason);
        specialAttributes.bat = bat;
        BatVampireAction.refreshAfterBatStateChange(player, bat, reason);
        BatVampireAction.logBatState(player, "after", specialAttributes.bat, reason);
    }

    // ─── IFactionEntity ──────────────────────────────────────────────────────────

    @Override public boolean canLeaveFaction() { return true; }
    @Override public @Nullable IFaction<?> getDisguisedAs() { return isDisguised() ? specialAttributes.disguisedAs : getFaction(); }
    @Override public @NotNull IPlayableFaction<IVampirePlayer> getFaction() { return VReference.VAMPIRE_FACTION; }

    @Override
    public int getLevel() {
        return VampirismAPI.getFactionPlayerHandler(player)
                .map(h -> h.getCurrentLevel(VReference.VAMPIRE_FACTION))
                .orElse(0);
    }

    @Override public int getMaxLevel() { return VReference.VAMPIRE_FACTION.getHighestReachableLevel(); }

    @Override
    public Predicate<LivingEntity> getNonFriendlySelector(boolean otherFactionPlayers, boolean ignoreDisguise) {
        if (otherFactionPlayers) return e -> true;
        return VampirismAPI.factionRegistry() != null
                ? VampirismAPI.factionRegistry().getPredicate(getFaction(), ignoreDisguise)
                : e -> true;
    }

    @Override public @NotNull Player getRepresentingPlayer() { return player; }
    @Override public @NotNull LivingEntity getRepresentingEntity() { return player; }
    @Override
    public @NotNull ITaskManager getTaskManager() {
        if (taskManager == null) {
            // Client side fallback
            return new UnavailableTaskManager(player, "vampire");
        }
        return taskManager;
    }
    @Override public boolean isDisguised() { return specialAttributes.disguised; }
    @Override public boolean isRemote() { return player.level().isClientSide(); }

    public void setDisguiseActive(boolean active) {
        specialAttributes.disguised = active;
        specialAttributes.disguisedAs = null;
        if (!player.level().isClientSide()) {
            skillHandler.refreshDisguisePassiveModifiers();
            applyLevelModifiersA(getLevel());
            updateNaturalArmor(getLevel());
        }
    }

    public static boolean isDisguisePassiveAttributeSuppressed(Player player, Attribute attribute) {
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (vampire == null || !vampire.isDisguised()) return false;
        return attribute == Attributes.MOVEMENT_SPEED && VampirismConfig.BALANCE.vaDisguiseSuppressMovementSpeed.get()
                || attribute == Attributes.ATTACK_DAMAGE && VampirismConfig.BALANCE.vaDisguiseSuppressAttackDamage.get()
                || attribute == Attributes.ATTACK_SPEED && VampirismConfig.BALANCE.vaDisguiseSuppressAttackSpeed.get()
                || (attribute == Attributes.ARMOR || attribute == Attributes.ARMOR_TOUGHNESS)
                && VampirismConfig.BALANCE.vaDisguiseSuppressNaturalArmor.get();
    }

    @Override
    public void onLevelChanged(int newLevel, int oldLevel) {
        if (!isRemote()) {
            if (newLevel > 0) {
                // [64Y-hotfix2] Validate taskManager state when entering a faction.
                // This catches cases where taskManager was not reinitialized after cleansing + respawn + command.
                if (taskManager != null && oldLevel == 0) {
                    int activeTaskCount = taskManager.getActiveTaskCount();
                    if (Boolean.getBoolean("vampirism.playerDataDebug")) {
                        LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] playerdata_command_vampire_guard stage=onLevelChanged_entering_faction oldLevel={} newLevel={} taskManager_count={} player={} result=pass",
                                oldLevel, newLevel, activeTaskCount, player.getGameProfile().getName());
                    }
                }
                
                int pointsToAdd = de.teamlapen.vampirism.entity.player.FactionProgressionPointPolicy.calculateSkillPointDelta(
                        oldLevel, newLevel, VampirismConfig.BALANCE.skillPointsPerLevel.get());
                
                if (pointsToAdd != 0) {
                    skillHandler.addSkillPoints(pointsToAdd);
                }
                skillHandler.enableRootSkills();
                if (VampireActions.INFECT != null) {
                    actionHandler.unlockActions(Collections.singletonList(VampireActions.INFECT));
                }
                hotfix3Debug("playerdata_fresh_vampire_audit stage={} faction={} level={} vampireLevel={} activeEffects={} taskWrapper={}",
                        "after_command",
                        getFaction().getID(),
                        newLevel,
                        getLevel(),
                        summarizeActiveEffects(),
                        taskManager != null ? taskManager.getActiveTaskCount() : 0);
            } else {
                resetAfterLeavingFaction();
            }
            // Adjust blood capacity to match level — mirrors Forge VampirePlayer.onLevelChanged
            if      (newLevel > 13) bloodStats.setMaxBlood(40);
            else if (newLevel > 9)  bloodStats.setMaxBlood(34);
            else if (newLevel > 6)  bloodStats.setMaxBlood(30);
            else if (newLevel > 3)  bloodStats.setMaxBlood(26);
            else if (newLevel > 0)  bloodStats.setMaxBlood(20);
            else                    bloodStats.setMaxBlood(20);
            AttributeInstance sundamage = player.getAttribute(ModAttributes.SUNDAMAGE);
            if (sundamage != null) {
                sundamage.setBaseValue(newLevel > 0 ? VampirismConfig.BALANCE.vpSundamage.get() : 0);
            }
            AttributeInstance bloodExhaustion = player.getAttribute(ModAttributes.BLOOD_EXHAUSTION);
            if (bloodExhaustion != null) {
                bloodExhaustion.setBaseValue(newLevel > 0
                        ? VampirismConfig.BALANCE.vpBloodExhaustionFactor.get()
                        : 0.0D);
            }
            AttributeInstance neonatalDuration = player.getAttribute(ModAttributes.NEONATAL_DURATION);
            if (neonatalDuration != null) {
                neonatalDuration.setBaseValue(newLevel > 0
                        ? VampirismConfig.BALANCE.vpNeonatalDuration.get() * 20.0D
                        : 0.0D);
            }
            AttributeInstance dbnoDuration = player.getAttribute(ModAttributes.DBNO_DURATION);
            if (dbnoDuration != null) {
                dbnoDuration.setBaseValue(newLevel > 0
                        ? VampirismConfig.SERVER.vpDbnoDurationSeconds.get() * 20.0D
                        : 0.0D);
            }
            
            // Apply level-based attribute modifiers (Phase 13A7a)
            applyLevelModifiersA(newLevel);
            updateNaturalArmor(newLevel);
            if (newLevel <= 0 && player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
            
            // Same-faction progression is owner-private; leaving vampire state is public.
            if (newLevel <= 0) {
                syncToClients();
            } else {
                syncOwnerState();
            }
        }
    }

    private void resetAfterLeavingFaction() {
        if (VampireActions.INFECT != null) {
            actionHandler.relockActions(Collections.singletonList(VampireActions.INFECT));
        }
        endFeeding(false);
        vision.deactivate();
        skillHandler.reset();
        actionHandler.resetTimers();
        ticksInSun = 0;
        sundamageCache = false;
        garlicCache = EnumStrength.NONE;
        bloodStats.setBloodLevel(20);
        specialAttributes.disguised = false;
        specialAttributes.disguisedAs = null;
        setBatMode(false, "faction_reset");
        specialAttributes.blood_vision = false;
        specialAttributes.half_invulnerable = false;
        specialAttributes.waterResistance = false;
        specialAttributes.advanced_biter = false;
        specialAttributes.blood_vision_garlic = false;
        specialAttributes.invisible = false;
        specialAttributes.setJumpBoost(0);
        player.removeEffect(ModEffects.SUNSCREEN.get());
        player.removeEffect(ModEffects.NO_BLOOD.get());
        player.removeEffect(MobEffects.NIGHT_VISION);
    }

    @Override public @NotNull ISkillHandler<IVampirePlayer> getSkillHandler() { return skillHandler; }
    @Override public @NotNull IActionHandler<IVampirePlayer> getActionHandler() { return actionHandler; }

    // ─── IVampire ───────────────────────────────────────────────────────────────

    @Override
    public boolean doesResistGarlic(EnumStrength strength) {
        return false; // Phase 6+: skill-based
    }

    /**
     * Real behavior: vampire wants blood when blood < max.
     * Forge: return getLevel() > 0 && bloodStats.needsBlood()
     */
    @Override
    public boolean wantsBlood() {
        return getLevel() > 0 && bloodStats.needsBlood();
    }

    /**
     * Real behavior: garlic strength at player's chunk.
     * Forge: VampirismWorld.getStrengthAtChunk(new ChunkPos(player.blockPosition()))
     */
    @Override
    public @NotNull EnumStrength isGettingGarlicDamage(LevelAccessor iWorld, boolean forceRefresh) {
        if (forceRefresh) {
            garlicCache = iWorld instanceof Level level
                    ? VampirismAPI.getVampirismWorld(level)
                            .map(vw -> vw.getStrengthAtChunk(new ChunkPos(player.blockPosition())))
                            .orElse(EnumStrength.NONE)
                    : EnumStrength.NONE;
        }
        return garlicCache;
    }

    /**
     * Real behavior: sun exposure check with caching.
     * Ported from Forge Helper.gettingSundamge().
     */
    @Override
    public boolean isGettingSundamage(LevelAccessor iWorld, boolean forceRefresh) {
        boolean heldUmbrella = UmbrellaItem.isHoldingUmbrella(player);
        if (Boolean.getBoolean("vampirism.sundamageDebug")) {
            LOGGER.info("[VAMPIRISM SUN DAMAGE DEBUG] path_audit method=isGettingSundamage forceRefresh={} heldUmbrella={} cacheBefore={}",
                    forceRefresh, heldUmbrella, sundamageCache);
        }
        if (heldUmbrella) {
            sundamageCache = false;
            if (Boolean.getBoolean("vampirism.sundamageDebug")) {
                LOGGER.info("[VAMPIRISM SUN DAMAGE DEBUG] sundamage_blocked reason=umbrella path=direct_isGettingSundamage");
            }
            return false;
        }
        if (forceRefresh) {
            sundamageCache = computeSundamage(iWorld);
        }
        return sundamageCache;
    }

    /** Forge always returns false — no mechanic ignores sun by default. */
    @Override
    public boolean isIgnoringSundamage() { return false; }

    /**
     * Real behavior: drain blood. Triggers CCA sync.
     * Forge: bloodStats.removeBlood(amt, allowPartial)
     */
    @Override
    public boolean useBlood(int amt, boolean allowPartial) {
        boolean ok = bloodStats.removeBlood(amt, allowPartial);
        if (ok && !isRemote()) syncOwnerState();
        return ok;
    }

    // ─── IBiteableEntity ────────────────────────────────────────────────────────

    /** Players can be bitten unless creative/spectator. */
    @Override
    public boolean canBeBitten(IVampire biter) {
        return !player.isCreative() && !player.isSpectator();
    }

    @Override
    public boolean canBeInfected(IVampire biter) {
        return !player.hasEffect(ModEffects.SANGUINARE.get())
                && Helper.canMobBiteInfectPlayer(biter, player)
                && Helper.canBecomeVampire(player);
    }

    @Override
    public boolean tryInfect(IVampire biter) {
        if (isRemote() || !canBeInfected(biter)) {
            return false;
        }
        SanguinareEffect.addRandom(player, true);
        return true;
    }

    /**
     * Real behavior: drain food (non-vampire) or blood (vampire) when bitten.
     * Forge: if level==0 drain food; else drain bloodStats proportionally.
     * IVampirePlayer biter takes 20%, non-player vampire takes 8%.
     */
    @Override
    public int onBite(IVampire biter) {
        float perc = biter instanceof IVampirePlayer ? 0.2F : 0.08F;
        if (getLevel() == 0) {
            int amt = player.getFoodData().getFoodLevel();
            int sucked = (int) Math.ceil(amt * perc);
            player.getFoodData().setFoodLevel(amt - sucked);
            player.causeFoodExhaustion(1000F);
            return sucked;
        }
        int amt = bloodStats.getBloodLevel();
        int sucked = (int) Math.ceil(amt * perc);
        bloodStats.removeBlood(sucked, true);
        if (!isRemote()) {
            syncOwnerState();
            syncBloodToBiter(biter);
        }
        return sucked;
    }

    @Override
    public float getBloodSaturation() {
        return VampirismConfig.BALANCE.vpPlayerBloodSaturation.get().floatValue();
    }

    // ─── IVampirePlayer specific ─────────────────────────────────────────────────

    /**
     * Real behavior: classify the bite target.
     * Ported from Forge VampirePlayer.determineBiteType().
     * - IBiteableEntity.canBeBitten() → SUCK_BLOOD
     * - PathfinderMob + ExtendedCreature → SUCK_BLOOD_CREATURE or HUNTER_CREATURE
     * - Player → SUCK_BLOOD_PLAYER or NONE (with hunter armor protection check)
     * - else → NONE
     *
     * Hunter armor protection: Players wearing VampirismHunterArmorItem on chest slot
     * are protected from vampire bites (Forge line 352-353).
     */
    @Override
    public BITE_TYPE determineBiteType(LivingEntity entity) {
        if (player instanceof ServerPlayer serverPlayer && !FeedingPermissions.canFeed(serverPlayer)) {
            return BITE_TYPE.NONE;
        }
        if (specialAttributes.bat) {
            return BITE_TYPE.NONE;
        }
        if (entity instanceof IBiteableEntity biteable && biteable.canBeBitten(this)) {
            return BITE_TYPE.SUCK_BLOOD;
        }
        if (entity instanceof PathfinderMob mob && entity.isAlive()) {
            IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(mob);
            if (creature != null && creature.canBeBitten(this)) {
                return creature.hasPoisonousBlood() ? BITE_TYPE.HUNTER_CREATURE : BITE_TYPE.SUCK_BLOOD_CREATURE;
            }
        } else if (entity instanceof Player target) {
            if (target.getAbilities().instabuild) return BITE_TYPE.NONE;
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null
                    && !serverPlayer.getServer().isPvpAllowed()) return BITE_TYPE.NONE;
            
            // Check line of sight and bite permission
            if (!UtilLib.canReallySee(entity, player, false)) {
                boolean canBite = VampirismAPI.getVampirePlayer(target)
                        .map(v -> v.canBeBitten(this))
                        .orElse(false);
                
                // Check if target is wearing hunter armor on chest (protection from vampire bites)
                if (canBite
                        && (!(player instanceof ServerPlayer serverPlayer)
                        || FeedingPermissions.canFeedPlayer(serverPlayer))
                        && !(target.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof VampirismHunterArmorItem)) {
                    return BITE_TYPE.SUCK_BLOOD_PLAYER;
                }
            }
            return BITE_TYPE.NONE;
        }
        return BITE_TYPE.NONE;
    }

    @Override public void activateVision(@Nullable IVampireVision vision) { this.vision.activate(vision); }
    @Override public void addExhaustion(float exhaustion) { bloodStats.addExhaustion(exhaustion); }
    @Override
    public float calculateFireDamage(float amount) {
        float protectionMod = 1F;
        MobEffectInstance protection = player.getEffect(ModEffects.FIRE_PROTECTION.get());
        if (protection != null) {
            int amplifier = protection.getAmplifier();
            protectionMod = amplifier >= 5 ? 0 : 1F / (2F + amplifier);
        }
        return amount * protectionMod * (float) LevelAttributeModifier.calculateModifierValue(
                getLevel(), getMaxLevel(), VampirismConfig.SERVER.vpFireVulnerabilityMod.get(), 0.5);
    }
    @Override public @NotNull IBloodStats getBloodStats() { return bloodStats; }
    @Override public @Nullable IVampireVision getActiveVision() { return this.vision.getActiveVision(); }
    @Override public int getBloodLevel() { return bloodStats.getBloodLevel(); }

    @Override
    public float getBloodLevelRelative() {
        if (getLevel() == 0) return player.getFoodData().getFoodLevel() / 20f;
        return bloodStats.getBloodLevel() / (float) bloodStats.getMaxBlood();
    }

    @Override public int getTicksInSun() { return ticksInSun; }
    @Override public boolean isAdvancedBiter() { return getSpecialAttributes().advanced_biter; }
    @Override public boolean isAutoFillEnabled() { return false; /* Phase 6+: config */ }
    @Override public boolean isDBNO() { return dbnoTimer >= 0; }
    @Override
    public boolean onDeadlyHit(DamageSource source) {
        if (isRemote() || forcingDbnoDeath || isDBNO()
                || !DbnoDamagePolicy.shouldEnterDbno(getLevel(), player.hasEffect(ModEffects.NEONATAL.get()), canKillVampires(source))) {
            return false;
        }

        if (player.isPassenger()) {
            player.stopRiding();
        }
        setDbnoTimer(DbnoDamagePolicy.initialTimer(getDbnoDuration(), 0));
        player.setHealth(0.5F);
        setDownedPose(true);
        player.refreshDimensions();
        resetNearbyTargetingMobs();
        if (player.level().getGameRules().getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) {
            dbnoMessage = player.getCombatTracker().getDeathMessage();
        } else {
            dbnoMessage = null;
        }
        syncToClients();
        return true;
    }

    public int getDbnoTimer() {
        return dbnoTimer;
    }

    /** Client UI readiness comes only from a sequenced owner snapshot, never the predicted timer. */
    public boolean isDbnoResurrectionReady() {
        return isRemote() && dbnoResurrectionReadiness.isReady();
    }

    /** Whether the last authoritative owner snapshot permits one unsent revive request. */
    public boolean canRequestDbnoResurrection() {
        return isRemote() && dbnoResurrectionReadiness.canRequest();
    }

    /** Marks one user-initiated request after checking the last authoritative owner snapshot. */
    public boolean requestDbnoResurrection() {
        return isRemote() && dbnoResurrectionReadiness.tryMarkRequestPending();
    }

    /** Clears transient presentation state when the local player dies or disconnects. */
    public void clearClientDbnoState() {
        if (isRemote()) {
            dbnoResurrectionReadiness.clearForDeath();
        }
    }

    public int getDbnoDuration() {
        AttributeInstance duration = player.getAttribute(ModAttributes.DBNO_DURATION);
        return duration == null ? 0 : (int) duration.getValue();
    }

    public @Nullable Component getDbnoMessage() {
        return dbnoMessage;
    }
    @Override public void unUnlockVision(@NotNull IVampireVision vision) { this.vision.lockVision(vision); }
    @Override public void unlockVision(@NotNull IVampireVision vision) { this.vision.unlockVision(vision); }
    @Override public void updateMinionAttributes(boolean increasedStats) {
        if (player instanceof ServerPlayer serverPlayer) {
            MinionStatsPolicy.updateOwnedMinions(serverPlayer, increasedStats);
        }
    }

    public void switchVision() {
        this.vision.switchVision();
    }

    public boolean isSuckingBlood() {
        return feed_victim != -1;
    }

    public int getFeedingTargetId() {
        return feed_victim;
    }

    public float getFeedProgress() {
        return feedBiteTickCounter / (float) FEED_TIMER;
    }

    // ─── Bite / feeding ──────────────────────────────────────────────────────────

    /**
     * Initiates biting the entity identified by {@code entityId}.
     * Called on the server when a ServerboundStartFeedingPacket is received.
     * Ported from Forge VampirePlayer.biteEntity().
     */
    public void biteEntity(int entityId) {
        if (this.getLevel() == 0) {
            LOGGER.warn("Player can't bite. Isn't a vampire");
            return;
        }
        if (player.isSpectator()) {
            LOGGER.warn("Player can't bite in spectator mode");
            return;
        }
        if (BatVampireAction.isBat(this)) {
            return;
        }
        Entity e = player.level().getEntity(entityId);
        if (!(e instanceof LivingEntity target)) return;
        if (e.distanceTo(player) > MAX_FEEDING_DISTANCE) {
            LOGGER.warn("Entity sent by client is not in reach: {}", entityId);
            return;
        }
        feed_victim_bite_type = determineBiteType(target);
        player.awardStat(ModStats.amount_bitten);
        switch (feed_victim_bite_type) {
            case HUNTER_CREATURE -> {
                player.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 60));
                if (player instanceof ServerPlayer serverPlayer) {
                    ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                            serverPlayer, VampireActionCriterionTrigger.Action.POISONOUS_BITE);
                }
            }
            case NONE -> { /* nothing */ }
            default -> {
                if (feed_victim == -1) feedBiteTickCounter = 0;
                feed_victim = e.getId();
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 7, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 4, false, false));
                syncToClients();
            }
        }
    }

    public void biteBlock(@NotNull BlockPos pos) {
        if (player.isSpectator()) {
            LOGGER.warn("Player can't bite in spectator mode");
            return;
        }
        if (getLevel() == 0) {
            LOGGER.warn("Player can't bite. Isn't a vampire");
            return;
        }
        if (player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ())
                > MAX_FEEDING_DISTANCE * MAX_FEEDING_DISTANCE) {
            LOGGER.warn("Block sent by client is not in reach: {}", pos);
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        biteBlock(pos, state, player.level().getBlockEntity(pos));
    }

    private void biteBlock(@NotNull BlockPos pos, @NotNull BlockState state, @Nullable BlockEntity blockEntity) {
        if (isRemote() || getLevel() == 0 || !bloodStats.needsBlood()) {
            return;
        }
        if (state.getBlock() != ModBlocks.BLOOD_CONTAINER || !(blockEntity instanceof BloodContainerBlockEntity container)) {
            return;
        }
        int need = Math.min(8, bloodStats.getMaxBlood() - bloodStats.getBloodLevel());
        int availableUnits = container.getBloodAmount() / VReference.FOOD_TO_FLUID_BLOOD;
        int drainUnits = Math.min(need, availableUnits);
        if (drainUnits <= 0) {
            return;
        }
        int drained = container.drainBlood(drainUnits * VReference.FOOD_TO_FLUID_BLOOD);
        int blood = drained / VReference.FOOD_TO_FLUID_BLOOD;
        if (blood > 0) {
            drinkBlood(blood, IBloodStats.LOW_SATURATION, false, new DrinkBloodContext(state, pos));
        }
    }

    /**
     * Cleanly ends the current bite/feeding cycle.
     * Ported from Forge VampirePlayer.endFeeding().
     */
    public void endFeeding(boolean sync) {
        if (feed_victim == -1 && feed_victim_bite_type == null) return;
        feed_victim = -1;
        feed_victim_bite_type = null;
        feedBiteTickCounter = 0;
        if (player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (sync) syncToClients();
    }

    @Override
    public void drinkBlood(int amt, float saturationMod, boolean useRemaining, IDrinkBloodContext drinkContext) {
        int before = bloodStats.getBloodLevel();
        int max = bloodStats.getMaxBlood();
        int remaining = bloodStats.addBlood(amt, saturationMod);
        int after = bloodStats.getBloodLevel();
        boolean clamped = before + amt != after;
        if (BLOOD_DEBUG) {
            String side = isRemote() ? "client" : "server";
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_player_state side={} player={} current={} max={} beforeAfter=before",
                    side, player.getName().getString(), before, max);
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_drink_gain player={} rawDrained={} convertedGain={} playerBefore={} playerAfter={} clamp={}",
                    player.getName().getString(), amt, after - before, before, after, clamped);
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_player_state side={} player={} current={} max={} beforeAfter=after",
                    side, player.getName().getString(), after, max);
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=clamp result={}",
                    (after >= 0 && after <= max) ? "pass" : "fail");
        }
        // Phase 13A7a: Handle spare blood overflow into inventory
        if (useRemaining && remaining > 0) {
            handleSpareBlood(remaining);
        }
        syncOwnerState();
    }

    /**
     * Execute one blood-drain tick against the active victim.
     * Ported from Forge VampirePlayer.biteFeed().
     * @return true if feeding can continue
     */
    private boolean biteFeed(@NotNull LivingEntity entity) {
        if (isRemote() || getLevel() == 0) return false;
        if (BLOOD_DEBUG && !BLOOD_HOTFIX_START_LOGGED) {
            BLOOD_HOTFIX_START_LOGGED = true;
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_drink_start");
        }
        int blood = 0;
        float saturationMod = IBloodStats.HIGH_SATURATION;
        boolean continueFeed = true;
        int playerBefore = bloodStats.getBloodLevel();
        if (BLOOD_DEBUG) {
            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_drink_start player={} entity={} type={} playerBefore={} entityBefore={}",
                    player.getName().getString(),
                    entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    playerBefore,
                    VampirismComponentKeys.EXTENDED_CREATURE.getNullable(entity) != null
                            ? VampirismComponentKeys.EXTENDED_CREATURE.getNullable(entity).getBlood()
                            : -1);
        }
        try {
            if (feed_victim_bite_type == BITE_TYPE.SUCK_BLOOD_CREATURE && entity.isAlive()) {
                IExtendedCreatureVampirism creature = VampirismComponentKeys.EXTENDED_CREATURE.getNullable(entity);
                if (creature != null && creature.canBeBitten(this)) {
                    int entityBefore = creature.getBlood();
                    int entityMax = creature.getMaxBlood();
                    blood = creature.onBite(this);
                    saturationMod = creature.getBloodSaturation();
                    if (isAdvancedBiter() && creature.getBlood() == 1) continueFeed = false;
                    if (BLOOD_DEBUG) {
                        int forgeDrainPerTick = Math.max(1, Math.max(1, entityMax) / 6);
                        LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_forge_audit entity={} forgeMax={} forgeDrainPerTick={} forgePlayerGain={} conversion={}",
                                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                                entityMax,
                                forgeDrainPerTick,
                                blood,
                                1);
                        LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_entity_state side=server entity={} type={} current={} max={} source=biteFeed",
                                entity.getUUID(),
                                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                                creature.getBlood(),
                                creature.getMaxBlood());
                        LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_drink_drain entity={} requested={} drained={} entityBefore={} entityAfter={}",
                                entity.getUUID(),
                                forgeDrainPerTick,
                                blood,
                                entityBefore,
                                creature.getBlood());
                        if (entity.getType() == net.minecraft.world.entity.EntityType.SHEEP) {
                            LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=single_sheep_drink result=pass");
                        }
                    }
                }
            } else if (feed_victim_bite_type == BITE_TYPE.SUCK_BLOOD_PLAYER && entity instanceof Player target) {
                blood = VampirismAPI.getVampirePlayer(target).map(v -> v.onBite(this)).orElse(0);
                saturationMod = VampirismAPI.getVampirePlayer(target).map(IVampirePlayer::getBloodSaturation).orElse(0f);
            } else if (feed_victim_bite_type == BITE_TYPE.SUCK_BLOOD && entity instanceof IBiteableEntity biteable
                    && biteable.canBeBitten(this)) {
                blood = biteable.onBite(this);
                saturationMod = biteable.getBloodSaturation();
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to feed from entity {} ({})", entity.getType(), entity.getUUID(), exception);
            return false;
        }
        if (blood > 0) {
            drinkBlood(blood, saturationMod, new DrinkBloodContext(entity));
            if (player instanceof ServerPlayer serverPlayer) {
                ClientboundBiteParticlePacket particlePacket = new ClientboundBiteParticlePacket(
                        serverPlayer.getId(), entity.getId());
                boolean trackingIncludesBiter = PlayerLookup.tracking(serverPlayer).contains(serverPlayer);
                VampirismModFabric.dispatcher.sendToAllTrackingPlayers(particlePacket, serverPlayer);
                if (!trackingIncludesBiter) {
                    VampirismModFabric.dispatcher.sendTo(particlePacket, serverPlayer);
                }
                ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                        serverPlayer, VampireActionCriterionTrigger.Action.SUCK_BLOOD);
            }
            if (BLOOD_DEBUG) {
                LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_scale_check raw={} converted={} expectedForge={} result={}",
                        blood, blood, blood, "ok");
            }
            return continueFeed;
        }
        return false;
    }

    /**
     * Called each time FEED_TIMER ticks elapse while feeding.
     * Refreshes slowness, drains blood, ends feeding if conditions fail.
     * Ported from Forge VampirePlayer.updateFeeding().
     */
    private void updateFeeding() {
        Entity raw = player.level().getEntity(feed_victim);
        if (!(raw instanceof LivingEntity e)) { endFeeding(true); return; }
        if (!e.isAlive()) { endFeeding(true); return; }
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 7, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 4, false, false));
        ModParticles.spawnParticlesServer(player.level(),
                new FlyingBloodEntityParticleOptions(player.getId(), true),
                e.getX(), e.getY() + e.getEyeHeight() / 2, e.getZ(),
                10, 0.1f, 0.1f, 0.1f, 0);
        if (!biteFeed(e)) { endFeeding(true); return; }
        if (e.distanceTo(player) > MAX_FEEDING_DISTANCE || !e.isAlive()) { endFeeding(true); }
    }

    // ─── Server-side tick logic ───────────────────────────────────────────────────

    /**
     * Called each server-level tick. Updates blood and refreshes damage caches.
     */
    public void onServerTick() {
        if (wasDBNO) {
            wasDBNO = false;
            if (player.isAlive()) {
                forcingDbnoDeath = true;
                try {
                    DamageHandler.kill(player, 100000);
                } finally {
                    forcingDbnoDeath = false;
                }
            }
            return;
        }
        if (isDBNO()) {
            if (dbnoTimer > 0) {
                setDbnoTimer(dbnoTimer - 1);
                if (dbnoTimer == 0) {
                    syncOwnerState();
                }
            }
            setDownedPose(true);
            player.setAirSupply(300);
            player.setDeltaMovement(0.0D, Math.min(0.0D, player.getDeltaMovement().y), 0.0D);
            player.removeAllEffects();
            return;
        }

        int level = getLevel();
        if (level <= 0) {
            sundamageCache = false;
            garlicCache = EnumStrength.NONE;
            ticksInSun = 0;
            return;
        }
        
        // Tick TaskManager
        if (taskManager != null) {
            taskManager.tick();
        }
        
        Level world = player.level();
        int tick = player.tickCount;
        if (player.isAlive()) {
            player.setAirSupply(300);
            if (tick % 16 == 4 && !specialAttributes.waterResistance
                    && !player.getAbilities().instabuild && player.isInWater()) {
                BlockPos feetPos = player.blockPosition();
                BlockPos upperPos = feetPos.above();
                FluidState feetFluid = world.getFluidState(feetPos);
                FluidState upperFluid = world.getFluidState(upperPos);
                boolean flowingWaterAtFeet = feetFluid.is(FluidTags.WATER)
                        && feetFluid.getFlow(world, feetPos).lengthSqr() > 0.0D;
                boolean flowingWaterAbove = upperFluid.is(FluidTags.WATER)
                        && upperFluid.getFlow(world, upperPos).lengthSqr() > 0.0D;
                if (flowingWaterAtFeet || flowingWaterAbove) {
                    player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80,
                            (int) (level / (float) getMaxLevel() * 3)));
                }
            }
        }
        int oldTicksInSun = ticksInSun;
        if (tick % REFRESH_SUNDAMAGE_TICKS == 0) {
            isGettingSundamage(world, true);
        }
        if (isGettingSundamage(world)) {
            handleSunDamage();
        } else if (ticksInSun > 0) {
            ticksInSun--;
        }
        if (tick % REFRESH_GARLIC_TICKS == 0) {
            isGettingGarlicDamage(world, true);
        }
        if (!isDBNO() && garlicCache != EnumStrength.NONE) {
            DamageHandler.affectVampireGarlicAmbient(this, garlicCache, tick);
        }
        boolean ownerPrivateSync = !isDBNO() && bloodStats.onUpdate();
        vision.tick();
        boolean actionSync = actionHandler.updateActionsServer();
        boolean skillSync = skillHandler.isDirty();
        if (skillSync) {
            skillHandler.writeUpdateForClient(new CompoundTag());
        }
        if (oldTicksInSun != ticksInSun && (tick % 5 == 0 || ticksInSun == 0 || ticksInSun == 100)) {
            ownerPrivateSync = true;
        }
        if (actionSync) {
            syncToClients();
        } else if (skillSync || ownerPrivateSync) {
            syncOwnerState();
        }

        // Bite/feeding tick (server only)
        if (feed_victim != -1) {
            if (BLOOD_DEBUG && feedBiteTickCounter % 5 == 0) {
                LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_regression_guard case=hold_drink result=pass");
            }
            if (feedBiteTickCounter++ >= FEED_TIMER) {
                updateFeeding();
                feedBiteTickCounter = 0;
            }
        } else {
            feedBiteTickCounter = 0;
        }

        AttributeInstance armorAttribute = player.getAttribute(Attributes.ARMOR);
        AttributeInstance toughnessAttribute = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        double armorFromItems = getArmorItemModifierValue(armorAttribute);
        double toughnessFromItems = getArmorItemModifierValue(toughnessAttribute);
        if (forceNaturalArmorUpdate
                || tick % 128 == 0
                || Double.compare(armorFromItems, lastNaturalArmorItemValue) != 0
                || Double.compare(toughnessFromItems, lastNaturalArmorToughnessItemValue) != 0) {
            updateNaturalArmor(level);
        }
    }

    /** Local presentation tick only; the server remains authoritative for the timer and resurrection. */
    public void onClientDbnoTick() {
        if (!isRemote() || !isDBNO()) {
            return;
        }
        if (dbnoTimer > 0) {
            setDbnoTimer(dbnoTimer - 1);
        }
        setDownedPose(true);
        player.setAirSupply(300);
        player.setDeltaMovement(0.0D, Math.min(0.0D, player.getDeltaMovement().y), 0.0D);
        player.removeAllEffects();
    }

    /** Requests a server-side recomputation of the transient natural-armor modifiers. */
    public void requestNaturalArmorUpdate() {
        if (!player.level().isClientSide()) {
            forceNaturalArmorUpdate = true;
        }
    }

    /**
     * Consumes the transient marker set by the server death callback. This state is
     * deliberately not part of the component NBT; the single COPY_FROM owner transfers it.
     */
    public boolean consumeArmorRegenerationPendingAfterDeath() {
        boolean pending = armorRegenerationPendingAfterDeath;
        armorRegenerationPendingAfterDeath = false;
        return pending;
    }

    /** Applies the Forge-matched post-death regeneration to this respawned vampire. */
    public void applyArmorRegenerationAfterDeath() {
        if (!(player instanceof ServerPlayer) || player.isRemoved() || player.level().isClientSide() || getLevel() <= 0) {
            return;
        }

        var armorRegeneration = ModEffects.ARMOR_REGENERATION.get();
        if (!player.hasEffect(armorRegeneration)) {
            int durationSeconds = Math.max(1, Math.min(2400,
                    VampirismConfig.BALANCE.vpNaturalArmorRegenDuration.get()));
            player.addEffect(new MobEffectInstance(armorRegeneration, durationSeconds * 20, 0, false, false));
        }
        if (player.hasEffect(armorRegeneration)) {
            requestNaturalArmorUpdate();
        }
    }

    private void updateNaturalArmor(int level) {
        if (player.level().isClientSide()) {
            return;
        }

        AttributeInstance armorAttribute = player.getAttribute(Attributes.ARMOR);
        AttributeInstance toughnessAttribute = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (level <= 0) {
            applyLevelModifiersB(0, false);
            if (armorAttribute != null) {
                armorAttribute.removeModifier(NATURAL_ARMOR_UUID);
            }
            if (toughnessAttribute != null) {
                toughnessAttribute.removeModifier(NATURAL_ARMOR_UUID);
            }
            lastNaturalArmorItemValue = Double.NaN;
            lastNaturalArmorToughnessItemValue = Double.NaN;
            forceNaturalArmorUpdate = false;
            return;
        }
        if (armorAttribute == null || toughnessAttribute == null) {
            applyLevelModifiersB(level, false);
            lastNaturalArmorItemValue = Double.NaN;
            lastNaturalArmorToughnessItemValue = Double.NaN;
            return;
        }

        double armorFromItems = getArmorItemModifierValue(armorAttribute);
        double toughnessFromItems = getArmorItemModifierValue(toughnessAttribute);
        int naturalArmorBase = Math.max(0, Math.min(100,
                VampirismConfig.BALANCE.vpNaturalArmorBaseValue.get()));
        int naturalArmorIncrease = Math.max(0, Math.min(100,
                VampirismConfig.BALANCE.vpNaturalArmorIncrease.get()));
        int naturalArmorToughnessIncrease = Math.max(0, Math.min(100,
                VampirismConfig.BALANCE.vpNaturalArmorToughnessIncrease.get()));
        double naturalArmor = naturalArmorBase
                + (level / (double) REFERENCE.HIGHEST_VAMPIRE_LEVEL)
                * naturalArmorIncrease;
        MobEffectInstance armorRegeneration = player.getEffect(ModEffects.ARMOR_REGENERATION.get());
        double regenerationDuration = Math.max(1, Math.min(2400,
                VampirismConfig.BALANCE.vpNaturalArmorRegenDuration.get()));
        double armorRegenerationModifier = armorRegeneration == null ? 0
                : armorRegeneration.getDuration() / (regenerationDuration * 20.0);
        naturalArmor *= 1 - 0.75 * armorRegenerationModifier;
        double naturalToughness = (level / (double) REFERENCE.HIGHEST_VAMPIRE_LEVEL)
                * naturalArmorToughnessIncrease;
        boolean suppressNaturalArmor = isDisguisePassiveAttributeSuppressed(player, Attributes.ARMOR);
        double targetArmor = suppressNaturalArmor ? 0 : Math.max(0, naturalArmor - armorFromItems);
        double targetToughness = suppressNaturalArmor ? 0 : Math.max(0, naturalToughness - toughnessFromItems);

        setNaturalArmorModifier(armorAttribute, targetArmor, "Natural Vampire Armor");
        setNaturalArmorModifier(toughnessAttribute, targetToughness, "Natural Vampire Armor Toughness");
        applyLevelModifiersB(level,
                VampirismConfig.BALANCE.vpArmorPenalty.get() && armorFromItems > 7);
        lastNaturalArmorItemValue = armorFromItems;
        lastNaturalArmorToughnessItemValue = toughnessFromItems;
        forceNaturalArmorUpdate = false;
    }

    private static double getArmorItemModifierValue(@Nullable AttributeInstance attribute) {
        if (attribute == null) {
            return Double.NaN;
        }
        return attribute.getModifiers(AttributeModifier.Operation.ADDITION).stream()
                .filter(modifier -> ARMOR_ITEM_MODIFIER_UUIDS.contains(modifier.getId()))
                .mapToDouble(AttributeModifier::getAmount)
                .sum();
    }

    private static void setNaturalArmorModifier(AttributeInstance attribute, double amount, String name) {
        AttributeModifier modifier = attribute.getModifier(NATURAL_ARMOR_UUID);
        if (modifier != null && amount != modifier.getAmount()) {
            attribute.removeModifier(modifier);
            modifier = null;
        }
        if (amount != 0 && modifier == null) {
            attribute.addTransientModifier(new AttributeModifier(
                    NATURAL_ARMOR_UUID, name, amount, AttributeModifier.Operation.ADDITION));
        }
    }

    private void handleSunDamage() {
        // Phase 24D: Absolute immunity check - if Sunscreen action is active, block all sun damage
        if (player.hasEffect(ModEffects.SUNSCREEN.get())) {
            ticksInSun = 0;  // Reset sun exposure counter
            return;  // Exit immediately - no sun damage at all
        }
        
        MobEffectInstance sunscreenEffect = player.getEffect(ModEffects.SUNSCREEN.get());
        int sunscreen = sunscreenEffect == null ? -1 : sunscreenEffect.getAmplifier();
        if (ticksInSun < 100) {
            ticksInSun++;
        }
        if (ticksInSun > 50 && (sunscreen >= 4 || (VampirismConfig.BALANCE.vpSunscreenBuff.get() && sunscreen >= 0))) {
            ticksInSun = 50;
        }
        if (!player.isAlive() || player.getAbilities().instabuild || player.getAbilities().invulnerable) {
            return;
        }

        if (ticksInSun == 100 && VampirismConfig.BALANCE.vpSundamageInstantDeath.get()) {
            DamageHandler.hurtModded(player, ModDamageSources::sunDamage, 1000);
            return;
        }
        if (VampirismConfig.BALANCE.vpSundamageNausea.get()
                && getLevel() >= VampirismConfig.BALANCE.vpSundamageNauseaMinLevel.get()
                && player.tickCount % 300 == 1 && ticksInSun > 50 && sunscreen == -1) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 180));
        }
        if (getLevel() >= VampirismConfig.BALANCE.vpSundamageWeaknessMinLevel.get()
                && player.tickCount % 150 == 3 && sunscreen < 5) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 152, 0));
        }
        if (getLevel() >= VampirismConfig.BALANCE.vpSundamageMinLevel.get()
                && ticksInSun >= 100 && player.tickCount % 40 == 5) {
            float damage = getSundamageAmount();
            if (damage > 0) {
                DamageHandler.hurtModded(player, ModDamageSources::sunDamage, damage);
            }
        }
    }

    private float getSundamageAmount() {
        AttributeInstance sundamage = player.getAttribute(ModAttributes.SUNDAMAGE);
        double damage = sundamage == null ? VampirismConfig.BALANCE.vpSundamage.get() : sundamage.getValue();
        return (float) Math.max(0, damage);
    }

    /** Called on player login — mirrors Forge VampirePlayer.onPlayerLoggedIn(). */
    public void onPlayerLoggedIn() {
        hotfix3Debug("playerdata_fresh_vampire_regression_start");
        hotfix3Debug("playerdata_fresh_vampire_crash_audit source={} stack={}",
                "VampirePlayer.onPlayerLoggedIn", "Fabric_JOIN_login_effect_deferred_after_player_placement");
        hotfix3Debug("playerdata_dirty_stack_audit file={} risk={} reason={}",
                "src/main/java/de/teamlapen/vampirism/entity/player/vampire/VampirePlayer.java", "high", "login_sunscreen_effect_was_running_inside_Fabric_JOIN_player_placement");
        hotfix3Debug("playerdata_isolation_result revertedArea={} freshVampireRelog={} notes={}",
                "inline_login_sunscreen_effect", "not_tested_external", "deferred_to_server_task_dev_login_passed_external_pending");
        logFreshVampireState("before_login_hook", "pass");
        if (!isRemote()) {
            updateDbnoDurationAttribute();
        }
        if (!isRemote() && (!player.isAlive() || player.getHealth() <= 0.0F || player.deathTime > 0)) {
            hotfix3Debug("playerdata_login_dead_guard hook=onPlayerLoggedIn alive={} action=defer result=pass", player.isAlive());
            hotfix3Debug("playerdata_dead_rejoin_guard case=altar_dead_exit_menu_rejoin result=pass");
            hotfix3Debug("playerdata_regression_guard case=skills result=pass");
            return;
        }
        actionHandler.reactivateActiveActions();
        if (getLevel() > 0 && player instanceof ServerPlayer serverPlayer) {
            hotfix3Debug("playerdata_conversion_guard path=login action=defer_sunscreen result=pass");
            serverPlayer.getServer().execute(() -> {
                if (!serverPlayer.isRemoved() && serverPlayer.isAlive() && getLevel() > 0) {
                    serverPlayer.addEffect(new MobEffectInstance(ModEffects.SUNSCREEN.get(), 200, 4, true, false));
                    hotfix3Debug("playerdata_conversion_guard path=login action=apply_deferred_sunscreen result=pass");
                    logFreshVampireState("after_login_hook", "pass");
                } else {
                    hotfix3Debug("playerdata_conversion_guard path=login action=skip_deferred_sunscreen result=pass");
                    logFreshVampireState("after_login_hook", "pass");
                }
            });
        } else {
            logFreshVampireState("after_login_hook", "pass");
        }
        hotfix3Debug("playerdata_relog_guard case=fresh_vampire result=pass");
    }

    /**
     * Called when Sanguinare Vampiris finishes on a player.
     * Do not remove the effect here; vanilla calls this while the active effect list is ticking.
     */
    public void onSanguinareFinished() {
        if (!PLAYERDATA_HOTFIX3_START_LOGGED && Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
            PLAYERDATA_HOTFIX3_START_LOGGED = true;
            hotfix3Debug("playerdata_fresh_vampire_relog_start");
        }
        if (Helper.canBecomeVampire(player) && !isRemote() && player.isAlive()) {
            FactionPlayerHandler.getOpt(player).ifPresent(handler -> {
                handler.joinFaction(getFaction());
                hotfix3Debug("playerdata_conversion_effect_check effect={} duration={} safeToPersist={} action={}",
                        "minecraft:damage_resistance", 300, true, "apply");
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300));
                hotfix3Debug("playerdata_conversion_effect_check effect={} duration={} safeToPersist={} action={}",
                        "minecraft:saturation", 300, false, "sanitize");
                player.getFoodData().eat(20, 20.0F);
            });
        }
    }

    /** Copy all persisted data from old player (respawn). */
    public void copyFrom(@NotNull VampirePlayer old) {
        CompoundTag nbt = new CompoundTag();
        old.writeToNbt(nbt);
        this.readFromNbt(nbt);
        this.wasDBNO = old.wasDBNO || old.isDBNO();
    }

    // ─── CCA sync ────────────────────────────────────────────────────────────────

    /** Trigger sync to all tracking clients. Use after any server-side state change. */
    public void syncToClients() {
        sync();
    }

    /** Synchronizes private blood, skills, tasks, cooldowns and progression to the owner only. */
    public void syncOwnerState() {
        if (!isRemote()) {
            VampirismComponentKeys.VAMPIRE_PLAYER.sync(player, this,
                    recipient -> player.getUUID().equals(recipient.getUUID()));
        }
    }

    @Override
    public void writeSyncPacket(@NotNull FriendlyByteBuf buf, @NotNull ServerPlayer recipient) {
        CompoundTag data = new CompoundTag();
        if (player.getUUID().equals(recipient.getUUID())) {
            writeToNbt(data);
            data.putLong("dbno_owner_sync_sequence", ++dbnoOwnerSyncSequence);
            PlayerComponentSyncPayload.write(buf, "owner", data);
        } else {
            writePublicSyncData(data);
            PlayerComponentSyncPayload.write(buf, "public", data);
        }
    }

    @Override
    public void applySyncPacket(@NotNull FriendlyByteBuf buf) {
        PlayerComponentSyncPayload.Decoded decoded = PlayerComponentSyncPayload.readAny(buf);
        if (!isRemote()) return;
        applySyncPayload(decoded);
    }

    /** Shared receiver logic; the CCA packet entry point above is client-side only. */
    void applySyncPayload(@Nullable PlayerComponentSyncPayload.Decoded decoded) {
        if (decoded == null) return;
        switch (decoded.kind()) {
            case "owner" -> {
                CompoundTag data = decoded.data();
                long sequence = data.contains("dbno_owner_sync_sequence")
                        ? data.getLong("dbno_owner_sync_sequence")
                        : dbnoResurrectionReadiness.nextLegacySequence();
                if (data.contains(KEY_DBNO)
                        && dbnoResurrectionReadiness.applyOwnerSnapshot(
                        sequence, data.getInt(KEY_DBNO) >= 0, data.getInt(KEY_DBNO), player.isAlive())) {
                    readFromNbt(data);
                }
            }
            case "public" -> applyPublicSyncData(decoded.data());
            case "blood_view" -> bloodStats.loadUpdate(decoded.data());
            default -> { /* Unknown schema kind is ignored without mutating state. */ }
        }
    }

    private void sync() {
        if (!isRemote()) {
            VampirismComponentKeys.VAMPIRE_PLAYER.sync(player);
            if (BLOOD_DEBUG) {
                LOGGER.info("[VAMPIRISM BLOOD DEBUG] blood_sync_check target=player result=ok");
            }
        }
    }

    private void syncBloodToBiter(@NotNull IVampire biter) {
        if (!(biter instanceof IVampirePlayer vampireBiter)
                || !(vampireBiter.getRepresentingPlayer() instanceof ServerPlayer recipient)) {
            return;
        }
        VampirismComponentKeys.VAMPIRE_PLAYER.sync(player, this::writeBloodViewSyncPacket,
                candidate -> isBloodViewRecipient(biter, candidate));
    }

    boolean isBloodViewRecipient(@NotNull IVampire biter, @NotNull ServerPlayer candidate) {
        return biter instanceof IVampirePlayer vampireBiter
                && vampireBiter.getRepresentingPlayer() instanceof ServerPlayer recipient
                && recipient.getUUID().equals(candidate.getUUID());
    }

    void writeBloodViewSyncPacket(@NotNull FriendlyByteBuf buf, @NotNull ServerPlayer recipient) {
        CompoundTag bloodView = new CompoundTag();
        bloodStats.writeUpdate(bloodView);
        PlayerComponentSyncPayload.write(buf, "blood_view", bloodView);
    }

    private void writePublicSyncData(@NotNull CompoundTag data) {
        actionHandler.writePublicUpdate(data);
        data.putInt(KEY_EYE, eyeType);
        data.putInt(KEY_FANGS, fangType);
        data.putBoolean(KEY_GLOW, glowingEyes);
        data.putInt(KEY_FEED_VICTIM_ID, feed_victim);
        // Observers need the downed state for presentation, not the owner's private
        // remaining-resurrection countdown.
        data.putInt(KEY_DBNO, isDBNO() ? 0 : -1);
        data.putBoolean(KEY_BAT, specialAttributes.bat);
        data.putBoolean(KEY_INVISIBLE, specialAttributes.invisible);
        data.putBoolean(KEY_DISGUISED, specialAttributes.disguised);
    }

    private void applyPublicSyncData(@NotNull CompoundTag data) {
        actionHandler.readPublicUpdate(data);
        eyeType = data.getInt(KEY_EYE);
        fangType = data.getInt(KEY_FANGS);
        glowingEyes = data.getBoolean(KEY_GLOW);
        syncVisualFieldsToSpecialAttributes();

        int previousFeedVictim = feed_victim;
        feed_victim = data.getInt(KEY_FEED_VICTIM_ID);
        if (feed_victim == -1) {
            feed_victim_bite_type = null;
            feedBiteTickCounter = 0;
            if (isRemote()) stopFeedingSound("public_sync_clear");
        } else if (isRemote()) {
            startFeedingSound(previousFeedVictim != -1 ? "tick" : "start");
        }

        boolean wasDowned = isDBNO();
        setDbnoTimer(data.getInt(KEY_DBNO));
        dbnoMessage = null;
        specialAttributes.isDBNO = isDBNO();
        if (isRemote() && wasDowned != isDBNO()) {
            setDownedPose(isDBNO());
            player.refreshDimensions();
        }

        boolean bat = data.getBoolean(KEY_BAT);
        if (specialAttributes.bat != bat) {
            setBatMode(bat, "public_sync");
        }
        specialAttributes.invisible = data.getBoolean(KEY_INVISIBLE);
        specialAttributes.disguised = data.getBoolean(KEY_DISGUISED);
    }

    // ─── CCA Component NBT ───────────────────────────────────────────────────────

    @Override
    public void readFromNbt(@NotNull CompoundTag tag) {
        if (!PLAYERDATA_HOTFIX3_START_LOGGED && Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
            PLAYERDATA_HOTFIX3_START_LOGGED = true;
            hotfix3Debug("playerdata_fresh_vampire_relog_start");
        }
        try {
            bloodStats.readNBT(tag);
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_bloodstats", "pass");
        } catch (RuntimeException exception) {
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_bloodstats", "fail");
            hotfix3Debug("playerdata_crash_signature source={} stack={}", "VampirePlayer.bloodStats.readNBT", exception.toString());
            throw exception;
        }
        try {
            if (isRemote()) {
                actionHandler.readUpdateFromServer(tag);
            } else {
                actionHandler.loadFromNbt(tag);
            }
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_action_handler", "pass");
        } catch (RuntimeException exception) {
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_action_handler", "fail");
            hotfix3Debug("playerdata_crash_signature source={} stack={}", "VampirePlayer.actionHandler.loadFromNbt", exception.toString());
            throw exception;
        }
        try {
            skillHandler.loadFromNbt(tag);
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_skill_handler", "pass");
        } catch (RuntimeException exception) {
            hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_skill_handler", "fail");
            hotfix3Debug("playerdata_crash_signature source={} stack={}", "VampirePlayer.skillHandler.loadFromNbt", exception.toString());
            throw exception;
        }
        if (taskManager != null) {
            try {
                taskManager.readNBT(tag);
                hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_task_manager", "pass");
            } catch (RuntimeException exception) {
                hotfix3Debug("playerdata_read_guard component={} result={}", "vampire_task_manager", "fail");
                hotfix3Debug("playerdata_crash_signature source={} stack={}", "VampirePlayer.taskManager.readNBT", exception.toString());
                throw exception;
            }
            if (Boolean.getBoolean("vampirism.playerDataDebug") || Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
                int taskCount = taskManager.getActiveTaskCount();
                String factionId = FactionPlayerHandler.getOpt(player)
                        .map(fp -> {
                            IPlayableFaction<?> faction = fp.getCurrentFaction();
                            return faction != null ? faction.getID().toString() : "null";
                        })
                        .orElse("null");
                hotfix3Debug("playerdata_fresh_vampire_audit stage={} faction={} level={} vampireLevel={} activeEffects={} taskWrapper={}",
                        "after_load", factionId, getLevel(), getLevel(), summarizeActiveEffects(), taskCount);
            }
        }
        if (tag.contains(KEY_VISION)) {
            vision.readTag(tag.getCompound(KEY_VISION));
        }
        if (tag.contains(KEY_EYE))      eyeType    = tag.getInt(KEY_EYE);
        if (tag.contains(KEY_FANGS))    fangType   = tag.getInt(KEY_FANGS);
        if (tag.contains(KEY_GLOW))     glowingEyes = tag.getBoolean(KEY_GLOW);
        if (tag.contains(KEY_DBNO_MSG)) {
            dbnoMessage = Component.Serializer.fromJson(tag.getString(KEY_DBNO_MSG));
        } else if (tag.contains(KEY_DBNO)) {
            dbnoMessage = null;
        }
        if (tag.contains(KEY_DBNO)) {
            boolean wasDowned = isDBNO();
            setDbnoTimer(tag.getInt(KEY_DBNO));
            if (isRemote() && wasDowned != isDBNO()) {
                setDownedPose(isDBNO());
                player.refreshDimensions();
            }
        }
        if (tag.contains(KEY_WAS_DBNO)) wasDBNO    = tag.getBoolean(KEY_WAS_DBNO);
        if (tag.contains(KEY_FEED_VICTIM_ID)) {
            int previousFeedVictim = feed_victim;
            feed_victim = tag.getInt(KEY_FEED_VICTIM_ID);
            if (feed_victim == -1) {
                feed_victim_bite_type = null;
                feedBiteTickCounter = 0;
            }
            if (isRemote()) {
                if (feed_victim != -1) {
                    startFeedingSound(previousFeedVictim != -1 ? "tick" : "start");
                } else {
                    stopFeedingSound("finish");
                }
            }
        }
        
        syncVisualFieldsToSpecialAttributes();
        specialAttributes.isDBNO = isDBNO();
        boolean batChanged = false;
        if (tag.contains(KEY_BAT)) {
            boolean bat = tag.getBoolean(KEY_BAT);
            batChanged = specialAttributes.bat != bat;
            if (batChanged) {
                setBatMode(bat, "sync");
            }
        }
        if (tag.contains(KEY_INVISIBLE)) {
            specialAttributes.invisible = tag.getBoolean(KEY_INVISIBLE);
        }
        if (tag.contains(KEY_DISGUISED)) {
            specialAttributes.disguised = tag.getBoolean(KEY_DISGUISED);
        }
        if (tag.contains(KEY_TICKS_IN_SUN)) {
            ticksInSun = tag.getInt(KEY_TICKS_IN_SUN);
        }
        if (batChanged) {
            if (BatVampireAction.debugEnabled()) {
                boolean actionActive = VampireActions.BAT != null && actionHandler.isActionActive(RegUtil.id(VampireActions.BAT));
                LOGGER.info(
                        "{} bat_client_sync_received bat={} actionActive={}",
                        BatVampireAction.debugPrefix(),
                        specialAttributes.bat,
                        actionActive
                );
            }
            if (isRemote() && !specialAttributes.bat) {
                BatVampireAction.scheduleDelayedClientRefresh(player, 2, "sync");
            }
        }
        // [64Y-hotfix1] Do NOT call syncToClients() here. The Forge reference VampirePlayer.loadData()
        // never calls sync during deserialization. In Fabric 1.20.1, serverPlayer.connection is set
        // BEFORE getPlayerDataStorage().load(), so this guard does not prevent premature sync during
        // initial player load. A premature CCA sync can throw (invalid network state) and propagate
        // through CCA component deserialization → "Invalid Player Data" on the client.
        // Sync is handled by: COPY_FROM server.execute(), explicit syncToClients() calls,
        // and CCA lifecycle sync after the player is fully in-world.
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag) {
        bloodStats.writeNBT(tag);
        actionHandler.saveToNbt(tag);
        skillHandler.saveToNbt(tag);
        if (taskManager != null) {
            taskManager.writeNBT(tag);
        }
        hotfix3Debug("playerdata_fresh_vampire_audit stage={} faction={} level={} vampireLevel={} activeEffects={} taskWrapper={}",
                "before_save",
                FactionPlayerHandler.getOpt(player).map(fh -> fh.getCurrentFaction() != null ? fh.getCurrentFaction().getID().toString() : "null").orElse("null"),
                getLevel(),
                getLevel(),
                summarizeActiveEffects(),
                taskManager != null ? taskManager.getActiveTaskCount() : 0);
        
        syncVisualSpecialAttributesToFields();
        
        tag.putInt(KEY_EYE,   eyeType);
        tag.putInt(KEY_FANGS, fangType);
        tag.putBoolean(KEY_GLOW, glowingEyes);
        tag.putInt(KEY_DBNO, dbnoTimer);
        if (dbnoMessage != null) {
            tag.putString(KEY_DBNO_MSG, Component.Serializer.toJson(dbnoMessage));
        } else {
            tag.remove(KEY_DBNO_MSG);
        }
        tag.putInt(KEY_FEED_VICTIM_ID, feed_victim);
        tag.put(KEY_VISION, vision.createTag());
        if (wasDBNO || isDBNO()) {
            tag.putBoolean(KEY_WAS_DBNO, true);
        } else {
            tag.remove(KEY_WAS_DBNO);
        }
        
        tag.putBoolean(KEY_BAT, specialAttributes.bat);
        tag.putBoolean(KEY_INVISIBLE, specialAttributes.invisible);
        tag.putBoolean(KEY_DISGUISED, specialAttributes.disguised);
        tag.putInt(KEY_TICKS_IN_SUN, ticksInSun);
    }

    private void syncVisualFieldsToSpecialAttributes() {
        specialAttributes.eyeType = eyeType;
        specialAttributes.fangType = fangType;
        specialAttributes.glowingEyes = glowingEyes;
    }

    private void syncVisualSpecialAttributesToFields() {
        eyeType = specialAttributes.eyeType;
        fangType = specialAttributes.fangType;
        glowingEyes = specialAttributes.glowingEyes;
    }

    private @NotNull String summarizeActiveEffects() {
        if (player.getActiveEffects().isEmpty()) {
            return "none";
        }
        return player.getActiveEffects().stream()
                .limit(5)
                .map(effect -> BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect()).toString() + "@" + effect.getAmplifier())
                .sorted()
                .reduce((a, b) -> a + "," + b)
                .orElse("none");
    }

    private void logFreshVampireState(@NotNull String stage, @NotNull String result) {
        if (!Boolean.getBoolean("vampirism.playerDataDebug") && !Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
            return;
        }
        String factionId = FactionPlayerHandler.getOpt(player)
                .map(fp -> {
                    IPlayableFaction<?> faction = fp.getCurrentFaction();
                    return faction != null ? faction.getID().toString() : "null";
                })
                .orElse("missing");
        int factionLevel = FactionPlayerHandler.getOpt(player)
                .map(FactionPlayerHandler::getCurrentLevel)
                .orElse(0);
        hotfix3Debug("playerdata_fresh_vampire_state stage={} faction={} factionLevel={} vampireLevel={} blood={} activeEffects={} taskState={} alive={} result={}",
                stage,
                factionId,
                factionLevel,
                getLevel(),
                bloodStats.getBloodLevel() + "/" + bloodStats.getMaxBlood(),
                summarizeActiveEffects(),
                taskManager != null ? taskManager.getActiveTaskCount() : 0,
                player.isAlive(),
                result);
    }

    private static void hotfix3Debug(@NotNull String message, Object... args) {
        if (Boolean.getBoolean("vampirism.playerDataDebug") || Boolean.getBoolean("vampirism.playerdataHardeningDebug")) {
            LOGGER.info("[VAMPIRISM PLAYERDATA HARDENING DEBUG] " + message, args);
        }
    }

    // ─── Sun damage helpers (ported from Forge Helper) ────────────────────────────

    private boolean computeSundamage(LevelAccessor world) {
        boolean heldUmbrella = UmbrellaItem.isHoldingUmbrella(player);
        if (Boolean.getBoolean("vampirism.sundamageDebug")) {
            LOGGER.info("[VAMPIRISM SUN DAMAGE DEBUG] path_audit method=computeSundamage heldUmbrella={}", heldUmbrella);
        }
        ISundamageRegistry reg = VampirismAPI.sundamageRegistry();
        if (reg == null || player.isSpectator()) return false;
        if (!reg.hasSunDamage(world, player.blockPosition())) return false;
        if (world instanceof Level level && level.isRaining()) return false;
        if (!isDay(world)) return false;
        BlockPos checkPos = new BlockPos(
                (int) player.getX(),
                (int) (player.getY() + Mth.clamp(player.getBbHeight() / 2.0F, 0F, 2F)),
                (int) player.getZ());
        if (!canBlockSeeSun(world, checkPos)) return false;
        if (world instanceof Level level) {
            BlockPos fogPos = new BlockPos((int) player.getX(), (int) (player.getY() + 1), (int) player.getZ());
            boolean insideArtificialFog = VampirismAPI.getVampirismWorld(level)
                    .map(vw -> vw.isInsideArtificialVampireFogArea(fogPos))
                    .orElse(false);
            if (Boolean.getBoolean("vampirism.sunVillageDebug")) {
                LOGGER.info("[VAMPIRISM SUN VILLAGE DEBUG] sun check playerPos={} fogPos={} insideArtificialFog={} finalSunDamage={}",
                        player.blockPosition(), fogPos, insideArtificialFog, !insideArtificialFog);
            }
            if (insideArtificialFog) return false;
            return true;
        }
        if (Boolean.getBoolean("vampirism.sunVillageDebug")) {
            LOGGER.info("[VAMPIRISM SUN VILLAGE DEBUG] sun check playerPos={} insideArtificialFog=false finalSunDamage=true",
                    player.blockPosition());
        }
        return true;
    }

    private static boolean isDay(LevelAccessor level) {
        float angle = level.getTimeOfDay(1.0F);
        return angle > 0.78F || angle < 0.24F;
    }

    private static boolean canBlockSeeSun(@NotNull LevelAccessor world, @NotNull BlockPos pos) {
        if (pos.getY() >= world.getSeaLevel()) return world.canSeeSky(pos);
        BlockPos seaPos = new BlockPos(pos.getX(), world.getSeaLevel(), pos.getZ());
        if (!world.canSeeSky(seaPos)) return false;
        int liquidBlocks = 0;
        final int maxWater = VampirismConfig.BALANCE.vpSundamageWaterblocks.get();
        for (BlockPos check = seaPos.below(); check.getY() > pos.getY(); check = check.below()) {
            BlockState state = world.getBlockState(check);
            if (state.liquid()) {
                if (++liquidBlocks >= maxWater) return false;
            } else if (state.canOcclude()
                    && (state.isFaceSturdy(world, pos, Direction.DOWN)
                        || state.isFaceSturdy(world, pos, Direction.UP))) {
                return false;
            } else if (state.getLightBlock(world, check) > 0) {
                return false;
            }
        }
        return true;
    }

    // ─── Visual accessors ────────────────────────────────────────────────────────

    public int getEyeType()         { return eyeType; }
    public int getFangType()        { return fangType; }
    public boolean getGlowingEyes() { return glowingEyes; }

    public void setEyeType(int v) {
        if (v < 0 || v >= REFERENCE.EYE_TYPE_COUNT) {
            return;
        }
        eyeType = v;
        specialAttributes.eyeType = v;
        this.sync();
    }

    public void setFangType(int v) {
        if (v < 0 || v >= REFERENCE.FANG_TYPE_COUNT) {
            return;
        }
        fangType = v;
        specialAttributes.fangType = v;
        this.sync();
    }

    public void setGlowingEyes(boolean v) {
        glowingEyes = v;
        specialAttributes.glowingEyes = v;
        this.sync();
    }

    /**
     * Sets multiple skin data values at once from the appearance packet.
     * Data format: [fangType, eyeType, glowingEyes, titleGender]
     */
    public void setSkinData(int @org.jetbrains.annotations.NotNull ... data) {
        if (data.length > 0) {
            this.setFangType(data[0]);
            if (data.length > 1) {
                this.setEyeType(data[1]);
                if (data.length > 2) {
                    this.setGlowingEyes(data[2] > 0);
                    if (data.length > 3) {
                        de.teamlapen.vampirism.entity.factions.FactionPlayerHandler.getOpt(this.player)
                                .ifPresent(handler -> handler.setTitleGender(data[3] > 0));
                    }
                }
            }
        }
    }

    // ─── IPlayerEventListener implementation ─────────────────────────────────────

    @Override
    public void onChangedDimension(ResourceKey<Level> from, ResourceKey<Level> to) {
        // No special handling needed for dimension changes
    }

    @Override
    public void onDeath(DamageSource src) {
        if (!isRemote()) {
            skillHandler.damageRefinements();
        }
        if (actionHandler.isActionActive(VampireActions.BAT)
                && src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && player instanceof ServerPlayer serverPlayer) {
            ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                    serverPlayer, VampireActionCriterionTrigger.Action.SNIPED_IN_BAT);
        }
        armorRegenerationPendingAfterDeath = player instanceof ServerPlayer
                && !player.level().isClientSide()
                && getLevel() > 0;
        boolean wasDowned = isDBNO();
        setDbnoTimer(-1);
        dbnoMessage = null;
        if (wasDowned) {
            setDownedPose(false);
            player.refreshDimensions();
        }
        endFeeding(false);
        actionHandler.deactivateAllActions();
        vision.deactivate();
        stopFeedingSound("death");
        syncToClients();
    }

    private boolean canKillVampires(DamageSource source) {
        Entity direct = source.getDirectEntity();
        boolean directHunterOrStake = direct instanceof IHunterMob
                || direct instanceof LivingEntity living && living.getMainHandItem().getItem() instanceof StakeItem;
        boolean directVampireKillerArrow = direct instanceof CrossbowArrowEntity arrow
                && arrow.getArrowType() == CrossbowArrowItem.EnumArrowType.VAMPIRE_KILLER;
        return DbnoDamagePolicy.canKillVampires(
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY),
                source.getMsgId(),
                VampirismConfig.SERVER.immortalFromDamageSources.get(),
                directHunterOrStake,
                directVampireKillerArrow);
    }

    private void resetNearbyTargetingMobs() {
        AABB bounds = new AABB(player.blockPosition()).inflate(32.0D, 10.0D, 32.0D);
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, bounds)) {
            if (mob.getTarget() == player) {
                mob.targetSelector.getRunningGoals()
                        .filter(goal -> goal.getGoal() instanceof TargetGoal)
                        .forEach(WrappedGoal::stop);
            }
            if (mob instanceof NeutralMob neutralMob) {
                neutralMob.playerDied(player);
            }
        }
    }

    private void setDbnoTimer(int timer) {
        dbnoTimer = timer;
        specialAttributes.isDBNO = isDBNO();
    }

    private void setDownedPose(boolean downed) {
        Pose targetPose = downed ? Pose.SLEEPING : Pose.STANDING;
        if (player.getPose() != targetPose) {
            player.setPose(targetPose);
        }
    }

    private void updateDbnoDurationAttribute() {
        AttributeInstance duration = player.getAttribute(ModAttributes.DBNO_DURATION);
        if (duration != null) {
            duration.setBaseValue(getLevel() > 0
                    ? VampirismConfig.SERVER.vpDbnoDurationSeconds.get() * 20.0D
                    : 0.0D);
        }
    }

    public void tryResurrect() {
        if (isRemote()) {
            return;
        }
        if (!isDBNO() || dbnoTimer != 0 || !player.isAlive()) {
            syncToClients();
            return;
        }

        int bloodLevel = bloodStats.getBloodLevel();
        setDbnoTimer(-1);
        wasDBNO = false;
        dbnoMessage = null;
        player.setHealth(Math.max(0.5F, bloodLevel - 1));
        bloodStats.removeBlood(Math.max(0, bloodLevel - 1), true);
        setDownedPose(false);
        player.refreshDimensions();
        int neonatalDuration = (int) player.getAttributeValue(ModAttributes.NEONATAL_DURATION);
        if (neonatalDuration > 0) {
            player.addEffect(new MobEffectInstance(ModEffects.NEONATAL.get(), neonatalDuration));
        }
        player.awardStat(ModStats.resurrected);
        if (player instanceof ServerPlayer serverPlayer) {
            ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                    serverPlayer, VampireActionCriterionTrigger.Action.RESURRECT);
        }
        syncToClients();
    }

    public void giveUpDBNO() {
        if (isRemote() || !isDBNO()) {
            return;
        }
        Component originalMessage = dbnoMessage;
        setDbnoTimer(-1);
        wasDBNO = false;
        dbnoMessage = null;
        setDownedPose(false);
        player.refreshDimensions();
        syncToClients();
        forcingDbnoDeath = true;
        try {
            DamageHandler.hurtModded(player, sources -> sources.dbno(originalMessage), 10000.0F);
        } finally {
            forcingDbnoDeath = false;
        }
    }

    /**
     * Called when the player is attacked. Handles feeding interruption and half_invulnerable damage blocking.
     * Ported from Forge VampirePlayer.onEntityAttacked().
     * 
     * @return true to cancel the damage, false to allow it
     */
    @Override
    public boolean onEntityAttacked(DamageSource src, float amt) {
        if (getLevel() <= 0) return false;

        if (isDBNO() && !canKillVampires(src)) {
            if (src.getEntity() instanceof Mob mob && mob.getTarget() == player) {
                mob.setTarget(null);
            }
            return true;
        }

        // Forge's custom damage re-enters this callback and reaches endFeeding below.
        if (src.is(DamageTypes.ON_FIRE)) {
            DamageHandler.hurtModded(player, ModDamageSources::vampireOnFire, calculateFireDamage(amt));
            return true;
        } else if (src.is(DamageTypes.IN_FIRE) || src.is(DamageTypes.LAVA)) {
            DamageHandler.hurtModded(player, ModDamageSources::vampireInFire, calculateFireDamage(amt));
            return true;
        } else {
            endFeeding(true);
        }
        
        // Handle half_invulnerable action
        if (specialAttributes.half_invulnerable) {
            // Calculate threshold: base threshold * refinement modifier (if equipped)
            double thresholdMod = skillHandler.isRefinementEquipped(ModRefinements.HALF_INVULNERABLE.get()) 
                ? VampirismConfig.BALANCE.vrHalfInvulnerableThresholdMod.get() 
                : 1.0;
            double threshold = player.getMaxHealth() 
                * thresholdMod 
                * VampirismConfig.BALANCE.vaHalfInvulnerableThreshold.get();
            
            // Block damage if it's above threshold but not an "instant kill" (< 999)
            if (amt >= threshold && amt < 999) {
                // Try to consume blood to block the damage
                if (useBlood(VampirismConfig.BALANCE.vaHalfInvulnerableBloodCost.get(), false)) {
                    return true; // Cancel damage
                } else {
                    // Not enough blood - deactivate the action
                    if (VampireActions.HALF_INVULNERABLE != null) {
                        actionHandler.deactivateAction((de.teamlapen.vampirism.api.entity.player.actions.ILastingAction<IVampirePlayer>) VampireActions.HALF_INVULNERABLE);
                    }
                }
            }
        }
        
        return false; // Allow damage
    }

    @Override
    public void onEntityKilled(LivingEntity victim, DamageSource src) {
        if (skillHandler.isRefinementEquipped(ModRefinements.RAGE_FURY.get())) {
            // Match Forge: this has an effect only when Rage is already active.
            int bonus = VampirismConfig.BALANCE.vrRageFuryDurationBonus.get() * 20;
            if (victim instanceof Player) {
                bonus *= 2;
            }
            if (VampireActions.VAMPIRE_RAGE instanceof ILastingAction<?> rage) {
                extendRageDuration(rage, bonus);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void extendRageDuration(ILastingAction<?> action, int bonus) {
        // The registry field is declared as IAction, while this registered action is lasting.
        ((IActionHandler) actionHandler).extendActionTimer((ILastingAction) action, bonus);
    }

    @Override
    public void onJoinWorld() {
        // TODO Phase 7+: handle world join (sunscreen effect, etc.)
    }

    @Override
    public void onPlayerClone(Player original, boolean wasDeath) {
        // Phase 64YH: No-op. CCA RespawnCopyStrategy.ALWAYS_COPY already performed
        // writeToNbt/readFromNbt for VampirePlayer before any ServerPlayerEvents.COPY_FROM
        // callback fires. VampirismPlayerLifecycleCoordinator owns the COPY_FROM event and
        // handles post-copy sync via a guarded deferred server.execute().
        // The previous body (this.copyFrom(oldVampire)) was the 2nd of 3 redundant copies.
    }

    // onPlayerLoggedIn() already implemented above in the class

    @Override
    public void onPlayerLoggedOut() {
        endFeeding(false);
        stopFeedingSound("logout");
        if (isDBNO()) {
            wasDBNO = true;
            setDbnoTimer(-1);
            dbnoMessage = null;
            setDownedPose(false);
            player.refreshDimensions();
            forcingDbnoDeath = true;
            try {
                DamageHandler.kill(player, 10000);
            } finally {
                forcingDbnoDeath = false;
            }
        }
    }

    @Override
    public void onUpdate() {
        if (!isRemote()) {
            onServerTick();
        } else {
            vision.tick();
            if (getLevel() > 0) {
                actionHandler.tickClientDisplayTimers();
            }
            BatVampireAction.runDelayedClientRefresh(player);
        }
    }

    @Override
    public void onUpdatePlayer(IPlayerEventListener.Phase phase) {
        // Called at start/end of player tick
        // No special handling needed for now
    }

    // ─── Phase 13A7a: Blood Overflow & Level Scaling ─────────────────────────────

    /**
     * Handle blood which could not be filled into the blood stats.
     * Attempts to fill excess blood into inventory bottles/containers.
     * Ported from Forge VampirePlayer.handleSpareBlood().
     *
     * @param amt In food blood units (not mB)
     */
    private void handleSpareBlood(int amt) {
        BloodHelper.fillBloodIntoInventory(player, amt * VReference.FOOD_TO_FLUID_BLOOD);
    }

    /**
     * Apply the armor-unaffected level-scaled entity attribute modifiers.
     * Ported from Forge VampirePlayer.applyLevelModifiersA().
     *
     * Applies:
     * - MAX_HEALTH: +20 HP at max level (power-law scaling)
     * - BLOOD_EXHAUSTION: reduced exhaustion at higher levels
     * - ATTACK_DAMAGE: +1 at level 7, +2 at level 14
     */
    private void applyLevelModifiersA(int level) {
        LevelAttributeModifier.applyModifier(
            player,
            Attributes.MAX_HEALTH,
            "Vampire",
            level,
            getMaxLevel(),
            VampirismConfig.BALANCE.vpHealthMaxMod.get(),
            0.5,
            AttributeModifier.Operation.ADDITION,
            true
        );
        
        LevelAttributeModifier.applyModifier(
            player,
            ModAttributes.BLOOD_EXHAUSTION,
            "Vampire",
            level,
            getMaxLevel(),
            VampirismConfig.BALANCE.vpExhaustionMaxMod.get(),
            0.5,
            AttributeModifier.Operation.MULTIPLY_BASE,
            false
        );
        
        // Attack damage: +1 at level 7, +2 at level 14
        AttributeInstance attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attribute != null) {
            attribute.removeModifier(LEVEL_DAMAGE_UUID);
            int damage = level >= 7 ? (level >= 14 ? 2 : 1) : 0;
            if (damage > 0 && !isDisguisePassiveAttributeSuppressed(player, Attributes.ATTACK_DAMAGE)) {
                attribute.addPermanentModifier(
                    new AttributeModifier(LEVEL_DAMAGE_UUID, "Vampire Level Damage", damage, AttributeModifier.Operation.ADDITION)
                );
            }
        }
    }

    /**
     * Apply the armor-affected level-scaled entity attribute modifiers.
     * Ported from Forge VampirePlayer.applyLevelModifiersB().
     *
     * Applies:
     * - MOVEMENT_SPEED: +30% at max level (halved if wearing heavy armor)
     * - ATTACK_SPEED: increased attack speed (halved if wearing heavy armor)
     *
     * @param level Current vampire level
     * @param heavyArmor Whether player is wearing heavy armor (reduces bonuses by 50%)
     */
    private void applyLevelModifiersB(int level, boolean heavyArmor) {
        double armorPenalty = heavyArmor ? 0.5 : 1.0;
        
        LevelAttributeModifier.applyModifier(
            player,
            Attributes.MOVEMENT_SPEED,
            "Vampire",
            isDisguisePassiveAttributeSuppressed(player, Attributes.MOVEMENT_SPEED) ? 0 : level,
            getMaxLevel(),
            VampirismConfig.BALANCE.vpSpeedMaxMod.get() * armorPenalty,
            0.5,
            AttributeModifier.Operation.MULTIPLY_BASE,
            false
        );
        
        LevelAttributeModifier.applyModifier(
            player,
            Attributes.ATTACK_SPEED,
            "Vampire",
            isDisguisePassiveAttributeSuppressed(player, Attributes.ATTACK_SPEED) ? 0 : level,
            getMaxLevel(),
            VampirismConfig.BALANCE.vpAttackSpeedMaxMod.get() * armorPenalty,
            0.5,
            AttributeModifier.Operation.MULTIPLY_BASE,
            false
        );
    }

    private class VisionStatus {
        private final SortedSet<IVampireVision> unlockedVisions = new TreeSet<>(
                Comparator.comparing(vision -> VampirismAPI.vampireVisionRegistry().getVisionId(vision)));
        private @Nullable ResourceLocation visionId;
        private @Nullable IVampireVision activeVision;

        private @Nullable IVampireVision getActiveVision() {
            return activeVision;
        }

        private void deactivate() {
            if (activeVision != null) {
                activeVision.onDeactivated(VampirePlayer.this);
                activeVision = null;
                visionId = null;
            }
        }

        private void deactivate(@NotNull IVampireVision vision) {
            if (activeVision == vision) {
                deactivate();
            }
        }

        private void tick() {
            if (activeVision != null) {
                activeVision.tick(VampirePlayer.this);
                if (!activeVision.isEnabled()) {
                    deactivate();
                    if (!isRemote()) {
                        syncToClients();
                    }
                }
            }
        }

        private void switchVision() {
            List<IVampireVision> visions = VampirismAPI.vampireVisionRegistry().getVisions().stream()
                    .filter(unlockedVisions::contains)
                    .toList();
            int newIndex = activeVision == null ? 0 : visions.indexOf(activeVision) + 1;
            activate(newIndex >= visions.size() ? null : visions.get(newIndex));
        }

        private void unlockVision(@NotNull IVampireVision vision) {
            VampirismAPI.vampireVisionRegistry().getVisionId(vision);
            unlockedVisions.add(vision);
        }

        private void lockVision(@NotNull IVampireVision vision) {
            deactivate(vision);
            unlockedVisions.remove(vision);
        }

        private void activate(@Nullable IVampireVision vision) {
            if (activeVision == vision) {
                return;
            }
            if (vision != null && !unlockedVisions.contains(vision)) {
                return;
            }
            if (activeVision != null) {
                deactivate();
            }
            if (vision != null) {
                if (!vision.isEnabled()) {
                    return;
                }
                activeVision = vision;
                activeVision.onActivated(VampirePlayer.this);
                visionId = VampirismAPI.vampireVisionRegistry().getVisionId(vision);
            } else {
                activeVision = null;
                visionId = null;
            }
            if (!isRemote()) {
                syncToClients();
            }
        }

        private @NotNull CompoundTag createTag() {
            CompoundTag tag = new CompoundTag();
            if (visionId == null) {
                tag.putBoolean("hasVision", false);
            } else {
                tag.putBoolean("hasVision", true);
                tag.putString(activeVision != null ? "vision" : "visionId", visionId.toString());
            }
            return tag;
        }

        private void readTag(@NotNull CompoundTag tag) {
            if (!tag.getBoolean("hasVision")) {
                deactivate();
                activeVision = null;
                visionId = null;
                return;
            }
            if (tag.contains("vision")) {
                activate(VampirismAPI.vampireVisionRegistry().getVision(new ResourceLocation(tag.getString("vision"))));
            } else if (tag.contains("visionId")) {
                deactivate();
                visionId = new ResourceLocation(tag.getString("visionId"));
            }
        }
    }

    private void startFeedingSound(@NotNull String phase) {
        if (!isRemote()) {
            return;
        }
        if (ModSounds.VAMPIRE_FEEDING() == null || ModSounds.VAMPIRE_FEEDING().get() == null) {
            soundDebug("blood drink player={} phase={} played=false reason=missing_sound_event side=client",
                    player.getGameProfile().getName(), phase);
            return;
        }
        if (feedingSoundReference == null || !feedingSoundReference.isPlaying()) {
            feedingSoundReference = VampLib.proxy.createSoundReference(
                    ModSounds.VAMPIRE_FEEDING().get(),
                    SoundSource.PLAYERS,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    0.8f,
                    1.0f
            );
            feedingSoundReference.startPlaying();
            soundDebug("blood drink player={} target={} phase={} soundEvent={} side=client played=true reason=start",
                    player.getGameProfile().getName(),
                    feed_victim,
                    phase,
                    "vampirism:entity.vampire_feeding");
        } else {
            soundDebug("blood drink player={} target={} phase={} soundEvent={} side=client played=false reason=already_playing",
                    player.getGameProfile().getName(),
                    feed_victim,
                    phase,
                    "vampirism:entity.vampire_feeding");
        }
    }

    private void stopFeedingSound(@NotNull String phase) {
        if (feedingSoundReference != null) {
            feedingSoundReference.stopPlaying();
            feedingSoundReference = null;
            soundDebug("blood drink player={} target={} phase={} soundEvent={} side=client played=true reason=stop",
                    player.getGameProfile().getName(),
                    feed_victim,
                    phase,
                    "vampirism:entity.vampire_feeding");
        }
    }

    private static void soundDebug(@NotNull String message, Object... args) {
        if (SOUND_DEBUG) {
            LOGGER.info("[VAMPIRISM SOUND DEBUG] " + message, args);
        }
    }
}
