package de.teamlapen.vampirism.blockentity;

import de.teamlapen.lib.lib.blockentity.InventoryBlockEntity;
import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.lib.lib.inventory.InventoryHelper;
import de.teamlapen.lib.lib.util.ValuedObject;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.AltarPillarBlock;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.advancements.trigger.VampireActionCriterionTrigger;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.inventory.AltarInfusionMenu;
import de.teamlapen.vampirism.items.PureBloodItem;
import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * BlockEntity for the Altar of Infusion.
 *
 * <p>Phase 12C: full ritual logic ported from Forge {@code AltarInfusionBlockEntity}.
 *
 * <p>Forge adaptations:
 * <ul>
 *   <li>{@code VampirismPlayerAttributes.get(player).vampireLevel}
 *       replaced with {@code FactionPlayerHandler.getOpt} + {@code getCurrentLevel}.</li>
 *   <li>{@code LazyOptional} replaced with {@code java.util.Optional}.</li>
 *   <li>{@code ModAdvancements} skipped — TODO deferred.</li>
 *   <li>{@code ModStats} skipped — TODO deferred.</li>
 * </ul>
 */
public class AltarInfusionBlockEntity extends InventoryBlockEntity {

    private static final Logger LOGGER = LogManager.getLogger(AltarInfusionBlockEntity.class);

    /** Ritual duration in ticks (matches Forge constant). */
    static final int DURATION_TICK = 450;

    /** Tip search radius in blocks around the altar. */
    private static final int TIP_SEARCH_RADIUS = 4;

    // ── State fields ──────────────────────────────────────────────────────────

    private int runningTick;

    @Nullable private Player   player;
    @Nullable private BlockPos[] tips;
    private int targetLevel;
    @Nullable private UUID playerToLoadUUID;

    // ── Construction ──────────────────────────────────────────────────────────

    public AltarInfusionBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.ALTAR_INFUSION, pos, state, 3,
                new InventoryContainerMenu.SelectorInfo(
                        s -> s.getItem() instanceof PureBloodItem, 44, 34),
                new InventoryContainerMenu.SelectorInfo(
                        s -> s.getItem() == ModItems.HUMAN_HEART, 80, 34),
                new InventoryContainerMenu.SelectorInfo(
                        s -> s.getItem() == ModItems.VAMPIRE_BOOK, 116, 34));
    }

    // ── Activation ───────────────────────────────────────────────────────────

    public @NotNull Result canActivate(@NotNull Player player) {
        if (runningTick > 0) return Result.ISRUNNING;

        this.player  = null;
        targetLevel  = getCurrentVampireLevel(player) + 1;

        int requiredPoints = VampireLeveling.getInfusionRequirement(targetLevel)
                .map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints)
                .orElse(-1);
        if (requiredPoints == -1) return Result.WRONGLEVEL;

        assert level != null;
        if (level.isDay()) return Result.NIGHTONLY;

        if (!checkStructureLevel(requiredPoints)) { tips = null; return Result.STRUCTUREWRONG; }
        if (!checkItemRequirements())             { tips = null; return Result.INVMISSING; }
        return Result.OK;
    }

    public void startRitual(@NotNull Player player) {
        this.player  = player;
        runningTick  = DURATION_TICK;
        setChanged();
        assert level != null;
        if (!level.isClientSide) {
            if (tips != null) {
                for (BlockPos tip : tips) {
                    ModParticles.spawnParticlesServer(level,
                            new FlyingBloodParticleOptions(60, false,
                                    tip.getX() + 0.5, tip.getY() + 0.3, tip.getZ() + 0.5,
                                    new ResourceLocation("minecraft", "critical_hit"), 1.0f),
                            worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                            3, 0.1, 0.1, 0.1, 0);
                }
            }
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DURATION_TICK, 10));
        setChanged();
    }

    // ── Static ticker ─────────────────────────────────────────────────────────

    public static void tick(@NotNull Level level, @NotNull BlockPos pos,
                            @NotNull BlockState state, @NotNull AltarInfusionBlockEntity be) {
        if (be.playerToLoadUUID != null) {
            if (!be.loadRitual(be.playerToLoadUUID)) return;
            be.playerToLoadUUID = null;
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }

        if (be.runningTick == DURATION_TICK && !level.isClientSide) {
            be.consumeItems();
            be.setChanged();
        }

        if (be.runningTick > 0) {
            be.runningTick--;
            be.tickRitual();
        }
    }

    // ── Per-tick logic ────────────────────────────────────────────────────────

    private void tickRitual() {
        if (player == null || !player.isAlive()) {
            runningTick = 1;
        } else if (player.getDeltaMovement().y >= 0) {
            player.setDeltaMovement(0D, 0D, 0D);
        } else {
            player.setDeltaMovement(0D, player.getDeltaMovement().y, 0D);
            player.setDeltaMovement(player.getDeltaMovement().multiply(1D, 0.5D, 1D));
        }

        PHASE phase = getCurrentPhase();

        assert level != null;
        if (level.isClientSide) {
            if (phase == PHASE.PARTICLE_SPREAD && runningTick % 15 == 0 && tips != null) {
                for (BlockPos tip : tips) {
                    ModParticles.spawnParticlesClient(level,
                            new FlyingBloodParticleOptions(60, false,
                                    tip.getX() + 0.5, tip.getY() + 0.3, tip.getZ() + 0.5,
                                    new ResourceLocation("minecraft", "critical_hit"), 1.0f),
                            worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                            0, 0, 0, 5, 0.1, RandomSource.create());
                }
            }
        }

        if (phase == PHASE.CLEAN_UP) {
            player = null;
            tips   = null;
            runningTick = 0;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            return;
        }

        if (phase == PHASE.LEVELUP) {
            if (!level.isClientSide) {
                if (player != null && getCurrentVampireLevel(player) == targetLevel - 1) {
                    FactionPlayerHandler.getOpt(player).ifPresent(handler ->
                            handler.setFactionLevel(VReference.VAMPIRE_FACTION,
                                    handler.getCurrentLevel(VReference.VAMPIRE_FACTION) + 1));
                    VampirePlayer.getOpt(player).ifPresent(v ->
                            v.drinkBlood(Integer.MAX_VALUE, 0, false, DrinkBloodContext.none()));
                    if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                        ModAdvancements.TRIGGER_VAMPIRE_ACTION.trigger(
                                serverPlayer, VampireActionCriterionTrigger.Action.PERFORM_RITUAL_INFUSION);
                    }
                }
            }
            else if (player != null) {
                level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE,
                        SoundSource.BLOCKS, 4.0F,
                        (1.0F + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F) * 0.7F, true);
                level.addParticle(ParticleTypes.EXPLOSION, player.getX(), player.getY(), player.getZ(),
                        1.0D, 0.0D, 0.0D);
            }

            if (player != null) {
                player.addEffect(new MobEffectInstance(ModEffects.SATURATION.get(), 400, 2));
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,   400, 2));
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,   400, 2));
            }
        }
    }

    // ── Structure / item checks ───────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private boolean checkStructureLevel(int required) {
        BlockPos[] allTips = findTips();
        if (allTips.length == 0) return false;

        ValuedObject<BlockPos>[] valuedTips = new ValuedObject[allTips.length];
        assert level != null;

        for (int i = 0; i < allTips.length; i++) {
            BlockPos tipPos = allTips[i];
            int pillarHeight = 0;
            AltarPillarBlock.EnumPillarType type = AltarPillarBlock.EnumPillarType.NONE;
            for (int dy = 1; dy <= 3; dy++) {
                BlockState s = level.getBlockState(tipPos.below(dy));
                if (s.getBlock() != ModBlocks.ALTAR_PILLAR) break;
                AltarPillarBlock.EnumPillarType t = s.getValue(AltarPillarBlock.TYPE_PROPERTY);
                if (t == AltarPillarBlock.EnumPillarType.NONE) break;
                if (pillarHeight == 0) { type = t; } else if (t != type) { break; }
                pillarHeight++;
            }
            int value = (int) (10 * Math.min(pillarHeight, 3) * type.getValue());
            valuedTips[i] = new ValuedObject<>(tipPos, value);
        }

        Arrays.sort(valuedTips, ValuedObject.getInvertedComparator());

        int found = 0;
        int limit = Math.min(valuedTips.length, 9);
        ValuedObject<BlockPos>[] subset = new ValuedObject[limit];
        for (int i = 0; i < limit; i++) {
            found  += valuedTips[i].value;
            subset[i] = valuedTips[i];
            if (found >= required * 10) {
                subset = Arrays.copyOf(subset, i + 1);
                break;
            }
        }
        this.tips = ValuedObject.extract(BlockPos.class, subset);
        return found >= required * 10;
    }

    private BlockPos @NotNull [] findTips() {
        assert level != null;
        List<BlockPos> found = new ArrayList<>();
        for (int x = -TIP_SEARCH_RADIUS; x <= TIP_SEARCH_RADIUS; x++) {
            for (int y = 1; y <= TIP_SEARCH_RADIUS; y++) {
                for (int z = -TIP_SEARCH_RADIUS; z <= TIP_SEARCH_RADIUS; z++) {
                    BlockPos p = worldPosition.offset(x, y, z);
                    if (level.getBlockState(p).getBlock() == ModBlocks.ALTAR_TIP) {
                        found.add(p);
                    }
                }
            }
        }
        return found.toArray(BlockPos[]::new);
    }

    private boolean checkItemRequirements() {
        return VampireLeveling.getInfusionRequirement(targetLevel).map(req -> {
            if (req.pureBloodQuantity() > 0) {
                ItemStack slot0 = getItem(0);
                if (!(slot0.getItem() instanceof PureBloodItem pbi)
                        || pbi.getLevel() < req.pureBloodLevel()
                        || slot0.getCount() < req.pureBloodQuantity()) return false;
            }
            if (req.humanHeartQuantity() > 0) {
                ItemStack slot1 = getItem(1);
                if (slot1.getItem() != ModItems.HUMAN_HEART
                        || slot1.getCount() < req.humanHeartQuantity()) return false;
            }
            if (req.vampireBookQuantity() > 0) {
                ItemStack slot2 = getItem(2);
                if (slot2.getItem() != ModItems.VAMPIRE_BOOK
                        || slot2.getCount() < req.vampireBookQuantity()) return false;
            }
            return true;
        }).orElse(false);
    }

    private void consumeItems() {
        VampireLeveling.getInfusionRequirement(targetLevel).ifPresent(req ->
                InventoryHelper.removeItems(this,
                        req.pureBloodQuantity(),
                        req.humanHeartQuantity(),
                        req.vampireBookQuantity()));
    }

    // ── NBT persistence ───────────────────────────────────────────────────────

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        int tick = tag.getInt("tick");
        if (tick > 0 && tag.hasUUID("playerUUID")) {
            this.playerToLoadUUID = tag.getUUID("playerUUID");
            this.runningTick      = tick;
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag compound) {
        super.saveAdditional(compound);
        compound.putInt("tick", runningTick);
        if (player != null) {
            compound.putUUID("playerUUID", player.getUUID());
        }
    }

    // ── Client sync ───────────────────────────────────────────────────────────

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    // ── Menu ─────────────────────────────────────────────────────────────────

    @Nullable
    @Override
    protected AbstractContainerMenu createMenu(int id, @NotNull Inventory playerInventory) {
        return new AltarInfusionMenu(id, playerInventory, this,
                level == null ? ContainerLevelAccess.NULL
                              : ContainerLevelAccess.create(level, worldPosition));
    }

    @Override
    protected @NotNull Component getDefaultName() {
        return Component.translatable("tile.vampirism.altar_infusion");
    }

    // ── State queries ─────────────────────────────────────────────────────────

    public @NotNull PHASE getCurrentPhase() {
        if (runningTick < 1)  return PHASE.NOT_RUNNING;
        if (runningTick == 1) return PHASE.CLEAN_UP;
        if (runningTick > (DURATION_TICK - 100))                               return PHASE.PARTICLE_SPREAD;
        if (runningTick < DURATION_TICK - 160 && runningTick >= DURATION_TICK - 200) return PHASE.BEAM1;
        if (runningTick < DURATION_TICK - 200 && runningTick > 50)             return PHASE.BEAM2;
        if (runningTick == 50) return PHASE.LEVELUP;
        if (runningTick < 50)  return PHASE.ENDING;
        return PHASE.WAITING;
    }

    public int getRunningTick() { return runningTick; }

    @Nullable
    public Player getPlayer() {
        return this.runningTick <= 1 ? null : this.player;
    }

    public BlockPos @Nullable [] getTips() {
        return this.runningTick <= 1 ? null : this.tips;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean loadRitual(@NotNull UUID playerID) {
        assert level != null;
        Player p = level.getPlayerByUUID(playerID);
        if (p == null || !p.isAlive()) {
            runningTick = 0;
            tips        = null;
            return true;
        }
        this.player      = p;
        this.targetLevel = getCurrentVampireLevel(p) + 1;
        int requiredPoints = VampireLeveling.getInfusionRequirement(targetLevel)
                .map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints)
                .orElse(-1);
        if (requiredPoints == -1 || !checkStructureLevel(requiredPoints)) {
            tips = null;
            runningTick = 0;
            LOGGER.warn("AltarInfusion @ {}: ritual aborted on reload (bad level/structure)", worldPosition);
        }
        return true;
    }

    private static int getCurrentVampireLevel(@Nullable Player player) {
        if (player == null) return 0;
        return FactionPlayerHandler.getOpt(player)
                .map(h -> h.getCurrentLevel(VReference.VAMPIRE_FACTION))
                .orElse(0);
    }

    // ── Enums ─────────────────────────────────────────────────────────────────

    public enum PHASE {
        NOT_RUNNING, PARTICLE_SPREAD, BEAM1, BEAM2, WAITING, LEVELUP, ENDING, CLEAN_UP
    }

    public enum Result {
        OK, ISRUNNING, WRONGLEVEL, NIGHTONLY, STRUCTUREWRONG, INVMISSING
    }
}
