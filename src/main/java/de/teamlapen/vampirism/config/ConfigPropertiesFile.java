package de.teamlapen.vampirism.config;

import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.StringReader;
import java.nio.channels.FileChannel;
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

    private static void copyPosixPermissions(Path source, Path target) throws IOException {
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(source);
            Files.setPosixFilePermissions(target, permissions);
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystems do not expose portable permission bits.
        }
    }
}
