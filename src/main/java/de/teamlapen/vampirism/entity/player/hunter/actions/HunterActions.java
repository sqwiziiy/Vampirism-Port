package de.teamlapen.vampirism.entity.player.hunter.actions;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/**
 * Registers and holds all actions for hunter players (Fabric port).
 * 
 * Phase 8A: server-safe hunter actions ported.
 */
@ApiStatus.Internal
public class HunterActions {

    // Ported actions
    public static AwarenessHunterAction AWARENESS_HUNTER;
    
    public static IAction<IHunterPlayer> POTION_RESISTANCE_HUNTER;

    public static DisguiseHunterAction DISGUISE_HUNTER;

    /**
     * Registers all hunter actions into the Fabric registry.
     * Must be called during mod initialization, after ModRegistries.init().
     */
    public static void register() {
        Registry<IAction<?>> registry = VampirismRegistries.ACTIONS.get();

        // Register ported actions
        AWARENESS_HUNTER = register(registry, "awareness_hunter", new AwarenessHunterAction());
        POTION_RESISTANCE_HUNTER = register(registry, "potion_resistance_hunter", new PotionResistanceHunterAction());
        DISGUISE_HUNTER = register(registry, "disguise_hunter", new DisguiseHunterAction());
        
        VampirismModFabric.LOGGER.info("Registered {} hunter actions (3 ported, 0 deferred)", 3);
        VampirismModFabric.LOGGER.info("All hunter actions ported.");
    }

    @SuppressWarnings("unchecked")
    private static <T extends IAction<IHunterPlayer>> T register(Registry<IAction<?>> registry, String name, T action) {
        return (T) Registry.register(registry, new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, name), action);
    }
}
