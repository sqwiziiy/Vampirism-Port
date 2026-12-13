package de.teamlapen.lib;

import com.google.common.collect.ImmutableMap;
import de.teamlapen.lib.lib.entity.IEntityComponentKey;
import de.teamlapen.lib.lib.entity.IPlayerEventListener;
import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.lib.util.ThreadSafeLibAPI;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Register things that should be handled by the library here
 */
public class HelperRegistry {

    private static @NotNull Map<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> syncablePlayerCaps = new ConcurrentHashMap<>();
    private static @NotNull Map<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> syncableEntityCaps = new ConcurrentHashMap<>();
    private static @NotNull Set<IEntityComponentKey<IPlayerEventListener>> playerEventListenerCaps = ConcurrentHashMap.newKeySet();
    private static IEntityComponentKey<IPlayerEventListener>[] playerEventListenerCapsFinal;
    /**
     * Stores syncable component keys for {@link net.minecraft.world.entity.player.Player}
     */
    private static ImmutableMap<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> syncablePlayerCapsFinal;
    /**
     * Stores syncable component keys for {@link net.minecraft.world.entity.Mob}
     */
    private static ImmutableMap<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> syncableEntityCapsFinal;

    /** FOR INTERNAL USAGE ONLY */
    @SuppressWarnings("unchecked")
    public static @NotNull IEntityComponentKey<IPlayerEventListener>[] getEventListenerCaps() {
        return playerEventListenerCapsFinal;
    }

    @ApiStatus.Internal
    public static @NotNull ImmutableMap<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> getSyncablePlayerCaps() {
        return syncablePlayerCapsFinal;
    }

    @ApiStatus.Internal
    public static @NotNull ImmutableMap<ResourceLocation, IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> getSyncableEntityCaps() {
        return syncableEntityCapsFinal;
    }

    /**
     * Register an entity component which instances should be synced on world join.
     * Only works for entities extending {@link net.minecraft.world.entity.PathfinderMob}.
     *
     * @param key Unique key for the component. Has to be called before post init.
     */
    @ThreadSafeLibAPI
    public static void registerSyncableEntityCapability(IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst> componentKey, ResourceLocation key, Class<? extends ISyncable.ISyncableEntityCapabilityInst> clz) {
        if (syncableEntityCaps == Collections.EMPTY_MAP) {
            throw new IllegalStateException("Cannot register syncable entity component " + clz + " after init");
        }
        syncableEntityCaps.put(key, componentKey);
    }

    /**
     * Register a player component which instances should be synced on world join.
     *
     * @param key Unique key for the component. Has to be called before post init.
     */
    @ThreadSafeLibAPI
    public static void registerSyncablePlayerCapability(IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst> componentKey, ResourceLocation key, Class<? extends ISyncable.ISyncableEntityCapabilityInst> clz) {
        if (syncablePlayerCaps == Collections.EMPTY_MAP) {
            throw new IllegalStateException("Cannot register syncable player component " + clz + " after init");
        }
        syncablePlayerCaps.put(key, componentKey);
    }

    /**
     * Register a component key whose instances implement {@link IPlayerEventListener} and should receive events.
     * Has to be called before post init.
     */
    @ThreadSafeLibAPI
    public static void registerPlayerEventReceivingCapability(IEntityComponentKey<IPlayerEventListener> componentKey, Class<? extends IPlayerEventListener> clz) {
        if (playerEventListenerCaps == Collections.EMPTY_SET) {
            throw new IllegalStateException("Cannot register PlayerEventReceiver after init");
        } else {
            playerEventListenerCaps.add(componentKey);
        }
    }

    /** Finishes registration. FOR INTERNAL USAGE ONLY */
    @SuppressWarnings("unchecked")
    static void finish() {
        syncableEntityCapsFinal = ImmutableMap.copyOf(syncableEntityCaps);
        syncableEntityCaps = Collections.emptyMap();
        syncablePlayerCapsFinal = ImmutableMap.copyOf(syncablePlayerCaps);
        syncablePlayerCaps = Collections.emptyMap();
        playerEventListenerCapsFinal = playerEventListenerCaps.toArray(new IEntityComponentKey[0]);
        playerEventListenerCaps = Collections.emptySet();
    }
}
