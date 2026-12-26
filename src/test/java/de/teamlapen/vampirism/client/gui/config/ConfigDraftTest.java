package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.config.ConfigEditorSchema;
import de.teamlapen.vampirism.config.ConfigSetting;
import de.teamlapen.vampirism.config.VampirismConfig;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConfigDraftTest {
    private static Map<String, String> defaults(List<ConfigSetting<?>> schema) {
        Map<String, String> out = new LinkedHashMap<>();
        schema.forEach(s -> out.put(s.key(), s.normalize(s.formatDefault())));
        return out;
    }

    @Test void noOpOrCancelDoesNotMutateSnapshotOrRuntime() {
        for (var schema : List.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())) {
            var original = defaults(schema);
            var draft = new LinkedHashMap<>(original);
            assertTrue(ConfigDraft.delta(schema, original, draft, Set.of()).isEmpty());
            for (var s : schema) {
                String before = s.formatCurrent();
                // Merely building a changed-only preview is not a write or an apply.
                ConfigDraft.delta(schema, original, draft, Set.of(s.key()));
                assertEquals(before, s.formatCurrent(), s.key());
            }
            assertEquals(defaults(schema), original);
        }
    }

    @Test void editsProduceOnlyCanonicalTouchedFieldsAndKnownExplicitRepairs() {
        var schema = ConfigEditorSchema.client();
        var original = defaults(schema);
        var draft = new LinkedHashMap<>(original);
        draft.put("guiLevelOffsetX", " 12 ");
        draft.put("guiLevelOffsetY", " 9 ");
        var changed = ConfigDraft.delta(schema, original, draft, Set.of("renderScreenOverlay"));
        assertEquals(Map.of("guiLevelOffsetX", "12", "guiLevelOffsetY", "9",
                "renderScreenOverlay", original.get("renderScreenOverlay")), changed);
        assertEquals(defaults(schema), original);
        assertThrows(UnsupportedOperationException.class, () -> changed.clear());
    }

    @Test void invalidValueOrUnknownKeyCannotProducePartialDelta() {
        var schema = ConfigEditorSchema.client();
        var original = defaults(schema);
        var draft = new LinkedHashMap<>(original);
        draft.put("guiLevelOffsetY", "271");
        assertThrows(IllegalArgumentException.class, () -> ConfigDraft.delta(schema, original, draft, Set.of()));
        draft.put("guiLevelOffsetY", "90");
        draft.put("someone.else", "true");
        assertThrows(IllegalArgumentException.class, () -> ConfigDraft.delta(schema, original, draft, Set.of()));
        draft.remove("someone.else");
        assertThrows(IllegalArgumentException.class, () -> ConfigDraft.delta(schema, original, draft, Set.of("typo")));
    }

    @Test void enumAndListRemainCanonicalAndInvalidFormsAreRejected() {
        var schema = ConfigEditorSchema.server();
        var original = defaults(schema);
        var draft = new LinkedHashMap<>(original);
        draft.put("entitiesIMob", "always_imob");
        draft.put("immortalFromDamageSources", "fall,fall,onFire");
        var delta = ConfigDraft.delta(schema, original, draft, Set.of());
        assertEquals("ALWAYS_IMOB", delta.get("entitiesIMob"));
        var list = schema.stream().filter(s -> s.key().equals("immortalFromDamageSources")).findFirst().orElseThrow();
        assertEquals(list.normalize("fall,fall,onFire"), delta.get("immortalFromDamageSources"));
        draft.put("entitiesIMob", "invented");
        assertThrows(IllegalArgumentException.class, () -> ConfigDraft.delta(schema, original, draft, Set.of()));
    }
}
