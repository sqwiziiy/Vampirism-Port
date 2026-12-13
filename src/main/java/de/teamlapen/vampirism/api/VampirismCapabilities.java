package de.teamlapen.vampirism.api;

import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.world.IVampirismWorld;
import de.teamlapen.vampirism.core.VampirismComponents;
import dev.onyxstudios.cca.api.v3.component.ComponentKey;
import de.teamlapen.vampirism.core.VampirismComponentKeys;

/**
 * Holds Cardinal Components API ComponentKey references for all Vampirism capabilities.
 *
 * These delegate to {@link VampirismComponents} which holds the actual ComponentKey instances.
 * Use this class in the API layer; use VampirismComponents in the implementation layer.
 *
 * Phase 5: Replaced Forge Capability tokens with CCA ComponentKey<T>.
 */
public class VampirismCapabilities {

    public static ComponentKey<IExtendedCreatureVampirism> EXTENDED_CREATURE;
    public static ComponentKey<IFactionPlayerHandler> FACTION_HANDLER_PLAYER;
    public static ComponentKey<IVampirismWorld> WORLD;
    public static ComponentKey<IVampirePlayer> VAMPIRE_PLAYER;
    public static ComponentKey<IHunterPlayer> HUNTER_PLAYER;

    /**
     * Called by ModRegistries.init() to wire the API-facing keys to the actual CCA ComponentKey instances.
     */
    public static void init() {
        EXTENDED_CREATURE = VampirismComponentKeys.EXTENDED_CREATURE;
        FACTION_HANDLER_PLAYER = VampirismComponentKeys.FACTION_HANDLER;
        WORLD = VampirismComponentKeys.VAMPIRISM_WORLD;
        VAMPIRE_PLAYER = VampirismComponentKeys.VAMPIRE_PLAYER;
        HUNTER_PLAYER = VampirismComponentKeys.HUNTER_PLAYER;
    }
}

