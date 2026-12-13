package de.teamlapen.vampirism.entity.minion.management;

import de.teamlapen.vampirism.core.ModAdvancements;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.minion.IMinionEntity;
import de.teamlapen.vampirism.api.entity.minion.IMinionTask;
import de.teamlapen.vampirism.api.entity.player.ILordPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public abstract class DefaultMinionTask<T extends IMinionTask.IMinionTaskDesc<Q>, Q extends IMinionData> implements IMinionTask<T, Q> {

    private final @NotNull Supplier<? extends ISkill<?>> requiredSkill;
    private @Nullable Component name;

    protected DefaultMinionTask() {
        this(() -> null);
    }

    protected DefaultMinionTask(@NotNull Supplier<? extends ISkill<?>> requiredSkill) {
        this.requiredSkill = requiredSkill;
    }

    @Nullable
    @Override
    public T activateTask(@Nullable Player lord, @Nullable IMinionEntity minion, Q data) {
        triggerAdvancements(lord);
        return null;
    }

    @Override
    public void deactivateTask(T desc) {
    }

    @Override
    public @NotNull Component getName() {
        if (this.name == null) {
            ResourceLocation id = VampirismRegistries.MINION_TASKS.get().getKey(this);
            if (id == null) {
                id = new ResourceLocation("vampirism", "unregistered_minion_task");
            }
            this.name = Component.translatable(Util.makeDescriptionId("minion_task", id));
        }
        return this.name;
    }

    @Override
    public boolean isAvailable(@NotNull IPlayableFaction<?> faction, @Nullable ILordPlayer player) {
        return isRequiredSkillUnlocked(faction, player);
    }

    protected void triggerAdvancements(@Nullable Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            ModAdvancements.TRIGGER_MINION_ACTION.trigger(serverPlayer, this);
        }
    }

    protected boolean isRequiredSkillUnlocked(@NotNull IPlayableFaction<?> faction, @Nullable ILordPlayer player) {
        ISkill<?> skill = this.requiredSkill.get();
        return skill == null || player == null || faction.getPlayerCapability(player.getPlayer())
                .map(factionPlayer -> factionPlayer.getSkillHandler().isSkillEnabled(skill))
                .orElse(false);
    }
}
