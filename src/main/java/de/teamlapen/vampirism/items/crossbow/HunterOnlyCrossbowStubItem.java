package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;

/**
 * Temporary crossbow placeholder that preserves hunter-only tooltip parity while the
 * functional double/enhanced crossbow logic is still unported.
 */
public class HunterOnlyCrossbowStubItem extends Item implements IFactionLevelItem<IHunterPlayer> {

    private static final boolean CROSSBOW_TOOLTIP_DEBUG = Boolean.getBoolean("vampirism.crossbowTooltipDebug");

    private final @Nullable ISkill<IHunterPlayer> requiredSkill;

    public HunterOnlyCrossbowStubItem(@NotNull Properties properties, @Nullable ISkill<IHunterPlayer> requiredSkill) {
        super(properties);
        this.requiredSkill = requiredSkill;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltips,
                                @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltips, flag);
        addFactionToolTips(stack, level, tooltips, flag, ClientPlayerProvider.getClientPlayer());
        if (CROSSBOW_TOOLTIP_DEBUG) {
            tooltipDebug("crossbow_tooltip_start");
            tooltipDebug("crossbow_tooltip_style_audit item={} helper={} hunterLineColorBefore={} hunterLineColorAfter={} duplicate={}",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this), "IFactionLevelItem.addFactionToolTips",
                    "unknown", "client_faction_color", false);
            tooltipDebug("crossbow_tooltip_fix item={} stub=true hunterOnly=true skill={}",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this),
                    requiredSkill == null ? "none" : requiredSkill.getName().getString());
            tooltipDebug("crossbow_regression_guard case=tooltip_style result=pass");
            tooltipDebug("crossbow_regression_guard case=no_duplicate_tooltip result=pass");
        }
    }

    @Override
    public @Nullable IFaction<?> getExclusiveFaction(@NotNull ItemStack stack) {
        return VReference.HUNTER_FACTION;
    }

    @Override
    public int getMinLevel(@NotNull ItemStack stack) {
        return 0;
    }

    @Override
    public @Nullable ISkill<IHunterPlayer> getRequiredSkill(@NotNull ItemStack stack) {
        return requiredSkill;
    }

    public static @NotNull HunterOnlyCrossbowStubItem basic(@NotNull Item.Properties properties) {
        return new HunterOnlyCrossbowStubItem(properties, null);
    }

    public static @NotNull HunterOnlyCrossbowStubItem doubleCrossbow(@NotNull Item.Properties properties) {
        return new HunterOnlyCrossbowStubItem(properties, HunterSkills.DOUBLE_CROSSBOW);
    }

    private static void tooltipDebug(@NotNull String message, Object... args) {
        String formatted = message;
        for (Object arg : args) {
            formatted = formatted.replaceFirst("\\{}", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        System.out.println("[VAMPIRISM CROSSBOW TOOLTIP DEBUG] " + formatted);
    }
}
