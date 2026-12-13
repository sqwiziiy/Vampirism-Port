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

public class StayTask extends DefaultMinionTask<StayTask.Desc, IMinionData> {

    @Nullable
    @Override
    public Desc activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, IMinionData data) {
        triggerAdvancements(lord);
        BlockPos pos = minion != null ? minion.getRepresentingEntity().blockPosition() : lord != null ? lord.blockPosition() : null;
        return pos == null ? null : new Desc(pos);
    }

    @Override
    public @NotNull Desc readFromNBT(@NotNull CompoundTag nbt) {
        return new Desc(NbtUtils.readBlockPos(nbt.getCompound("pos")));
    }

    public static class Desc implements IMinionTask.IMinionTaskDesc<IMinionData> {
        public final BlockPos position;

        public Desc(BlockPos position) {
            this.position = position;
        }

        @Override
        public @NotNull IMinionTask<?, IMinionData> getTask() {
            return MinionTasks.STAY;
        }

        @Override
        public void writeToNBT(@NotNull CompoundTag nbt) {
            nbt.put("pos", NbtUtils.writeBlockPos(this.position));
        }
    }
}
