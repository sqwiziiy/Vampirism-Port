package de.teamlapen.vampirism.config;

import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.StringReader;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/** Safe append-only migration for supported keys in existing Java properties files. */
final class ConfigPropertiesFile {
    private ConfigPropertiesFile() { }

    static Properties load(Path path, String initialContents, List<ConfigSetting<?>> settings, Logger logger)
            throws IOException {
        Files.createDirectories(path.getParent());
        try {
            Files.writeString(path, initialContents, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
            // Existing owner-edited bytes are retained and only missing known keys may be appended.
        }
        appendMissing(path, settings, () -> { }, logger);
        return parse(Files.readAllBytes(path));
    }

    static boolean appendMissing(Path path, List<ConfigSetting<?>> settings, Logger logger) {
        return appendMissing(path, settings, () -> { }, logger);
    }

    static boolean appendMissing(Path path, List<ConfigSetting<?>> settings, Runnable beforeReplace, Logger logger) {
        Path temporary = null;
        try {
            byte[] original = Files.readAllBytes(path);
            Properties properties = parse(original);
            List<ConfigSetting<?>> missing = settings.stream()
                    .filter(setting -> !properties.containsKey(setting.key()))
                    .toList();
            if (missing.isEmpty()) return true;
            if (!isWritableConfig(path)) {
                logger.warn("Cannot append Vampirism settings to {}; config file is not writable", path);
                return false;
            }
            if (endsWithUnfinishedContinuation(original)) {
                logger.warn("Cannot append Vampirism settings to {}; final properties line is continued", path);
                return false;
            }

            byte[] addition = render(missing).getBytes(StandardCharsets.UTF_8);
            byte[] updated = new byte[original.length + addition.length + (hasLineEnding(original) ? 0 : 1)];
            System.arraycopy(original, 0, updated, 0, original.length);
            int offset = original.length;
            if (!hasLineEnding(original)) updated[offset++] = '\n';
            System.arraycopy(addition, 0, updated, offset, addition.length);

            Path parent = path.toAbsolutePath().getParent();
            temporary = Files.createTempFile(parent, "." + path.getFileName() + ".", ".tmp");
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(updated);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            copyPosixPermissions(path, temporary);

            beforeReplace.run();
            if (!java.util.Arrays.equals(original, Files.readAllBytes(path))) {
                logger.warn("Vampirism config {} changed during migration; leaving the concurrent edit intact", path);
                return false;
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                temporary = null;
                return true;
            } catch (AtomicMoveNotSupportedException exception) {
                logger.warn("Filesystem does not support atomic config migration for {}; leaving it unchanged", path);
                return false;
            }
        } catch (IOException | RuntimeException exception) {
            logger.warn("Could not append missing Vampirism settings to {}; existing values remain in use", path, exception);
            return false;
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }

    static Properties parse(byte[] bytes) throws IOException {
        Properties properties = new Properties();
        try (StringReader reader = new StringReader(new String(bytes, StandardCharsets.UTF_8))) {
            properties.load(reader);
        }
        return properties;
    }

    /*
     * The editor must never use load(): opening a screen is read-only and unlike
     * loader migration it may not append defaults or repair files automatically.
     */
    private static final long MAX_EDITOR_BYTES = 2 * 1024 * 1024;

    record Snapshot(byte[] bytes, Object fileKey, Set<PosixFilePermission> permissions) {
        boolean exists() { return bytes != null; }
        Properties properties() throws IOException {
            return bytes == null ? new Properties() : parseEditorBytes(bytes);
        }
    }

    static Snapshot snapshot(Path file) throws IOException {
        // Caller binds the target to a real config directory or locked world root.
        verifyDirectoryPath(file.getParent());
        try {
            BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class,
                    LinkOption.NOFOLLOW_LINKS);
            if (!attrs.isRegularFile() || attrs.size() > MAX_EDITOR_BYTES) {
                throw new IOException("Not an ordinary supported config file");
            }
            byte[] data;
            try (var stream = java.nio.channels.Channels.newInputStream(FileChannel.open(file,
                    StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))) {
                data = stream.readNBytes((int) MAX_EDITOR_BYTES + 1);
            }
            BasicFileAttributes after = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (data.length > MAX_EDITOR_BYTES || !after.isRegularFile()
                    || data.length != after.size() || attrs.size() != after.size()
                    || !Objects.equals(attrs.fileKey(), after.fileKey())
                    || !attrs.lastModifiedTime().equals(after.lastModifiedTime())) {
                throw new IOException("Config changed while reading");
            }
            return new Snapshot(data, attrs.fileKey(), readPosixPermissions(file));
        } catch (NoSuchFileException missing) {
            if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) return new Snapshot(null, null, null);
            throw missing;
        }
    }

    /** The path is canonicalized at the trusted config/world root, never by following target symlinks. */
    private static void verifyDirectoryPath(Path directory) throws IOException {
        Path existing = directory.toAbsolutePath().normalize();
        while (Files.notExists(existing, LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
            if (existing == null) throw new IOException("Missing config root");
        }
        if (!Files.isDirectory(existing, LinkOption.NOFOLLOW_LINKS) || !existing.equals(existing.toRealPath())) {
            throw new IOException("Config directory is not an ordinary directory at the bound path");
        }
    }

    private static String decodeEditorBytes(byte[] data) throws IOException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(data)).toString();
    }

    private static Properties parseEditorBytes(byte[] data) throws IOException {
        String source = decodeEditorBytes(data);
        try {
            Properties result = new Properties();
            result.load(new StringReader(source));
            return result;
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Malformed Java properties; original file left untouched", malformed);
        }
    }

    /*
     * Replace only the effective (last) record for an explicitly edited known key.
     * Java properties support CR/LF/CRLF, comments, escaped separators and nested
     * continuations; parse individual logical records using the actual Properties
     * parser rather than guessing key spelling. All other bytes remain intact.
     */
    private record RecordSpan(int begin, int end, String ending) { }

    private static byte[] edit(byte[] original, Map<String, String> changes) throws IOException {
        String source = original == null ? "" : decodeEditorBytes(original);
        if (original != null) parseEditorBytes(original);
        Map<String, RecordSpan> records = new HashMap<>();
        int start = 0;
        String newline = null;
        while (start < source.length()) {
            int cursor = start;
            int first = cursor;
            while (first < source.length() && " \t\f".indexOf(source.charAt(first)) >= 0) first++;
            boolean comment = first < source.length() && "#!".indexOf(source.charAt(first)) >= 0;
            String ending;
            while (true) {
                int end = cursor;
                while (end < source.length() && source.charAt(end) != '\r' && source.charAt(end) != '\n') end++;
                int lineEnd = end;
                if (lineEnd < source.length() && source.charAt(lineEnd) == '\r') lineEnd++;
                if (lineEnd < source.length() && source.charAt(lineEnd) == '\n') lineEnd++;
                ending = source.substring(end, lineEnd);
                if (newline == null && !ending.isEmpty()) newline = ending;
                int slashes = 0;
                for (int i = end - 1; i >= cursor && source.charAt(i) == '\\'; i--) slashes++;
                cursor = lineEnd;
                if (comment || (slashes & 1) == 0) break;
                if (cursor == source.length()) throw new IOException("Unfinished properties continuation; repair file before editing");
            }
            String chunk = source.substring(start, cursor);
            Properties property = new Properties();
            try { property.load(new StringReader(chunk)); }
            catch (IllegalArgumentException malformed) {
                throw new IOException("Malformed properties record", malformed);
            }
            if (property.size() > 1) throw new IOException("Ambiguous logical properties record");
            if (!property.isEmpty()) {
                records.put(property.stringPropertyNames().iterator().next(), new RecordSpan(start, cursor, ending));
            }
            start = cursor;
        }
        if (newline == null) newline = "\n";
        StringBuilder next = new StringBuilder(source);
        var replacements = changes.entrySet().stream().filter(e -> records.containsKey(e.getKey()))
                .sorted(Comparator.comparingInt((Map.Entry<String, String> e) -> records.get(e.getKey()).begin()).reversed())
                .toList();
        for (var entry : replacements) {
            RecordSpan span = records.get(entry.getKey());
            next.replace(span.begin(), span.end(), encodeProperty(entry.getKey(), entry.getValue()) + span.ending());
        }
        for (var entry : changes.entrySet()) {
            if (records.containsKey(entry.getKey())) continue;
            if (next.length() > 0 && next.charAt(next.length() - 1) != '\n'
                    && next.charAt(next.length() - 1) != '\r') next.append(newline);
            next.append(encodeProperty(entry.getKey(), entry.getValue())).append(newline);
        }
        byte[] output = next.toString().getBytes(StandardCharsets.UTF_8);
        if (output.length > MAX_EDITOR_BYTES) throw new IOException("Config exceeds supported editor size");
        Properties expected = original == null ? new Properties() : parseEditorBytes(original);
        changes.forEach(expected::setProperty);
        if (!expected.equals(parseEditorBytes(output))) throw new IOException("Config edit roundtrip mismatch");
        return output;
    }

    private static String encodeProperty(String key, String value) {
        // Schema keys are fixed ASCII identifiers, never user paths. Encode values
        // using Reader-compatible property escapes for the exact canonical string.
        if (!key.matches("[A-Za-z0-9_.-]+")) throw new IllegalArgumentException("Invalid setting key");
        StringBuilder out = new StringBuilder(key).append('=');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\f' -> out.append("\\f");
                case ' ' -> out.append("\\ ");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    static Snapshot replace(Path path, Snapshot expected, Map<String, String> changes) throws IOException {
        return replace(path, expected, changes, () -> {});
    }

    @FunctionalInterface
    interface FinalCheck { void run() throws IOException; }

    static Snapshot replace(Path path, Snapshot expected, Map<String, String> changes, FinalCheck beforeReplace)
            throws IOException {
        if (changes.isEmpty()) return expected;
        byte[] next = edit(expected.bytes(), changes);
        requireUnchanged(path, expected);
        verifyDirectoryPath(path.getParent());
        Files.createDirectories(path.getParent());
        verifyDirectoryPath(path.getParent());
        if (!isWritableConfig(path.getParent()) || expected.exists() && !isWritableConfig(path)) {
            throw new IOException("Config or its directory is not writable");
        }
        Path temporary = Files.createTempFile(path.getParent(), "." + path.getFileName() + ".", ".tmp");
        boolean committed = false;
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(next);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            if (expected.permissions() != null) Files.setPosixFilePermissions(temporary, expected.permissions());
            Snapshot installed = snapshot(temporary);
            beforeReplace.run();
            requireUnchanged(path, expected);
            if (!isWritableConfig(path.getParent())) throw new IOException("Config directory became read-only");
            if (expected.exists()) {
                if (!isWritableConfig(path)) throw new IOException("Config became read-only");
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                // ATOMIC_MOVE is allowed to replace a target even without REPLACE_EXISTING.
                // A same-directory link instead provides atomic no-clobber publication.
                try { Files.createLink(path, temporary); }
                catch (UnsupportedOperationException unsupported) {
                    throw new IOException("Filesystem does not support safe creation of new config", unsupported);
                }
            }
            committed = true;
            // Do not reread the target after a completed commit: a concurrent
            // subsequent edit must be treated as stale at the next save, not
            // mistaken for this transaction's data or for a failed commit.
            return installed;
        } finally {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) {
                org.apache.logging.log4j.LogManager.getLogger(ConfigPropertiesFile.class)
                        .warn("Could not remove temporary config file (commit completed: {})", committed, cleanup);
            }
        }
    }

    private static void requireUnchanged(Path path, Snapshot expected) throws IOException {
        Snapshot current = snapshot(path);
        if (!Arrays.equals(expected.bytes(), current.bytes())
                || !Objects.equals(expected.fileKey(), current.fileKey())
                || !Objects.equals(expected.permissions(), current.permissions())) {
            throw new IOException("Config changed since opening; reopen the editor before saving");
        }
    }

    private static String render(List<ConfigSetting<?>> settings) {
        List<ConfigSetting<?>> ordered = new ArrayList<>(settings);
        ordered.sort(Comparator.comparing((ConfigSetting<?> setting) -> setting.group())
                .thenComparing(setting -> setting.key()));
        StringBuilder builder = new StringBuilder("# Added missing Vampirism options; existing properties were preserved.\n");
        String currentGroup = null;
        for (ConfigSetting<?> setting : ordered) {
            if (!setting.group().equals(currentGroup)) {
                currentGroup = setting.group();
                builder.append("\n# ").append(currentGroup).append('\n');
            }
            builder.append(setting.renderPropertiesBlock()).append('\n');
        }
        return builder.toString();
    }

    private static boolean hasLineEnding(byte[] bytes) {
        if (bytes.length == 0) return true;
        byte last = bytes[bytes.length - 1];
        return last == '\n' || last == '\r';
    }

    private static boolean endsWithUnfinishedContinuation(byte[] bytes) {
        int end = bytes.length - 1;
        while (end >= 0 && (bytes[end] == '\n' || bytes[end] == '\r')) end--;
        int slashes = 0;
        while (end >= 0 && bytes[end] == '\\') { slashes++; end--; }
        return (slashes & 1) == 1;
    }

    private static boolean isWritableConfig(Path path) throws IOException {
        if (!Files.isWritable(path)) return false;
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(path);
            return permissions.contains(PosixFilePermission.OWNER_WRITE)
                    || permissions.contains(PosixFilePermission.GROUP_WRITE)
                    || permissions.contains(PosixFilePermission.OTHERS_WRITE);
        } catch (UnsupportedOperationException ignored) {
            return true;
        }
    }

    private static Set<PosixFilePermission> readPosixPermissions(Path path) throws IOException {
        try { return Files.getPosixFilePermissions(path, LinkOption.NOFOLLOW_LINKS); }
        catch (UnsupportedOperationException ignored) { return null; }
    }

    private static void copyPosixPermissions(Path source, Path target) throws IOException {
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(source);
            Files.setPosixFilePermissions(target, permissions);
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystems do not expose portable permission bits.
        }
    }
}
