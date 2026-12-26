package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.config.ConfigEditorSchema;
import de.teamlapen.vampirism.config.ConfigSetting;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigSectionsTest {
    @Test void everyGroupAndFieldAppearsExactlyOnceInStableVerticalOrder() {
        for (var schema : List.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())) {
            var sections = ConfigSections.from(schema);
            var expected = schema.stream().map(ConfigSetting::group).distinct().toList();
            assertEquals(expected, sections.stream().map(ConfigSections.Section::group).toList());
            assertEquals(schema, sections.stream().flatMap(s -> s.fields().stream()).toList());
            assertEquals(schema.size(), sections.stream().flatMap(s -> s.fields().stream())
                    .map(ConfigSetting::key).distinct().count());
            for (var section : sections) {
                assertFalse(section.fields().isEmpty());
                assertTrue(section.fields().stream().allMatch(s -> s.group().equals(section.group())));
            }
        }
    }

    @Test void middleAndLastServerSectionsCannotBeDroppedByWidthOrLocalizedLength() {
        var sections = ConfigSections.from(ConfigEditorSchema.server());
        assertTrue(sections.size() > 10, "exercise the long formerly clipped strip");
        for (var section : sections) {
            assertFalse(section.translationId().contains(" "));
            // Translation keys are stable group IDs, not localized label lengths.
            assertEquals(section.group().replace(' ', '_'), section.translationId());
        }
        assertEquals(sections.size(), sections.stream().map(ConfigSections.Section::translationId).distinct().count());
        var middle = sections.get(sections.size()/2);
        var last = sections.get(sections.size()-1);
        assertTrue(middle.fields().size() > 0 && last.fields().size() > 0);
        assertThrows(UnsupportedOperationException.class, () -> sections.remove(middle));
        assertThrows(UnsupportedOperationException.class, () -> last.fields().clear());
    }
}
