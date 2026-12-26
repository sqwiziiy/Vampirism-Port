package de.teamlapen.vampirism.config;

import org.apache.logging.log4j.Logger;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** A typed, source-documented setting backed by an existing Vampirism config value. */
public final class ConfigSetting<T> {
    /** Editor types reflect the on-disk parser, not necessarily the runtime holder's Java type. */
    public enum Kind { BOOLEAN, INTEGER, DECIMAL, ENUM, TEXT }

    private final Kind kind;
    private final double minimum;
    private final double maximum;
    private final List<String> choices;
    private final String key;
    private final String group;
    private final String forgeKey;
    private final String description;
    private final String range;
    private final String restartScope;
    private final VampirismConfig.ConfigValue<T> value;
    private final Supplier<T> defaultSupplier;
    private final Function<String, T> parser;
    private final Predicate<T> validator;
    private final Function<T, String> formatter;

    private ConfigSetting(String key, String group, String forgeKey, String description, String range,
                          String restartScope, VampirismConfig.ConfigValue<T> value,
                          Kind kind, double minimum, double maximum, List<String> choices,
                          Function<String, T> parser, Predicate<T> validator, Function<T, String> formatter) {
        this(key, group, forgeKey, description, range, restartScope, value, value::defaultValue,
                kind, minimum, maximum, choices, parser, validator, formatter);
    }

    private ConfigSetting(String key, String group, String forgeKey, String description, String range,
                          String restartScope, VampirismConfig.ConfigValue<T> value, Supplier<T> defaultSupplier,
                          Kind kind, double minimum, double maximum, List<String> choices,
                          Function<String, T> parser, Predicate<T> validator, Function<T, String> formatter) {
        this.key = key;
        this.group = group;
        this.forgeKey = forgeKey;
        this.description = description;
        this.range = range;
        this.restartScope = restartScope;
        this.value = value;
        this.defaultSupplier = defaultSupplier;
        this.kind = kind;
        this.minimum = minimum;
        this.maximum = maximum;
        this.choices = List.copyOf(choices);
        this.parser = parser;
        this.validator = validator;
        this.formatter = formatter;
    }

    public static ConfigSetting<Boolean> bool(String key, String group, String forgeKey, String description,
                                               String restartScope, VampirismConfig.ConfigValue<Boolean> value) {
        return new ConfigSetting<>(key, group, forgeKey, description, "true or false", restartScope, value,
                Kind.BOOLEAN, Double.NaN, Double.NaN, List.of(), raw -> {
                    String normalized = raw.trim().toLowerCase(Locale.ROOT);
                    if (normalized.equals("true")) return true;
                    if (normalized.equals("false")) return false;
                    throw new IllegalArgumentException("expected true or false");
                }, ignored -> true, String::valueOf);
    }

    public static ConfigSetting<Boolean> boolWithDefault(String key, String group, String forgeKey,
                                                          String description, String restartScope,
                                                          VampirismConfig.ConfigValue<Boolean> value,
                                                          Supplier<Boolean> defaultSupplier) {
        return new ConfigSetting<>(key, group, forgeKey, description, "true or false", restartScope, value,
                defaultSupplier, Kind.BOOLEAN, Double.NaN, Double.NaN, List.of(), raw -> {
                    String normalized = raw.trim().toLowerCase(Locale.ROOT);
                    if (normalized.equals("true")) return true;
                    if (normalized.equals("false")) return false;
                    throw new IllegalArgumentException("expected true or false");
                }, ignored -> true, String::valueOf);
    }

    public static ConfigSetting<Integer> integer(String key, String group, String forgeKey, String description,
                                                 String range, String restartScope,
                                                 VampirismConfig.ConfigValue<Integer> value, int minimum, int maximum) {
        return new ConfigSetting<>(key, group, forgeKey, description, range, restartScope, value,
                Kind.INTEGER, minimum, maximum, List.of(), raw -> Integer.parseInt(raw.trim()), parsed -> parsed >= minimum && parsed <= maximum, String::valueOf);
    }

    public static ConfigSetting<Double> decimal(String key, String group, String forgeKey, String description,
                                                String range, String restartScope,
                                                VampirismConfig.ConfigValue<Double> value, double minimum, double maximum) {
        return decimalWithDefault(key, group, forgeKey, description, range, restartScope, value,
                minimum, maximum, value::defaultValue);
    }

    public static ConfigSetting<Double> decimalWithDefault(String key, String group, String forgeKey, String description,
                                                            String range, String restartScope,
                                                            VampirismConfig.ConfigValue<Double> value, double minimum,
                                                            double maximum, Supplier<Double> defaultSupplier) {
        return new ConfigSetting<>(key, group, forgeKey, description, range, restartScope, value, defaultSupplier,
                Kind.DECIMAL, minimum, maximum, List.of(), raw -> Double.parseDouble(raw.trim()),
                parsed -> Double.isFinite(parsed) && parsed >= minimum && parsed <= maximum, String::valueOf);
    }

    /** An existing integer-seconds file key extended to accept fractional seconds.
     * Keep integral values serialized without a fractional suffix for compatibility
     * with readers from before the extension. Other decimal settings are unchanged.
     */
    public static ConfigSetting<Double> fractionalSeconds(String key, String group, String forgeKey, String description,
                                                          String range, String restartScope,
                                                          VampirismConfig.ConfigValue<Double> value, double minimum, double maximum) {
        return new ConfigSetting<>(key, group, forgeKey, description, range, restartScope, value,
                Kind.DECIMAL, minimum, maximum, List.of(), raw -> Double.parseDouble(raw.trim()),
                parsed -> Double.isFinite(parsed) && parsed >= minimum && parsed <= maximum,
                parsed -> java.math.BigDecimal.valueOf(parsed).stripTrailingZeros().toPlainString());
    }

    /** Forge exposes this option as an integer, while existing Fabric callers use a double holder. */
    public static ConfigSetting<Double> integerAsDecimal(String key, String group, String forgeKey, String description,
                                                          String range, String restartScope,
                                                          VampirismConfig.ConfigValue<Double> value, int minimum, int maximum) {
        return new ConfigSetting<>(key, group, forgeKey, description, range, restartScope, value,
                Kind.INTEGER, minimum, maximum, List.of(), raw -> (double) Integer.parseInt(raw.trim()),
                parsed -> Double.isFinite(parsed) && parsed >= minimum && parsed <= maximum
                        && parsed == Math.rint(parsed), integerValue -> Integer.toString(integerValue.intValue()));
    }

    /** Forge stores a double; the existing Fabric movement API retains its float holder. */
    public static ConfigSetting<Float> decimalAsFloat(String key, String group, String forgeKey, String description,
                                                       String range, String restartScope,
                                                       VampirismConfig.ConfigValue<Float> value, double minimum, double maximum) {
        return new ConfigSetting<>(key, group, forgeKey, description, range, restartScope, value,
                Kind.DECIMAL, minimum, maximum, List.of(), raw -> {
                    double parsed = Double.parseDouble(raw.trim());
                    if (!Double.isFinite(parsed) || parsed < minimum || parsed > maximum || !Float.isFinite((float) parsed)) {
                        throw new IllegalArgumentException("outside finite float range");
                    }
                    return (float) parsed;
                }, parsed -> Float.isFinite(parsed) && parsed >= minimum && parsed <= maximum, String::valueOf);
    }

    public static <E extends Enum<E>> ConfigSetting<E> enumeration(String key, String group, String forgeKey,
                                                                    String description, String choices,
                                                                    String restartScope,
                                                                    VampirismConfig.ConfigValue<E> value,
                                                                    Class<E> enumType) {
        List<String> accepted = Arrays.stream(enumType.getEnumConstants()).map(Enum::name).toList();
        return new ConfigSetting<>(key, group, forgeKey, description, choices, restartScope, value,
                Kind.ENUM, Double.NaN, Double.NaN, accepted, raw -> Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT)),
                parsed -> accepted.contains(parsed.name()),
                Enum::name);
    }

    public static ConfigSetting<List<String>> resourceIdList(String key, String group, String forgeKey,
                                                              String description, String restartScope,
                                                              VampirismConfig.ConfigValue<List<String>> value) {
        return new ConfigSetting<>(key, group, forgeKey, description,
                "comma-separated Minecraft resource identifiers", restartScope, value,
                Kind.TEXT, Double.NaN, Double.NaN, List.of(), ConfigSetting::parseResourceIds,
                ids -> ids != null && ids.stream().allMatch(ConfigSetting::isResourceId),
                ids -> String.join(",", ids));
    }

    /** Legacy DBNO damage message IDs are not namespaced resource IDs and the list cannot be empty. */
    public static ConfigSetting<List<String>> damageMessageIdList(String key, String group, String forgeKey,
                                                                 String description, String restartScope,
                                                                 VampirismConfig.ConfigValue<List<String>> value) {
        return new ConfigSetting<>(key, group, forgeKey, description,
                "nonempty comma-separated damage message IDs (letters, digits, _, ., -)", restartScope, value,
                Kind.TEXT, Double.NaN, Double.NaN, List.of(), raw -> {
                    List<String> ids = Arrays.stream(raw.split(",", -1)).map(String::trim).toList();
                    if (ids.stream().anyMatch(id -> !isDamageMessageId(id))) {
                        throw new IllegalArgumentException("expected nonempty damage message IDs");
                    }
                    return ids.stream().distinct().toList();
                }, ids -> ids != null && !ids.isEmpty() && ids.stream().allMatch(ConfigSetting::isDamageMessageId),
                ids -> String.join(",", ids));
    }

    private static boolean isDamageMessageId(String value) {
        return value.matches("[A-Za-z0-9_.-]+");
    }

    private static List<String> parseResourceIds(String raw) {
        if (raw.trim().isEmpty()) return List.of();
        List<String> values = Arrays.stream(raw.split(",", -1)).map(String::trim).toList();
        if (values.stream().anyMatch(value -> value.isEmpty() || !isResourceId(value))) {
            throw new IllegalArgumentException("expected a comma-separated list of resource identifiers");
        }
        return values.stream().distinct().toList();
    }

    private static boolean isResourceId(String value) {
        return value.matches("[a-z0-9_.-]+:[a-z0-9/._-]+");
    }

    public void load(Properties properties, Path file, Logger logger) {
        String raw = properties.getProperty(key);
        if (raw == null) return;
        try {
            value.set(parseValidated(raw));
        } catch (RuntimeException exception) {
            logger.warn("Invalid value for {} in {}; using default {} ({})", key, file,
                    formatDefault(), exception.getMessage());
            value.reset();
        }
    }

    private T parseValidated(String raw) {
        if (raw == null) throw new IllegalArgumentException("missing value");
        T parsed = parser.apply(raw);
        if (!validator.test(parsed)) throw new IllegalArgumentException("outside " + range);
        return parsed;
    }

    /** Validate and canonicalize an editor value without touching runtime state. */
    public String normalize(String raw) {
        return formatter.apply(parseValidated(raw));
    }

    public Kind kind() { return kind; }
    public double min() { return minimum; }
    public double max() { return maximum; }
    public List<String> choices() { return choices; }
    public String formatCurrent() { return formatter.apply(value.get()); }

    public void reset() {
        value.set(defaultSupplier.get());
    }

    public String key() { return key; }
    public String group() { return group; }
    public String forgeKey() { return forgeKey; }
    public String description() { return description; }
    public String range() { return range; }
    public String restartScope() { return restartScope; }
    public String formatDefault() { return formatter.apply(defaultSupplier.get()); }

    public String renderPropertiesBlock() {
        return "# " + description + "\n"
                + "# Forge key: " + forgeKey + "\n"
                + "# " + range + "; " + restartScope + "\n"
                + key + "=" + formatDefault() + "\n";
    }
}
