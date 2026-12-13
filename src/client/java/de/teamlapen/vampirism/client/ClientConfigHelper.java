package de.teamlapen.vampirism.client;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.client.gui.screens.SelectMinionTaskRadialScreen;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Client-side configuration helper for Vampirism.
 * Handles persistence of action ordering using Gson and JSON files.
 * 
 * <p>Fabric port: Uses FabricLoader.getInstance().getConfigDir() instead of Forge config system.
 */
@Environment(EnvType.CLIENT)
public class ClientConfigHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientConfigHelper.class);
    private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("vampirism_action_order.json");
    private static final Path MINION_TASK_CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("vampirism_minion_task_order.json");
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final Map<ResourceLocation, ResourceLocation> MINION_TASK_ALIASES = Map.of(
            new ResourceLocation(REFERENCE.MODID, "recall_single"), new ResourceLocation(REFERENCE.MODID, "call_single"),
            new ResourceLocation(REFERENCE.MODID, "recall_single_minion"), new ResourceLocation(REFERENCE.MODID, "call_single")
    );

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .registerTypeAdapter(ResourceLocation.class, new de.teamlapen.lib.lib.util.ResourceLocationTypeAdapter())
            .registerTypeAdapter(new TypeToken<List<IAction<?>>>() {}.getType(), new IActionListTypeAdapter())
            .create();

    /**
     * Phase 25N: Use anonymous TypeToken to avoid GSON trying to instantiate IAction interface.
     * The custom IActionListTypeAdapter handles the actual serialization/deserialization.
     */
    private static final java.lang.reflect.Type ACTION_TOKEN = new TypeToken<Map<ResourceLocation, List<IAction<?>>>>() {}.getType();
    private static final java.lang.reflect.Type MINION_TASK_TOKEN = new TypeToken<Map<ResourceLocation, List<ResourceLocation>>>() {}.getType();

    /**
     * Cache for the action order
     */
    private static Map<ResourceLocation, List<IAction<?>>> ACTION_ORDER = new HashMap<>();
    private static Map<ResourceLocation, List<ResourceLocation>> MINION_TASK_ORDER = new HashMap<>();
    
    /**
     * Flag to track if initialization has been attempted
     */
    private static boolean initialized = false;

    /**
     * Phase 23D: Safe initialization method to be called during client startup.
     * This replaces the static block to prevent ExceptionInInitializerError.
     */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        
        try {
            loadFromFile();
            loadMinionTaskOrderFromFile();
            LOGGER.info("ClientConfigHelper initialized successfully");
        } catch (Exception e) {
            LOGGER.error("Failed to initialize ClientConfigHelper - using empty config", e);
            ACTION_ORDER = new HashMap<>();
            MINION_TASK_ORDER = new HashMap<>();
        }
    }

    /**
     * Load action order from JSON file
     */
    private static void loadFromFile() {
        if (!Files.exists(CONFIG_FILE)) {
            LOGGER.info("Action order config file does not exist yet: {}", CONFIG_FILE);
            ACTION_ORDER = new HashMap<>();
            return;
        }

        try {
            String json = Files.readString(CONFIG_FILE);
            ACTION_ORDER = Objects.requireNonNullElseGet(
                    GSON.fromJson(json, ACTION_TOKEN),
                    HashMap::new
            );
            LOGGER.info("Loaded action order from {}", CONFIG_FILE);
        } catch (IOException | JsonSyntaxException | IllegalStateException e) {
            LOGGER.warn("Failed to load action order from {} - resetting to defaults and overwriting corrupted file: {}", CONFIG_FILE, e.getMessage());
            ACTION_ORDER = new HashMap<>();
            // Immediately save default config to overwrite corrupted file
            saveToFile();
        }
    }

    /**
     * Save action order to JSON file
     */
    private static void saveToFile() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            String json = GSON.toJson(ACTION_ORDER, ACTION_TOKEN);
            Files.writeString(CONFIG_FILE, json);
            LOGGER.debug("Saved action order to {}", CONFIG_FILE);
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to save action order to {}", CONFIG_FILE, e);
        }
    }

    private static void loadMinionTaskOrderFromFile() {
        if (!Files.exists(MINION_TASK_CONFIG_FILE)) {
            LOGGER.info("Minion task order config file does not exist yet: {}", MINION_TASK_CONFIG_FILE);
            MINION_TASK_ORDER = new HashMap<>();
            return;
        }

        try {
            String json = Files.readString(MINION_TASK_CONFIG_FILE);
            MINION_TASK_ORDER = Objects.requireNonNullElseGet(
                    GSON.fromJson(json, MINION_TASK_TOKEN),
                    HashMap::new
            );
            LOGGER.info("Loaded minion task order from {}", MINION_TASK_CONFIG_FILE);
        } catch (IOException | JsonSyntaxException | IllegalStateException e) {
            LOGGER.warn("Failed to load minion task order from {} - resetting to defaults and overwriting corrupted file: {}", MINION_TASK_CONFIG_FILE, e.getMessage());
            MINION_TASK_ORDER = new HashMap<>();
            saveMinionTaskOrderToFile();
        }
    }

    private static void saveMinionTaskOrderToFile() {
        try {
            Files.createDirectories(MINION_TASK_CONFIG_FILE.getParent());
            String json = GSON.toJson(MINION_TASK_ORDER, MINION_TASK_TOKEN);
            Files.writeString(MINION_TASK_CONFIG_FILE, json);
            LOGGER.debug("Saved minion task order to {}", MINION_TASK_CONFIG_FILE);
        } catch (IOException | JsonParseException e) {
            LOGGER.error("Failed to save minion task order to {}", MINION_TASK_CONFIG_FILE, e);
        }
    }

    /**
     * Get the action order for a specific faction.
     * If no order is set, returns and saves the default order.
     *
     * @param faction the faction for which the order should be returned
     * @return a valid order for the given faction
     */
    @NotNull
    public static List<IAction<?>> getActionOrder(@NotNull IPlayableFaction<?> faction) {
        // Phase 23D: Ensure initialization before accessing ACTION_ORDER
        if (!initialized) {
            init();
        }

        List<IAction<?>> stored = ACTION_ORDER.get(faction.getID());
        if (stored != null) {
            List<IAction<?>> defaults = getDefaultActionOrder(faction);
            LinkedHashMap<ResourceLocation, IAction<?>> merged = new LinkedHashMap<>();
            for (IAction<?> action : stored) {
                merged.putIfAbsent(RegUtil.id(action), action);
            }
            boolean repaired = false;
            for (IAction<?> action : defaults) {
                ResourceLocation id = RegUtil.id(action);
                if (!merged.containsKey(id)) {
                    merged.put(id, action);
                    repaired = true;
                    if (Boolean.getBoolean("vampirism.skillDebug")) {
                        LOGGER.info("[VAMPIRISM SKILL DEBUG] lord_action_available player=<client_config> action={} unlocked=<unknown> lord=<unknown> result=true reason=restored_missing_action_order_entry", id);
                    }
                }
            }
            if (repaired) {
                List<IAction<?>> repairedOrder = new ArrayList<>(merged.values());
                saveActionOrder(faction.getID(), repairedOrder);
                return repairedOrder;
            }
            return stored;
        }

        return Objects.requireNonNullElseGet(ACTION_ORDER.get(faction.getID()), () -> {
            List<IAction<?>> order = getDefaultActionOrder(faction);
            saveActionOrder(faction.getID(), order);
            return order;
        });
    }

    /**
     * Get the default action order for a faction (all actions matching the faction)
     *
     * @param faction the faction
     * @return default action order
     */
    public static List<IAction<?>> getDefaultActionOrder(IPlayableFaction<?> faction) {
        return VampirismRegistries.ACTIONS.get().stream()
                .filter(action -> action.matchesFaction(faction))
                .collect(Collectors.toList());
    }

    @NotNull
    public static List<SelectMinionTaskRadialScreen.Entry> getMinionTaskOrder(@Nullable IPlayableFaction<?> faction) {
        ResourceLocation id = Optional.ofNullable(faction).map(IPlayableFaction::getID).orElse(new ResourceLocation("none"));
        List<SelectMinionTaskRadialScreen.Entry> defaults = getDefaultMinionTaskOrder(faction);
        List<ResourceLocation> stored = MINION_TASK_ORDER.get(id);
        if (stored != null) {
            if (stored.isEmpty()) {
                LOGGER.info("Using intentional empty minion task order for {}", id);
                return List.of();
            }
            List<SelectMinionTaskRadialScreen.Entry> parsed = stored.stream()
                    .map(ClientConfigHelper::repairMinionTaskAlias)
                    .map(taskId -> ClientConfigHelper.minionTaskEntry(taskId, faction))
                    .flatMap(Optional::stream)
                    .collect(Collectors.toList());
            java.util.LinkedHashMap<ResourceLocation, SelectMinionTaskRadialScreen.Entry> merged = new java.util.LinkedHashMap<>();
            for (SelectMinionTaskRadialScreen.Entry entry : parsed) {
                merged.putIfAbsent(entry.getId(), entry);
            }
            for (SelectMinionTaskRadialScreen.Entry entry : defaults) {
                merged.putIfAbsent(entry.getId(), entry);
            }
            List<SelectMinionTaskRadialScreen.Entry> entries = new ArrayList<>(merged.values());
            if (!entries.isEmpty()) {
                List<ResourceLocation> mergedIds = entries.stream().map(SelectMinionTaskRadialScreen.Entry::getId).toList();
                if (!stored.equals(mergedIds)) {
                    LOGGER.info("Repairing minion task order for {}: restoring missing/default entries", id);
                    saveMinionTaskOrder(faction, entries);
                }
                return entries;
            }
            LOGGER.warn("Stored minion task order for {} resolved to empty set; restoring defaults", id);
        }
        List<SelectMinionTaskRadialScreen.Entry> order = defaults;
        LOGGER.info("Using default minion task order for {}", id);
        saveMinionTaskOrder(faction, order);
        return order;
    }

    @NotNull
    public static List<SelectMinionTaskRadialScreen.Entry> getDefaultMinionTaskOrder(@Nullable IPlayableFaction<?> faction) {
        return java.util.stream.Stream.concat(
                        VampirismRegistries.MINION_TASKS.get().stream()
                                .filter(task -> !(task instanceof de.teamlapen.vampirism.api.entity.minion.INoGlobalCommandTask<?, ?>))
                                .filter(task -> {
                                    if (task instanceof de.teamlapen.vampirism.api.entity.minion.IFactionMinionTask<?, ?> factionTask) {
                                        return factionTask.getFaction() == null || (faction != null && factionTask.getFaction().getID().equals(faction.getID()));
                                    }
                                    return true;
                                })
                                .map(SelectMinionTaskRadialScreen.Entry::new),
                        SelectMinionTaskRadialScreen.getDefaultEntries(faction).stream())
                .collect(Collectors.toList());
    }

    private static @NotNull Optional<SelectMinionTaskRadialScreen.Entry> minionTaskEntry(@NotNull ResourceLocation id, @Nullable IPlayableFaction<?> faction) {
        SelectMinionTaskRadialScreen.Entry customEntry = SelectMinionTaskRadialScreen.CUSTOM_ENTRIES.get(id);
        if (customEntry != null && customEntry.isEditorVisibleFor(faction)) {
            return Optional.of(customEntry);
        }
        return Optional.ofNullable(RegUtil.getMinionTask(id)).map(SelectMinionTaskRadialScreen.Entry::new);
    }

    private static @NotNull ResourceLocation repairMinionTaskAlias(@NotNull ResourceLocation id) {
        ResourceLocation repaired = MINION_TASK_ALIASES.get(id);
        if (repaired != null) {
            logMinionDebug("task_order_alias_repaired old={} new={}", id, repaired);
            return repaired;
        }
        return id;
    }

    /**
     * Save the action order for a specific faction
     *
     * @param id      the faction ID
     * @param actions the action order
     */
    public static void saveActionOrder(@NotNull ResourceLocation id, @NotNull List<IAction<?>> actions) {
        ACTION_ORDER.put(id, actions);
        saveToFile();
    }

    public static void saveMinionTaskOrder(@Nullable IPlayableFaction<?> faction, @NotNull List<SelectMinionTaskRadialScreen.Entry> tasks) {
        ResourceLocation id = Optional.ofNullable(faction).map(IPlayableFaction::getID).orElse(new ResourceLocation("none"));
        MINION_TASK_ORDER.put(id, tasks.stream().map(SelectMinionTaskRadialScreen.Entry::getId).collect(Collectors.toList()));
        saveMinionTaskOrderToFile();
    }

    private static void logMinionDebug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            LOGGER.info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    /**
     * Custom Gson TypeAdapter for serializing/deserializing List<IAction<?>>
     * Converts actions to/from their ResourceLocation IDs
     */
    private static class IActionListTypeAdapter implements JsonSerializer<List<IAction<?>>>, JsonDeserializer<List<IAction<?>>> {

        @Override
        public JsonElement serialize(List<IAction<?>> src, java.lang.reflect.Type typeOfSrc, JsonSerializationContext context) {
            JsonArray array = new JsonArray();
            for (IAction<?> action : src) {
                ResourceLocation id = RegUtil.id(action);
                array.add(context.serialize(id, ResourceLocation.class));
            }
            return array;
        }

        @Override
        public List<IAction<?>> deserialize(JsonElement json, java.lang.reflect.Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
            if (!json.isJsonArray()) {
                throw new JsonParseException("Expected JsonArray for action list");
            }

            List<IAction<?>> actions = new ArrayList<>();
            JsonArray array = json.getAsJsonArray();
            
            for (JsonElement element : array) {
                try {
                    ResourceLocation id = context.deserialize(element, ResourceLocation.class);
                    IAction<?> action = RegUtil.getAction(id);
                    if (action != null) {
                        actions.add(action);
                    } else {
                        LOGGER.warn("Action not found in registry: {}", id);
                    }
                } catch (JsonParseException e) {
                    LOGGER.warn("Failed to deserialize action ID", e);
                }
            }
            
            return actions;
        }
    }
}
