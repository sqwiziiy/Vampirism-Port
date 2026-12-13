package de.teamlapen.vampirism.entity.action;

import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityAction;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionManager;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.apache.commons.lang3.ArrayUtils;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Fabric port of Forge {@code ActionManagerEntity}.
 *
 * <p>Delegates all lookups to the real Fabric registry at
 * {@link VampirismRegistries#ENTITY_ACTIONS}. Since no entity actions are
 * registered until Phase 6, lookup methods return empty — which is the correct
 * Forge behaviour for an empty registry.
 */
public class EntityActionManager implements IEntityActionManager {

    @Override
    public @NotNull List<IEntityAction> getAllEntityActions() {
        Registry<IEntityAction> reg = VampirismRegistries.ENTITY_ACTIONS.get();
        List<IEntityAction> result = new ArrayList<>();
        for (Map.Entry<ResourceKey<IEntityAction>, IEntityAction> entry : reg.entrySet()) {
            result.add(entry.getValue());
        }
        return result;
    }

    @Override
    public @NotNull List<IEntityAction> getAllEntityActionsByTierAndClassType(
            IFaction<?> faction, @NotNull EntityActionTier tier, EntityClassType classType) {
        List<IEntityAction> actions = getAllEntityActions();
        actions.removeIf(action ->
                action.getFaction() != faction
                || action.getTier().getId() > tier.getId()
                || !ArrayUtils.contains(action.getClassTypes(), classType));
        return actions;
    }

    @Override
    public Registry<IEntityAction> getRegistry() {
        return VampirismRegistries.ENTITY_ACTIONS.get();
    }
}
