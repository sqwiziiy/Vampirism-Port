package de.teamlapen.lib;

import de.teamlapen.lib.entity.EntityEventHandler;
import de.teamlapen.lib.lib.network.AbstractPacketDispatcher;
import de.teamlapen.lib.network.LibraryPacketDispatcher;
import de.teamlapen.lib.proxy.CommonProxy;
import de.teamlapen.lib.proxy.IProxy;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Library helper class. Previously a Forge @Mod; now just an init helper called from VampirismModFabric.
 */
public class VampLib {

    public static final AbstractPacketDispatcher dispatcher = new LibraryPacketDispatcher();
    public static final IProxy proxy = createProxy();
    public static boolean inDev = false;

    @Nullable
    private static MinecraftServer currentServer;

    /**
     * Call from common ModInitializer.
     */
    public static void onCommonInit() {
        checkDevEnv();
        dispatcher.registerPackets();

        // Track the server instance for packet sending
        ServerLifecycleEvents.SERVER_STARTED.register(server -> currentServer = server);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> currentServer = null);

        // Register entity events
        HelperRegistry.finish();
        EntityEventHandler.register(HelperRegistry.getEventListenerCaps());
    }

    /**
     * Call from ClientModInitializer.
     * Client-only packet registration is handled separately via LibraryPacketDispatcherClient.
     */
    public static void onClientInit() {
        dispatcher.registerClientPackets();
    }

    /** Provides the current server to the given consumer (may be null if no server is running). */
    public static void withServer(Consumer<@Nullable MinecraftServer> consumer) {
        consumer.accept(currentServer);
    }

    @Nullable
    public static MinecraftServer getCurrentServer() {
        return currentServer;
    }

    private static void checkDevEnv() {
        String launchTarget = System.getenv("target");
        if (launchTarget != null && launchTarget.contains("dev")) {
            inDev = true;
        }
        // Also mark as dev if FabricLoader says so
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            inDev = true;
        }
    }

    private static IProxy createProxy() {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            try {
                return (IProxy) Class.forName("de.teamlapen.lib.proxy.ClientProxy").getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return new CommonProxy();
    }
}
