package de.teamlapen.vampirism.entity.player;

import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Player;

/** Server-owned formatting for the opt-in chat and player-list faction presentation. */
public final class FactionDisplayFormatter {
    private FactionDisplayFormatter() { }

    public static Component formatChatName(Player player, Component vanillaName) {
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        if (handler == null || handler.getCurrentFaction() == null) return vanillaName;
        IFactionPlayer<?> factionPlayer = handler.getCurrentFactionPlayer().orElse(null);
        if (factionPlayer == null) return vanillaName;

        boolean disguised = factionPlayer.isDisguised();
        IFaction<?> actualFaction = handler.getCurrentFaction();
        IFaction<?> apparentFaction = factionPlayer.getDisguisedAs();
        VampirismConfig.Server.FactionDisplayMode colorMode = VampirismConfig.SERVER.chatFactionColorMode.get();
        VampirismConfig.Server.FactionDisplayMode factionPrefixMode = VampirismConfig.SERVER.chatFactionPrefixMode.get();
        VampirismConfig.Server.FactionDisplayMode lordMode = VampirismConfig.SERVER.chatLordPrefixMode.get();

        IFaction<?> colorFaction = selectedFaction(colorMode, actualFaction, apparentFaction, disguised,
                VampirismConfig.SERVER.factionColorInChat.get());
        boolean legacyLord = VampirismConfig.SERVER.factionColorInChat.get()
                && VampirismConfig.SERVER.lordPrefixInChat.get() && apparentFaction != null;
        boolean showLord = modeEnabled(lordMode, legacyLord, disguised)
                && handler.getLordLevel() > 0;
        IFaction<?> prefixFaction = factionPrefixMode == VampirismConfig.Server.FactionDisplayMode.LEGACY
                ? null
                : selectedFaction(factionPrefixMode, actualFaction, apparentFaction, disguised, false);

        return composeName(vanillaName, colorFaction == null ? null : colorFaction.getChatColor(),
                prefixFaction == null ? null : prefixFaction.getName(), showLord ? handler.getLordTitle() : null);
    }

    /** Returns null when no TAB customization is active, leaving vanilla/team formatting intact. */
    public static @Nullable Component formatTabName(ServerPlayer player, Component vanillaName) {
        var server = VampirismConfig.SERVER;
        if (!tabModeExplicit(server.tabFactionColorMode.get())
                && !tabModeExplicit(server.tabFactionPrefixMode.get())
                && !tabModeExplicit(server.tabLordPrefixMode.get())) {
            return null;
        }

        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        Component base = vanillaName;
        if (base == null) {
            Component profileName = player.getName();
            base = player.getTeam() == null ? profileName : player.getTeam().getFormattedName(profileName);
        }
        if (handler == null || handler.getCurrentFaction() == null) return base;
        IFactionPlayer<?> factionPlayer = handler.getCurrentFactionPlayer().orElse(null);
        if (factionPlayer == null) return base;

        boolean disguised = factionPlayer.isDisguised();
        IFaction<?> actualFaction = handler.getCurrentFaction();
        IFaction<?> apparentFaction = factionPlayer.getDisguisedAs();
        IFaction<?> colorFaction = selectedFaction(server.tabFactionColorMode.get(), actualFaction,
                apparentFaction, disguised, false);
        IFaction<?> prefixFaction = selectedFaction(server.tabFactionPrefixMode.get(), actualFaction,
                apparentFaction, disguised, false);
        boolean showLord = modeEnabled(server.tabLordPrefixMode.get(), false, disguised)
                && handler.getLordLevel() > 0;

        return composeName(base, colorFaction == null ? null : colorFaction.getChatColor(),
                prefixFaction == null ? null : prefixFaction.getName(), showLord ? handler.getLordTitle() : null);
    }

    /** Color the visible lord title and name alike, without tinting an independent faction label. */
    static Component composeName(Component base, @Nullable TextColor color, @Nullable Component factionLabel,
                                 @Nullable Component lordTitle) {
        MutableComponent name = base.copy();
        if (color != null) name.withStyle(style -> style.withColor(color));
        if (factionLabel == null && lordTitle == null) return name;

        MutableComponent result = Component.empty();
        if (lordTitle != null) {
            MutableComponent title = bracketed(lordTitle);
            if (color != null) title.withStyle(style -> style.withColor(color));
            result.append(title);
        }
        if (factionLabel != null) result.append(bracketed(factionLabel));
        return result.append(name);
    }

    private static MutableComponent bracketed(Component label) {
        return Component.literal("[").append(label.copy()).append("] ");
    }

    public static boolean modeEnabled(VampirismConfig.Server.FactionDisplayMode mode,
                                      boolean legacyEnabled, boolean disguised) {
        return switch (mode) {
            case LEGACY -> legacyEnabled;
            case ALWAYS -> true;
            case NEVER -> false;
            case HIDE_WHEN_DISGUISED -> !disguised;
        };
    }

    private static boolean tabModeExplicit(VampirismConfig.Server.FactionDisplayMode mode) {
        return mode == VampirismConfig.Server.FactionDisplayMode.ALWAYS
                || mode == VampirismConfig.Server.FactionDisplayMode.HIDE_WHEN_DISGUISED;
    }

    private static @Nullable IFaction<?> selectedFaction(VampirismConfig.Server.FactionDisplayMode mode,
                                                          IFaction<?> actualFaction,
                                                          @Nullable IFaction<?> apparentFaction,
                                                          boolean disguised,
                                                          boolean legacyEnabled) {
        return switch (mode) {
            case LEGACY -> legacyEnabled ? apparentFaction : null;
            case ALWAYS -> actualFaction;
            case NEVER -> null;
            case HIDE_WHEN_DISGUISED -> disguised ? null : actualFaction;
        };
    }
}
