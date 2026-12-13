package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * BlockEntity for coffins.
 *
 * <p>Phase 11C: ported from Forge CoffinBlockEntity.
 *
 * <p>Stores:
 * <ul>
 *   <li>{@link #color} — the dye colour of this coffin variant (default RED).</li>
 *   <li>{@link #lidPos} — animation progress 0–1 (client-only; deferred for Phase 11C).</li>
 * </ul>
 *
 * <p>Forge adaptations:
 * <ul>
 *   <li>{@code ModTiles.COFFIN.get()} → {@link ModBlockEntities#COFFIN} (direct field).</li>
 *   <li>{@code @OnlyIn(Dist.CLIENT) onDataPacket()} removed — vanilla
 *       {@link #handleUpdateTag(CompoundTag)} calls {@link #load(CompoundTag)} by default.</li>
 *   <li>{@code clientTickHead()} removed — ticker deferred (no BER in Phase 11C).
 *       {@link CoffinBlock#getTicker} returns {@code null}.</li>
 * </ul>
 */
public class CoffinBlockEntity extends BlockEntity {

    /** Animation state for the lid, 0 = closed, 1 = open. Client-side only; not ticked in Phase 11C. */
    public float lidPos;

    /** Dye colour of this coffin (default RED, matches Forge). */
    public DyeColor color = DyeColor.RED;

    private boolean playLidSoundFlag;

    public CoffinBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.COFFIN, pos, state);
    }

    public CoffinBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state, DyeColor color) {
        super(ModBlockEntities.COFFIN, pos, state);
        this.color = color;
    }

    /** Changes the dye colour and marks the block entity dirty for sync. */
    public void changeColor(DyeColor color) {
        this.color = color;
        setChanged();
    }

    // ── Sync ─────────────────────────────────────────────────────────────────

    /**
     * Returns the update packet sent to clients when the block entity changes.
     * Vanilla will call {@link #getUpdateTag()} to populate the packet.
     */
    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Returns the tag included in the update packet (and in the initial chunk data).
     * Vanilla's default {@link #handleUpdateTag(CompoundTag)} calls {@link #load(CompoundTag)},
     * so no separate override is needed.
     */
    @NotNull
    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    // ── NBT ──────────────────────────────────────────────────────────────────

    @Override
    public void load(@NotNull CompoundTag compound) {
        super.load(compound);
        this.color  = compound.contains("color") ? DyeColor.byId(compound.getInt("color")) : DyeColor.BLACK;
        this.lidPos = compound.getFloat("lidPos");
    }

    @Override
    public void saveAdditional(@NotNull CompoundTag compound) {
        super.saveAdditional(compound);
        compound.putInt("color",  this.color.getId());
        compound.putFloat("lidPos", this.lidPos);
    }

    /**
     * Marks dirty and immediately requests a sync packet so nearby clients see the new colour.
     */
    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null) {
            level.sendBlockUpdated(getBlockPos(),
                    level.getBlockState(worldPosition),
                    level.getBlockState(worldPosition), 3);
        }
    }

    /**
     * Client-side lid animation tick. Forge also played a lid sound here; the
     * Fabric port does not have the coffin sound registered yet, so this keeps
     * the visual animation without inventing a placeholder sound.
     */
    public static void clientTickHead(@NotNull Level level, @NotNull BlockPos pos, BlockState state,
                                      @NotNull CoffinBlockEntity blockEntity) {
        boolean isClosed = blockEntity.hasLevel() && CoffinBlock.isClosed(level, pos);
        if (!isClosed) {
            blockEntity.lidPos += 0.02F;
        } else {
            blockEntity.lidPos -= 0.02F;
        }
        blockEntity.lidPos = Mth.clamp(blockEntity.lidPos, 0.0F, 1.0F);
        blockEntity.playLidSoundFlag = isClosed;
    }
}
