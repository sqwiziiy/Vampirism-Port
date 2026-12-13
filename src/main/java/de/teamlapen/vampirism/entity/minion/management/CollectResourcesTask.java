package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IFactionMinionTask;
import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.minion.IMinionEntity;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.api.entity.player.ILordPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class CollectResourcesTask extends DefaultMinionTask<IMinionTask.NoDesc<IMinionData>, IMinionData>
        implements IFactionMinionTask<IMinionTask.NoDesc<IMinionData>, IMinionData> {

    private final @Nullable IFaction<?> faction;

    public CollectResourcesTask(@Nullable IFaction<?> faction, @NotNull Supplier<? extends ISkill<?>> requiredSkill) {
        super(requiredSkill);
        this.faction = faction;
    }

    @Override
    public @Nullable IMinionTask.NoDesc<IMinionData> activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, IMinionData data) {
        triggerAdvancements(lord);
        if (lord != null) {
            lord.displayClientMessage(Component.translatable(Util.makeDescriptionId("minion_task", RegUtil.id(this)) + ".start"), true);
        }
        return new IMinionTask.NoDesc<>(this);
    }

    @Override
    public @NotNull IMinionTask.NoDesc<IMinionData> readFromNBT(CompoundTag nbt) {
        return new IMinionTask.NoDesc<>(this);
    }

    @Override
    public boolean isAvailable(@NotNull IPlayableFaction<?> faction, @Nullable ILordPlayer player) {
        return (this.faction == null || this.faction.getID().equals(faction.getID())) && super.isAvailable(faction, player);
    }

    @Override
    public @Nullable IFaction<?> getFaction() {
        return this.faction;
    }
}
