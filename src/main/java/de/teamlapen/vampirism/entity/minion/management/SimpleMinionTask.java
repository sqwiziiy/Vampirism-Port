package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.minion.IMinionEntity;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SimpleMinionTask extends DefaultMinionTask<IMinionTask.NoDesc<IMinionData>, IMinionData> {

    @Nullable
    @Override
    public IMinionTask.NoDesc<IMinionData> activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, IMinionData data) {
        triggerAdvancements(lord);
        return new IMinionTask.NoDesc<>(this);
    }

    @Override
    public @NotNull IMinionTask.NoDesc<IMinionData> readFromNBT(CompoundTag nbt) {
        return new IMinionTask.NoDesc<>(this);
    }
}
