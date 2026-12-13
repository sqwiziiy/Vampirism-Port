package de.teamlapen.vampirism.data.reloadlistener;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Loads Forge-parity blood value datapack definitions from the
 * vampirism/bloodvalues/{items,fluids,entities} server-data folders.
 */
public class BloodValuesReloadListener extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {

    private static final Gson GSON = new Gson();
    private static final Logger LOGGER = LogManager.getLogger();
    private static final ResourceLocation ID = new ResourceLocation("vampirism", "blood_values");
    private static final boolean GRINDER_DEBUG = Boolean.getBoolean("vampirism.grinderDebug");

    public BloodValuesReloadListener() {
        super(GSON, "vampirism/bloodvalues");
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resources,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        if (GRINDER_DEBUG) {
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_values_reload_start source={} files={}", "server_data", resources.size());
        }
        Map<ResourceLocation, Float> items = new HashMap<>();
        Map<ResourceLocation, Float> fluids = new HashMap<>();
        Map<ResourceLocation, Float> entities = new HashMap<>();

        resources.forEach((id, json) -> {
            try {
                JsonObject object = GsonHelper.convertToJsonObject(json, "blood values");
                boolean replace = GsonHelper.getAsBoolean(object, "replace", false);
                String path = id.getPath();

                Map<ResourceLocation, Float> target;
                if (path.startsWith("items/")) {
                    target = items;
                } else if (path.startsWith("fluids/")) {
                    target = fluids;
                } else if (path.startsWith("entities/")) {
                    target = entities;
                } else {
                    return;
                }

                if (replace) {
                    target.clear();
                }

                GsonHelper.getAsJsonArray(object, "values").forEach(valueEntry -> {
                    JsonObject entry = GsonHelper.convertToJsonObject(valueEntry, "blood value entry");
                    ResourceLocation entryId = ResourceLocation.tryParse(GsonHelper.getAsString(entry, "id"));
                    if (entryId == null) {
                        return;
                    }
                    float value = (float) GsonHelper.getAsDouble(entry, "value");
                    target.put(entryId, value);
                });
            } catch (Exception e) {
                LOGGER.error("Could not read blood values file {}: {}", id, e.getMessage());
            }
        });

        BloodConversionRegistry.applyNewItemResources(items);
        BloodConversionRegistry.applyNewFluidResources(fluids);
        BloodConversionRegistry.applyNewEntitiesResources(entities);
        if (GRINDER_DEBUG) {
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_values_loaded type={} entries={} beef={} human_heart={}",
                    "items", items.size(), items.get(new ResourceLocation("minecraft", "beef")),
                    items.get(new ResourceLocation("vampirism", "human_heart")));
            LOGGER.info("[VAMPIRISM GRINDER DEBUG] blood_values_loaded type={} entries={} beef={} human_heart={}",
                    "fluids", fluids.size(), "null", "null");
        }
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }
}
