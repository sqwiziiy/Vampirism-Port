package de.teamlapen.vampirism;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuideApiNoticeTest {
    @Test
    void optionalNoticeContainsTheExactClickableProjectAndReleaseUrls() {
        List<Component> notice = GuideApiNotice.messages();
        assertEquals(3, notice.size());
        assertEquals("text.vampirism.guideapi_available.first",
                assertInstanceOf(TranslatableContents.class, notice.get(0).getContents()).getKey());
        assertNull(notice.get(0).getStyle().getClickEvent());
        assertVisibleUrl(notice.get(1), "https://modrinth.com/mod/guide-api-vp-fabric");
        assertVisibleUrl(notice.get(2), "https://github.com/sqwiziiy/Guide-API-VP-Fabric/releases");
    }

    @Test
    void linksUseTheNormalChatSerializationAcrossClientServerBoundary() {
        for (Component message : GuideApiNotice.messages().subList(1, 3)) {
            Component received = Component.Serializer.fromJson(Component.Serializer.toJson(message));
            assertNotNull(received);
            assertVisibleUrl(received, message.getString());
        }
    }

    @Test
    void existingTranslationsMentionTheSeparateFabricLibraryWithoutStaleDownloadWarning() throws Exception {
        for (String locale : List.of("en_us", "ru_ru", "de_de", "es_es", "it_it", "ko_kr", "pl_pl", "pt_br",
                "tr_tr", "uk_ua", "vi_vn", "zh_cn", "zh_tw")) {
            try (InputStream stream = getClass().getResourceAsStream("/assets/vampirism/lang/" + locale + ".json")) {
                assertNotNull(stream, locale);
                JsonObject language = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(language.get("text.vampirism.guideapi_available.first").getAsString()
                        .contains("Guide-API VP Fabric"), locale);
                assertFalse(language.has("text.vampirism.guideapi_available.download"), locale);
            }
        }
    }

    private static void assertVisibleUrl(Component component, String url) {
        assertEquals(url, component.getString());
        assertTrue(component.getStyle().isUnderlined());
        ClickEvent click = component.getStyle().getClickEvent();
        assertNotNull(click);
        assertEquals(ClickEvent.Action.OPEN_URL, click.getAction());
        assertEquals(url, click.getValue());
        assertTrue(component.getSiblings().isEmpty());
    }
}
