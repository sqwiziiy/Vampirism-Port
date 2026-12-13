package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.entity.CaptureEntityEntry;
import de.teamlapen.vampirism.api.entity.factions.IFactionVillageBuilder;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.vampire.VampireBaseEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatterns;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class VampireVillage {

    private VampireVillage() {
    }

    public static @NotNull ItemStack createBanner() {
        ItemStack itemStack = new ItemStack(Items.BLACK_BANNER);
        CompoundTag tag = itemStack.getOrCreateTagElement("BlockEntityTag");
        ListTag patterns = new BannerPattern.Builder()
                .addPattern(BannerPatterns.TRIANGLES_BOTTOM, DyeColor.RED)
                .addPattern(BannerPatterns.TRIANGLES_TOP, DyeColor.RED)
                .addPattern(BannerPatterns.BORDER, DyeColor.PURPLE)
                .addPattern(BannerPatterns.RHOMBUS_MIDDLE, DyeColor.RED)
                .addPattern(BannerPatterns.STRAIGHT_CROSS, DyeColor.RED)
                .addPattern(BannerPatterns.CIRCLE_MIDDLE, DyeColor.PURPLE)
                .toListTag();
        tag.put("Patterns", patterns);
        itemStack.hideTooltipPart(ItemStack.TooltipPart.ADDITIONAL);
        itemStack.setHoverName(Component.translatable("block.minecraft.ominous_banner").withStyle(ChatFormatting.GOLD));
        return itemStack;
    }

    public static void vampireVillage(@NotNull IFactionVillageBuilder builder) {
        builder.badOmenEffect(() -> ModEffects.BAD_OMEN_VAMPIRE == null ? null : ModEffects.BAD_OMEN_VAMPIRE.get())
                .captureEntities(List.of(
                        new CaptureEntityEntry<>(() -> ModEntities.VAMPIRE, 10),
                        new CaptureEntityEntry<>(() -> ModEntities.ADVANCED_VAMPIRE, 2)))
                .factionVillagerProfession(() -> VillagerProfession.NONE)
                .guardSuperClass(VampireBaseEntity.class)
                .taskMaster(() -> ModEntities.TASK_MASTER_VAMPIRE)
                .banner(VampireVillage::createBanner)
                .totem(() -> ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE, () -> ModBlocks.TOTEM_TOP_VAMPIRISM_VAMPIRE_CRAFTED);
    }
}
