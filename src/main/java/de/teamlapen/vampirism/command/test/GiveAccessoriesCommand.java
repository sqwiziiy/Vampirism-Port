package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.entity.factions.PlayableFaction;
import de.teamlapen.vampirism.items.RefinementItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

public final class GiveAccessoriesCommand {

    private static final DynamicCommandExceptionType SET_NOT_FOUND = new DynamicCommandExceptionType(
            id -> Component.translatable("command.vampirism.argument.refinement_set.notfound", id));
    private static final SuggestionProvider<CommandSourceStack> SET_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(VampirismRegistries.REFINEMENT_SETS.get().keySet(), builder);

    private GiveAccessoriesCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("giveAccessories")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("slot", IntegerArgumentType.integer(1, 3))
                        .then(Commands.argument("set", ResourceLocationArgument.id()).suggests(SET_SUGGESTIONS)
                                .executes(context -> give(context.getSource(),
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot"),
                                        getSet(context.getArgument("set", ResourceLocation.class))))))
                .then(Commands.literal("random")
                        .executes(context -> giveRandom(context.getSource(), context.getSource().getPlayerOrException(), 1))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(context -> giveRandom(context.getSource(),
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "amount")))))
                .then(Commands.literal("help")
                        .executes(context -> {
                            context.getSource().sendSuccess(() -> Component.translatable(
                                    "command.vampirism.test.give_accessories.help"), false);
                            return 0;
                        }));
    }

    private static IRefinementSet getSet(ResourceLocation id) throws CommandSyntaxException {
        IRefinementSet set = VampirismRegistries.REFINEMENT_SETS.get().get(id);
        if (set == null) {
            throw SET_NOT_FOUND.create(id);
        }
        return set;
    }

    private static int give(CommandSourceStack source, ServerPlayer player, int slotNumber, IRefinementSet set) {
        IFaction<?> faction = set.getFaction();
        if (!(faction instanceof PlayableFaction<?> playableFaction)) {
            source.sendFailure(Component.literal("Refinement set faction is not playable: " + faction.getID()));
            return 0;
        }

        IRefinementItem.AccessorySlotType slot = IRefinementItem.AccessorySlotType.values()[slotNumber - 1];
        IRefinementItem item = playableFaction.getRefinementItem(slot);
        ItemStack stack = new ItemStack((net.minecraft.world.item.Item) item);
        if (item.applyRefinementSet(stack, set)) {
            player.addItem(stack);
            source.sendSuccess(() -> Component.translatable(
                    "command.vampirism.test.give_accessories.success", set.getName(), slotNumber), false);
        } else {
            source.sendSuccess(() -> Component.translatable(
                    "command.vampirism.test.give_accessories.incompatible", set.getName(), slotNumber), false);
        }
        return 0;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int giveRandom(CommandSourceStack source, ServerPlayer player, int amount) {
        IFaction<?> faction = VampirismAPI.factionRegistry().getFaction(player);
        if (!(faction instanceof IPlayableFaction<?> playableFaction)) {
            return 0;
        }
        for (int i = 0; i < amount; i++) {
            ItemStack stack = RefinementItem.getRandomRefinementItem((IPlayableFaction) playableFaction);
            if (stack.isEmpty()) {
                source.sendSuccess(() -> Component.translatable(
                        "command.vampirism.test.give_accessories.no_item"), false);
                return 0;
            }
            player.addItem(stack);
        }
        return 0;
    }
}
