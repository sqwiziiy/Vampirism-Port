package de.teamlapen.vampirism.entity.player;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LordPrefixColorTest {
    private record Run(String text, TextColor color) { }

    private static List<Run> runs(Component name) {
        List<Run> styled = new ArrayList<>();
        name.visit((style, text) -> {
            if (!text.isEmpty()) styled.add(new Run(text, style.getColor()));
            return Optional.empty();
        }, Style.EMPTY);
        return styled;
    }

    @Test
    void bothFactionColorsCoverTheTranslatedTitleBracketsAndNameAfterWireRoundTrip() {
        var title = Component.translatableWithFallback("test.vampirism.lord", "Lord");
        for (var formatting : List.of(ChatFormatting.DARK_PURPLE, ChatFormatting.BLUE)) {
            var color = TextColor.fromLegacyFormat(formatting);
            var composed = FactionDisplayFormatter.composeName(Component.literal("Alex"), color, null, title);
            var received = Component.Serializer.fromJson(Component.Serializer.toJson(composed));
            assertEquals(List.of(new Run("[", color), new Run("Lord", color), new Run("] ", color),
                    new Run("Alex", color)), runs(received));
        }
        assertNull(title.getStyle().getColor(), "shared title components must stay reusable");
    }

    @Test
    void independentFactionLabelAndExplicitTeamDecorationAreNotRecolored() {
        var purple = TextColor.fromLegacyFormat(ChatFormatting.DARK_PURPLE);
        var gold = TextColor.fromLegacyFormat(ChatFormatting.GOLD);
        var base = Component.empty().append(Component.literal("VIP ").withStyle(ChatFormatting.GOLD)).append("Alex");
        var name = FactionDisplayFormatter.composeName(base, purple, Component.literal("V"), Component.literal("Lord"));
        assertEquals(List.of(new Run("[", purple), new Run("Lord", purple), new Run("] ", purple),
                new Run("[", null), new Run("V", null), new Run("] ", null),
                new Run("VIP ", gold), new Run("Alex", purple)), runs(name));
        assertNull(base.getStyle().getColor());
    }

    @Test
    void independentLordLabelDoesNotRevealFactionColorWhenColorPolicySuppressesIt() {
        var base = Component.literal("Alex").withStyle(ChatFormatting.GREEN);
        var green = TextColor.fromLegacyFormat(ChatFormatting.GREEN);
        assertEquals(List.of(new Run("[", null), new Run("Lord", null), new Run("] ", null), new Run("Alex", green)),
                runs(FactionDisplayFormatter.composeName(base, null, null, Component.literal("Lord"))));
        assertEquals(List.of(new Run("Alex", green)), runs(FactionDisplayFormatter.composeName(base, null, null, null)));
    }
}
