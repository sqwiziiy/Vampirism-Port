package de.teamlapen.vampirism.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.NotNull;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loads the static Vampire Book corpus used by loot and the book reader. */
public final class VampireBookManager {
    private static final Logger LOGGER = LogManager.getLogger();
    public static final String OLD_ID = "old";
    private static final VampireBookManager INSTANCE = new VampireBookManager();

    private final Map<String, BookContext> idToBook = new HashMap<>();
    private final List<BookContext> nonUnique = new ArrayList<>();
    private final BookContext dummy = new BookContext(new BookInfo("Unknown", "Unknown", "Failed to load"), "error", false);
    private final BookContext old = new BookContext(
            new BookInfo("Unknown", "Unknown", "☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰☰"),
            OLD_ID, false);

    private VampireBookManager() {
    }

    public static @NotNull VampireBookManager getInstance() {
        return INSTANCE;
    }

    public synchronized void init() {
        idToBook.clear();
        nonUnique.clear();
        idToBook.put(OLD_ID, old);
        try (InputStream stream = VampirismModFabric.class.getResourceAsStream("/vampireBooks.json")) {
            if (stream == null) {
                throw new IOException("Could not find vampireBooks.json in mod resources");
            }
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                List<BookContext> books = BookContext.CODEC.listOf()
                        .parse(new Dynamic<>(JsonOps.INSTANCE, json))
                        .getOrThrow(false, error -> LOGGER.error("Failed to decode Vampire Book data: {}", error));
                for (BookContext book : books) {
                    idToBook.put(book.id(), book);
                    if (!book.unique()) {
                        nonUnique.add(book);
                    }
                }
            }
        } catch (IOException exception) {
            LOGGER.error("Failed to load Vampire Books from /vampireBooks.json", exception);
            idToBook.clear();
            nonUnique.clear();
            idToBook.put(OLD_ID, old);
        }
    }

    public synchronized @NotNull BookInfo getBookById(String id) {
        return getBookContextById(id).book();
    }

    public synchronized @NotNull BookContext getBookContextById(String id) {
        return idToBook.getOrDefault(id, dummy);
    }

    public synchronized @NotNull BookContext getRandomBook(@NotNull RandomSource random) {
        return nonUnique.isEmpty() ? dummy : nonUnique.get(random.nextInt(nonUnique.size()));
    }

    public synchronized @NotNull List<ItemStack> getAllBookItems() {
        return idToBook.values().stream()
                .filter(book -> !OLD_ID.equals(book.id()))
                .map(book -> {
                    ItemStack stack = new ItemStack(ModItems.VAMPIRE_BOOK);
                    stack.setTag(de.teamlapen.vampirism.items.VampireBookItem.createTagFromContext(book));
                    return stack;
                })
                .toList();
    }

    public record BookContext(BookInfo book, String id, boolean unique, String... tags) {
        public static final Codec<BookContext> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BookInfo.CODEC.fieldOf("book").forGetter(BookContext::book),
                Codec.STRING.fieldOf("id").forGetter(BookContext::id),
                Codec.BOOL.optionalFieldOf("unique", false).forGetter(BookContext::unique),
                Codec.STRING.listOf().fieldOf("tags")
                        .forGetter(context -> Arrays.asList(context.tags()))
        ).apply(instance, (book, id, unique, tags) ->
                new BookContext(book, id, unique, tags.toArray(new String[0]))));
    }

    public record BookInfo(String title, String author, String... content) {
        public static final Codec<BookInfo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("title").forGetter(BookInfo::title),
                Codec.STRING.fieldOf("author").forGetter(BookInfo::author),
                Codec.STRING.listOf().fieldOf("content").forGetter(info -> Arrays.asList(info.content()))
        ).apply(instance, (title, author, content) ->
                new BookInfo(title, author, content.toArray(new String[0]))));
    }
}
