package de.teamlapen.vampirism.client.renderer;

import de.teamlapen.vampirism.VampirismModFabric;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.Method;
import java.util.function.Supplier;

/** Optional, version-specific adapter. No Iris classes in our descriptors or mandatory dependencies. */
public final class IrisVampireFogUniforms {
    private IrisVampireFogUniforms() {}
    private static final String ABI = "1.7.6+mc1.20.1";
    private static boolean disabled;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void register(Object holder) {
        if (disabled) return;
        if (!FabricLoader.getInstance().getModContainer("iris")
                .map(mod -> ABI.equals(mod.getMetadata().getVersion().getFriendlyString())).orElse(false)) {
            disabled = true;
            return;
        }
        // Only at shader construction/reload. Unused uniforms do not alter any pack.
        try {
            ClassLoader loader = holder.getClass().getClassLoader();
            Class<?> type = Class.forName("net.irisshaders.iris.gl.uniform.UniformHolder", false, loader);
            Class<? extends Enum> rate = Class.forName("net.irisshaders.iris.gl.uniform.UniformUpdateFrequency", false, loader).asSubclass(Enum.class);
            Method bind = type.getMethod("uniform3f", rate, String.class, Supplier.class);
            Object perFrame = Enum.valueOf(rate, "PER_FRAME");
            bind.invoke(holder, perFrame, "vampirismFogColor", (Supplier<?>) ArtificialFogRenderer::packTerrainColor);
            bind.invoke(holder, perFrame, "vampirismFogRange", (Supplier<?>) ArtificialFogRenderer::packTerrainRange);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            disabled = true;
            VampirismModFabric.LOGGER.warn("Optional Iris vampire fog uniforms unavailable; ordinary fog remains active", e);
        }
    }
}
