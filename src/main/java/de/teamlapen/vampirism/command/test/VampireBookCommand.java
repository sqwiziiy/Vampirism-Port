package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.VampireBookItem;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Forge-compatible developer helper that gives the executing player a random non-unique book. */
public final class VampireBookCommand {

    private VampireBookCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("vampireBook")
                .requires(source -> source.hasPermission(2))
                .executes(context -> give(context.getSource().getPlayerOrException()));
    }

    private static int give(ServerPlayer player) {
        ItemStack book = new ItemStack(ModItems.VAMPIRE_BOOK);
        book.setTag(VampireBookItem.createTagFromContext(
                VampireBookManager.getInstance().getRandomBook(player.getRandom())));
        player.getInventory().add(book);
        return 0;
    }
}
