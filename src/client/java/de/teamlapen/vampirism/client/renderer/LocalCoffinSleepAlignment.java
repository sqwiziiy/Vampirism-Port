package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.blocks.CoffinBlock;
import de.teamlapen.vampirism.blocks.CoffinSleepPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Restores the owner client's predicted coffin state after vanilla movement and pose updates. */
public final class LocalCoffinSleepAlignment {
    private LocalCoffinSleepAlignment() {}

    public static void restore(LocalPlayer player) {
        if (Minecraft.getInstance().player != player || !player.isAlive() || player.isRemoved()
                || player.isSpectator() || player.isPassenger() || !player.isSleeping()) {
            return;
        }
        BlockPos sleepingPos = player.getSleepingPos().orElse(null);
        if (sleepingPos == null) {
            return;
        }

        CoffinSleepPlacement placement = CoffinSleepPlacement.resolveOccupiedPair(sleepingPos,
                pos -> loadedHalf(player, pos));
        if (placement == null || !placement.withinLocalCorrectionRange(player.getX(), player.getY(), player.getZ())) {
            return;
        }

        if (player.getPose() != placement.pose()) {
            player.setPose(placement.pose());
        }

        if (!placement.positionMatches(player.getX(), player.getY(), player.getZ())) {
            player.setPos(placement.x(), placement.y(), placement.z());
            // The camera and world renderer use different previous-position fields.
            // Prevent interpolation from the erroneous position without resetting view angles.
            player.xo = player.xOld = placement.x();
            player.yo = player.yOld = placement.y();
            player.zo = player.zOld = placement.z();
        }

        AABB bounds = placement.vertical()
                ? placement.verticalBounds()
                : placement.horizontalBounds(player.getDimensions(placement.pose()));
        if (!bounds.equals(player.getBoundingBox())) {
            player.setBoundingBox(bounds);
        }

        if (placement.vertical()) {
            if (player.yBodyRot != placement.bodyYaw()) {
                player.yBodyRot = player.yBodyRotO = placement.bodyYaw();
            }
            if (player.yHeadRot != placement.bodyYaw()) {
                player.yHeadRot = player.yHeadRotO = placement.bodyYaw();
            }
        }
    }

    @Nullable
    private static CoffinSleepPlacement.Half loadedHalf(LocalPlayer player, BlockPos pos) {
        if (!player.level().hasChunkAt(pos)) {
            return null;
        }
        BlockState state = player.level().getBlockState(pos);
        if (!(state.getBlock() instanceof CoffinBlock coffin)) {
            return null;
        }
        return new CoffinSleepPlacement.Half(coffin,
                state.getValue(CoffinBlock.PART) == CoffinBlock.CoffinPart.HEAD,
                state.getValue(CoffinBlock.VERTICAL), state.getValue(HORIZONTAL_FACING),
                state.getValue(BedBlock.OCCUPIED), state.getValue(CoffinBlock.CLOSED));
    }
}
