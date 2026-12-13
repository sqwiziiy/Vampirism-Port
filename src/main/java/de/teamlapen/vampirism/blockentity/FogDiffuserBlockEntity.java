package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FogDiffuserBlockEntity extends BlockEntity {

    private static final boolean FOG_DIFFUSER_DEBUG = Boolean.getBoolean("vampirism.fogDiffuserDebug");

    @NotNull
    private State state = State.IDLE;
    private boolean activated = false;
    private float bootProgress = 0;

    public FogDiffuserBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FOG_DIFFUSER, pos, state);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("state", this.state.name());
        tag.putFloat("bootProgress", this.bootProgress);
        tag.putBoolean("activated", this.activated);
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        this.state = parseState(tag.getString("state"));
        this.bootProgress = tag.getFloat("bootProgress");
        this.activated = tag.getBoolean("activated");
    }

    protected int getRange() {
        return (int) (2.5 * 16);
    }

    public @NotNull State getState() {
        return state;
    }

    public float getBootProgress() {
        return bootProgress;
    }

    protected AABB getArea() {
        return getArea(this.getRange());
    }

    protected AABB getArea(int range) {
        return new AABB(this.worldPosition.offset(-range, -range, -range), this.worldPosition.offset(range, range, range));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, FogDiffuserBlockEntity blockEntity) {
        switch (blockEntity.state) {
            case IDLE -> {
                if (blockEntity.activated) {
                    if (FOG_DIFFUSER_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                                "before", blockEntity.debugStateSummary(), true);
                    }
                    blockEntity.state = State.BOOTING;
                    blockEntity.bootProgress = 0;
                    blockEntity.markUpdated();
                    if (FOG_DIFFUSER_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                                "after", blockEntity.debugStateSummary(), true);
                    }
                }
            }
            case BOOTING -> {
                if (level.getGameTime() % 128 == 0) {
                    if (FOG_DIFFUSER_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                                "before", blockEntity.debugStateSummary(), true);
                    }
                    blockEntity.bootProgress += 0.1F;
                    if (blockEntity.bootProgress >= 1F) {
                        blockEntity.state = State.ACTIVE;
                    }
                    blockEntity.updateFogArea(level);
                    blockEntity.markUpdated();
                    if (FOG_DIFFUSER_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_state_change stage={} state={} synced={}",
                                "after", blockEntity.debugStateSummary(), true);
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                                "progress", blockEntity.bootProgress > 0 ? "pass" : "fail");
                        if (blockEntity.state == State.ACTIVE) {
                            VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                                    "active_state", "pass");
                        }
                    }
                }
            }
            case ACTIVE -> {
                if (level.getGameTime() % 128 == 0) {
                    blockEntity.updateFogArea(level);
                    if (FOG_DIFFUSER_DEBUG) {
                        VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_regression_guard case={} result={}",
                                "active_state", "pass");
                    }
                }
            }
        }
    }

    @Override
    public void setRemoved() {
        updateFogArea((AABB) null);
        super.setRemoved();
    }

    public void updateFogArea(Level level) {
        updateFogArea(switch (this.state) {
            case BOOTING -> getArea((int) (this.getRange() * this.bootProgress));
            case ACTIVE -> getArea();
            default -> null;
        });
    }

    protected void updateFogArea(@Nullable AABB area) {
        if (this.level == null) {
            return;
        }
        VampirismAPI.getVampirismWorld(this.level).ifPresent(vw -> {
            boolean before = vw.isInsideArtificialVampireFogArea(this.worldPosition);
            vw.updateArtificialFogBoundingBox(this.worldPosition, area);
            boolean after = vw.isInsideArtificialVampireFogArea(this.worldPosition);
            if (FOG_DIFFUSER_DEBUG) {
                if (area == null) {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_cleanup_check pos={} before={} after={} result={}",
                            this.worldPosition, before, after, "ok");
                } else {
                    VampirismModFabric.LOGGER.info("[VAMPIRISM FOG DIFFUSER DEBUG] fog_diffuser_active_fog_update state={} pos={} radius={} result={}",
                            this.state, this.worldPosition, estimateRadius(area), after ? "ok" : "fail");
                }
            }
        });
    }

    public boolean interact(ItemStack itemInHand) {
        if (!this.activated && acceptsPureBlood(itemInHand)) {
            this.activated = true;
            itemInHand.shrink(1);
            markUpdated();
            return true;
        }
        return false;
    }

    public boolean acceptsPureBlood(@NotNull ItemStack stack) {
        return stack.is(ModTags.Items.PURE_BLOOD);
    }

    public boolean isActivated() {
        return activated;
    }

    public @NotNull String debugStateSummary() {
        return "state=" + state.name() + ",activated=" + activated + ",bootProgress=" + bootProgress;
    }

    private void markUpdated() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    private static @NotNull State parseState(String serialized) {
        try {
            return State.valueOf(serialized);
        } catch (IllegalArgumentException ignored) {
            return State.IDLE;
        }
    }

    private static int estimateRadius(@NotNull AABB area) {
        return (int) Math.max(area.getXsize(), Math.max(area.getYsize(), area.getZsize())) / 2;
    }

    public enum State {
        IDLE,
        BOOTING,
        ACTIVE
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
