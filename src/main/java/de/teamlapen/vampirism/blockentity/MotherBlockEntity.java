package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.blocks.mother.IRemainsBlock;
import de.teamlapen.vampirism.blocks.mother.MotherTreeStructure;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.GhostEntity;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.network.ClientboundBossEventSoundPacket;
import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Triple;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public class MotherBlockEntity extends BlockEntity {

    private static final String STATE_KEY = "mother_state";
    private static final String DESTRUCTION_TIMER_KEY = "destruction_timer";
    private static final String FROZEN_KEY = "is_frozen";
    private static final String FREEZE_TIMER_KEY = "freeze_timer";
    private static final String INVOLVED_PLAYERS_KEY = "involved_players";
    private static final String COMPLETION_PROGRESSION_APPLIED_KEY = "completion_progression_applied";
    private static final int FREEZE_DURATION = 20 * 20;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("block.vampirism.mother"),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10);
    private final Set<ServerPlayer> activePlayers = new HashSet<>();
    private final Set<UUID> involvedPlayers = new HashSet<>();

    private MotherState state = MotherState.LOCKED_WITH_OBJECTIVES;
    private int destructionTimer;
    private boolean firstServerTick = true;
    private boolean frozen;
    private int freezeTimer;
    private boolean pendingPlayerDamageReevaluation;
    private boolean completionProgressionApplied;
    private @Nullable MotherTreeStructure cachedStructure;
    private @Nullable AABB area;

    public MotherBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.MOTHER, pos, state);
        bossEvent.setProgress(1.0F);
        bossEvent.setPlayBossMusic(true);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull MotherBlockEntity blockEntity) {
        if (blockEntity.firstServerTick) {
            blockEntity.firstServerTick = false;
            if (blockEntity.state == MotherState.FINALIZING_AFTER_LAST_OBJECTIVE && blockEntity.destructionTimer <= 0) {
                blockEntity.destructionTimer = 1;
                blockEntity.refreshStructure(true);
                blockEntity.sync();
            }
            if (blockEntity.state == MotherState.LOCKED_WITH_OBJECTIVES) {
                blockEntity.updateFightStatus();
            }
        }

        if (blockEntity.pendingPlayerDamageReevaluation) {
            blockEntity.pendingPlayerDamageReevaluation = false;
            blockEntity.updateFightStatus();
        }

        if (blockEntity.frozen && blockEntity.freezeTimer-- <= 0) {
            blockEntity.unFreezeFight(level);
        }

        if (!blockEntity.frozen && blockEntity.state == MotherState.LOCKED_WITH_OBJECTIVES) {
            blockEntity.tickEncounter((ServerLevel) level);
        }

        if (blockEntity.state == MotherState.FINALIZING_AFTER_LAST_OBJECTIVE && blockEntity.destructionTimer > 0) {
            blockEntity.tickFinalization(level);
        }

        if (level.getGameTime() % 64L == 0L) {
            blockEntity.updatePlayers((ServerLevel) level);
        }
    }

    public boolean isCanBeBroken() {
        return state == MotherState.UNLOCKED;
    }

    public void updateFightStatus() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<Triple<BlockPos, BlockState, IRemainsBlock>> vulnerabilities =
                refreshStructure(false).getVerifiedVulnerabilities(serverLevel).toList();
        List<Triple<BlockPos, BlockState, IRemainsBlock>> remaining = vulnerabilities.stream()
                .filter(vulnerability -> vulnerability.getRight().isVulnerable(vulnerability.getMiddle()))
                .toList();
        if (!remaining.isEmpty()) {
            int remainingHealth = remaining.stream().mapToInt(vulnerability -> {
                if (serverLevel.hasChunkAt(vulnerability.getLeft())
                        && serverLevel.getBlockEntity(vulnerability.getLeft()) instanceof VulnerableRemainsBlockEntity objective) {
                    return objective.getHealth();
                }
                return VulnerableRemainsBlockEntity.MAX_HEALTH;
            }).sum();
            bossEvent.setProgress(remainingHealth / ((float) vulnerabilities.size() * VulnerableRemainsBlockEntity.MAX_HEALTH));
            if (state != MotherState.LOCKED_WITH_OBJECTIVES || destructionTimer != 0) {
                state = MotherState.LOCKED_WITH_OBJECTIVES;
                destructionTimer = 0;
                bossEvent.setVisible(true);
                sync();
            }
        } else {
            bossEvent.setProgress(0.0F);
            beginFinalization();
        }
    }

    public void notifyObjectiveDestroyed() {
        updateFightStatus();
    }

    /** Invalidates the cached tree when a connected Remains block is removed. */
    public void onStructureBlockRemoved() {
        cachedStructure = null;
    }

    public void onVulnerabilityHit(@NotNull LivingEntity attacker, boolean destroyed) {
        if (attacker instanceof ServerPlayer serverPlayer) {
            informAboutAttacker(serverPlayer);
            if (destroyed) {
                pendingPlayerDamageReevaluation = true;
            }
        }
        updateFightStatus();
        if (destroyed && isIntact()) {
            freezeFight((ServerLevel) level);
        }
    }

    public void informAboutAttacker(@NotNull ServerPlayer serverPlayer) {
        if (activePlayers.add(serverPlayer)) {
            updateFightStatus();
            addPlayerToBossEvent(serverPlayer);
        }
        if (involvedPlayers.add(serverPlayer.getUUID())) {
            setChanged();
        }
    }

    public Set<UUID> involvedPlayerIds() {
        return Collections.unmodifiableSet(involvedPlayers);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        state = MotherState.fromSerialized(tag.getString(STATE_KEY));
        destructionTimer = tag.getInt(DESTRUCTION_TIMER_KEY);
        frozen = tag.getBoolean(FROZEN_KEY);
        freezeTimer = tag.getInt(FREEZE_TIMER_KEY);
        completionProgressionApplied = tag.contains(COMPLETION_PROGRESSION_APPLIED_KEY, Tag.TAG_BYTE)
                ? tag.getBoolean(COMPLETION_PROGRESSION_APPLIED_KEY)
                : state == MotherState.UNLOCKED;
        involvedPlayers.clear();
        if (tag.contains(INVOLVED_PLAYERS_KEY, Tag.TAG_LIST)) {
            ListTag players = tag.getList(INVOLVED_PLAYERS_KEY, Tag.TAG_INT_ARRAY);
            for (Tag player : players) {
                try {
                    involvedPlayers.add(NbtUtils.loadUUID(player));
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed legacy entries without invalidating the Mother.
                }
            }
        }
        if (frozen) {
            bossEvent.setColor(BossEvent.BossBarColor.WHITE);
        }
        if (state != MotherState.LOCKED_WITH_OBJECTIVES) {
            bossEvent.setVisible(false);
        }
        firstServerTick = true;
        cachedStructure = null;
        area = null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(STATE_KEY, state.serializedName);
        tag.putInt(DESTRUCTION_TIMER_KEY, destructionTimer);
        tag.putBoolean(FROZEN_KEY, frozen);
        tag.putInt(FREEZE_TIMER_KEY, freezeTimer);
        tag.putBoolean(COMPLETION_PROGRESSION_APPLIED_KEY, completionProgressionApplied);
        ListTag players = new ListTag();
        for (UUID player : involvedPlayers) {
            players.add(NbtUtils.createUUID(player));
        }
        tag.put(INVOLVED_PLAYERS_KEY, players);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        bossEvent.removeAllPlayers();
        activePlayers.clear();
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void tickEncounter(@NotNull ServerLevel level) {
        if (level.getRandom().nextInt(50) == 0) {
            List<Triple<BlockPos, BlockState, IRemainsBlock>> vulnerabilities = refreshStructure(false)
                    .getVerifiedVulnerabilities(level)
                    .filter(vulnerability -> vulnerability.getRight().isVulnerable(vulnerability.getMiddle()))
                    .toList();
            if (!vulnerabilities.isEmpty()) {
                for (ServerPlayer player : activePlayers) {
                    if (player.getAbilities().invulnerable) {
                        continue;
                    }
                    BlockPos target = vulnerabilities.get(level.getRandom().nextInt(vulnerabilities.size())).getLeft();
                    player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 5 * 20, 2));
                    ModParticles.spawnParticlesServer(player.level(),
                            new FlyingBloodParticleOptions(100, false, target.getX() + 0.5, target.getY() + 0.5,
                                    target.getZ() + 0.5, new ResourceLocation("minecraft", "critical_hit"), 0.5F),
                            player.getX(), player.getY() + player.getEyeHeight() / 2.0, player.getZ(),
                            5, 0.1, 0.1, 0.1, 0);
                }
            }
        }

        float chance = Math.max(0.02F, Math.min(0.1F, activePlayers.size() * 0.002F));
        if (level.getRandom().nextFloat() < chance) {
            Set<BlockPos> blocks = refreshStructure(false).getCachedBlocks();
            double cap = Math.min(activePlayers.size() * 1.6, 10);
            if (!blocks.isEmpty() && level.getEntitiesOfClass(GhostEntity.class, getArea().inflate(10)).size() < cap) {
                spawnRandomGhost(level, blocks);
            }
        }
    }

    private void updatePlayers(@NotNull ServerLevel level) {
        AABB encounterArea = getArea();
        Stream.concat(activePlayers.stream(), bossEvent.getPlayers().stream())
                .distinct()
                .filter(player -> encounterArea.distanceToSqr(player.position()) > 1600)
                .toList()
                .forEach(player -> {
                    bossEvent.removePlayer(player);
                    activePlayers.remove(player);
                });

        AABB activeArea = encounterArea.inflate(5, 5, 5);
        AABB bossArea = activeArea.inflate(10, 10, 10);
        if (!activePlayers.isEmpty()) {
            activeArea = activeArea.inflate(10, 10, 10);
            bossArea = bossArea.inflate(20, 10, 20);
        }
        if (isIntact()) {
            level.getEntitiesOfClass(ServerPlayer.class, activeArea).forEach(this::addPlayer);
        }
        if (bossEvent.isVisible()) {
            level.getEntitiesOfClass(ServerPlayer.class, bossArea).forEach(this::addPlayerToBossEvent);
        }
    }

    private void addPlayer(@NotNull ServerPlayer player) {
        if (activePlayers.add(player)) {
            updateFightStatus();
            addPlayerToBossEvent(player);
        }
    }

    private void addPlayerToBossEvent(@NotNull ServerPlayer player) {
        bossEvent.addPlayer(player);
        ClientboundBossEventSoundPacket.send(player, bossEvent.getId(),
                BuiltInRegistries.SOUND_EVENT.getKey(ModSounds.MOTHER_AMBIENT));
    }

    private void freezeFight(@NotNull ServerLevel level) {
        if (frozen || state != MotherState.LOCKED_WITH_OBJECTIVES) {
            return;
        }
        spawnInitialGhosts(level);
        frozen = true;
        freezeTimer = FREEZE_DURATION;
        for (Triple<BlockPos, BlockState, IRemainsBlock> vulnerability : refreshStructure(false).getVerifiedVulnerabilities(level).toList()) {
            if (level.getBlockState(vulnerability.getLeft()).getBlock() == ModBlocks.ACTIVE_VULNERABLE_REMAINS) {
                level.setBlock(vulnerability.getLeft(), ModBlocks.VULNERABLE_REMAINS.defaultBlockState(), 3);
            }
        }
        bossEvent.setColor(BossEvent.BossBarColor.WHITE);
        sync();
    }

    private void unFreezeFight(@NotNull Level level) {
        frozen = false;
        for (Triple<BlockPos, BlockState, IRemainsBlock> vulnerability : refreshStructure(false).getVerifiedVulnerabilities(level).toList()) {
            if (level.getBlockState(vulnerability.getLeft()).getBlock() == ModBlocks.VULNERABLE_REMAINS) {
                level.setBlock(vulnerability.getLeft(), ModBlocks.ACTIVE_VULNERABLE_REMAINS.defaultBlockState(), 3);
            }
        }
        bossEvent.setColor(BossEvent.BossBarColor.RED);
        sync();
    }

    private void spawnInitialGhosts(@NotNull ServerLevel level) {
        Set<BlockPos> blocks = refreshStructure(false).getCachedBlocks();
        if (blocks.isEmpty()) {
            return;
        }
        int current = level.getEntitiesOfClass(GhostEntity.class, getArea()).size();
        double target = Math.max(3, Math.min(activePlayers.size() * 1.6, 10));
        for (int i = current; i < target; i++) {
            spawnRandomGhost(level, blocks);
        }
    }

    private void spawnRandomGhost(@NotNull ServerLevel level, @NotNull Set<BlockPos> blocks) {
        BlockPos target = blocks.stream().skip(level.getRandom().nextInt(blocks.size())).findFirst().orElse(null);
        if (target == null) {
            return;
        }
        GhostEntity ghost = ModEntities.GHOST.create(level);
        if (ghost == null) {
            return;
        }
        Vec3 center = Vec3.atCenterOf(target);
        ghost.setPos(center.x, center.y, center.z);
        ghost.setHome(getArea().inflate(15));
        level.addFreshEntity(ghost);
    }

    private boolean isIntact() {
        return state == MotherState.LOCKED_WITH_OBJECTIVES && destructionTimer == 0;
    }

    private void beginFinalization() {
        if (state != MotherState.LOCKED_WITH_OBJECTIVES) {
            return;
        }
        state = MotherState.FINALIZING_AFTER_LAST_OBJECTIVE;
        destructionTimer = 1;
        bossEvent.removeAllPlayers();
        bossEvent.setVisible(false);
        activePlayers.clear();
        refreshStructure(true);
        sync();
    }

    private void tickFinalization(@NotNull Level level) {
        int currentTimer = destructionTimer;
        destructionTimer++;
        if (currentTimer % 3 != 0) {
            setChanged();
            return;
        }

        Optional<Set<BlockPos>> hierarchy = refreshStructure(false).popHierarchy();
        if (hierarchy.isPresent()) {
            for (BlockPos hierarchyPos : hierarchy.get()) {
                if (hierarchyPos.equals(worldPosition) || !level.hasChunkAt(hierarchyPos)) {
                    continue;
                }
                BlockState hierarchyState = level.getBlockState(hierarchyPos);
                if (hierarchyState.getBlock() instanceof IRemainsBlock) {
                    level.removeBlock(hierarchyPos, false);
                    level.playSound(null, hierarchyPos, ModSounds.REMAINS_DEATH,
                            net.minecraft.sounds.SoundSource.BLOCKS, 0.2F, 1.0F);
                }
            }
            sync();
            return;
        }

        destructionTimer = -1;
        state = MotherState.UNLOCKED;
        level.playSound(null, worldPosition, ModSounds.MOTHER_DEATH,
                net.minecraft.sounds.SoundSource.BLOCKS, 2.0F, 0.8F);
        concludeFight();
        sync();
    }

    /**
     * Applies terminal Mother progression exactly once to online, non-spectator players who
     * were recorded as involved by objective damage. The persisted claim is made before the
     * player callbacks; a process crash between the claim and a later world save can therefore
     * replay the callback after restart, but no later normal tick or reload can do so once saved.
     */
    private void concludeFight() {
        if (completionProgressionApplied || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        completionProgressionApplied = true;
        setChanged();

        for (UUID playerId : involvedPlayers) {
            ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(playerId);
            if (player == null || player.isSpectator()) {
                continue;
            }
            ModAdvancements.TRIGGER_MOTHER_WIN.trigger(player);
            player.awardStat(ModStats.mother_defeated, 1);
            FactionPlayerHandler.getOpt(player).ifPresent(handler -> {
                if (handler.getCurrentFaction() != null
                        && handler.getCurrentLevel() < handler.getCurrentFaction().getHighestReachableLevel()) {
                    handler.setFactionLevel(handler.getCurrentFaction(), handler.getCurrentLevel() + 1);
                }
            });
        }
    }

    private MotherTreeStructure refreshStructure(boolean forceRefresh) {
        if (level == null) {
            return cachedStructure == null ? MotherTreeStructure.empty() : cachedStructure;
        }
        if (forceRefresh || cachedStructure == null) {
            cachedStructure = MotherTreeStructure.getTreeView(level, worldPosition);
        }
        return cachedStructure;
    }

    private AABB getArea() {
        if (area == null) {
            area = new AABB(worldPosition).inflate(9, 0, 9)
                    .expandTowards(0, -10, 0)
                    .expandTowards(0, 4, 0);
        }
        return area;
    }

    private void sync() {
        setChanged();
        if (level != null) {
            BlockState blockState = getBlockState();
            level.sendBlockUpdated(worldPosition, blockState, blockState, 3);
        }
    }

    private enum MotherState {
        LOCKED_WITH_OBJECTIVES("locked_with_objectives"),
        FINALIZING_AFTER_LAST_OBJECTIVE("finalizing_after_last_objective"),
        UNLOCKED("unlocked");

        private final String serializedName;

        MotherState(String serializedName) {
            this.serializedName = serializedName;
        }

        private static MotherState fromSerialized(String serializedName) {
            for (MotherState value : values()) {
                if (value.serializedName.equals(serializedName)) {
                    return value;
                }
            }
            return LOCKED_WITH_OBJECTIVES;
        }
    }
}
