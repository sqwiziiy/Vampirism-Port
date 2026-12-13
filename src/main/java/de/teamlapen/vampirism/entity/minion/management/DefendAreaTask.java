package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.minion.IMinionEntity;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class DefendAreaTask extends DefaultMinionTask<DefendAreaTask.Desc, IMinionData> {

    @Nullable
    @Override
    public Desc activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, IMinionData data) {
        triggerAdvancements(lord);
        BlockPos pos = minion != null ? minion.getRepresentingEntity().blockPosition() : lord != null ? lord.blockPosition() : null;
        return pos == null ? null : new Desc(pos, 10);
    }

    @Override
    public @NotNull Desc readFromNBT(@NotNull CompoundTag nbt) {
        BlockPos center = NbtUtils.readBlockPos(nbt.getCompound("center"));
        return new Desc(center, nbt.getInt("radius"));
    }

    public static class Desc implements IMinionTask.IMinionTaskDesc<IMinionData> {
        public final BlockPos center;
        public final int distance;

        public Desc(BlockPos center, int distance) {
            this.center = center;
            this.distance = distance;
        }

        @Override
        public @NotNull IMinionTask<?, IMinionData> getTask() {
            return MinionTasks.DEFEND_AREA;
        }

        @Override
        public void writeToNBT(@NotNull CompoundTag nbt) {
            nbt.put("center", NbtUtils.writeBlockPos(this.center));
            nbt.putInt("radius", this.distance);
        }
    }
}
