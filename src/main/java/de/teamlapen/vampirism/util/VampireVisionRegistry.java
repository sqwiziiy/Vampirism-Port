package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.entity.player.vampire.IVampireVision;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampireVisionRegistry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Fabric implementation of the small API registry for vampire visions.
 */
@SuppressWarnings("removal")
public class VampireVisionRegistry implements IVampireVisionRegistry {

    private static final String LEGACY_NAMESPACE = "vampirismlegacy";

    private final List<IVampireVision> visionList = new ArrayList<>();
    private final Map<ResourceLocation, IVampireVision> visionsById = new HashMap<>();
    private final Map<IVampireVision, ResourceLocation> idsByVision = new HashMap<>();

    @Deprecated(forRemoval = true)
    @Override
    public int getIdOfVision(IVampireVision vision) {
        return visionList.indexOf(vision);
    }

    @Override
    public @NotNull ResourceLocation getVisionId(IVampireVision vision) {
        ResourceLocation id = idsByVision.get(vision);
        if (id == null) {
            throw new IllegalArgumentException("The given vision is not registered");
        }
        return id;
    }

    @Deprecated(forRemoval = true)
    @Override
    public @Nullable IVampireVision getVisionOfId(int id) {
        return id >= 0 && id < visionList.size() ? visionList.get(id) : null;
    }

    @Deprecated(forRemoval = true)
    @Override
    public @Nullable ResourceLocation getIdForId(int id) {
        IVampireVision vision = getVisionOfId(id);
        return vision != null ? idsByVision.get(vision) : null;
    }

    @Override
    public @Nullable IVampireVision getVision(ResourceLocation id) {
        return visionsById.get(id);
    }

    @Override
    public @NotNull List<IVampireVision> getVisions() {
        return List.copyOf(visionList);
    }

    @Deprecated(forRemoval = true)
    @Override
    public <T extends IVampireVision> T registerVision(String key, T vision) {
        String path = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        return registerVision(new ResourceLocation(LEGACY_NAMESPACE, path), vision);
    }

    @Override
    public <T extends IVampireVision> T registerVision(@NotNull ResourceLocation key, @NotNull T vision) {
        if (visionsById.containsKey(key)) {
            throw new IllegalArgumentException("The given key is already registered");
        }
        if (idsByVision.containsKey(vision)) {
            throw new IllegalArgumentException("The given vision is already registered");
        }
        visionList.add(vision);
        visionsById.put(key, vision);
        idsByVision.put(vision, key);
        return vision;
    }
}
