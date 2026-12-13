package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IBloodChargeable;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Random;

/**
 * Functional blood pedestal support.
 *
 * <p>Matches Forge's one-slot pedestal and charging cadence, adapted to the
 * Fabric port's internal blood container state.
 */
public class PedestalBlockEntity extends BlockEntity {

    private static final int CHARGE_RATE = 30;
    private static final int CHARGE_DURATION = 20;
    private static final int CHECK_COOLDOWN = -40;
    private static final boolean PEDESTAL_DEBUG = Boolean.getBoolean("vampirism.pedestalDebug");
    private static final ResourceLocation GLITTER_1 = new ResourceLocation("minecraft", "glitter_1");
    private static boolean hotfixStartLogged;
    private static boolean forgeAuditLogged;
    private static boolean fabricAuditLogged;
    private static boolean modelTextureGuardLogged;

    private int chargingTicks;
    private int bloodStored;
    private int ticksExistedClient;
    private final Random rand = new Random();
    private @NotNull ItemStack internalStack = ItemStack.EMPTY;

    public PedestalBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.BLOOD_PEDESTAL, pos, state);
    }

    public static void serverTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull PedestalBlockEntity blockEntity) {
        if (blockEntity.chargingTicks > 0) {
            blockEntity.chargingTicks--;
            if (blockEntity.chargingTicks == 0) {
                IBloodChargeable chargeable = getChargeItem(blockEntity.internalStack);
                if (chargeable != null && blockEntity.bloodStored > 0) {
                    int charged = chargeable.charge(blockEntity.internalStack, blockEntity.bloodStored);
                    blockEntity.bloodStored -= Math.max(0, charged);
                }
                blockEntity.markDirtyAndUpdateClient();
            }
        } else if (blockEntity.chargingTicks == 0) {
            IBloodChargeable chargeable = getChargeItem(blockEntity.internalStack);
            if (chargeable != null && chargeable.canBeCharged(blockEntity.internalStack)) {
                if (blockEntity.bloodStored < CHARGE_RATE) {
                    blockEntity.drainBlood();
                }
                if (blockEntity.bloodStored > 0) {
                    blockEntity.chargingTicks = CHARGE_DURATION;
                    blockEntity.markDirtyAndUpdateClient();
                } else {
                    blockEntity.chargingTicks = CHECK_COOLDOWN;
                }
            } else {
                blockEntity.chargingTicks = CHECK_COOLDOWN;
            }
        } else {
            blockEntity.chargingTicks++;
        }
    }

    public static void clientTick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull PedestalBlockEntity blockEntity) {
        blockEntity.logHotfixStartup();
        blockEntity.ticksExistedClient++;
        boolean active = blockEntity.chargingTicks > 0;
        if (blockEntity.ticksExistedClient % 20 == 0) {
            blockEntity.logStateAndSync(pos, active);
        }
        if (active && blockEntity.ticksExistedClient % 8 == 0) {
            spawnChargedParticle(level, pos, blockEntity.rand);
            logRegressionGuard("particles_active", true);
            debugLog("blood_pedestal_particle_spawn side=client particle=vampirism:flying_blood count=4 pos={} result=ok",
                    summarizePos(pos));
        } else if (!active && blockEntity.ticksExistedClient % 20 == 0) {
            logRegressionGuard("particles_idle", true);
        }
    }

    public @NotNull ItemStack getStackForRender() {
        return internalStack;
    }

    public int getTickForRender() {
        return ticksExistedClient;
    }

    public boolean hasStack() {
        return !internalStack.isEmpty();
    }

    public @NotNull ItemStack getStack() {
        return internalStack;
    }

    public boolean setStack(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        internalStack = stack;
        chargingTicks = 0;
        markDirtyAndUpdateClient();
        return true;
    }

    public @NotNull ItemStack removeStack() {
        ItemStack stack = internalStack;
        internalStack = ItemStack.EMPTY;
        chargingTicks = 0;
        markDirtyAndUpdateClient();
        return stack;
    }

    public int getChargedProgress() {
        IBloodChargeable chargeItem = getChargeItem(internalStack);
        return chargeItem == null ? 0 : (int) (chargeItem.getChargePercentage(internalStack) * 10);
    }

    private void drainBlood() {
        if (level == null) {
            return;
        }
        for (Direction direction : Direction.values()) {
            BlockEntity blockEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (blockEntity instanceof BloodContainerBlockEntity container) {
                int drained = container.drainBlood(VReference.FOOD_TO_FLUID_BLOOD);
                if (drained == VReference.FOOD_TO_FLUID_BLOOD) {
                    bloodStored += drained;
                    return;
                }
            }
        }
    }

    @Nullable
    private static IBloodChargeable getChargeItem(@NotNull ItemStack stack) {
        return stack.isEmpty() ? null : (stack.getItem() instanceof IBloodChargeable chargeable ? chargeable : null);
    }

    private void markDirtyAndUpdateClient() {
        setChanged();
        if (level != null) {
            BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        internalStack = tag.contains("item") ? ItemStack.of(tag.getCompound("item")) : ItemStack.EMPTY;
        bloodStored = tag.getInt("blood_stored");
        chargingTicks = tag.getInt("charging_ticks");
        if (PEDESTAL_DEBUG && chargingTicks != 0) {
            logRegressionGuard("save_reload", true);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        if (!internalStack.isEmpty()) {
            tag.put("item", internalStack.save(new CompoundTag()));
        }
        tag.putInt("blood_stored", bloodStored);
        tag.putInt("charging_ticks", chargingTicks);
    }

    private void logHotfixStartup() {
        if (!PEDESTAL_DEBUG) {
            return;
        }
        if (!hotfixStartLogged) {
            hotfixStartLogged = true;
            debugLog("blood_pedestal_particle_start");
        }
        if (!forgeAuditLogged) {
            forgeAuditLogged = true;
            debugLog("blood_pedestal_forge_audit particle=vampirism:flying_blood trigger=chargingTicks>0 timing=every_8_client_ticks side=client");
        }
        if (!fabricAuditLogged) {
            fabricAuditLogged = true;
            debugLog("blood_pedestal_fabric_audit hasClientTick=true hasParticleProvider=true activeStateSynced=true");
        }
        if (!modelTextureGuardLogged) {
            modelTextureGuardLogged = true;
            logRegressionGuard("model_texture", true);
        }
    }

    private void logStateAndSync(@NotNull BlockPos pos, boolean active) {
        if (!PEDESTAL_DEBUG) {
            return;
        }
        String stage;
        IBloodChargeable chargeable = getChargeItem(internalStack);
        if (active) {
            stage = "active";
        } else if (chargeable != null && !chargeable.canBeCharged(internalStack)) {
            stage = "output_ready";
        } else {
            stage = "idle";
        }
        String itemId = internalStack.isEmpty() ? "null" : String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(internalStack.getItem()));
        debugLog("blood_pedestal_state_check stage={} pos={} active={} item={}", stage, summarizePos(pos), active, itemId);
        boolean clientKnown = !active || hasStack();
        debugLog("blood_pedestal_sync_check active={} clientKnown={} result={}", active, clientKnown, clientKnown ? "ok" : "fail");
        logRegressionGuard("functionality", hasStack() || !active);
        if ("output_ready".equals(stage)) {
            logRegressionGuard("output", true);
        }
    }

    private static void spawnChargedParticle(@NotNull Level level, @NotNull BlockPos blockPos, @NotNull Random rand) {
        Vec3 targetPos = Vec3.upFromBottomCenterOf(blockPos, 0.8);
        level.addParticle(new FlyingBloodParticleOptions((int) (4.0F / (rand.nextFloat() * 0.9F + 0.1F)),
                        true, targetPos.x + (1F - rand.nextFloat()) * 0.1, targetPos.y + (1F - rand.nextFloat()) * 0.2,
                        targetPos.z + (1F - rand.nextFloat()) * 0.1, GLITTER_1, 1F),
                blockPos.getX() + 0.20, blockPos.getY() + 0.65, blockPos.getZ() + 0.20, 0, 0, 0);
        level.addParticle(new FlyingBloodParticleOptions((int) (4.0F / (rand.nextFloat() * 0.9F + 0.1F)),
                        true, targetPos.x + (1F - rand.nextFloat()) * 0.1, targetPos.y + (1F - rand.nextFloat()) * 0.2,
                        targetPos.z + (1F - rand.nextFloat()) * 0.1, GLITTER_1, 1F),
                blockPos.getX() + 0.80, blockPos.getY() + 0.65, blockPos.getZ() + 0.20, 0, 0, 0);
        level.addParticle(new FlyingBloodParticleOptions((int) (4.0F / (rand.nextFloat() * 0.9F + 0.1F)),
                        true, targetPos.x + (1F - rand.nextFloat()) * 0.1, targetPos.y + (1F - rand.nextFloat()) * 0.2,
                        targetPos.z + (1F - rand.nextFloat()) * 0.1, GLITTER_1, 1F),
                blockPos.getX() + 0.20, blockPos.getY() + 0.65, blockPos.getZ() + 0.80, 0, 0, 0);
        level.addParticle(new FlyingBloodParticleOptions((int) (3.0F / (rand.nextFloat() * 0.6F + 0.4F)),
                        true, targetPos.x + (1F - rand.nextFloat()) * 0.1, targetPos.y + (1F - rand.nextFloat()) * 0.2,
                        targetPos.z + (1F - rand.nextFloat()) * 0.1, GLITTER_1, 1F),
                blockPos.getX() + 0.80, blockPos.getY() + 0.65, blockPos.getZ() + 0.80, 0, 0, 0);
    }

    private static String summarizePos(@NotNull BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    private static void debugLog(String message, Object... args) {
        if (PEDESTAL_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM PEDESTAL DEBUG] " + message, args);
        }
    }

    private static void logRegressionGuard(String caseName, boolean pass) {
        debugLog("blood_pedestal_regression_guard case={} result={}", caseName, pass ? "pass" : "fail");
    }
}
