package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.blocks.CoffinSleepPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;

/** Restores the owner client's predicted coffin state after vanilla movement and pose updates. */
public final class LocalCoffinSleepAlignment {
    private LocalCoffinSleepAlignment() {}

    public static void restore(LocalPlayer player) {
        if (Minecraft.getInstance().player != player) return;
        CoffinSleepPlacement placement = CoffinSleepPlacement.occupiedFor(player);
        if (placement == null) return;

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
}
