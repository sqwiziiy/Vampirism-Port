package de.teamlapen.vampirism;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Login notice for the separate, optional guidebook library. */
final class GuideApiNotice {
    private static final String MODRINTH = "https://modrinth.com/mod/guide-api-vp-fabric";
    private static final String GITHUB_RELEASES = "https://github.com/sqwiziiy/Guide-API-VP-Fabric/releases";

    private GuideApiNotice() {}

    static List<Component> messages() {
        return List.of(
                Component.translatable("text.vampirism.guideapi_available.first"),
                downloadLink(MODRINTH),
                downloadLink(GITHUB_RELEASES));
    }

    private static Component downloadLink(String url) {
        // Use the URL itself as the visible text, even when clicking links is disabled in chat settings.
        return Component.literal(url).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)));
    }
}
