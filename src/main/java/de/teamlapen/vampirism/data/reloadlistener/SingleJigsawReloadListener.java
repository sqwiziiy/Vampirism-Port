package de.teamlapen.vampirism.data.reloadlistener;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.teamlapen.vampirism.world.gen.VillageJigsawLimiter;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SingleJigsawReloadListener extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {

    private static final Gson GSON = new Gson();
    private static final Logger LOGGER = LogManager.getLogger();
    private static final ResourceLocation ID = new ResourceLocation("vampirism", "single_jigsaw_pieces");

    public SingleJigsawReloadListener() {
        super(GSON, "vampirism");
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resources,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        List<ResourceLocation> entries = new ArrayList<>();
        resources.forEach((id, json) -> {
            if (!"single_jigsaw_pieces".equals(id.getPath())) {
                return;
            }
            try {
                JsonObject object = GsonHelper.convertToJsonObject(json, "single jigsaw pieces");
                GsonHelper.getAsJsonArray(object, "single_pieces").forEach(entry ->
                        entries.add(new ResourceLocation(GsonHelper.convertToString(entry, "single_pieces entry")))
                );
            } catch (IllegalArgumentException | JsonParseException e) {
                LOGGER.error("Could not read single jigsaw pieces file {}: {}", id, e.getMessage());
            }
        });

        if (!entries.isEmpty()) {
            VillageJigsawLimiter.replaceSingleInstanceStructures(entries);
        }
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }
}
