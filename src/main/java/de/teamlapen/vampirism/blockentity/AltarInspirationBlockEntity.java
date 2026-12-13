package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModParticles;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import de.teamlapen.vampirism.particle.FlyingBloodEntityParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Altar of Inspiration - handles vampire leveling for levels 1-4.
 *
 * <p>Phase 13A7f: Ported from Forge {@code AltarInspirationBlockEntity}.
 *
 * <p>Fabric adaptations:
 * <ul>
 *   <li>Removed Forge Capabilities (FluidHandler) - using direct blood storage</li>
 *   <li>Removed ModelData (not supported in Fabric) - renderer will read bloodAmount directly</li>
 *   <li>{@code VampirismPlayerAttributes.get(player).vampireLevel} replaced with
 *       {@code FactionPlayerHandler.getOpt} + {@code getCurrentLevel}</li>
 *   <li>{@code LazyOptional} replaced with {@code java.util.Optional}</li>
 * </ul>
 *
 * <p>Ritual mechanics:
 * <ul>
 *   <li>Duration: 60 ticks (3 seconds)</li>
 *   <li>Tick 5: Lightning bolt (visual only) + heal player to full</li>
 *   <li>Tick 1: Drain blood, level up, regeneration effect, fill blood stats</li>
 * </ul>
 *
 * <p>Requirements (from {@link VampireLeveling}):
 * <ul>
 *   <li>Level 2: 40 blood units (4000 mB)</li>
 *   <li>Level 3: 70 blood units (7000 mB)</li>
 *   <li>Level 4: 100 blood units (10000 mB)</li>
 * </ul>
 */
public class AltarInspirationBlockEntity extends BlockEntity {

    /** Maximum blood capacity (100 units = 10000 mB). */
    public static final int CAPACITY = 100 * VReference.FOOD_TO_FLUID_BLOOD;

    /** Ritual duration in ticks. */
    private static final int RITUAL_TIME = 60;

    // ── State fields ──────────────────────────────────────────────────────────

    /** Current blood amount in mB (0-10000). */
    private int bloodAmount = 0;

    /** Remaining ritual ticks (0 = no ritual). */
    private int ritualTicksLeft = 0;

    /** Target level for current ritual (only valid when ritualTicksLeft > 0). */
    private int targetLevel = 0;

    /** Player performing the ritual (only valid when ritualTicksLeft > 0). */
    @Nullable
    private Player ritualPlayer = null;

    /** Server-side fallback for resolving the ritual player if the entity reference is refreshed. */
    @Nullable
    private UUID ritualPlayerId = null;

    // ── Construction ──────────────────────────────────────────────────────────

    public AltarInspirationBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.ALTAR_INSPIRATION, pos, state);
    }

    // ── Blood Management ──────────────────────────────────────────────────────

    /**
     * Gets current blood amount in mB.
     */
    public int getBloodAmount() {
        return bloodAmount;
    }

    /**
     * Gets fluid level for rendering (0-10, matching Forge's ModelData).
     */
    public int getFluidLevel() {
        if (bloodAmount == 0) return 0;
        float ratio = bloodAmount / (float) CAPACITY * 10;
        return (ratio > 0 && ratio < 1) ? 1 : (int) ratio;
    }

    /**
     * Fills blood into the altar.
     *
     * @param amount Amount in mB to fill
     * @return Actual amount filled
     */
    public int fillBlood(int amount) {
        int adjusted = amount - amount % VReference.FOOD_TO_FLUID_BLOOD;
        int filled = Math.min(CAPACITY - bloodAmount, adjusted);
        if (filled > 0) {
            bloodAmount += filled;
            setChanged();
            syncToClient();
        }
        return filled;
    }

    /**
     * Drains blood from the altar (only during ritual).
     *
     * @param amount Amount in mB to drain
     * @return Actual amount drained
     */
    private int drainBlood(int amount) {
        int drained = Math.min(bloodAmount, amount);
        if (drained > 0) {
            bloodAmount -= drained;
            setChanged();
            syncToClient();
        }
        return drained;
    }

    // ── Ritual Logic ──────────────────────────────────────────────────────────

    /**
     * Starts the inspiration ritual for the given player.
     *
     * @param player Player to level up
     */
    public void startRitual(@NotNull Player player) {
        if (ritualTicksLeft > 0 || !player.isAlive()) {
            return;
        }

        // Get current vampire level
        int currentLevel = FactionPlayerHandler.getOpt(player)
                .map(h -> h.getCurrentLevel(VReference.VAMPIRE_FACTION))
                .orElse(0);
        targetLevel = currentLevel + 1;

        // Check if level is valid for inspiration altar (1-4 only)
        var requirement = VampireLeveling.getInspirationRequirement(targetLevel);
        if (requirement.isEmpty()) {
            if (player.level().isClientSide) {
                player.displayClientMessage(
                        Component.translatable("text.vampirism.altar_infusion.ritual_level_wrong"),
                        true);
            }
            return;
        }

        // Check if enough blood is available
        int neededBlood = requirement.get().bloodAmount() * VReference.FOOD_TO_FLUID_BLOOD;
        if (bloodAmount + 99 < neededBlood) { // +99 for rounding (container fills in 100 mB steps)
            if (player.level().isClientSide) {
                player.displayClientMessage(
                        Component.translatable("text.vampirism.not_enough_blood"),
                        true);
            }
            return;
        }

        // Start ritual
        if (!player.level().isClientSide) {
            // Phase 13A8: Spawn blood particles flying to player
            ModParticles.spawnParticlesServer(
                    player.level(),
                    new FlyingBloodEntityParticleOptions(player.getId(), false),
                    worldPosition.getX() + 0.5,
                    worldPosition.getY() + 1,
                    worldPosition.getZ() + 0.5,
                    40, 0.1, 0.1, 0.1, 0);
        } else {
            // Client-side: optimistically drain blood for visual feedback
            drainBlood(neededBlood);
        }

        ritualPlayer = player;
        ritualPlayerId = player.getUUID();
        ritualTicksLeft = RITUAL_TIME;
        setChanged();
    }

    /**
     * Server tick handler for ritual progression.
     */
    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos,
                                   @NotNull BlockState state,
                                   @NotNull AltarInspirationBlockEntity blockEntity) {
        if (blockEntity.ritualTicksLeft <= 0) {
            return;
        }

        Player ritualPlayer = blockEntity.resolveRitualPlayer(level);
        if (ritualPlayer == null || !ritualPlayer.isAlive()) {
            blockEntity.clearRitual();
            return;
        }

        switch (blockEntity.ritualTicksLeft) {
            case 5 -> {
                // Spawn lightning bolt (visual only)
                LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(level);
                if (lightning != null) {
                    lightning.moveTo(Vec3.atBottomCenterOf(pos));
                    lightning.setVisualOnly(true);
                    level.addFreshEntity(lightning);
                }
                // Heal player to full health
                ritualPlayer.setHealth(ritualPlayer.getMaxHealth());
            }
            case 1 -> {
                // Drain blood
                var req = VampireLeveling.getInspirationRequirement(blockEntity.targetLevel);
                if (req.isEmpty()) {
                    blockEntity.clearRitual();
                    return;
                }
                int blood = req.get().bloodAmount() * VReference.FOOD_TO_FLUID_BLOOD;
                if (blockEntity.bloodAmount + 99 < blood) {
                    blockEntity.clearRitual();
                    return;
                }
                blockEntity.drainBlood(blood);

                // Apply regeneration effect (duration scales with level)
                ritualPlayer.addEffect(
                        new MobEffectInstance(MobEffects.REGENERATION,
                                blockEntity.targetLevel * 10 * 20));

                // Level up player
                FactionPlayerHandler.getOpt(ritualPlayer).ifPresent(h ->
                        h.setFactionLevel(VReference.VAMPIRE_FACTION, blockEntity.targetLevel));

                // Fill blood stats to max
                VampirePlayer.getOpt(ritualPlayer).ifPresent(v -> {
                    int missing = Math.max(0, v.getBloodStats().getMaxBlood() - v.getBloodLevel());
                    if (missing > 0) {
                        v.drinkBlood(missing, 0, false, DrinkBloodContext.none());
                    } else {
                        v.syncToClients();
                    }
                });
                blockEntity.clearRitual();
                return;
            }
        }

        blockEntity.ritualTicksLeft--;
        blockEntity.setChanged();
    }

    @Nullable
    private Player resolveRitualPlayer(@NotNull Level level) {
        if (ritualPlayer != null && ritualPlayer.isAlive() && ritualPlayer.level() == level) {
            return ritualPlayer;
        }
        if (!level.isClientSide && ritualPlayerId != null && level.getServer() != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(ritualPlayerId);
            if (player != null && player.isAlive() && player.level() == level) {
                ritualPlayer = player;
                return player;
            }
        }
        return null;
    }

    private void clearRitual() {
        ritualTicksLeft = 0;
        targetLevel = 0;
        ritualPlayer = null;
        ritualPlayerId = null;
        setChanged();
        syncToClient();
    }

    // ── NBT Persistence ───────────────────────────────────────────────────────

    @Override
    public void load(@NotNull CompoundTag nbt) {
        super.load(nbt);
        bloodAmount = nbt.getInt("BloodAmount");
        // Note: ritualPlayer is not persisted (ritual resets on chunk unload)
        ritualTicksLeft = 0;
        targetLevel = 0;
        ritualPlayer = null;
        ritualPlayerId = null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag nbt) {
        super.saveAdditional(nbt);
        nbt.putInt("BloodAmount", bloodAmount);
    }

    // ── Client Sync ───────────────────────────────────────────────────────────

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag nbt = super.getUpdateTag();
        nbt.putInt("BloodAmount", bloodAmount);
        return nbt;
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Syncs block entity data to client.
     */
    private void syncToClient() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
}
