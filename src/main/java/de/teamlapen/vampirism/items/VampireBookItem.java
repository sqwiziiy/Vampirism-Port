package de.teamlapen.vampirism.items;

import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.network.ClientboundOpenVampireBookPacket;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.WritableBookItem;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class VampireBookItem extends Item implements ModDisplayItemGenerator.CreativeTabItemProvider {

    public static boolean validBookTagContents(@NotNull CompoundTag tag) {
        if (!WritableBookItem.makeSureTagIsValid(tag) || !tag.contains("title")) {
            return false;
        }
        String title = tag.getString("title");
        return title.length() <= 32 && tag.contains("author");
    }

    public VampireBookItem() {
        super(new Properties().rarity(Rarity.UNCOMMON).stacksTo(1));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        if (stack.hasTag()) {
            CompoundTag tag = stack.getTag();
            String author = tag.getString("author");
            if (!StringUtil.isNullOrEmpty(author)) {
                tooltip.add(Component.translatable("book.byAuthor", author).withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.literal("Vampirism knowledge").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        if (stack.hasTag()) {
            CompoundTag tag = stack.getTag();
            String title = tag.getString("title");
            if (!StringUtil.isNullOrEmpty(title)) {
                return Component.literal(title);
            }
        }
        return super.getName(stack);
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return true;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                            @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            String id = stack.hasTag() ? stack.getTag().getString("id") : VampireBookManager.OLD_ID;
            VampirismModFabric.dispatcher.sendTo(new ClientboundOpenVampireBookPacket(id), serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static @NotNull CompoundTag createTagFromContext(@NotNull VampireBookManager.BookContext context) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", context.id());
        tag.putString("author", context.book().author());
        tag.putString("title", context.book().title());
        return tag;
    }

    @Override
    public void generateCreativeTab(CreativeModeTab.@NotNull ItemDisplayParameters parameters,
                                    CreativeModeTab.Output output) {
        List<ItemStack> books = VampireBookManager.getInstance().getAllBookItems();
        if (!books.isEmpty()) {
            output.accept(books.get(0), CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
        }
        books.forEach(stack -> output.accept(stack, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY));
    }
}
