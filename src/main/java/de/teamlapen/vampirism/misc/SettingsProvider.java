package de.teamlapen.vampirism.misc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import de.teamlapen.lib.lib.util.ResourceLocationTypeAdapter;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.settings.ISettingsProvider;
import de.teamlapen.vampirism.api.settings.Supporter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Forge-compatible asynchronous settings and supporter source. */
public final class SettingsProvider implements ISettingsProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(SettingsProvider.class);
    private static final Gson GSON = new GsonBuilder()
            .registerTypeHierarchyAdapter(ResourceLocation.class, new ResourceLocationTypeAdapter())
            .registerTypeHierarchyAdapter(Supporter.class, new SupporterDeserializer())
            .create();

    private final HttpClient client;
    private final String baseUrl;
    private volatile Map<String, String> settingValues = Map.of();

    public SettingsProvider(String baseUrl) {
        this.baseUrl = baseUrl;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .executor(Util.ioPool())
                .build();
    }

    @Override
    public void syncSettingsCache() {
        retrieveSettingValuesAsync().handleAsync(this::checkSettings).thenAccept(values ->
                settingValues = values.map(SettingsProvider::immutableCopy).orElseGet(Map::of));
    }

    @Override
    public @NotNull Optional<String> getSettingsValue(@NotNull String key) {
        return Optional.ofNullable(settingValues.get(key));
    }

    @Override
    public boolean isSettingTrue(@NotNull String key) {
        return "true".equals(settingValues.get(key));
    }

    @Override
    public @NotNull CompletableFuture<Optional<Collection<Supporter>>> getSupportersAsync() {
        return retrieveSupportersAsync().handleAsync(this::checkSupporters);
    }

    @Nullable
    public CompletableFuture<String> getSettingValueAsync(String key) {
        return get("config/get?configId=" + key);
    }

    public CompletableFuture<Map<String, String>> retrieveSettingValuesAsync() {
        return get("config/list").thenApply(json -> GSON.fromJson(json,
                TypeToken.getParameterized(Map.class, String.class, String.class).getType()));
    }

    public CompletableFuture<Map<String, String>> retrieveSettingValuesAsync(String modId) {
        return get("config/list?modid=" + modId).thenApply(json -> GSON.fromJson(json,
                TypeToken.getParameterized(Map.class, String.class, String.class).getType()));
    }

    public CompletableFuture<Collection<Supporter>> retrieveSupportersAsync() {
        return get("supporter/list").thenApply(json -> GSON.fromJson(json,
                TypeToken.getParameterized(List.class, Supporter.class).getType()));
    }

    private CompletableFuture<String> get(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(new URI(baseUrl + "/" + path)).GET().build();
            return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(HttpResponse::body);
        } catch (URISyntaxException exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    private Optional<Map<String, String>> checkSettings(Map<String, String> settings, Throwable error) {
        if (error != null) {
            LOGGER.error("Failed to retrieve settings from server", error);
        }
        if (FabricLoader.getInstance().isDevelopmentEnvironment() || settings == null) {
            Map<String, String> defaults = readResource("/default_remote_config.json",
                    TypeToken.getParameterized(Map.class, String.class, String.class).getType(),
                    "Failed to retrieve settings from file");
            if (defaults != null) {
                return Optional.of(defaults);
            }
        }
        return Optional.ofNullable(settings);
    }

    private Optional<Collection<Supporter>> checkSupporters(Collection<Supporter> supporters, Throwable error) {
        if (error != null) {
            LOGGER.error("Failed to retrieve supporters from server", error);
        }
        if (FabricLoader.getInstance().isDevelopmentEnvironment() || supporters == null) {
            List<Supporter> defaults = readResource("/supporters.json",
                    TypeToken.getParameterized(List.class, Supporter.class).getType(),
                    "Failed to retrieve supporters from file");
            if (defaults != null) {
                return Optional.of(defaults);
            }
        }
        return Optional.ofNullable(supporters);
    }

    private <T> T readResource(String path, java.lang.reflect.Type type, String errorMessage) {
        try (InputStream stream = VampirismModFabric.class.getResourceAsStream(path)) {
            if (stream == null) {
                return null;
            }
            return GSON.fromJson(new JsonReader(new InputStreamReader(stream, StandardCharsets.UTF_8)), type);
        } catch (IOException | JsonSyntaxException exception) {
            LOGGER.error(errorMessage, exception);
            return null;
        }
    }

    private static Map<String, String> immutableCopy(Map<String, String> values) {
        return Collections.unmodifiableMap(new HashMap<>(values));
    }
}
