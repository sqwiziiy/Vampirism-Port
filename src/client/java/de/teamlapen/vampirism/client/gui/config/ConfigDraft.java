package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.config.ConfigSetting;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Canonical, changed-only draft submission; no config holder is changed here. */
final class ConfigDraft {
    private ConfigDraft() {}

    static Map<String, String> delta(List<ConfigSetting<?>> schema, Map<String, String> original,
                                     Map<String, String> current, Set<String> explicitRepairs) {
        if (original.size() != schema.size() || !original.keySet().equals(current.keySet()))
            throw new IllegalArgumentException("Invalid editor snapshot");
        if (!original.keySet().containsAll(explicitRepairs))
            throw new IllegalArgumentException("Unknown reset setting");
        Map<String, String> result = new LinkedHashMap<>();
        for (var field : schema) {
            String baseline = field.normalize(original.get(field.key()));
            String next = field.normalize(current.get(field.key()));
            if (!next.equals(baseline) || explicitRepairs.contains(field.key()))
                result.put(field.key(), next);
        }
        return Collections.unmodifiableMap(result);
    }
}
