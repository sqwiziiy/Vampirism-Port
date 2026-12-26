package de.teamlapen.vampirism.client.gui.hud;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HudConfigTest {
    @TempDir Path temp;
    private static final String FILE="vampirism-hud.json";

    @Test void openingAndCancellingCreatesNothingAndNestedPresetChangesAreIsolated() {
        var store=new HudConfig.Store(temp);
        var original=store.current();
        var working=original.withLayout(HudLayout.preset(HudLayout.Builtin.LEFT_SIDE))
                .store("Слева").rename("Слева","Новый").store("Два").delete("Новый");
        assertNotEquals(original,working); assertEquals(Map.of(),store.current().presets());
        assertEquals(HudLayout.preset(HudLayout.Builtin.CLASSIC),store.current().layout());
        assertFalse(Files.exists(temp.resolve(FILE)));
    }

    @Test void atomicSaveAndReloadRoundTripEveryPresetAndOffset() throws Exception {
        var store=new HudConfig.Store(temp);
        var d=store.current().withLayout(HudLayout.preset(HudLayout.Builtin.RIGHT_SIDE)).store("S1")
                .withLayout(HudLayout.preset(HudLayout.Builtin.MINIMAL)).store("Мои настройки");
        var p=new HudLayout.Placement(HudLayout.Anchor.CENTER,-27,34,175,true,false);
        d=d.withLayout(d.layout().with(HudElement.LEVEL,p));
        store.save(d);
        assertSame(d,store.current()); assertEquals(d,new HudConfig.Store(temp).current());
        assertEquals(d,HudConfig.decode(HudConfig.encode(d)));
        try(var files=Files.list(temp)) {assertEquals(1,files.count());}
    }

    @Test void invalidBrokenAndFutureConfigsAreRetainedAndBackedUpOnlyOnSave() throws Exception {
        for(String bad:new String[]{"{foo","null","[]","{\"schema\":2}","{\"schema\":0}",
                "{\"schema\":1,\"layout\":{\"level\":{\"x\":1e300}}}",
                "{\"schema\":1,\"layout\":{\"level\":{\"scale\":\"NaN\"}}}",
                "{\"schema\":1,\"layout\":{\"blood\":{\"visible\":false}}}"}) {
            Path dir=Files.createTempDirectory(temp,"case"); Path file=dir.resolve(FILE); Files.writeString(file,bad);
            var store=new HudConfig.Store(dir);
            assertEquals(HudConfig.Document.defaults(),store.current()); assertEquals(bad,Files.readString(file));
            store.save(store.current());
            try(var files=Files.list(dir)) {
                var backups=files.filter(it->it.toString().endsWith(".json.bak")).toList();
                assertEquals(1,backups.size()); assertEquals(bad,Files.readString(backups.get(0)));
            }
        }
    }

    @Test void missingEntriesUseClassicAndUnknownIdsDoNotBreakKnownGroups() {
        var doc=HudConfig.decode("{\"schema\":1,\"layout\":{\"new_id\":{\"scale\":30},\"level\":{\"x\":11}}}");
        assertEquals(11,doc.layout().get(HudElement.LEVEL).x());
        assertEquals(HudConfig.Document.defaults().layout().get(HudElement.BLOOD),doc.layout().get(HudElement.BLOOD));
    }

    @Test void successfulEditRetainsUnknownSchemaOneFieldsAndUnknownElements() throws Exception {
        Path file=temp.resolve(FILE);
        String original="{\"schema\":1,\"customGlobal\":{\"v\":true},\"layout\":{\"ghost\":{\"x\":7},\"level\":{\"extra\":2}}}";
        Files.writeString(file,original);
        var store=new HudConfig.Store(temp);
        store.save(store.current().withLayout(HudLayout.preset(HudLayout.Builtin.LEFT_SIDE)));
        var read=com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertTrue(read.getAsJsonObject("customGlobal").get("v").getAsBoolean());
        assertEquals(7,read.getAsJsonObject("layout").getAsJsonObject("ghost").get("x").getAsInt());
        assertEquals(2,read.getAsJsonObject("layout").getAsJsonObject("level").get("extra").getAsInt());
    }

    @Test void deeplyNestedAndNonfiniteConfigIsRejectedBeforeSaveOrTreeCopy() {
        assertThrows(RuntimeException.class,()->HudConfig.decode("{\"schema\":1,\"unknown\":"+"[".repeat(150)+"0"+"]".repeat(150)+"}"));
        assertThrows(RuntimeException.class,()->HudConfig.decode("{\"schema\":1,\"layout\":{\"level\":{\"x\":NaN}}}"));
    }

    @Test void presetNamesCountsAndWriteBoundariesAreEnforced() throws Exception {
        var initial=HudConfig.Document.defaults();
        for(String name:new String[]{"../x","a/b","a\\b","", " lead","abc ","/tmp/out","a\n", "x".repeat(33)})
            assertThrows(IllegalArgumentException.class,()->initial.store(name));
        var s=initial.store("Alpha").store("Beta");
        assertThrows(IllegalArgumentException.class,()->s.rename("Alpha","Beta"));
        assertThrows(IllegalArgumentException.class,()->s.store("ALPHA"));
        assertEquals(1,s.rename("Alpha","alpha").delete("Beta").presets().size());
        var full=initial;
        for(int i=0;i<24;i++) full=full.store("Slot "+i);
        var last=full; assertThrows(IllegalArgumentException.class,()->last.store("Extra"));
        Path outside=Files.writeString(temp.resolve("do-not-change"),"sentinel");
        Files.createSymbolicLink(temp.resolve(FILE),outside);
        var store=new HudConfig.Store(temp);
        assertThrows(java.io.IOException.class,()->store.save(s));
        assertEquals(initial,store.current()); assertEquals("sentinel",Files.readString(outside));
    }
}
