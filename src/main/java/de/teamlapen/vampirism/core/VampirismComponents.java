package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.entity.ExtendedCreature;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import dev.onyxstudios.cca.api.v3.entity.EntityComponentFactoryRegistry;
import dev.onyxstudios.cca.api.v3.entity.EntityComponentInitializer;
import dev.onyxstudios.cca.api.v3.entity.RespawnCopyStrategy;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.NotNull;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Phase 24H: Clean Break Architecture for CCA Stability.
 * 
 * This class implements ONLY the EntityComponentInitializer interface and contains
 * NO static ComponentKey fields. All ComponentKeys are now in {@link VampirismComponentKeys}.
 * 
 * This separation prevents circular dependencies and static initialization race conditions
 * that were causing IllegalStateException in CCA's LazyDispatcher when FallingBlockEntity
 * or other entities spawned during world generation.
 * 
 * CRITICAL: This class MUST be registered in fabric.mod.json under "cardinal-components-entity"
 * entrypoint, otherwise CCA will never call registerEntityComponentFactories() and components
 * won't be attached to entities.
 * 
 * Component registration strategy:
 * - Player components: Use registerForPlayers() with RespawnCopyStrategy.ALWAYS_COPY
 * - Mob components: Use registerFor(PathfinderMob.class) without respawn strategy
 * - World components: Registered separately via WorldComponentInitializer
 */
public class VampirismComponents implements EntityComponentInitializer {

    private static final Logger LOGGER = LogManager.getLogger();

    /**
     * Phase 24H: EntityComponentInitializer implementation.
     * Phase 24K: Added heartbeat logging for bottleneck identification.
     *
     * This method is called by Cardinal Components API during mod initialization.
     * It registers component factories for all Vampirism components.
     *
     * IMPORTANT: This method references ComponentKeys from VampirismComponentKeys,
     * not from this class. This prevents static initialization issues.
     */
    @Override
    public void registerEntityComponentFactories(@NotNull EntityComponentFactoryRegistry registry) {
        LOGGER.info("CCA: Starting component registration...");
        
        // ─── Player components (all use ALWAYS_COPY to persist through death) ──────
        LOGGER.info("CCA: Registering player components...");
        
        // Register FactionPlayerHandler for all players
        // This component tracks faction, level, and lord status
        // ALWAYS_COPY ensures faction persists through death
        registry.registerForPlayers(
                VampirismComponentKeys.FACTION_HANDLER,
                player -> new FactionPlayerHandler(player),
                RespawnCopyStrategy.ALWAYS_COPY
        );

        // Register VampirePlayer for all players
        // This component tracks vampire-specific data: blood, skills, actions
        // ALWAYS_COPY ensures vampire skills survive death
        registry.registerForPlayers(
                VampirismComponentKeys.VAMPIRE_PLAYER,
                player -> new VampirePlayer(player),
                RespawnCopyStrategy.ALWAYS_COPY
        );

        // Register HunterPlayer for all players
        // This component tracks hunter-specific data: skills, actions
        // ALWAYS_COPY ensures hunter skills survive death
        registry.registerForPlayers(
                VampirismComponentKeys.HUNTER_PLAYER,
                player -> new HunterPlayer(player),
                RespawnCopyStrategy.ALWAYS_COPY
        );
        registry.registerForPlayers(
                VampirismComponentKeys.MINION_STORAGE,
                PlayerMinionStorage::new,
                RespawnCopyStrategy.ALWAYS_COPY
        );
        
        LOGGER.info("CCA: Player components registered successfully.");

        // ─── Mob components (no respawn strategy - mobs die permanently) ───────────
        
        LOGGER.info("CCA: Registering creature components...");
        registry.registerFor(
                PathfinderMob.class,
                VampirismComponentKeys.EXTENDED_CREATURE,
                ExtendedCreature::new
        );
        
        LOGGER.info("CCA: Component registration completed.");

        // Note: VAMPIRISM_WORLD is registered via WorldComponentInitializer (not EntityComponentInitializer)
    }

    // Phase 24T: Removed private constructor to allow Fabric Loader to instantiate this class.
    // Fabric's DefaultLanguageAdapter requires a public no-args constructor for entrypoint classes.
}
