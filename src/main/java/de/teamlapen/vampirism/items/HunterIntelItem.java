package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Hunter intel produced by the hunter table and consumed by hunter trainers.
 */
public class HunterIntelItem extends Item {

    private static final Logger LOGGER = LogManager.getLogger();

    public static @NotNull HunterIntelItem getIntelForExactlyLevel(int level) {
        return getIntelForLevel(level - 5);
    }

    public static @NotNull HunterIntelItem getIntelForLevel(int level) {
        return switch (level) {
            case 0 -> ModItems.HUNTER_INTEL_0;
            case 1 -> ModItems.HUNTER_INTEL_1;
            case 2 -> ModItems.HUNTER_INTEL_2;
            case 3 -> ModItems.HUNTER_INTEL_3;
            case 4 -> ModItems.HUNTER_INTEL_4;
            case 5 -> ModItems.HUNTER_INTEL_5;
            case 6 -> ModItems.HUNTER_INTEL_6;
            case 7 -> ModItems.HUNTER_INTEL_7;
            case 8 -> ModItems.HUNTER_INTEL_8;
            case 9 -> ModItems.HUNTER_INTEL_9;
            default -> {
                LOGGER.warn("Hunter intel of level {} does not exist, using highest intel", level);
                yield ModItems.HUNTER_INTEL_9;
            }
        };
    }

    private final int level;
    @Nullable
    private Component tooltip;
    @Nullable
    private String descriptionId;

    public HunterIntelItem(int level) {
        super(new Properties());
        this.level = level;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        if (this.tooltip == null) {
            this.tooltip = Component.translatable("text.vampirism.for_up_to_level")
                    .append(Component.literal(": " + (this.level + 5)))
                    .withStyle(ChatFormatting.RED);
        }
        tooltip.add(this.tooltip);
    }

    public @NotNull Component getCustomName() {
        return Component.translatable(this.getOrCreateDescriptionId())
                .append(Component.literal(" "))
                .append(Component.translatable("text.vampirism.for_up_to_level")
                        .append(Component.literal(" " + (level + 5))));
    }

    public int getLevel() {
        return level;
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return true;
    }

    @Override
    protected @NotNull String getOrCreateDescriptionId() {
        if (this.descriptionId == null) {
            this.descriptionId = super.getOrCreateDescriptionId().replaceAll("_\\d", "");
        }
        return this.descriptionId;
    }
}
