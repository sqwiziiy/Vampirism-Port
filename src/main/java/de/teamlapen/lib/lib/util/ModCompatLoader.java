package de.teamlapen.lib.lib.util;

import com.google.common.collect.ImmutableList;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Handles loading of mod compatibilities.
 * @deprecated Will be removed once all integrations use their own class.
 */
@Deprecated(forRemoval = true)
public class ModCompatLoader implements IInitListener {

    private static final Logger LOGGER = LogManager.getLogger();
    private final List<IModCompat> incompatibleCompats = new LinkedList<>();
    @Nullable
    private List<IModCompat> availableModCompats = new LinkedList<>();
    private List<IModCompat> loadedModCompats = new LinkedList<>();

    public void addModCompat(@NotNull IModCompat compat) {
        if (availableModCompats == null) {
            throw new IllegalStateException("Add mod compats BEFORE init (" + compat.getModID() + ")");
        }
        availableModCompats.add(compat);
    }

    @Nullable
    public List<IModCompat> getAvailableModCompats() {
        return availableModCompats;
    }

    public @NotNull List<IModCompat> getIncompatibleCompats() {
        return ImmutableList.copyOf(incompatibleCompats);
    }

    public @NotNull List<IModCompat> getLoadedModCompats() {
        return ImmutableList.copyOf(loadedModCompats);
    }

    @Override
    public void onInitStep(Step step) {
        if (step == Step.COMMON_SETUP) {
            prepareModCompats();
        }
        Iterator<IModCompat> it = loadedModCompats.iterator();
        while (it.hasNext()) {
            IModCompat next = it.next();
            try {
                next.onInitStep(step);
            } catch (Exception e) {
                LOGGER.error("Mod Compat {} threw an exception during {}. Unloading.", next.getModID(), step);
                LOGGER.error("Exception:", e);
                it.remove();
            }
        }
    }

    private boolean isModLoaded(@NotNull IModCompat modCompat) {
        return FabricLoader.getInstance().isModLoaded(modCompat.getModID());
    }

    private boolean isVersionOk(@NotNull IModCompat modCompat) {
        Optional<ModContainer> mod = FabricLoader.getInstance().getModContainer(modCompat.getModID());
        if (mod.isPresent()) {
            String s = modCompat.getAcceptedVersionRange();
            if (s == null) return true;
            try {
                VersionPredicate predicate = VersionPredicate.parse(s);
                return predicate.test(mod.get().getMetadata().getVersion());
            } catch (Exception e) {
                LOGGER.error("Invalid version spec {} for {}", s, modCompat.getModID());
                return false;
            }
        }
        return false;
    }

    private void prepareModCompats() {
        if (availableModCompats == null) {
            LOGGER.warn("Trying to load mod compat twice");
            return;
        }
        List<IModCompat> loaded = new LinkedList<>();
        for (IModCompat modCompat : availableModCompats) {
            if (isModLoaded(modCompat)) {
                if (isVersionOk(modCompat)) {
                    loaded.add(modCompat);
                    LOGGER.debug("Prepared {} compatibility", modCompat.getModID());
                } else {
                    LOGGER.warn("Cannot load {} compat due to incompatible version", modCompat.getModID());
                    incompatibleCompats.add(modCompat);
                }
            }
        }
        loadedModCompats = loaded;
        availableModCompats = null;
    }
}
