package de.teamlapen.vampirism.entity.player.actions;

import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionManager;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fabric port of Forge {@code ActionManager}.
 *
 * <p>Delegates all lookups to the real Fabric registry at
 * {@link VampirismRegistries#ACTIONS}. Since no actions are registered until
 * Phase 6, {@link #getActionsForFaction} returns an empty list — which is the
 * correct Forge behaviour when the registry is empty.
 */
public class ActionManager implements IActionManager {

    @SuppressWarnings("unchecked")
    @Override
    public <T extends IFactionPlayer<T>> @NotNull List<IAction<T>> getActionsForFaction(IPlayableFaction<T> faction) {
        Registry<IAction<?>> reg = VampirismRegistries.ACTIONS.get();
        List<IAction<T>> result = new ArrayList<>();
        for (Map.Entry<ResourceKey<IAction<?>>, IAction<?>> entry : reg.entrySet()) {
            IAction<?> action = entry.getValue();
            if (action.getFaction().map(f -> f == faction).orElse(true)) {
                result.add((IAction<T>) action);
            }
        }
        return result;
    }

    @Override
    public Registry<IAction<?>> getRegistry() {
        return VampirismRegistries.ACTIONS.get();
    }
}
