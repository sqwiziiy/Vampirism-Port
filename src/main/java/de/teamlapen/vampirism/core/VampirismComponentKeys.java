package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.world.IVampirismWorld;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import dev.onyxstudios.cca.api.v3.component.ComponentKey;
import dev.onyxstudios.cca.api.v3.component.ComponentRegistry;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Phase 24H: Decoupled ComponentKey declarations from EntityComponentInitializer.
 * Phase 24L: Added static initializer logging for initialization order tracking.
 * 
 * This class holds ONLY the static ComponentKey fields. It does NOT implement any interfaces
 * and has NO registration logic. This prevents circular dependencies and static initialization
 * race conditions that were causing IllegalStateException in CCA's LazyDispatcher.
 * 
 * The actual component registration happens in {@link VampirismComponents}.
 * 
 * These replace Forge Capability tokens:
 *   FACTION_HANDLER  ← VampirismCapabilities.FACTION_HANDLER_PLAYER
 *   VAMPIRE_PLAYER   ← VampirismCapabilities.VAMPIRE_PLAYER
 *   HUNTER_PLAYER    ← VampirismCapabilities.HUNTER_PLAYER
 *   EXTENDED_CREATURE← VampirismCapabilities.EXTENDED_CREATURE
 *   VAMPIRISM_WORLD  ← VampirismCapabilities.WORLD
 * 
 * The namespace is "vampirism" (not "vampirism_port") to keep component keys stable
 * across save data — CCA uses these IDs in chunk/entity NBT.
 */
public final class VampirismComponentKeys {

    private static final Logger LOGGER = LogManager.getLogger();

    static {
        LOGGER.info("VampirismComponentKeys: Static initialization starting...");
        LOGGER.info("VampirismComponentKeys: This should happen BEFORE VampirismComponents.registerEntityComponentFactories()");
    }

    public static final String NAMESPACE = "vampirism";

    /**
     * Player faction + level + lord data.
     * Implemented by: FactionPlayerHandler
     * Respawn: ALWAYS_COPY (faction/level persists through death)
     */
    public static final ComponentKey<IFactionPlayerHandler> FACTION_HANDLER =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "faction_handler"), IFactionPlayerHandler.class);

    /**
     * Vampire-specific player data: blood, skills, actions, visual settings.
     * Implemented by: VampirePlayer
     * Respawn: ALWAYS_COPY (vampire skills survive death; on new death reset via FactionPlayerHandler logic)
     */
    public static final ComponentKey<IVampirePlayer> VAMPIRE_PLAYER =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "vampire_player"), IVampirePlayer.class);

    /**
     * Hunter-specific player data: skills, actions.
     * Implemented by: HunterPlayer
     * Respawn: ALWAYS_COPY
     */
    public static final ComponentKey<IHunterPlayer> HUNTER_PLAYER =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "hunter_player"), IHunterPlayer.class);

    /**
     * Player-scoped minion ownership storage (Phase 59A foundation).
     * Implemented by: PlayerMinionStorage
     * Respawn: ALWAYS_COPY
     */
    public static final ComponentKey<PlayerMinionStorage> MINION_STORAGE =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "minion_storage"), PlayerMinionStorage.class);

    /**
     * Extended creature data: blood level, poisonous blood flag.
     * Implemented by: ExtendedCreature (on PathfinderMob entities)
     * No respawn handling — mobs don't respawn.
     */
    public static final ComponentKey<IExtendedCreatureVampirism> EXTENDED_CREATURE =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "extended_creature"), IExtendedCreatureVampirism.class);

    /**
     * Per-Level (world) runtime data: garlic strength map, totem data.
     * Implemented by: VampirismWorldComponent
     * No persistence needed — runtime only (original had empty saveNBTData).
     */
    public static final ComponentKey<IVampirismWorld> VAMPIRISM_WORLD =
            ComponentRegistry.getOrCreate(new ResourceLocation(NAMESPACE, "vampirism_world"), IVampirismWorld.class);

    private VampirismComponentKeys() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}
