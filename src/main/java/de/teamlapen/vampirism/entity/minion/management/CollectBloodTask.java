package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IFactionMinionTask;
import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.minion.IMinionEntity;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class CollectBloodTask extends DefaultMinionTask<IMinionTask.NoDesc<IMinionData>, IMinionData>
        implements IFactionMinionTask<IMinionTask.NoDesc<IMinionData>, IMinionData> {

    public CollectBloodTask() {
        super(() -> VampireSkills.MINION_COLLECT);
    }

    @Override
    public @Nullable IMinionTask.NoDesc<IMinionData> activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, IMinionData data) {
        triggerAdvancements(lord);
        if (lord != null) {
            lord.displayClientMessage(Component.translatable(Util.makeDescriptionId("minion_task", de.teamlapen.vampirism.util.RegUtil.id(this)) + ".start"), true);
        }
        return new IMinionTask.NoDesc<>(this);
    }

    @Override
    public @NotNull IMinionTask.NoDesc<IMinionData> readFromNBT(CompoundTag nbt) {
        return new IMinionTask.NoDesc<>(this);
    }

    @Override
    public @Nullable IFaction<?> getFaction() {
        return VReference.VAMPIRE_FACTION;
    }

    @Override
    public boolean isAvailable(@NotNull IPlayableFaction<?> faction, @Nullable de.teamlapen.vampirism.api.entity.player.ILordPlayer player) {
        return faction == VReference.VAMPIRE_FACTION && super.isAvailable(faction, player);
    }
}
