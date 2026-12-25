package de.teamlapen.vampirism.blockentity;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IAggressiveVillager;
import de.teamlapen.vampirism.api.entity.ICaptureIgnore;
import de.teamlapen.vampirism.api.entity.ITaskMasterEntity;
import de.teamlapen.vampirism.api.entity.IVillageCaptureEntity;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.api.world.ICaptureAttributes;
import de.teamlapen.vampirism.api.world.ITotem;
import de.teamlapen.vampirism.api.event.VampirismVillageEvent;
import de.teamlapen.vampirism.blocks.TotemBaseBlock;
import de.teamlapen.vampirism.blocks.TotemTopBlock;
import de.teamlapen.vampirism.blocks.TotemRemovalPolicy;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModBiomes;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.VampirismComponents;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import de.teamlapen.vampirism.particle.GenericParticleOptions;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.hunter.AggressiveVillagerEntity;
import de.teamlapen.vampirism.entity.hunter.DummyHunterTrainerEntity;
import de.teamlapen.vampirism.entity.hunter.HunterBaseEntity;
import de.teamlapen.vampirism.entity.hunter.HunterTrainerEntity;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import de.teamlapen.vampirism.util.VampirismEventFactory;
import de.teamlapen.vampirism.world.FactionVillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.Util;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

public class TotemBlockEntity extends BlockEntity implements ITotem, ICaptureAttributes {
    private static final Logger LOGGER = LogManager.getLogger(TotemBlockEntity.class);
    private static final boolean VILLAGE_DEBUG = Boolean.getBoolean("vampirism.villageDebug");
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    private static final boolean JOIN_DEBUG = Boolean.getBoolean("vampirism.joinDebug");
    private static final RandomSource RNG = RandomSource.create();
    private static final int DEFAULT_CAPTURE_DURATION = 24_000;
    private static final int MAX_CAPTURE_MOBS_PER_FACTION = 5;
    private static final int FORGE_INITIAL_VILLAGE_POI_RADIUS = 50;
    private static final int FORGE_CONNECTED_VILLAGE_POI_RADIUS = 40;
    private static final int FORGE_POI_AREA_INFLATE = 25;
    private static final TagKey<PoiType> HAS_FACTION_POI = TagKey.create(
            Registries.POINT_OF_INTEREST_TYPE, new ResourceLocation("vampirism", "has_faction"));
    private static final int POPULATION_CONVERSION_CHECK_INTERVAL = 40;
    private static final long RANDOM_RAID_COOLDOWN_TICKS = 12_000L;
    private static final boolean SUN_VILLAGE_DEBUG = Boolean.getBoolean("vampirism.sunVillageDebug");

    private final ServerBossEvent captureInfo = new ServerBossEvent(
            Component.translatable("text.vampirism.village.bossinfo.capture"),
            BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.PROGRESS);
    private static final RaidBarAudience<ServerLevel, TotemBlockEntity, ServerPlayer> RAID_HUD =
            new RaidBarAudience<>(t -> t.captureInfo.getPlayers(),
                    (t, p) -> t.captureInfo.addPlayer(p), (t, p) -> t.captureInfo.removePlayer(p));

    private boolean complete;
    private boolean insideVillage;
    private boolean isDisabled;
    private @Nullable IFaction<?> controllingFaction;
    private @Nullable IFaction<?> capturingFaction;
    private @Nullable IFaction<?> forcedFaction;
    private int forcedFactionTimer;
    private CapturePhase phase = CapturePhase.PHASE_1_NEUTRAL;
    private int captureTimer;
    private int captureAbortTimer;
    private int captureDuration;
    private int captureForceTargetTimer;
    private int badOmenLevel = -1;
    private long timeSinceLastRaid;
    private float strengthRatio = 0.5F;
    private long beamRenderCounter;
    private float beamRenderScale;
    private AABB villageArea;
    private AABB villageAreaReduced;
    private Set<BlockPos> villagePoiPositions;
    private CompletableFuture<BlockPos> closestVampireForest;

    public TotemBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.TOTEM, pos, state);
        this.captureInfo.setVisible(false);
        this.villageArea = new AABB(pos).inflate(48.0D, 16.0D, 48.0D);
        this.villageAreaReduced = new AABB(pos).inflate(24.0D, 8.0D, 24.0D);
    }

    public static void clientTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull TotemBlockEntity blockEntity) {
        if (level.getGameTime() % 10 == 7 && blockEntity.controllingFaction != null) {
            ModParticles.spawnParticlesClient(level,
                    new GenericParticleOptions(new ResourceLocation("minecraft", "generic_4"), 20,
                            blockEntity.controllingFaction.getColor(), 0.2F),
                    pos.getX(), pos.getY(), pos.getZ(), 3, 30, level.random);
        }
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull TotemBlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (blockEntity.isDisabled) {
            debug("duplicate totem removed pos={} reason=disabled", pos);
            level.destroyBlock(pos, true);
            if (level.getBlockState(pos.below()).getBlock() instanceof TotemBaseBlock) {
                level.destroyBlock(pos.below(), true);
            }
            return;
        }
        if (level.getGameTime() % 20 == 0) {
            blockEntity.updateTileStatus();
        }
        setupVampireForestSearch(blockEntity, serverLevel, pos);
        if (blockEntity.forcedFaction != null) {
            if (!blockEntity.complete || !blockEntity.insideVillage || blockEntity.isDisabled || blockEntity.isRemoved()) {
                blockEntity.forcedFaction = null;
                blockEntity.forcedFactionTimer = 0;
            } else if (blockEntity.forcedFactionTimer > 0) {
                if (blockEntity.forcedFactionTimer == 1) {
                    blockEntity.breakCapture();
                }
                blockEntity.forcedFactionTimer--;
            } else {
                IFaction<?> faction = blockEntity.forcedFaction;
                blockEntity.forcedFaction = null;
                blockEntity.capturingFaction = faction;
                blockEntity.completeCapture(false);
            }
        }
        if (blockEntity.capturingFaction != null) {
            if (level.getGameTime() % 20 == 0) {
                blockEntity.tickCapture(serverLevel);
                blockEntity.setChanged();
            }
        } else {
            if (level.getGameTime() % POPULATION_CONVERSION_CHECK_INTERVAL == 0) {
                blockEntity.tryConvertGeneratedVillagePopulation(serverLevel);
            }
            blockEntity.clearBossbarPlayers("inactive");
            if (blockEntity.complete && blockEntity.insideVillage && !blockEntity.isDisabled
                    && !blockEntity.isRemoved() && blockEntity.villagePoiPositions != null
                    && !blockEntity.villagePoiPositions.isEmpty()) {
                blockEntity.timeSinceLastRaid++;
                if (serverLevel.getGameTime() % 20 == 7) {
                    blockEntity.tryRandomVillageRaid(serverLevel);
                    blockEntity.trySpawnTaskMaster(serverLevel, (int) (serverLevel.getGameTime() / 20));
                }
            }
        }
    }

    private static void setupVampireForestSearch(@NotNull TotemBlockEntity blockEntity,
                                                  @NotNull ServerLevel level,
                                                  @NotNull BlockPos center) {
        if (blockEntity.closestVampireForest == null) {
            blockEntity.closestVampireForest = CompletableFuture.supplyAsync(
                    Util.wrapThreadWithTaskName("Find vampire forest", () -> {
                        var location = level.findClosestBiome3d(
                                biome -> biome.is(ModBiomes.VAMPIRE_FOREST), center, 5000, 8, 16);
                        return location == null ? null : location.getFirst();
                    }), Util.backgroundExecutor())
                    .handle((result, exception) -> result);
        }
    }

    @Override
    public Optional<BlockPos> getVampireForestLocation() {
        if (closestVampireForest == null || !closestVampireForest.isDone()) {
            return Optional.empty();
        }
        return Optional.ofNullable(closestVampireForest.join());
    }

    public void initiateCapture(@NotNull Player player) {
        if (!(level instanceof ServerLevel serverLevel) || !player.isAlive()) {
            return;
        }
        updateTileStatus();
        IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(player);
        if (!capturePreconditions(faction, player::displayClientMessage)) {
            return;
        }
        boolean started = FactionVillageData.get(serverLevel).startCapture(
                worldPosition,
                factionId(controllingFaction),
                faction.getID(),
                DEFAULT_CAPTURE_DURATION);
        if (!started) {
            debug("capture start blocked pos={} attacker={} defender={} reason=world-data-reject",
                    worldPosition, faction.getID(), factionId(controllingFaction));
            player.displayClientMessage(Component.translatable("text.vampirism.village.same_faction"), true);
            return;
        }
        this.capturingFaction = faction;
        this.captureTimer = 0;
        this.captureAbortTimer = 0;
        this.captureDuration = DEFAULT_CAPTURE_DURATION;
        this.captureForceTargetTimer = 0;
        this.badOmenLevel = -1;
        this.calculateAttackStrength(this.badOmenLevel, -1.0F);
        this.timeSinceLastRaid = 0;
        this.phase = controllingFaction == null ? CapturePhase.PHASE_1_NEUTRAL : CapturePhase.PHASE_1_OPPOSITE;
        debug("capture started pos={} attacker={} defender={} phase={} bossbar={}",
                worldPosition, faction.getID(), factionId(controllingFaction), phase,
                Component.translatable("text.vampirism.village.bossinfo.raid", faction.getName()).getString());
        notifyNearbyPlayers(controllingFaction == null
                ? Component.translatable("text.vampirism.village.neutral_village_under_attack", faction.getNamePlural())
                : Component.translatable("text.vampirism.village.faction_village_under_attack",
                        controllingFaction.getNamePlural(), faction.getNamePlural()));
        makeAggressive(serverLevel);
        setChanged();
    }

    /**
     * Starts a faction capture without a player actor, using the same admission and state owners as manual starts.
     */
    private void initiateCapture(@NotNull IFaction<?> faction,
                                 @Nullable BiConsumer<Component, Boolean> feedback,
                                 int requestedBadOmenLevel,
                                 float strengthModifier) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        updateTileStatus();
        BiConsumer<Component, Boolean> actualFeedback = feedback == null ? (message, overlay) -> { } : feedback;
        if (!capturePreconditions(faction, actualFeedback)) {
            return;
        }
        if (!FactionVillageData.get(serverLevel).startCapture(
                worldPosition, factionId(controllingFaction), faction.getID(), DEFAULT_CAPTURE_DURATION)) {
            return;
        }

        capturingFaction = faction;
        captureTimer = 0;
        captureAbortTimer = 0;
        captureDuration = DEFAULT_CAPTURE_DURATION;
        captureForceTargetTimer = 0;
        calculateAttackStrength(requestedBadOmenLevel, strengthModifier);
        timeSinceLastRaid = 0;
        phase = controllingFaction == null ? CapturePhase.PHASE_1_NEUTRAL : CapturePhase.PHASE_1_OPPOSITE;
        notifyNearbyPlayers(controllingFaction == null
                ? Component.translatable("text.vampirism.village.neutral_village_under_attack", faction.getNamePlural())
                : Component.translatable("text.vampirism.village.faction_village_under_attack",
                        controllingFaction.getNamePlural(), faction.getNamePlural()));
        makeAggressive(serverLevel);
        setChanged();
    }

    private void tryRandomVillageRaid(@NotNull ServerLevel serverLevel) {
        if (timeSinceLastRaid <= RANDOM_RAID_COOLDOWN_TICKS
                || serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        Double configuredChance = VampirismConfig.BALANCE.viRandomRaidChance.get();
        if (configuredChance == null || !Double.isFinite(configuredChance)) {
            return;
        }
        double chance = Mth.clamp(configuredChance, 0.0D, 1.0D);
        if (!(serverLevel.random.nextFloat() < chance)) {
            return;
        }

        List<IFaction<?>> eligibleFactions = new ArrayList<>();
        for (IFaction<?> candidate : VampirismAPI.factionRegistry().getFactions()) {
            if (candidate != null && candidate != controllingFaction) {
                eligibleFactions.add(candidate);
            }
        }
        if (eligibleFactions.isEmpty()) {
            return;
        }
        IFaction<?> faction = eligibleFactions.get(serverLevel.random.nextInt(eligibleFactions.size()));
        initiateCapture(faction, null, 0, -1.0F);
    }

    /** Replenishes residents below the Forge bed cap and checks for a TaskMaster every 16 seconds. */
    private void trySpawnTaskMaster(@NotNull ServerLevel serverLevel, int timeInSeconds) {
        if (timeInSeconds % 16 != 0
                || !TaskMasterSpawnPolicy.isEligibleVillage(complete, insideVillage, isDisabled, isRemoved(),
                controllingFaction != null, capturingFaction != null)) {
            return;
        }

        int bedSearchRadius = ((int) Math.sqrt(Math.pow(villageArea.getXsize(), 2) + Math.pow(villageArea.getZsize(), 2))) / 2;
        int beds = (int) serverLevel.getPoiManager()
                .getInRange(type -> type.is(PoiTypes.HOME), worldPosition, bedSearchRadius, PoiManager.Occupancy.ANY)
                .count();
        int maximumVillagers = Math.min(beds, VampirismConfig.BALANCE.viMaxVillagerRespawn.get());
        int villagers = serverLevel.getEntitiesOfClass(Villager.class, villageArea.inflate(20)).size();
        if (VillageVillagerSpawnPolicy.shouldReplenish(villagers, maximumVillagers)) {
            boolean vampireOwned = sameFaction(controllingFaction, VReference.VAMPIRE_FACTION);
            boolean conversionRoll = vampireOwned && serverLevel.random.nextBoolean();
            boolean converted = VillageVillagerSpawnPolicy.shouldSpawnConvertedVillager(vampireOwned, conversionRoll);
            Villager villager = converted
                    ? ModEntities.VILLAGER_CONVERTED.create(serverLevel)
                    : EntityType.VILLAGER.create(serverLevel);
            if (villager != null) {
                boolean poisonousBlood = VillageVillagerSpawnPolicy.shouldHavePoisonousBlood(
                        sameFaction(controllingFaction, VReference.HUNTER_FACTION));
                VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                        .ifPresent(creature -> creature.setPoisonousBlood(poisonousBlood));
                UtilLib.spawnEntityInWorld(serverLevel, villageAreaReduced, villager, 50, List.of(), MobSpawnType.EVENT);
            }
        }
        boolean spawnTaskMaster = TaskMasterSpawnPolicy.shouldAttemptSpawn(villagers, maximumVillagers, RNG.nextInt(6));

        // Match Forge's loaded-entity guard. TaskMasters are persistent and do not despawn at a distance.
        if (!spawnTaskMaster || !serverLevel.getEntitiesOfClass(VampirismEntity.class, villageArea,
                entity -> entity instanceof ITaskMasterEntity).isEmpty()) {
            return;
        }

        var entityType = controllingFaction.getVillageData().getTaskMasterEntity();
        if (entityType == null) {
            return;
        }
        ITaskMasterEntity taskMaster = entityType.create(serverLevel);
        if (taskMaster == null) {
            return;
        }
        taskMaster.setHome(villageAreaReduced);
        UtilLib.spawnEntityInWorld(serverLevel, villageAreaReduced, (net.minecraft.world.entity.Entity) taskMaster,
                25, List.of(), MobSpawnType.EVENT);
    }

    /**
     * Starts a capture from faction Bad Omen, or upgrades a matching active raid.
     * A found-target new-start attempt consumes Bad Omen even if its preconditions or admission reject the start.
     */
    public boolean initiateCaptureOrIncreaseBadOmenLevel(@NotNull IFaction<?> faction, int incomingBadOmenLevel) {
        if (!(level instanceof ServerLevel serverLevel)
                || !serverLevel.isPositionEntityTicking(worldPosition)
                || !isEligibleBadOmenTarget()
                || faction == controllingFaction) {
            return false;
        }

        int boundedIncomingLevel = Mth.clamp(incomingBadOmenLevel, 0, 5);
        if (capturingFaction != null) {
            if (capturingFaction != faction) {
                return false;
            }
            if (phase == CapturePhase.PHASE_1_OPPOSITE) {
                badOmenLevel = Mth.clamp(badOmenLevel + boundedIncomingLevel, 0, 5);
                calculateAttackStrength(badOmenLevel, 0.0F);
                captureTimer /= 2;
                setChanged();
            }
            return true;
        }

        updateTileStatus();
        if (!isEligibleBadOmenTarget() || !capturePreconditions(faction, (message, overlay) -> { })) {
            return true;
        }
        if (!FactionVillageData.get(serverLevel).startCapture(
                worldPosition, factionId(controllingFaction), faction.getID(), DEFAULT_CAPTURE_DURATION)) {
            return true;
        }

        capturingFaction = faction;
        captureTimer = 0;
        captureAbortTimer = 0;
        captureDuration = DEFAULT_CAPTURE_DURATION;
        captureForceTargetTimer = 0;
        badOmenLevel = boundedIncomingLevel;
        calculateAttackStrength(badOmenLevel, 0.0F);
        timeSinceLastRaid = 0;
        phase = controllingFaction == null ? CapturePhase.PHASE_1_NEUTRAL : CapturePhase.PHASE_1_OPPOSITE;
        notifyNearbyPlayers(controllingFaction == null
                ? Component.translatable("text.vampirism.village.neutral_village_under_attack", faction.getNamePlural())
                : Component.translatable("text.vampirism.village.faction_village_under_attack",
                        controllingFaction.getNamePlural(), faction.getNamePlural()));
        makeAggressive(serverLevel);
        setChanged();
        return true;
    }

    private void calculateAttackStrength(int requestedBadOmenLevel, float strengthModifier) {
        badOmenLevel = Mth.clamp(requestedBadOmenLevel, -1, 5);
        int eventLevel = badOmenLevel - 1;
        float defaultDefenderStrength = 1.0F;
        float defaultAttackerStrength = 1.0F;
        if (eventLevel >= 0) {
            defaultAttackerStrength += 0.25F + 0.4375F * eventLevel;
        }
        if (strengthModifier > 0.0F) {
            defaultAttackerStrength += strengthModifier;
        } else {
            defaultDefenderStrength -= strengthModifier;
        }
        if (!hasValidRaidStrengths(defaultAttackerStrength, defaultDefenderStrength)) {
            defaultAttackerStrength = 1.0F;
            defaultDefenderStrength = 1.0F;
        }

        VampirismVillageEvent.DefineRaidStrength event = VampirismEventFactory.fireDefineRaidStrengthEvent(
                this, eventLevel, defaultDefenderStrength, defaultAttackerStrength);
        float attackerStrength = event.getAttackStrength();
        float defenderStrength = event.getDefendStrength();
        if (!hasValidRaidStrengths(attackerStrength, defenderStrength)) {
            attackerStrength = defaultAttackerStrength;
            defenderStrength = defaultDefenderStrength;
        }
        this.strengthRatio = attackerStrength / (attackerStrength + defenderStrength);
    }

    private static boolean hasValidRaidStrengths(float attackerStrength, float defenderStrength) {
        float totalStrength = attackerStrength + defenderStrength;
        return Float.isFinite(attackerStrength)
                && Float.isFinite(defenderStrength)
                && attackerStrength >= 0.0F
                && defenderStrength >= 0.0F
                && Float.isFinite(totalStrength)
                && totalStrength > 0.0F;
    }

    public boolean isEligibleBadOmenTarget() {
        return level instanceof ServerLevel && complete && insideVillage && !isDisabled && !isRemoved();
    }

    public boolean hasVillagePoiSnapshot() {
        return villagePoiPositions != null;
    }

    /** Returns -1 when the POI snapshot has not been computed yet. */
    public int getCachedVillagePoiCount() {
        return villagePoiPositions == null ? -1 : villagePoiPositions.size();
    }

    public boolean isComplete() {
        return complete;
    }

    public boolean isInsideVillage() {
        return insideVillage;
    }

    public boolean isDisabled() {
        return isDisabled;
    }

    public @NotNull String getCapturePhaseName() {
        return phase.name();
    }

    public int getCaptureTimerTicks() {
        return captureTimer;
    }

    public int getCaptureDurationTicks() {
        return captureDuration;
    }

    public int getCaptureAbortTimerTicks() {
        return captureAbortTimer;
    }

    public boolean hasVillagePoi(@NotNull ServerLevel serverLevel, @NotNull BlockPos poiPosition) {
        if (level != serverLevel || !serverLevel.isPositionEntityTicking(worldPosition)) {
            return false;
        }
        if (villagePoiPositions == null) {
            cacheVillagePoiPositions(getVillagePointsOfInterest(serverLevel));
        }
        return villagePoiPositions.contains(poiPosition);
    }

    public boolean canPlayerRemoveBlock(@NotNull Player player) {
        return canPlayerRemoveBlock(player, true);
    }

    public boolean canPlayerRemoveBlock(@NotNull Player player, boolean notify) {
        IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(player);
        boolean sameControllingFaction = faction == controllingFaction;
        boolean mayRemove = TotemRemovalPolicy.canRemove(player.getAbilities().instabuild, player.isAlive(),
                sameControllingFaction, faction == capturingFaction,
                controllingFaction != null, capturingFaction != null);
        if (!mayRemove && notify && player.isAlive() && !player.getAbilities().instabuild) {
            String message = sameControllingFaction && capturingFaction != null
                    ? "text.vampirism.village.totem_destroy.fail_other_capturing"
                    : "text.vampirism.village.totem_destroy.fail_other_faction";
            player.displayClientMessage(Component.translatable(message), true);
        }
        return mayRemove;
    }

    public void notifyNearbyPlayers(@NotNull Component message) {
        if (level == null) {
            return;
        }
        for (Player player : level.players()) {
            if (player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ())
                    <= VampirismConfig.BALANCE.viNotifyDistanceSQ.get()) {
                player.displayClientMessage(message, true);
            }
        }
    }

    /** Same six-second glowing effect as the original's player-rung raid bell. */
    public void ringBell(@NotNull Player player) {
        if (!(level instanceof ServerLevel serverLevel) || player.level() != serverLevel
                || capturingFaction == null || !isEligibleBadOmenTarget() || !player.isAlive()
                || player.isSpectator()) {
            return;
        }
        VillageRaidFeedbackPolicy.Side viewer = raidSide(VampirismAPI.factionRegistry().getFaction(player));
        for (LivingEntity entity : serverLevel.getEntitiesOfClass(LivingEntity.class, villageArea)) {
            if (!entity.isAlive() || entity instanceof ICaptureIgnore || entity.isSpectator()) {
                continue;
            }
            IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(entity);
            if (VillageRaidFeedbackPolicy.shouldGlow(viewer, raidSide(faction))) {
                entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120));
            }
        }
    }

    private VillageRaidFeedbackPolicy.Side raidSide(@Nullable IFaction<?> faction) {
        return VillageRaidFeedbackPolicy.side(sameFaction(faction, capturingFaction),
                sameFaction(faction, controllingFaction));
    }

    public void onRemovedNotDueToChunkUnload() {
        clearArtificialVampireFogArea();
        if (level instanceof ServerLevel serverLevel) {
            FactionVillageData.get(serverLevel).remove(worldPosition);
        }
        clearBossbarPlayers("totem removed");
    }

    @Override
    public void setRemoved() {
        // Chunk unload also disposes this particular ServerBossEvent. Remove
        // its packet ID from clients, without aborting the saved raid.
        clearBossbarPlayers("totem unloaded or removed");
        clearArtificialVampireFogArea();
        super.setRemoved();
    }

    public void updateTileStatus() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState state = getBlockState();
        this.complete = state.getBlock() instanceof TotemTopBlock
                && level.getBlockState(worldPosition.below()).getBlock() instanceof TotemBaseBlock;
        Set<PoiRecord> villagePois = getVillagePointsOfInterest(serverLevel);
        boolean villageStructure = updateVillageArea(serverLevel, villagePois);

        IFaction<?> previousFaction = controllingFaction;
        if (state.getBlock() instanceof TotemTopBlock top && top.getFactionId() != null) {
            IFaction<?> blockFaction = VampirismAPI.factionRegistry().getFactionByID(top.getFactionId());
            if (blockFaction != null && blockFaction != controllingFaction) {
                this.controllingFaction = blockFaction;
            }
        }
        this.insideVillage = this.complete
                && !villagePois.isEmpty()
                && (villageStructure || de.teamlapen.vampirism.util.TotemHelper.isVillage(
                        de.teamlapen.vampirism.util.TotemHelper.getVillageStats(villagePois, serverLevel),
                        controllingFaction != null || capturingFaction != null) == 7);
        if (this.complete && !this.insideVillage && controllingFaction != null) {
            setControllingFaction(null);
        }

        FactionVillageData data = FactionVillageData.get(serverLevel);
        Vec3 center = Vec3.atCenterOf(worldPosition);
        Optional<FactionVillageData.VillageEntry> overlapping = data.findVillageContaining(center)
                .filter(entry -> !entry.getPos().equals(worldPosition));
        boolean wasDisabled = isDisabled;
        isDisabled = overlapping.isPresent();
        if (isDisabled) {
            if (capturingFaction != null) {
                abortCapture();
            }
            clearBossbarPlayers("duplicate totem disabled");
            data.remove(worldPosition);
            FactionVillageData.VillageEntry entry = overlapping.get();
            debug("duplicate totem detected pos={} complete={} insideVillage={} owner={} capturing={} existingPos={} existingOwner={} existingCapturing={} capture=rejected reason=duplicate_totem",
                    worldPosition,
                    complete,
                    insideVillage,
                    factionId(controllingFaction),
                    factionId(capturingFaction),
                    entry.getPos(),
                    entry.getOwner(),
                    entry.getCapturing());
        } else {
            data.updateArea(worldPosition, villageArea);
            data.updateOwner(worldPosition, factionId(controllingFaction));
        }
        if (!sameFactionOrBothNull(previousFaction, controllingFaction)) {
            debug("totem faction resolved pos={} block={} complete={} insideVillage={} owner={}",
                    worldPosition, state.getBlock(), complete, insideVillage, factionId(controllingFaction));
        }
        if (wasDisabled != isDisabled) {
            debug("totem disable state changed pos={} disabled={} owner={} capturing={}",
                    worldPosition, isDisabled, factionId(controllingFaction), factionId(capturingFaction));
        }
        setChanged();
    }

    private boolean capturePreconditions(@Nullable IFaction<?> faction,
                                         @NotNull java.util.function.BiConsumer<Component, Boolean> feedback) {
        if (faction == null) {
            feedback.accept(Component.translatable("text.vampirism.village.no_faction"), true);
            return false;
        }
        if (!complete) {
            feedback.accept(Component.translatable("text.vampirism.village.missing_components"), true);
            return false;
        }
        if (!insideVillage) {
            if (level instanceof ServerLevel serverLevel) {
                var stats = de.teamlapen.vampirism.util.TotemHelper.getVillageStats(
                        getVillagePointsOfInterest(serverLevel), serverLevel);
                int status = de.teamlapen.vampirism.util.TotemHelper.isVillage(
                        stats, controllingFaction != null || capturingFaction != null);
                MutableComponent message = Component.translatable("text.vampirism.village.missing_components");
                if ((status & 1) == 0) {
                    message.append("\n  - ");
                    message.append(Component.translatable("text.vampirism.village.missing_components.home"));
                    message.append(" " + stats.get(1) + "/" + de.teamlapen.vampirism.util.TotemHelper.MIN_HOMES);
                }
                if ((status & 2) == 0) {
                    message.append("\n  - ");
                    message.append(Component.translatable("text.vampirism.village.missing_components.workstations"));
                    message.append(" " + stats.get(2) + "/" + de.teamlapen.vampirism.util.TotemHelper.MIN_WORKSTATIONS);
                }
                if ((status & 4) == 0) {
                    message.append("\n  - ");
                    message.append(Component.translatable("text.vampirism.village.missing_components.villager"));
                    message.append(" " + stats.get(4) + "/" + de.teamlapen.vampirism.util.TotemHelper.MIN_VILLAGER);
                }
                feedback.accept(message, false);
            } else {
                feedback.accept(Component.translatable("text.vampirism.village.missing_components"), false);
            }
            return false;
        }
        if (isDisabled) {
            feedback.accept(Component.translatable("text.vampirism.village.othertotem"), true);
            debug("capture rejected pos={} attacker={} owner={} capturing={} reason=duplicate_totem",
                    worldPosition, factionId(faction), factionId(controllingFaction), factionId(capturingFaction));
            return false;
        }
        if (capturingFaction != null) {
            feedback.accept(Component.translatable("text.vampirism.village.capturing_in_progress"), true);
            return false;
        }
        if (faction == controllingFaction) {
            feedback.accept(Component.translatable("text.vampirism.village.same_faction"), true);
            return false;
        }
        VampirismVillageEvent.InitiateCapture event =
                VampirismEventFactory.fireInitiateCaptureEvent(this, faction);
        if (event.isCanceled()) {
            String message = event.getMessage();
            Component feedbackMessage = message == null || message.isBlank()
                    ? Component.translatable("text.vampirism.village.village_capture_aborted")
                    : Component.translatable(message);
            feedback.accept(feedbackMessage, true);
            return false;
        }
        return true;
    }

    private void completeCapture(boolean notify) {
        if (capturingFaction == null) {
            return;
        }
        IFaction<?> winner = capturingFaction;
        if (level instanceof ServerLevel serverLevel && sameFaction(winner, VReference.HUNTER_FACTION)) {
            applyHunterCapturePopulation(serverLevel, villageArea, villageAreaReduced);
        }
        if (level instanceof ServerLevel serverLevel) {
            updateTrainerForCapture(serverLevel, winner);
        }
        applyVictoryBonus(true);
        applyVillageConversion(winner);
        if (level instanceof ServerLevel serverLevel) {
            clearFactionVillagerProfessions(serverLevel);
        }
        setControllingFaction(winner);
        capturingFaction = null;
        captureTimer = 0;
        captureDuration = 0;
        clearBossbarPlayers("capture completed");
        if (level instanceof ServerLevel serverLevel) {
            FactionVillageData data = FactionVillageData.get(serverLevel);
            data.updateOwner(worldPosition, factionId(controllingFaction));
            data.markPopulationConverted(worldPosition, null);
            data.abortCapture(worldPosition);
        }
        debug("capture completed pos={} winner={} owner={}", worldPosition, winner.getID(), factionId(controllingFaction));
        if (notify) {
            notifyNearbyPlayers(Component.translatable("text.vampirism.village.village_captured_by", winner.getNamePlural()));
        }
        setChanged();
    }

    /** Mirrors Forge's updateTrainer call in the successful capture transition. */
    private void updateTrainerForCapture(@NotNull ServerLevel serverLevel, @NotNull IFaction<?> winner) {
        boolean capturedByHunters = sameFaction(winner, VReference.HUNTER_FACTION);
        if (capturedByHunters) {
            for (DummyHunterTrainerEntity oldTrainer : serverLevel.getEntitiesOfClass(
                    DummyHunterTrainerEntity.class, villageArea)) {
                replaceTrainer(serverLevel, oldTrainer, ModEntities.HUNTER_TRAINER);
            }
        } else {
            for (HunterTrainerEntity oldTrainer : serverLevel.getEntitiesOfClass(
                    HunterTrainerEntity.class, villageArea)) {
                replaceTrainer(serverLevel, oldTrainer, ModEntities.HUNTER_TRAINER_DUMMY);
            }
        }
    }

    private static void replaceTrainer(@NotNull ServerLevel serverLevel, @NotNull VampirismEntity oldTrainer,
                                       @NotNull EntityType<? extends VampirismEntity> replacementType) {
        VampirismEntity replacement = replacementType.create(serverLevel);
        if (replacement == null) {
            return;
        }
        replacement.restoreFrom(oldTrainer);
        replacement.setUUID(Mth.createInsecureUUID());
        replacement.setInvulnerable(true);
        if (!serverLevel.addFreshEntity(replacement)) {
            replacement.discard();
            return;
        }
        oldTrainer.discard();
    }

    private void clearFactionVillagerProfessions(@NotNull ServerLevel serverLevel) {
        for (Villager villager : serverLevel.getEntitiesOfClass(Villager.class, villageArea)) {
            boolean factionProfession = BuiltInRegistries.VILLAGER_PROFESSION
                    .getResourceKey(villager.getVillagerData().getProfession())
                    .flatMap(BuiltInRegistries.VILLAGER_PROFESSION::getHolder)
                    .map(holder -> holder.is(ModTags.Professions.HAS_FACTION))
                    .orElse(false);
            if (factionProfession) {
                villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.NONE));
            }
        }
    }

    public void abortCapture() {
        abortCapture(false);
    }

    /** Ends an active capture without treating it as a defense victory. */
    public void breakCapture() {
        capturingFaction = null;
        captureTimer = 0;
        captureAbortTimer = 0;
        captureDuration = 0;
        captureForceTargetTimer = 0;
        clearBossbarPlayers("capture broken");
        informEntitiesAboutCaptureStop();
        if (level instanceof ServerLevel serverLevel) {
            FactionVillageData.get(serverLevel).abortCapture(worldPosition);
        }
        debug("capture broken pos={} owner={}", worldPosition, factionId(controllingFaction));
        setChanged();
    }

    private void abortCapture(boolean genuineDefenseVictory) {
        if (capturingFaction != null) {
            applyVictoryBonus(false, genuineDefenseVictory);
        }
        capturingFaction = null;
        captureTimer = 0;
        captureAbortTimer = 0;
        captureDuration = 0;
        captureForceTargetTimer = 0;
        clearBossbarPlayers("capture aborted");
        informEntitiesAboutCaptureStop();
        if (level instanceof ServerLevel serverLevel) {
            FactionVillageData.get(serverLevel).abortCapture(worldPosition);
        }
        debug("capture aborted pos={} owner={}", worldPosition, factionId(controllingFaction));
        notifyNearbyPlayers(Component.translatable("text.vampirism.village.village_capture_aborted"));
        setChanged();
    }

    public boolean abortCaptureIfAttacker(@Nullable ResourceLocation attacker, @NotNull String reason) {
        if (attacker == null || capturingFaction == null || !attacker.equals(capturingFaction.getID())) {
            return false;
        }
        debug("capture aborted by lifecycle pos={} attacker={} reason={}", worldPosition, attacker, reason);
        abortCapture();
        return true;
    }

    public static void removeRaidHudViewer(ServerLevel level, ServerPlayer player) {
        RAID_HUD.removeIf(level, (totem, viewer) -> viewer == player);
    }

    public static void clearRaidHudInWorld(ServerLevel level) {
        RAID_HUD.removeIf(level, (totem, viewer) -> true);
    }

    public static void pruneRaidHudInWorld(ServerLevel level) {
        // Even a still-loaded totem may have stopped ticking at the simulation
        // boundary. A viewer who leaves must not depend on its next block tick.
        if (level.getGameTime() % 10 == 0) {
            RAID_HUD.removeIf(level, (totem, viewer) -> !totem.isRaidViewer(level, viewer));
        }
    }

    private boolean isRaidViewer(ServerLevel serverLevel, ServerPlayer player) {
        return !isRemoved() && capturingFaction != null && level == serverLevel
                && player.serverLevel() == serverLevel && !player.isRemoved() && player.isAlive()
                && !player.isSpectator() && player.connection != null
                && serverLevel.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && villageArea.inflate(16.0D).intersects(player.getBoundingBox());
    }

    private void applyVictoryBonus(boolean attackWin) {
        applyVictoryBonus(attackWin, false);
    }

    private void applyVictoryBonus(boolean attackWin, boolean genuineDefenseVictory) {
        if (level == null) {
            return;
        }
        IFaction<?> rewardedFaction = attackWin ? this.capturingFaction : this.controllingFaction;
        if (rewardedFaction == null && (attackWin || !genuineDefenseVictory)) {
            return;
        }
        for (Player player : level.players()) {
            if (player.isSpectator() || !this.villageArea.contains(player.position())) {
                continue;
            }
            IFaction<?> playerFaction = VampirismAPI.factionRegistry().getFaction(player);
            if (playerFaction != rewardedFaction) {
                continue;
            }
            if (genuineDefenseVictory && !attackWin && level instanceof ServerLevel) {
                player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 48000,
                        Math.max(this.badOmenLevel - 1, 0), false, false, true));
            }
            player.awardStat(ModStats.win_village_capture);
            player.awardStat(attackWin ? ModStats.capture_village : ModStats.defend_village);
            if (LORD_DEBUG && player instanceof ServerPlayer serverPlayer) {
                int newValue = serverPlayer.getStats().getValue(Stats.CUSTOM.get(ModStats.win_village_capture));
                LOGGER.info("[VAMPIRISM LORD DEBUG] raid win stat awarded player={} village={} mode={} stat={} newValue={}",
                        serverPlayer.getGameProfile().getName(),
                        worldPosition,
                        attackWin ? "attack" : "defense",
                        ModStats.win_village_capture,
                        newValue);
            }
        }
    }

    private void setControllingFaction(@Nullable IFaction<?> faction) {
        this.controllingFaction = faction;
        if (level != null && getBlockState().getBlock() instanceof TotemTopBlock top) {
            Block newBlock = blockForFaction(faction, top.isCrafted());
            if (newBlock != getBlockState().getBlock()) {
                level.setBlock(worldPosition, newBlock.defaultBlockState(), 3);
            }
        }
    }

    /**
     * Schedule the same short forced-ownership transition used by the Forge test command.
     * This intentionally bypasses normal raid admission, but only for a currently valid,
     * loaded village totem selected by the guarded test command.
     */
    public boolean setForcedFaction(@NotNull IFaction<?> faction) {
        if (!(level instanceof ServerLevel) || isRemoved() || !complete || !insideVillage || isDisabled
                || villagePoiPositions == null || villagePoiPositions.isEmpty()) {
            return false;
        }
        forcedFaction = faction;
        forcedFactionTimer = 5;
        setChanged();
        return true;
    }

    private static @NotNull Block blockForFaction(@Nullable IFaction<?> faction, boolean crafted) {
        if (faction == null) {
            return crafted ? ModBlocks.TOTEM_TOP_CRAFTED : ModBlocks.TOTEM_TOP;
        }
        ResourceLocation id = faction.getID();
        if (VReference.VAMPIRE_FACTION != null && id.equals(VReference.VAMPIRE_FACTION.getID())) {
            return crafted ? ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED : ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE;
        }
        if (VReference.HUNTER_FACTION != null && id.equals(VReference.HUNTER_FACTION.getID())) {
            return crafted ? ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER_CRAFTED : ModBlocks.TOTEM_TOP_VAMPIRISM_HUNTER;
        }
        return crafted ? ModBlocks.TOTEM_TOP_CRAFTED : ModBlocks.TOTEM_TOP;
    }

    private static @Nullable ResourceLocation factionId(@Nullable IFaction<?> faction) {
        return faction == null ? null : faction.getID();
    }

    private boolean updateVillageArea(@NotNull ServerLevel serverLevel, @NotNull Set<PoiRecord> pois) {
        cacheVillagePoiPositions(pois);
        AABB area = getAabbAroundPois(pois).orElseGet(() -> new AABB(worldPosition));
        Optional<StructureStart> start = UtilLib.getStructureStartAt(serverLevel, worldPosition, StructureTags.VILLAGE);
        if (start.isPresent()) {
            area = area.minmax(UtilLib.MBtoAABB(start.get().getBoundingBox()));
        }
        this.villageArea = area;
        this.villageAreaReduced = area.inflate(-30.0D, -10.0D, -30.0D);
        sunVillageDebug("villageArea update pos={} poiCount={} structure={} min=({}, {}, {}) max=({}, {}, {}) size=({}, {}, {})",
                worldPosition,
                pois.size(),
                start.isPresent(),
                area.minX, area.minY, area.minZ,
                area.maxX, area.maxY, area.maxZ,
                area.getXsize(), area.getYsize(), area.getZsize());
        return start.isPresent();
    }

    private void cacheVillagePoiPositions(@NotNull Set<PoiRecord> pois) {
        Set<BlockPos> positions = new HashSet<>();
        for (PoiRecord poi : pois) {
            positions.add(poi.getPos().immutable());
        }
        villagePoiPositions = positions;
    }

    private @NotNull Set<PoiRecord> getVillagePointsOfInterest(@NotNull ServerLevel serverLevel) {
        PoiManager manager = serverLevel.getPoiManager();
        Set<PoiRecord> finished = new HashSet<>();
        Set<PoiRecord> points = new HashSet<>();
        manager.getInRange(holder -> !holder.is(HAS_FACTION_POI), worldPosition,
                FORGE_INITIAL_VILLAGE_POI_RADIUS, PoiManager.Occupancy.ANY).forEach(points::add);
        while (!points.isEmpty()) {
            Set<PoiRecord> current = new HashSet<>(points);
            points.clear();
            for (PoiRecord poi : current) {
                manager.getInRange(holder -> !holder.is(HAS_FACTION_POI), poi.getPos(),
                        FORGE_CONNECTED_VILLAGE_POI_RADIUS, PoiManager.Occupancy.ANY).forEach(candidate -> {
                    if (!finished.contains(candidate)
                            && candidate.getPos().closerThan(worldPosition, VampirismConfig.BALANCE.viMaxTotemRadius.get())) {
                        points.add(candidate);
                    }
                    finished.add(candidate);
                });
            }
        }
        return finished;
    }

    private static @NotNull Optional<AABB> getAabbAroundPois(@NotNull Set<PoiRecord> pois) {
        return pois.stream()
                .map(poi -> new AABB(poi.getPos()).inflate(FORGE_POI_AREA_INFLATE))
                .reduce(AABB::minmax);
    }

    private void tickCapture(@NotNull ServerLevel serverLevel) {
        List<LivingEntity> entities = serverLevel.getEntitiesOfClass(LivingEntity.class, villageArea);
        updateBossInfo(serverLevel);
        CaptureStats stats = assignVillageRolesAndCount(entities);
        if (stats.currentAttacker == 0) {
            captureAbortTimer++;
        } else {
            captureAbortTimer = 0;
        }
        captureTimer++;
        captureDuration--;
        if (phase == CapturePhase.PHASE_2) {
            captureForceTargetTimer++;
        }
        if (captureDuration <= 0 || captureAbortTimer > 10) {
            abortCapture(true);
            return;
        }
        if (captureTimer % 20 == 0) {
            debug("capture tick pos={} phase={} timer={} remaining={} attackers={} defenders={} neutral={} attackerStrength={} defenderStrength={} abortTimer={}",
                    worldPosition, phase, captureTimer, captureDuration, stats.currentAttacker, stats.currentDefender,
                    stats.neutral, stats.attackerStrength, stats.defenderStrength, captureAbortTimer);
        }
        switch (phase) {
            case PHASE_1_NEUTRAL -> tickNeutralPhase(serverLevel, stats);
            case PHASE_1_OPPOSITE -> tickOppositePhase(serverLevel, stats);
            case PHASE_2 -> tickFinalPhase(stats);
        }
    }

    private void updateBossInfo(@NotNull ServerLevel serverLevel) {
        if (capturingFaction == null) {
            clearBossbarPlayers("no capturing faction");
            return;
        }
        captureInfo.setVisible(true);
        captureInfo.setProgress(capturingFaction == null ? 0.0F : phase == CapturePhase.PHASE_2
                ? 0.8F
                : Mth.clamp(captureTimer / (float) VampirismConfig.BALANCE.viPhase1Duration.get() * 0.8F, 0.0F, 0.8F));
        captureInfo.setColor(bossColor(capturingFaction));
        captureInfo.setName(Component.translatable("text.vampirism.village.bossinfo.raid",
                capturingFaction.getName().plainCopy().withStyle(style -> style.withColor(capturingFaction.getChatColor()))));

        AABB bossArea = villageArea.inflate(16.0D);
        List<ServerPlayer> nearbyPlayers = serverLevel.getEntitiesOfClass(ServerPlayer.class, bossArea,
                player -> isRaidViewer(serverLevel, player));
        RAID_HUD.update(serverLevel, this, nearbyPlayers);
    }

    private CaptureStats assignVillageRolesAndCount(@NotNull List<LivingEntity> entities) {
        CaptureStats stats = new CaptureStats();
        for (LivingEntity entity : entities) {
            IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(entity);
            if (faction == null || !entity.isAlive() || entity instanceof ICaptureIgnore) {
                continue;
            }
            if (sameFaction(faction, capturingFaction)) {
                stats.currentAttacker++;
                stats.attackerStrength += getStrength(entity);
                if (entity instanceof IVillageCaptureEntity captureEntity) {
                    captureEntity.attackVillage(this);
                }
            } else if (sameFaction(faction, controllingFaction)) {
                stats.currentDefender++;
                stats.defenderStrength += getStrength(entity);
                if (entity instanceof IVillageCaptureEntity captureEntity) {
                    captureEntity.defendVillage(this);
                }
            } else if (entity instanceof Villager) {
                stats.neutral++;
            }
        }
        return stats;
    }

    private void tickNeutralPhase(@NotNull ServerLevel serverLevel, @NotNull CaptureStats stats) {
        if (captureTimer >= VampirismConfig.BALANCE.viPhase1Duration.get()) {
            setupPhase2();
            return;
        }
        if (captureTimer % 2 == 0 && stats.attackerStrength < 5.0F) {
            spawnCaptureMob(serverLevel, capturingFaction, true);
        }
    }

    private void tickOppositePhase(@NotNull ServerLevel serverLevel, @NotNull CaptureStats stats) {
        if (captureTimer >= VampirismConfig.BALANCE.viPhase1Duration.get()) {
            setupPhase2();
            notifyFinalPhaseParticipants(stats);
            return;
        }
        if (captureTimer % 2 == 0) {
            float total = stats.attackerStrength + stats.defenderStrength;
            if (total > 0.0F && stats.attackerStrength / total <= strengthRatio) {
                spawnCaptureMob(serverLevel, capturingFaction, true);
            } else if (stats.defenderStrength / total <= 1.0F - strengthRatio) {
                spawnCaptureMob(serverLevel, controllingFaction, false);
            }
        }
    }

    private void notifyFinalPhaseParticipants(@NotNull CaptureStats stats) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // Keep the original one-shot notification radius and phase timing. Only its per-viewer text changes.
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ())
                    <= VampirismConfig.BALANCE.viNotifyDistanceSQ.get()) {
                VillageRaidFeedbackPolicy.Side viewer = raidSide(VampirismAPI.factionRegistry().getFaction(player));
                VillageRaidFeedbackPolicy.PhaseNotice notice = VillageRaidFeedbackPolicy.finalPhaseNotice(
                        viewer, stats.currentAttacker, stats.currentDefender);
                Component message = notice.remaining() == null
                        ? Component.translatable(notice.translationKey())
                        : Component.translatable(notice.translationKey(), notice.remaining());
                player.displayClientMessage(message, true);
            }
        }
    }

    private void tickFinalPhase(@NotNull CaptureStats stats) {
        if (stats.currentDefender == 0) {
            captureTimer++;
            if (captureTimer > 4) {
                completeCapture(true);
            }
        } else if (stats.currentAttacker == 0) {
            captureTimer++;
            if (captureTimer > 4) {
                abortCapture(true);
            }
        } else {
            captureTimer = 1;
        }
    }

    private void setupPhase2() {
        this.phase = CapturePhase.PHASE_2;
        this.captureTimer = 1;
        this.captureForceTargetTimer = 0;
        this.captureInfo.setName(Component.translatable("text.vampirism.village.bossinfo.remaining"));
        debug("capture phase2 pos={} owner={} attacker={}", worldPosition, factionId(controllingFaction), factionId(capturingFaction));
        setChanged();
    }

    private void spawnCaptureMob(@NotNull ServerLevel serverLevel, @Nullable IFaction<?> faction, boolean attacking) {
        if (faction == null || countCaptureMobs(serverLevel, faction) >= MAX_CAPTURE_MOBS_PER_FACTION) {
            return;
        }
        Optional<EntityType<? extends Mob>> type = getCaptureEntityForFaction(faction);
        if (type.isEmpty()) {
            return;
        }
        Mob mob = type.get().create(serverLevel);
        if (!(mob instanceof IVillageCaptureEntity captureEntity)) {
            return;
        }
        if (mob instanceof VampireBaseEntity vampire) {
            vampire.setSpawnRestriction(VampireBaseEntity.SpawnRestriction.SIMPLE);
        }
        List<Player> players = new ArrayList<>(serverLevel.players());
        players.removeIf(Player::isSpectator);
        if (!UtilLib.spawnEntityInWorld(serverLevel, villageAreaReduced, mob, 50, players, MobSpawnType.EVENT)) {
            mob.discard();
            return;
        }
        if (attacking) {
            captureEntity.attackVillage(this);
        } else {
            captureEntity.defendVillage(this);
        }
    }

    private int countCaptureMobs(@NotNull ServerLevel serverLevel, @NotNull IFaction<?> faction) {
        return serverLevel.getEntitiesOfClass(Mob.class, villageArea,
                mob -> mob.isAlive()
                        && mob instanceof IVillageCaptureEntity
                        && sameFaction(VampirismAPI.factionRegistry().getFaction(mob), faction)).size();
    }

    private Optional<BlockPos> findSpawnPosition(@NotNull ServerLevel serverLevel) {
        for (int i = 0; i < 16; i++) {
            int x = worldPosition.getX() + serverLevel.random.nextInt(49) - 24;
            int z = worldPosition.getZ() + serverLevel.random.nextInt(49) - 24;
            int y = serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos spawnPos = new BlockPos(x, y, z);
            if (villageArea.contains(Vec3.atCenterOf(spawnPos)) && serverLevel.getWorldBorder().isWithinBounds(spawnPos)) {
                return Optional.of(spawnPos);
            }
        }
        return Optional.empty();
    }

    private void makeAggressive(@NotNull ServerLevel serverLevel) {
        if (!sameFaction(capturingFaction, VReference.VAMPIRE_FACTION)) {
            return;
        }
        for (Villager villager : serverLevel.getEntitiesOfClass(Villager.class, villageArea)) {
            if (villager instanceof IFactionEntity || villager.isBaby()) {
                continue;
            }
            if (serverLevel.random.nextInt(3) == 0) {
                AggressiveVillagerEntity hunter = AggressiveVillagerEntity.makeHunter(villager);
                hunter.defendVillage(this);
                UtilLib.replaceEntity(villager, hunter);
            }
        }
    }

    private float getStrength(@NotNull LivingEntity entity) {
        if (entity instanceof Player player) {
            return FactionPlayerHandler.getOpt(player)
                    .map(FactionPlayerHandler::getCurrentLevelRelative)
                    .orElse(0.0F);
        }
        if (entity instanceof IAggressiveVillager) {
            return 0.7F;
        }
        if (entity instanceof Villager) {
            return 0.4F;
        }
        return 1.0F;
    }

    private void informEntitiesAboutCaptureStop() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, villageArea)) {
            if (mob instanceof IVillageCaptureEntity captureEntity) {
                captureEntity.stopVillageAttackDefense();
            }
        }
    }

    private void applyVillageConversion(@NotNull IFaction<?> winner) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Villager villager : serverLevel.getEntitiesOfClass(Villager.class, villageArea)) {
            if (sameFaction(winner, VReference.HUNTER_FACTION)) {
                VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                        .ifPresent(creature -> creature.setPoisonousBlood(true));
            } else {
                if (sameFaction(controllingFaction, VReference.HUNTER_FACTION)) {
                    VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                            .ifPresent(creature -> creature.setPoisonousBlood(false));
                }
                if (sameFaction(winner, VReference.VAMPIRE_FACTION) && serverLevel.random.nextInt(2) == 0) {
                    SanguinareEffect.addRandom(villager, false);
                }
            }
        }
    }

    /** Mirrors Forge's normal hunter-capture replacement and minimum resident population. */
    static void applyHunterCapturePopulation(@NotNull ServerLevel serverLevel, @NotNull AABB villageArea,
                                             @NotNull AABB villageAreaReduced) {
        List<HunterBaseEntity> hunters = serverLevel.getEntitiesOfClass(HunterBaseEntity.class, villageArea);
        int replacementsRemaining = Math.max(2, hunters.size() / 2);
        for (HunterBaseEntity hunter : hunters) {
            if (hunter instanceof ICaptureIgnore) {
                continue;
            }
            if (replacementsRemaining-- > 0) {
                Villager villager = EntityType.VILLAGER.create(serverLevel);
                if (villager == null) {
                    continue;
                }
                villager.restoreFrom(hunter);
                villager.setUUID(UUID.randomUUID());
                VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                        .ifPresent(creature -> creature.setPoisonousBlood(true));
                UtilLib.replaceEntity(hunter, villager);
            }
        }
        for (int missingResidents = replacementsRemaining; missingResidents > 0; missingResidents--) {
            Villager villager = EntityType.VILLAGER.create(serverLevel);
            if (villager == null) {
                continue;
            }
            VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                    .ifPresent(creature -> creature.setPoisonousBlood(true));
            UtilLib.spawnEntityInWorld(serverLevel, villageAreaReduced, villager, 50, List.of(), MobSpawnType.EVENT);
        }
    }

    private void tryConvertGeneratedVillagePopulation(@NotNull ServerLevel serverLevel) {
        if (!complete || !insideVillage || isDisabled || controllingFaction == null || capturingFaction != null) {
            return;
        }
        ResourceLocation ownerId = controllingFaction.getID();
        FactionVillageData data = FactionVillageData.get(serverLevel);
        if (data.isPopulationConvertedFor(worldPosition, ownerId)) {
            debug("population conversion skip pos={} owner={} alreadyConverted=true",
                    worldPosition, ownerId);
            return;
        }

        String reason = determinePopulationConversionReason(data, ownerId);
        List<Villager> villagers = serverLevel.getEntitiesOfClass(Villager.class, villageArea, villager -> villager.getType() == EntityType.VILLAGER);
        List<IronGolem> golems = serverLevel.getEntitiesOfClass(IronGolem.class, villageArea);
        int convertedVillagers = 0;
        int hunterMarked = 0;
        int golemActions = 0;

        debug("population conversion start pos={} owner={} center={} area={} reason={} villagersFound={} golemsFound={} alreadyConverted={}",
                worldPosition, ownerId, Vec3.atCenterOf(worldPosition), villageArea, reason, villagers.size(), golems.size(), false);

        if (sameFaction(controllingFaction, VReference.VAMPIRE_FACTION)) {
            for (Villager villager : villagers) {
                if (VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                        .map(creature -> creature.makeVampire() != null)
                        .orElse(false)) {
                    convertedVillagers++;
                }
            }
        } else if (sameFaction(controllingFaction, VReference.HUNTER_FACTION)) {
            for (Villager villager : villagers) {
                boolean changed = VampirismComponentKeys.EXTENDED_CREATURE.maybeGet(villager)
                        .map(creature -> {
                            boolean before = creature.hasPoisonousBlood();
                            creature.setPoisonousBlood(true);
                            return !before;
                        })
                        .orElse(false);
                if (changed) {
                    hunterMarked++;
                }
            }
        } else {
            debug("population conversion skip pos={} owner={} reason=unsupported_faction villagersFound={} golemsFound={}",
                    worldPosition, ownerId, villagers.size(), golems.size());
            return;
        }

        for (IronGolem golem : golems) {
            LivingEntity target = golem.getTarget();
            IFaction<?> targetFaction = target == null ? null : VampirismAPI.factionRegistry().getFaction(target);
            if (targetFaction != null && sameFaction(targetFaction, controllingFaction)) {
                golem.setTarget(null);
                golemActions++;
            }
        }

        data.markPopulationConverted(worldPosition, ownerId);
        debug("population conversion done pos={} owner={} reason={} villagerConversions={} hunterPoisonMarked={} golemActionCount={} save/load populationConverted=true",
                worldPosition, ownerId, reason, convertedVillagers, hunterMarked, golemActions);
    }

    private @NotNull String determinePopulationConversionReason(@NotNull FactionVillageData data, @NotNull ResourceLocation ownerId) {
        ResourceLocation previousOwner = data.getPopulationConvertedForOwner(worldPosition);
        if (sameFaction(controllingFaction, VReference.VAMPIRE_FACTION) && previousOwner == null) {
            return "generated_vampire_village";
        }
        if (previousOwner != null && !previousOwner.equals(ownerId)) {
            return "owner_change";
        }
        return "captured_village";
    }

    private static boolean sameFaction(@Nullable IFaction<?> first, @Nullable IFaction<?> second) {
        return first != null && second != null && first.getID().equals(second.getID());
    }

    private static boolean sameFactionOrBothNull(@Nullable IFaction<?> first, @Nullable IFaction<?> second) {
        if (first == null || second == null) {
            return first == second;
        }
        return first.getID().equals(second.getID());
    }

    private static @NotNull BossEvent.BossBarColor bossColor(@NotNull IFaction<?> faction) {
        if (sameFaction(faction, VReference.VAMPIRE_FACTION)) {
            return BossEvent.BossBarColor.PURPLE;
        }
        if (sameFaction(faction, VReference.HUNTER_FACTION)) {
            return BossEvent.BossBarColor.BLUE;
        }
        return BossEvent.BossBarColor.WHITE;
    }

    private static float @NotNull [] colors(@Nullable IFaction<?> faction) {
        int color = faction == null ? 0xFFFFFF : faction.getColor();
        return new float[]{
                ((color >> 16) & 0xFF) / 255.0F,
                ((color >> 8) & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F
        };
    }

    private static void debug(@NotNull String message, Object... args) {
        if (VILLAGE_DEBUG || JOIN_DEBUG) {
            LOGGER.info("[VAMPIRISM VILLAGE DEBUG] " + message, args);
        }
    }

    private void clearBossbarPlayers(@NotNull String reason) {
        if (VILLAGE_DEBUG && !captureInfo.getPlayers().isEmpty()) {
            debug("bossbar clear reason={} pos={} players={}", reason, worldPosition, captureInfo.getPlayers().size());
        }
        if (level instanceof ServerLevel serverLevel && !captureInfo.getPlayers().isEmpty()) {
            RAID_HUD.close(serverLevel, this);
        }
    }

    private @Nullable IFaction<?> factionFromTag(@NotNull CompoundTag tag, @NotNull String key) {
        if (!tag.contains(key)) {
            return null;
        }
        String value = tag.getString(key);
        try {
            ResourceLocation id = new ResourceLocation(value);
            IFaction<?> faction = VampirismAPI.factionRegistry().getFactionByID(id);
            if (faction == null) {
                LOGGER.warn("[Vampirism] Unknown totem faction '{}' for key '{}' at {}. Ignoring saved value.", id, key, worldPosition);
            }
            return faction;
        } catch (RuntimeException exception) {
            LOGGER.warn("[Vampirism] Invalid totem faction '{}' for key '{}' at {}. Ignoring saved value.", value, key, worldPosition);
            return null;
        }
    }

    public float @NotNull [] getBaseColors() {
        return colors(controllingFaction);
    }

    public float @NotNull [] getCapturingColors() {
        return colors(capturingFaction);
    }

    public float shouldRenderBeam() {
        if (!complete || !insideVillage || isDisabled || capturingFaction == null || level == null) {
            return 0.0F;
        }
        int tickDelta = (int) (level.getGameTime() - beamRenderCounter);
        beamRenderCounter = level.getGameTime();
        if (tickDelta > 1) {
            beamRenderScale = Math.max(0.0F, beamRenderScale - tickDelta / 40.0F);
        }
        beamRenderScale = Math.min(1.0F, beamRenderScale + 0.025F);
        return beamRenderScale;
    }

    public int getCaptureProgress() {
        return capturingFaction == null ? 0 : phase == CapturePhase.PHASE_2 ? 80
                : (int) (captureTimer / (float) VampirismConfig.BALANCE.viPhase1Duration.get() * 80.0F);
    }

    @Override
    public @NotNull Optional<EntityType<? extends Mob>> getCaptureEntityForFaction(@NotNull IFaction<?> faction) {
        Optional<EntityType<? extends Mob>> weighted = WeightedRandom.getRandomItem(RNG, faction.getVillageData().getCaptureEntries())
                .map(entry -> (EntityType<? extends Mob>) entry.getEntity());
        if (weighted.isPresent()) {
            return weighted;
        }
        if (sameFaction(faction, VReference.VAMPIRE_FACTION) && ModEntities.VAMPIRE != null) {
            return Optional.of(ModEntities.VAMPIRE);
        }
        if (sameFaction(faction, VReference.HUNTER_FACTION) && ModEntities.HUNTER != null) {
            return Optional.of(ModEntities.HUNTER);
        }
        return Optional.empty();
    }

    @Override
    public @Nullable IFaction<?> getAttackingFaction() {
        return capturingFaction;
    }

    @Override
    public @Nullable IFaction<?> getDefendingFaction() {
        return controllingFaction;
    }

    @Override
    public @NotNull BlockPos getPosition() {
        return worldPosition;
    }

    @Override
    public @Nullable IFaction<?> getCapturingFaction() {
        return capturingFaction;
    }

    @Override
    public @Nullable IFaction<?> getControllingFaction() {
        return controllingFaction;
    }

    @Override
    public @NotNull AABB getVillageArea() {
        return villageArea;
    }

    @Override
    public @NotNull AABB getVillageAreaReduced() {
        return villageAreaReduced;
    }

    @Override
    public boolean isRaidTriggeredByBadOmen() {
        return badOmenLevel >= 0;
    }

    @Override
    public boolean shouldForceTargets() {
        return capturingFaction != null && captureForceTargetTimer > VampirismConfig.BALANCE.viForceTargetTime.get();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        complete = tag.getBoolean("isComplete");
        insideVillage = tag.getBoolean("isInsideVillage");
        isDisabled = tag.getBoolean("isDisabled");
        controllingFaction = factionFromTag(tag, "controllingFaction");
        capturingFaction = factionFromTag(tag, "capturingFaction");
        captureTimer = tag.getInt("captureTimer");
        captureAbortTimer = tag.getInt("captureAbortTimer");
        captureDuration = tag.getInt("captureDuration");
        captureForceTargetTimer = tag.getInt("captureForceTargetTimer");
        badOmenLevel = tag.contains("badOmenTriggered", Tag.TAG_INT) ? tag.getInt("badOmenTriggered") : -1;
        timeSinceLastRaid = tag.getLong("timeSinceLastRaid");
        strengthRatio = tag.contains("strengthRatio") ? tag.getFloat("strengthRatio") : 0.5F;
        phase = readCapturePhase(tag, controllingFaction == null ? CapturePhase.PHASE_1_NEUTRAL : CapturePhase.PHASE_1_OPPOSITE);
        if (capturingFaction == null) {
            captureTimer = 0;
            captureAbortTimer = 0;
            captureDuration = 0;
            captureForceTargetTimer = 0;
            clearBossbarPlayers("load without capturing faction");
        } else if (captureDuration <= 0) {
            debug("capture cleared during load pos={} attacker={} reason=invalid_duration duration={}",
                    worldPosition, factionId(capturingFaction), captureDuration);
            capturingFaction = null;
            captureTimer = 0;
            captureAbortTimer = 0;
            captureDuration = 0;
            captureForceTargetTimer = 0;
            clearBossbarPlayers("load invalid capture duration");
        }
        if (tag.contains("villageArea")) {
            int[] area = tag.getIntArray("villageArea");
            if (area.length == 6) {
                villageArea = new AABB(area[0], area[1], area[2], area[3], area[4], area[5]);
                villageAreaReduced = villageArea.inflate(-24.0D, -8.0D, -24.0D);
            }
        }
        debug("totem loaded pos={} owner={} capturing={} complete={} insideVillage={} disabled={} phase={} timer={} remaining={}",
                worldPosition, factionId(controllingFaction), factionId(capturingFaction), complete, insideVillage, isDisabled,
                phase, captureTimer, captureDuration);
        updateArtificialVampireFogArea();
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("isComplete", complete);
        tag.putBoolean("isInsideVillage", insideVillage);
        tag.putBoolean("isDisabled", isDisabled);
        tag.putInt("badOmenTriggered", badOmenLevel);
        tag.putLong("timeSinceLastRaid", timeSinceLastRaid);
        if (controllingFaction != null) {
            tag.putString("controllingFaction", controllingFaction.getID().toString());
        }
        if (capturingFaction != null) {
            tag.putString("capturingFaction", capturingFaction.getID().toString());
            tag.putInt("captureTimer", captureTimer);
            tag.putInt("captureAbortTimer", captureAbortTimer);
            tag.putInt("captureDuration", captureDuration);
            tag.putInt("captureForceTargetTimer", captureForceTargetTimer);
            tag.putFloat("strengthRatio", strengthRatio);
            tag.putString("phase", phase.name());
        }
        tag.putIntArray("villageArea", new int[]{
                (int) Math.floor(villageArea.minX),
                (int) Math.floor(villageArea.minY),
                (int) Math.floor(villageArea.minZ),
                (int) Math.ceil(villageArea.maxX),
                (int) Math.ceil(villageArea.maxY),
                (int) Math.ceil(villageArea.maxZ)
        });
        debug("totem saved pos={} owner={} capturing={} complete={} insideVillage={} disabled={} phase={} timer={} remaining={}",
                worldPosition, factionId(controllingFaction), factionId(capturingFaction), complete, insideVillage, isDisabled,
                phase, captureTimer, captureDuration);
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    public void onDataPacket(Connection connection, @NotNull ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    private @NotNull CapturePhase readCapturePhase(@NotNull CompoundTag tag, @NotNull CapturePhase fallback) {
        if (!tag.contains("phase")) {
            return fallback;
        }
        String value = tag.getString("phase");
        try {
            return CapturePhase.valueOf(value);
        } catch (RuntimeException exception) {
            LOGGER.warn("[Vampirism] Invalid totem capture phase '{}' at {}. Falling back to {}.", value, worldPosition, fallback);
            return fallback;
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null) {
            updateArtificialVampireFogArea();
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    private void updateArtificialVampireFogArea() {
        if (level != null) {
            AABB area = shouldProvideVampireFogProtection() ? getVillageArea() : null;
            VampirismAPI.getVampirismWorld(level).ifPresent(world -> world.updateArtificialFogBoundingBox(
                    worldPosition,
                    area));
            if (level instanceof ServerLevel) {
                sunVillageDebug("fog registration pos={} complete={} insideVillage={} disabled={} faction={} action={} min={} max={} size={}",
                        worldPosition,
                        complete,
                        insideVillage,
                        isDisabled,
                        factionId(controllingFaction),
                        area == null ? "clear" : "register",
                        area == null ? null : new Vec3(area.minX, area.minY, area.minZ),
                        area == null ? null : new Vec3(area.maxX, area.maxY, area.maxZ),
                        area == null ? null : new Vec3(area.getXsize(), area.getYsize(), area.getZsize()));
            }
        }
        if (level != null) {
            AABB temporaryArea = complete
                    && insideVillage
                    && !isDisabled
                    && capturingFaction == VReference.VAMPIRE_FACTION
                    && isRaidTriggeredByBadOmen()
                    ? getVillageArea()
                    : null;
            VampirismAPI.getVampirismWorld(level).ifPresent(world -> world.updateTemporaryArtificialFog(
                    worldPosition,
                    temporaryArea));
        }
    }

    private void clearArtificialVampireFogArea() {
        if (level != null) {
            VampirismAPI.getVampirismWorld(level).ifPresent(world -> {
                world.updateArtificialFogBoundingBox(worldPosition, null);
                world.updateTemporaryArtificialFog(worldPosition, null);
            });
            if (level instanceof ServerLevel) {
                sunVillageDebug("fog registration pos={} action=clear reason=removed", worldPosition);
            }
        }
    }

    private boolean shouldProvideVampireFogProtection() {
        return VampireVillageFogPolicy.shouldRegister(complete, insideVillage, isDisabled,
                sameFaction(controllingFaction, VReference.VAMPIRE_FACTION));
    }

    private static void sunVillageDebug(@NotNull String message, Object... args) {
        if (SUN_VILLAGE_DEBUG) {
            LOGGER.info("[VAMPIRISM SUN VILLAGE DEBUG] " + message, args);
        }
    }

    private enum CapturePhase {
        PHASE_1_NEUTRAL,
        PHASE_1_OPPOSITE,
        PHASE_2
    }

    private static class CaptureStats {
        int currentAttacker;
        int currentDefender;
        int neutral;
        float attackerStrength;
        float defenderStrength;
    }
}
