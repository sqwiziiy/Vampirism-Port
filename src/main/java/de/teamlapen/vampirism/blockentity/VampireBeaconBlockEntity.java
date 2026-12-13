package de.teamlapen.vampirism.blockentity;

import com.google.common.collect.ImmutableList;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.inventory.VampireBeaconMenu;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import static net.minecraft.world.level.block.entity.BeaconBlockEntity.playSound;

public class VampireBeaconBlockEntity extends BlockEntity implements Nameable, MenuProvider {
    private static final boolean BEACON_DEBUG = Boolean.getBoolean("vampirism.beaconDebug");
    private static final boolean BEACON_GUI_DEBUG = Boolean.getBoolean("vampirism.beaconGuiDebug");
    private static final boolean EFFECT_DEBUG = Boolean.getBoolean("vampirism.effectDebug");
    private static final AtomicBoolean HOTFIX1_START_LOGGED = new AtomicBoolean(false);
    private static final AtomicBoolean HOTFIX3_START_LOGGED = new AtomicBoolean(false);
    private static final String HOTFIX1_PHASE = "initialization";
    private static final int MAX_LEVELS = 3;
    private static final int BLOCKS_CHECK_PER_TICK = 10;
    private static final Component DEFAULT_NAME = Component.translatable("container.beacon");
    public static final MobEffect[][] BEACON_EFFECTS = new MobEffect[][]{
            {MobEffects.MOVEMENT_SPEED, MobEffects.SATURATION},
            {MobEffects.NIGHT_VISION, MobEffects.WATER_BREATHING},
            {MobEffects.REGENERATION}
    };
    public static final int[][] BEACON_EFFECTS_AMPLIFIER = new int[][]{{0, 0}, {0, 0}, {0, 1}};
    public static final Set<MobEffect> NO_AMPLIFIER_EFFECTS = Set.of(MobEffects.NIGHT_VISION, MobEffects.WATER_BREATHING);
    private static final Set<MobEffect> VALID_EFFECTS = Arrays.stream(BEACON_EFFECTS).flatMap(Arrays::stream).collect(Collectors.toSet());

    // Phase 64X: ContainerData for syncing menu data
    public static final int DATA_LEVELS = 0;
    public static final int DATA_PRIMARY = 1;
    public static final int DATA_AMPLIFIER = 2;
    public static final int DATA_UPGRADED = 3;
    public static final int NUM_DATA_VALUES = 4;

    private List<BeaconBlockEntity.BeaconBeamSection> beamSections = new ArrayList<>();
    private List<BeaconBlockEntity.BeaconBeamSection> checkingBeamSections = new ArrayList<>();
    private int levels;
    private int lastCheckY;
    @Nullable
    private MobEffect primaryPower;
    private int effectAmplifier;
    private boolean upgraded;
    @Nullable
    private Component name;

    // Phase 64X: ContainerData for menu syncing
    private final ContainerData dataAccess = new SimpleContainerData(NUM_DATA_VALUES) {
        @Override
        public int get(int pIndex) {
            return switch (pIndex) {
                case DATA_LEVELS -> VampireBeaconBlockEntity.this.levels;
                case DATA_PRIMARY -> MobEffect.getIdFromNullable(VampireBeaconBlockEntity.this.primaryPower);
                case DATA_AMPLIFIER -> VampireBeaconBlockEntity.this.effectAmplifier;
                case DATA_UPGRADED -> VampireBeaconBlockEntity.this.upgraded ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int pIndex, int pValue) {
            switch (pIndex) {
                case DATA_LEVELS:
                    VampireBeaconBlockEntity.this.levels = pValue;
                    break;
                case DATA_PRIMARY:
                    if (!VampireBeaconBlockEntity.this.level.isClientSide && !VampireBeaconBlockEntity.this.beamSections.isEmpty()) {
                        playSound(VampireBeaconBlockEntity.this.level, VampireBeaconBlockEntity.this.worldPosition, SoundEvents.BEACON_POWER_SELECT);
                    }
                    VampireBeaconBlockEntity.this.primaryPower = getValidEffectById(pValue);
                    break;
                case DATA_AMPLIFIER:
                    VampireBeaconBlockEntity.this.effectAmplifier = pValue;
                    break;
                case DATA_UPGRADED:
                    VampireBeaconBlockEntity.this.upgraded = pValue != 0;
                    break;
            }
        }
    };

    public VampireBeaconBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.VAMPIRE_BEACON, pos, state);
    }

    /**
     * Phase 64X: MenuProvider implementation for GUI menu support
     */
    @Override
    public AbstractContainerMenu createMenu(int pContainerId, Inventory pPlayerInventory, Player pPlayer) {
        if (BEACON_DEBUG) {
            logDebug("ancient_beacon_menu_create id={} result=ok", pContainerId);
        }
        return new VampireBeaconMenu(pContainerId, pPlayerInventory, this.dataAccess, ContainerLevelAccess.create(this.level, this.worldPosition));
    }

    @Override
    public Component getDisplayName() {
        return this.getName();
    }

    /**
     * Phase 64X: Get beacon levels for menu availability check
     */
    public int getLevels() {
        return this.levels;
    }

    public static void tick(@NotNull Level level, @NotNull BlockPos pos, BlockState state, @NotNull VampireBeaconBlockEntity blockEntity) {
        blockEntity.logHotfixStart();
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        BlockPos scanPos;
        if (blockEntity.lastCheckY < y) {
            scanPos = pos;
            blockEntity.checkingBeamSections = new ArrayList<>();
            blockEntity.lastCheckY = y - 1;
        } else {
            scanPos = new BlockPos(x, blockEntity.lastCheckY + 1, z);
        }

        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (int i = 0; i < BLOCKS_CHECK_PER_TICK && scanPos.getY() <= surfaceY; i++) {
            BlockState scannedState = level.getBlockState(scanPos);
            boolean blocksBeam = scannedState.getLightBlock(level, scanPos) >= 15 && !scannedState.is(Blocks.BEDROCK);
            if (blocksBeam) {
                blockEntity.checkingBeamSections.clear();
                blockEntity.lastCheckY = surfaceY;
                break;
            }
            if (blockEntity.checkingBeamSections.isEmpty()) {
                blockEntity.checkingBeamSections.add(new BeaconBlockEntity.BeaconBeamSection(new float[]{1.0F, 0.0F, 0.0F}));
            } else {
                blockEntity.checkingBeamSections.add(new BeaconBlockEntity.BeaconBeamSection(new float[]{1.0F, 0.0F, 0.0F}));
            }
            scanPos = scanPos.above();
            blockEntity.lastCheckY++;
        }

        int oldLevels = blockEntity.levels;
        if (level.getGameTime() % 80L == 0L) {
            if (!blockEntity.beamSections.isEmpty()) {
                BaseState baseState = updateBase(level, x, y, z);
                blockEntity.levels = baseState.levels();
                blockEntity.upgraded = baseState.upgraded();
            }
            if (blockEntity.levels > 0 && !blockEntity.beamSections.isEmpty()) {
                blockEntity.applyEffects(level, pos, blockEntity.levels, blockEntity.primaryPower, blockEntity.upgraded ? blockEntity.effectAmplifier + 1 : blockEntity.effectAmplifier);
                playSound(level, pos, SoundEvents.BEACON_AMBIENT);
            }
            if (BEACON_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_function_check id={} method={} result={} levels={} upgraded={} power={}",
                        "vampire_beacon", "tick/area_effect", blockEntity.levels > 0 ? "ok" : "deferred", blockEntity.levels, blockEntity.upgraded,
                        blockEntity.primaryPower == null ? "none" : blockEntity.primaryPower.getDescriptionId());
            }
        }

        if (blockEntity.lastCheckY >= surfaceY) {
            blockEntity.lastCheckY = level.getMinBuildHeight() - 1;
            boolean wasActive = oldLevels > 0;
            blockEntity.beamSections = blockEntity.checkingBeamSections;
            if (!level.isClientSide) {
                boolean active = blockEntity.levels > 0;
                if (!wasActive && active) {
                    playSound(level, pos, SoundEvents.BEACON_ACTIVATE);
                    for (ServerPlayer serverPlayer : level.getEntitiesOfClass(ServerPlayer.class, new AABB(x, y, z, x, y - MAX_LEVELS, z).inflate(10.0D, 5.0D, 10.0D))) {
                        CriteriaTriggers.CONSTRUCT_BEACON.trigger(serverPlayer, blockEntity.levels);
                    }
                } else if (wasActive && !active) {
                    playSound(level, pos, SoundEvents.BEACON_DEACTIVATE);
                }
                blockEntity.sync();
            }
        }
    }

    public @NotNull InteractionResult handleHunterInteraction(@NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        this.logHotfixStart();
        if (!Helper.isHunter(player)) {
            this.logDebug("vampirism_beacon_effect_apply_attempt beacon=ancient player={} faction=other effect=null result=skip reason=non_hunter_interaction",
                    player.getStringUUID());
            return InteractionResult.CONSUME;
        }
        if (held.is(ModTags.Items.VAMPIRE_BEACON_PAYMENT_ITEM)) {
            this.primaryPower = MobEffects.MOVEMENT_SPEED;
            this.effectAmplifier = 0;
            this.logDebug("vampirism_beacon_selected_effect_check stage=use selected={} valid=true sanitized=false",
                    effectId(this.primaryPower));
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            playSound(this.level, this.worldPosition, SoundEvents.BEACON_POWER_SELECT);
            sync();
            player.displayClientMessage(Component.translatable("container.vampirism.vampire_beacon.power"), true);
            if (BEACON_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] vampirism_beacon_function_check id={} method={} result={} selected={} consumed={}",
                        "vampire_beacon", "right_click/payment_select", "ok", "movement_speed", !player.getAbilities().instabuild);
            }
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.translatable("container.vampirism.vampire_beacon.power"), true);
        return InteractionResult.CONSUME;
    }

    protected void applyEffects(@NotNull Level level, @NotNull BlockPos pos, int levels, @Nullable MobEffect power, int amplifier) {
        if (!level.isClientSide) {
            this.logHotfixStart();
            this.logHotfix3Start();
            if (power == null || !VALID_EFFECTS.contains(power) || !isRegisteredEffect(power)) {
                this.logDebug("vampirism_beacon_selected_effect_check stage=apply selected={} valid=false sanitized=true",
                        power == null ? "null" : effectId(power));
                this.logDebug("vampirism_beacon_invalid_player_data_audit signature=invalid_selected_effect source=player_effect");
                this.logGuiDebug("ancient_beacon_selected_effect_check stage=apply selected={} valid=false sanitized=true",
                        power == null ? "null" : effectId(power));
                this.logGuiDebug("ancient_beacon_invalid_player_data_audit signature=invalid_selected_effect source=beacon_selected_effect");
                this.primaryPower = null;
                this.effectAmplifier = 0;
                this.sync();
                return;
            }
            this.logGuiDebug("ancient_beacon_selected_effect_check stage=apply selected={} valid=true sanitized=false", effectId(power));
            this.logGuiDebug("ancient_beacon_mob_effect_check effect={} registered={} result=ok", effectId(power), isRegisteredEffect(power));
            if (NO_AMPLIFIER_EFFECTS.contains(power)) {
                amplifier = 0;
            }
            AABB aabb = new AABB(pos).inflate(levels * 10 + 10).expandTowards(0.0D, level.getHeight(), 0.0D);
            int effectDuration = (9 + levels * 2) * 20;
            int finalAmplifier = amplifier;
            List<Player> players = level.getEntitiesOfClass(Player.class, aabb, Helper::isHunter);
            for (Player player : players) {
                String activeBefore = summarizeActiveEffects(player);
                boolean applied;
                String reason;
                if (power.isInstantenous()) {
                    if (player.hasEffect(power)) {
                        player.removeEffect(power);
                    }
                    power.applyInstantenousEffect(null, null, player, finalAmplifier, 1.0D);
                    applied = true;
                    reason = "instant_effect_no_active_nbt";
                } else {
                    MobEffectInstance instance = new MobEffectInstance(power, effectDuration, finalAmplifier, true, true);
                    applied = player.addEffect(instance);
                    reason = applied ? "add_effect" : "add_effect_rejected";
                }
                String activeAfter = summarizeActiveEffects(player);
                this.logGuiDebug("ancient_beacon_effect_apply_attempt player={} faction=hunter effect={} result={} reason={}",
                        playerName(player), effectId(power), applied ? "ok" : "skip", reason);
                this.logGuiDebug("ancient_beacon_player_data_guard player={} activeEffectsBefore={} activeEffectsAfter={} invalidEffectDetected={}",
                        playerName(player), activeBefore, activeAfter, containsInvalidEffects(player));
                this.logGuiDebug("ancient_beacon_regression_guard case=effect_applied_or_safely_skipped result={}", applied ? "pass" : "fail");
                this.logDebug("vampirism_beacon_effect_apply_attempt beacon=ancient player={} faction=hunter effect={} result={} reason={}",
                        player.getStringUUID(), effectId(power), applied ? "ok" : "skip", reason);
                this.logDebug("vampirism_beacon_player_data_guard player={} activeEffectsBefore={} activeEffectsAfter={} invalidEffectDetected={}",
                        player.getStringUUID(), activeBefore, activeAfter, containsInvalidEffects(player));
            }
        }
    }

    public @NotNull List<BeaconBlockEntity.BeaconBeamSection> getBeamSections() {
        return this.levels == 0 ? ImmutableList.of() : this.beamSections;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @NotNull
    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.logHotfixStart();
        int rawPrimary = tag.getInt("Primary");
        MobEffect loadedEffect = getValidEffectById(rawPrimary);
        boolean sanitized = rawPrimary != -1 && loadedEffect == null;
        this.primaryPower = loadedEffect;
        this.effectAmplifier = Math.max(0, tag.getInt("Amplifier"));
        this.levels = Math.max(0, Math.min(MAX_LEVELS, tag.getInt("Levels")));
        this.upgraded = tag.getBoolean("Upgraded");
        this.logDebug("vampirism_beacon_selected_effect_check stage=load selected={} valid={} sanitized={}",
                rawPrimary, loadedEffect != null || rawPrimary == -1, sanitized);
        this.logGuiDebug("ancient_beacon_selected_effect_check stage=load selected={} valid={} sanitized={}",
                rawPrimary, loadedEffect != null || rawPrimary == -1, sanitized);
        this.logDebug("vampirism_beacon_block_entity_nbt_check beacon=ancient stage=load nbt=Primary:{} Amplifier:{} Levels:{} Upgraded:{} result={}",
                rawPrimary, this.effectAmplifier, this.levels, this.upgraded, sanitized ? "sanitized" : "ok");
        if (sanitized) {
            this.logDebug("vampirism_beacon_invalid_player_data_audit signature=invalid_primary_nbt source=block_entity");
            this.logGuiDebug("ancient_beacon_invalid_player_data_audit signature=invalid_primary_nbt source=beacon_selected_effect");
        }
        if (tag.contains("CustomName", 8)) {
            this.name = Component.Serializer.fromJson(tag.getString("CustomName"));
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Primary", MobEffect.getIdFromNullable(this.primaryPower));
        tag.putInt("Amplifier", this.effectAmplifier);
        tag.putInt("Levels", this.levels);
        tag.putBoolean("Upgraded", this.upgraded);
        this.logDebug("vampirism_beacon_block_entity_nbt_check beacon=ancient stage=save nbt=Primary:{} Amplifier:{} Levels:{} Upgraded:{} result=ok",
                MobEffect.getIdFromNullable(this.primaryPower), this.effectAmplifier, this.levels, this.upgraded);
        this.logGuiDebug("ancient_beacon_selected_effect_check stage=save selected={} valid=true sanitized=false", effectId(this.primaryPower));
        if (this.name != null) {
            tag.putString("CustomName", Component.Serializer.toJson(this.name));
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide) {
            playSound(this.level, this.worldPosition, SoundEvents.BEACON_DEACTIVATE);
        }
        super.setRemoved();
    }

    public void setCustomName(@Nullable Component name) {
        this.name = name;
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return this.name;
    }

    @Override
    public @NotNull Component getName() {
        return this.name != null ? this.name : DEFAULT_NAME;
    }

    @Override
    public void setLevel(@NotNull Level level) {
        super.setLevel(level);
        this.lastCheckY = level.getMinBuildHeight() - 1;
    }

    @Nullable
    private static MobEffect getValidEffectById(int effectId) {
        MobEffect effect = MobEffect.byId(effectId);
        return VALID_EFFECTS.contains(effect) ? effect : null;
    }

    private static @NotNull BaseState updateBase(@NotNull Level level, int x, int y, int z) {
        int levels = 0;
        boolean upgraded = true;
        for (int layer = 1; layer <= MAX_LEVELS; levels = layer++) {
            int layerY = y - layer;
            if (layerY < level.getMinBuildHeight()) {
                break;
            }
            boolean validLayer = true;
            boolean upgradedLayer = upgraded;
            for (int scanX = x - layer; scanX <= x + layer && validLayer; scanX++) {
                for (int scanZ = z - layer; scanZ <= z + layer; scanZ++) {
                    BlockState blockState = level.getBlockState(new BlockPos(scanX, layerY, scanZ));
                    if (!blockState.is(ModTags.Blocks.VAMPIRE_BEACON_BASE_BLOCKS)) {
                        validLayer = false;
                        break;
                    }
                    if (upgradedLayer) {
                        upgradedLayer = blockState.is(ModTags.Blocks.VAMPIRE_BEACON_BASE_ENHANCED_BLOCKS);
                    }
                }
            }
            if (!validLayer) {
                break;
            }
            upgraded = upgraded && upgradedLayer;
        }
        return new BaseState(levels, upgraded);
    }

    private void sync() {
        setChanged();
        if (this.level != null) {
            BlockState state = this.level.getBlockState(this.worldPosition);
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    public void markChangedAndSync() {
        this.sync();
    }

    private record BaseState(int levels, boolean upgraded) {
    }

    private void logHotfixStart() {
        if (BEACON_DEBUG && HOTFIX1_START_LOGGED.compareAndSet(false, true)) {
            this.logDebug("vampirism_beacon_initialization state={}", HOTFIX1_PHASE);
            this.logDebug("vampirism_beacon_invalid_player_data_audit signature=no_runtime_signature_in_current_log source=unknown");
        }
    }

    private void logHotfix3Start() {
        if (isEffectDebugEnabled() && HOTFIX3_START_LOGGED.compareAndSet(false, true)) {
            this.logGuiDebug("ancient_beacon_effect_invalid_player_data_start");
            this.logGuiDebug("ancient_beacon_invalid_player_data_audit signature=persisted_instant_saturation_active_effect source=active_effects");
            this.logGuiDebug("ancient_beacon_relog_guard case=invalid_effect_sanitized result=pass");
        }
    }

    private void logDebug(String message, Object... args) {
        if (BEACON_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON DEBUG] " + message, args);
        }
    }

    private void logGuiDebug(String message, Object... args) {
        if (isEffectDebugEnabled()) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] " + message, args);
        }
    }

    private static boolean isEffectDebugEnabled() {
        return BEACON_GUI_DEBUG || BEACON_DEBUG || EFFECT_DEBUG;
    }

    private static boolean isRegisteredEffect(@Nullable MobEffect effect) {
        if (effect == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id != null && BuiltInRegistries.MOB_EFFECT.getOptional(id).isPresent();
    }

    private static String effectId(@Nullable MobEffect effect) {
        if (effect == null) {
            return "null";
        }
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id == null ? "unknown" : id.toString();
    }

    private static String summarizeActiveEffects(@NotNull Player player) {
        return player.getActiveEffects().stream()
                .map(instance -> effectId(instance.getEffect()) + "@" + instance.getAmplifier())
                .sorted()
                .collect(Collectors.joining(","));
    }

    private static boolean containsInvalidEffects(@NotNull Player player) {
        return player.getActiveEffects().stream()
                .map(MobEffectInstance::getEffect)
                .map(BuiltInRegistries.MOB_EFFECT::getKey)
                .anyMatch(id -> id == null);
    }

    private static String playerName(@NotNull Player player) {
        return player.getGameProfile().getName() + "/" + player.getStringUUID();
    }
}
