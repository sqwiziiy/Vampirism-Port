package de.teamlapen.vampirism.world;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;

/** Mirrors the pinned Forge ModEntityEventHandler finalize-spawn support-block rule. */
public final class SpawnSurfacePolicy {
    private SpawnSurfacePolicy() {
    }

    public static boolean shouldCancel(Mob mob, ServerLevelAccessor level) {
        BlockPos supportPos = new BlockPos(
                (int) (mob.getX() - 0.6F),
                (int) mob.getY(),
                (int) (mob.getZ() - 0.6F)
        ).below();
        if (!level.hasChunkAt(supportPos)) {
            return false;
        }

        var supportState = level.getBlockState(supportPos);
        return supportState.is(ModTags.Blocks.NO_SPAWN)
                || supportState.is(ModTags.Blocks.VAMPIRE_SPAWN)
                && mob.getType().getCategory() != VReference.VAMPIRE_CREATURE_TYPE;
    }
}
