package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.config.VampirismConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** Server-side adapter for Forge's optional FEED and FEED_PLAYER permission nodes. */
public final class FeedingPermissions {
    private static final String API_MOD_ID = "fabric-permissions-api-v0";
    private static final String API_CLASS = "me.lucko.fabric.api.permissions.v0.Permissions";
    private static final String[] PERMISSION_SUBJECT_CLASS_NAMES = {
            "net.minecraft.world.entity.Entity", // Loom development namespace
            "net.minecraft.class_1297"           // Fabric runtime intermediary namespace
    };

    /** Forge node {@code vampirism:bite.feed}, mapped to the conventional Fabric permission string. */
    public static final String FEED = "vampirism.bite.feed";
    /** Forge node {@code vampirism:bite.feed.player}, mapped to the conventional Fabric permission string. */
    public static final String FEED_PLAYER = "vampirism.bite.feed.player";

    private static final Logger LOGGER = LogManager.getLogger(FeedingPermissions.class);
    private static volatile Method apiCheckMethod;
    private static volatile boolean apiMethodResolved;
    private static volatile PermissionLookup testLookup;

    private FeedingPermissions() {
    }

    public static boolean canFeed(ServerPlayer player) {
        return checkIfEnabled(player, FEED);
    }

    public static boolean canFeedPlayer(ServerPlayer player) {
        return checkIfEnabled(player, FEED_PLAYER);
    }

    private static boolean checkIfEnabled(ServerPlayer player, String permission) {
        if (!VampirismConfig.SERVER.usePermissions.get()) {
            return true;
        }
        PermissionLookup override = testLookup;
        if (override != null) {
            try {
                Boolean decision = override.check(player, permission);
                return decision == null || decision;
            } catch (RuntimeException failure) {
                LOGGER.error("Permission check failed for {}; denying vampire feeding request", permission, failure);
                return false;
            }
        }
        if (!FabricLoader.getInstance().isModLoaded(API_MOD_ID)) {
            // Forge's built-in resolver allows by default when permissions are enabled but no
            // external provider supplies a decision.
            return true;
        }
        try {
            // PAPI remains optional. This fixed API class/method bridge avoids linking Vampirism
            // against PAPI at class-load time and works with Loom's named and Fabric's
            // intermediary namespaces. The descriptor is validated before invocation.
            Method check = getApiCheckMethod();
            Object result = check.invoke(null, player, permission, true);
            if (result instanceof Boolean allowed) {
                return allowed;
            }
            LOGGER.error("Permission API returned a non-boolean result for {}; denying request", permission);
            return false;
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause() == null ? failure : failure.getCause();
            LOGGER.error("Permission provider failed for {}; denying vampire feeding request", permission, cause);
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            // A present but incompatible or broken API must not turn a failed authorization check into an allow.
            LOGGER.error("Permission check failed for {}; denying vampire feeding request", permission, failure);
            return false;
        }
    }

    private static Method getApiCheckMethod() throws ReflectiveOperationException {
        Method result = apiCheckMethod;
        if (result != null) {
            return result;
        }
        synchronized (FeedingPermissions.class) {
            if (apiCheckMethod != null) {
                return apiCheckMethod;
            }
            if (apiMethodResolved) {
                throw new NoSuchMethodException("Cached Fabric Permissions API check method is unavailable");
            }
            ClassLoader loader = FeedingPermissions.class.getClassLoader();
            Class<?> api = Class.forName(API_CLASS, false, loader);
            // PAPI's Entity overload obtains the server command source from the entity and is
            // the supported contract for ServerPlayer in Minecraft 1.20.1.
            for (String sourceName : PERMISSION_SUBJECT_CLASS_NAMES) {
                Class<?> sourceType;
                try {
                    sourceType = Class.forName(sourceName, false, loader);
                } catch (ClassNotFoundException ignored) {
                    continue;
                }
                if (!sourceType.isAssignableFrom(ServerPlayer.class)) {
                    continue;
                }
                Method method = api.getMethod("check", sourceType, String.class, boolean.class);
                if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != boolean.class) {
                    throw new NoSuchMethodException("Unexpected Fabric Permissions API check signature");
                }
                apiCheckMethod = method;
                apiMethodResolved = true;
                return method;
            }
            apiMethodResolved = true;
            throw new NoSuchMethodException("No supported Fabric Permissions API check descriptor found");
        }
    }

    @FunctionalInterface
    interface PermissionLookup {
        /** Returns null to model the API's DEFAULT response. */
        Boolean check(ServerPlayer player, String permission);
    }

    static void setTestLookup(PermissionLookup lookup) {
        testLookup = lookup;
    }
}
