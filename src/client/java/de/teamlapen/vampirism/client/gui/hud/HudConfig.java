package de.teamlapen.vampirism.client.gui.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.StringReader;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Client-only, bounded single-file store. Named presets are keys, never file paths. */
public final class HudConfig {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int MAX_BYTES = 131072, MAX_PRESETS = 24;
    private HudConfig() {}

    public record Document(HudLayout layout, Map<String, HudLayout> presets) {
        public Document {
            Objects.requireNonNull(layout);
            if (presets.size() > MAX_PRESETS) throw new IllegalArgumentException("Too many presets");
            var copy = new LinkedHashMap<String, HudLayout>();
            presets.forEach((name, value) -> {
                if (!validName(name) || copy.keySet().stream().anyMatch(k -> k.equalsIgnoreCase(name)))
                    throw new IllegalArgumentException("Invalid or duplicate preset name");
                copy.put(name, Objects.requireNonNull(value));
            });
            presets = Collections.unmodifiableMap(copy);
        }
        public static Document defaults() { return new Document(HudLayout.preset(HudLayout.Builtin.CLASSIC), Map.of()); }
        public Document withLayout(HudLayout other) { return new Document(other, presets); }
        public Document store(String name) {
            var copy = new LinkedHashMap<>(presets);
            copy.put(name, layout);
            return new Document(layout, copy);
        }
        public Document rename(String name, String newName) {
            if (!presets.containsKey(name) || (!name.equals(newName) && presets.containsKey(newName)))
                throw new IllegalArgumentException("Unknown source or conflicting name");
            var copy = new LinkedHashMap<>(presets);
            copy.put(newName, copy.remove(name));
            return new Document(layout, copy);
        }
        public Document delete(String name) {
            if (!presets.containsKey(name)) throw new IllegalArgumentException("Unknown preset");
            var copy = new LinkedHashMap<>(presets);
            copy.remove(name);
            return new Document(layout, copy);
        }
    }

    /** Allows localized names without control characters, path separators or leading/trailing whitespace. */
    public static boolean validName(String s) {
        return s != null && !s.isBlank() && s.equals(s.strip()) && s.codePointCount(0, s.length()) <= 32
                && s.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_');
    }

    private static final class Holder {
        static final Store STORE = new Store(FabricLoader.getInstance().getConfigDir());
    }
    public static void initialize() { edit(); }
    public static Document edit() { return Holder.STORE.current(); }
    public static void save(Document d) throws IOException { Holder.STORE.save(d); }

    static final class Store {
        private final Path file;
        private Document current = Document.defaults();
        private boolean preserveOriginal;
        private JsonObject source;
        Store(Path dir) {
            file = dir.resolve("vampirism-hud.json");
            if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) return;
            try {
                checkRegular();
                byte[] bytes;
                try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) { bytes = in.readNBytes(MAX_BYTES + 1); }
                if (bytes.length > MAX_BYTES) throw new IOException("HUD config too large");
                JsonObject parsed = parse(new String(bytes, StandardCharsets.UTF_8));
                current = decode(parsed);
                source = parsed;
            } catch (IOException | RuntimeException e) {
                preserveOriginal = true;
                LoggerFactory.getLogger(HudConfig.class).warn("Cannot read vampirism-hud.json; using Classic. Original retained until explicit save.");
            }
        }
        Document current() { return current; }
        private void checkRegular() throws IOException {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Not a regular HUD config");
        }
        void save(Document document) throws IOException {
            Objects.requireNonNull(document);
            Files.createDirectories(file.getParent());
            if (!Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
                checkRegular();
                if (preserveOriginal) {
                    if (Files.size(file) > MAX_BYTES * 8L)
                        throw new IOException("Move oversized invalid HUD config aside before saving");
                    Path backup = Files.createTempFile(file.getParent(), "vampirism-hud-original-", ".json.bak");
                    // Temp path was created by this process; never resolve a preset name as a path.
                    Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING, LinkOption.NOFOLLOW_LINKS);
                    if (Files.isSymbolicLink(backup)) throw new IOException("Refusing symbolic HUD config");
                    preserveOriginal = false;
                }
            }
            Path temp = Files.createTempFile(file.getParent(), ".vampirism-hud-", ".tmp");
            try {
                JsonObject next = encodeTree(document);
                if (source != null) preserveExtensions(source, next);
                String encoded = JSON.toJson(next) + "\n";
                if (encoded.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
                    throw new IOException("HUD config with preserved extension data exceeds limit");
                Files.writeString(temp, encoded, StandardCharsets.UTF_8);
                // On an unsupported filesystem, keep the old file and report save failure to the editor.
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                current = document;
                source = next;
            } catch (AtomicMoveNotSupportedException e) {
                throw new IOException("Atomic HUD layout replacement unavailable", e);
            } finally { Files.deleteIfExists(temp); }
        }
    }

    static String encode(Document d) { return JSON.toJson(encodeTree(d)) + "\n"; }
    private static JsonObject encodeTree(Document d) {
        var root = new JsonObject();
        root.addProperty("schema", 1);
        root.add("layout", encodeLayout(d.layout));
        var presets = new JsonObject();
        d.presets.forEach((name, value) -> presets.add(name, encodeLayout(value)));
        root.add("presets", presets);
        return root;
    }

    private static JsonObject encodeLayout(HudLayout layout) {
        var obj = new JsonObject();
        for (HudElement element : HudElement.values()) {
            var p = layout.get(element);
            var fields = new JsonObject();
            fields.addProperty("anchor", p.anchor().name());
            fields.addProperty("x", p.x());
            fields.addProperty("y", p.y());
            fields.addProperty("scale", p.scale());
            fields.addProperty("visible", p.visible());
            fields.addProperty("classic", p.classic());
            obj.add(element.id, fields);
        }
        return obj;
    }
    // Do not descend into deleted presets or copy deleted IDs from an old known layout over replacements.
    private static void preserveExtensions(JsonObject old, JsonObject next) {
        old.entrySet().forEach(e -> { if (!next.has(e.getKey())) next.add(e.getKey(), e.getValue()); });
        if (old.has("layout")) mergeLayoutFields(old.getAsJsonObject("layout"), next.getAsJsonObject("layout"));
        if (!old.has("presets")) return;
        var before = old.getAsJsonObject("presets");
        var after = next.getAsJsonObject("presets");
        after.entrySet().forEach(e -> {
            if (before.has(e.getKey())) mergeLayoutFields(before.getAsJsonObject(e.getKey()), e.getValue().getAsJsonObject());
        });
    }
    private static void mergeLayoutFields(JsonObject old, JsonObject next) {
        old.entrySet().forEach(e -> {
            if (!next.has(e.getKey())) next.add(e.getKey(), e.getValue());
            else {
                JsonObject known = next.getAsJsonObject(e.getKey());
                e.getValue().getAsJsonObject().entrySet().forEach(f -> {
                    if (!known.has(f.getKey())) known.add(f.getKey(), f.getValue());
                });
            }
        });
    }
    private static JsonObject parse(String text) {
        // A bounded pass rejects pathological nesting before any recursive JSON tree serialization.
        try (JsonReader r = new JsonReader(new StringReader(text))) {
            int depth = 0;
            while (r.peek() != JsonToken.END_DOCUMENT) {
                switch (r.peek()) {
                    case BEGIN_ARRAY -> { r.beginArray(); depth++; }
                    case BEGIN_OBJECT -> { r.beginObject(); depth++; }
                    case END_ARRAY -> { r.endArray(); depth--; }
                    case END_OBJECT -> { r.endObject(); depth--; }
                    case NAME -> r.nextName();
                    default -> r.skipValue();
                }
                if (depth > 32) throw new JsonParseException("HUD config nested too deeply");
            }
        } catch (IOException e) { throw new JsonParseException(e); }
        return JsonParser.parseString(text).getAsJsonObject();
    }
    static Document decode(String text) { return decode(parse(text)); }
    private static Document decode(JsonObject obj) {
        if (!obj.has("schema") || integer(obj.get("schema")) != 1) throw new JsonParseException("Unknown HUD schema");
        HudLayout layout = decodeLayout(obj.has("layout") ? obj.getAsJsonObject("layout") : new JsonObject());
        var presets = new LinkedHashMap<String, HudLayout>();
        if (obj.has("presets")) {
            var entries = obj.getAsJsonObject("presets").entrySet();
            if (entries.size() > MAX_PRESETS) throw new JsonParseException("Too many HUD presets");
            entries.forEach(e -> presets.put(e.getKey(), decodeLayout(e.getValue().getAsJsonObject())));
        }
        return new Document(layout, presets);
    }
    private static HudLayout decodeLayout(JsonObject o) {
        HudLayout layout = HudLayout.preset(HudLayout.Builtin.CLASSIC);
        for (HudElement e : HudElement.values()) {
            if (!o.has(e.id)) continue;
            JsonObject f = o.getAsJsonObject(e.id);
            var p = layout.get(e);
            layout = layout.with(e, new HudLayout.Placement(
                    f.has("anchor") ? HudLayout.Anchor.valueOf(f.get("anchor").getAsString()) : p.anchor(),
                    f.has("x") ? integer(f.get("x")) : p.x(), f.has("y") ? integer(f.get("y")) : p.y(),
                    f.has("scale") ? integer(f.get("scale")) : p.scale(),
                    f.has("visible") ? bool(f.get("visible")) : p.visible(),
                    f.has("classic") ? bool(f.get("classic")) : p.classic()));
        }
        return layout;
    }
    private static int integer(JsonElement e) {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new JsonParseException("Integer required");
        return e.getAsBigDecimal().intValueExact();
    }
    private static boolean bool(JsonElement e) {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new JsonParseException("Boolean required");
        return e.getAsBoolean();
    }
}
