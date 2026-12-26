package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.config.ConfigSetting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Width- and language-independent vertical navigation. Stable schema order,
 * not translated title length or positions in a horizontally scrolling tab strip.
 */
final class ConfigSections {
    private ConfigSections() {}

    record Section(String group, List<ConfigSetting<?>> fields) {
        Section { fields = List.copyOf(fields); }
        String translationId() { return group.replace(' ', '_'); }
    }

    static List<Section> from(List<ConfigSetting<?>> schema) {
        var groups = new LinkedHashMap<String, List<ConfigSetting<?>>>();
        for (var setting : schema)
            groups.computeIfAbsent(setting.group(), ignored -> new ArrayList<>()).add(setting);
        return groups.entrySet().stream().map(entry -> new Section(entry.getKey(), entry.getValue())).toList();
    }
}
