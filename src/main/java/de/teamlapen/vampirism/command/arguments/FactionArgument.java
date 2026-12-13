package de.teamlapen.vampirism.command.arguments;

import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

public class FactionArgument implements ArgumentType<IFaction<?>> {

    private static final Collection<String> EXAMPLES = Arrays.asList("vampirism:vampire", "vampirism:hunter");
    private static final DynamicCommandExceptionType FACTION_NOT_FOUND = new DynamicCommandExceptionType(
            id -> Component.translatable("command.vampirism.argument.faction.notfound", id));
    private static final DynamicCommandExceptionType FACTION_NOT_PLAYABLE = new DynamicCommandExceptionType(
            id -> Component.translatable("command.vampirism.argument.faction.notplayable", id));

    public static IFaction<?> getFaction(@NotNull CommandContext<CommandSourceStack> context, String id) {
        return (IFaction<?>) context.getArgument(id, IFaction.class);
    }

    public static IPlayableFaction<?> getPlayableFaction(@NotNull CommandContext<CommandSourceStack> context, String id) {
        return (IPlayableFaction<?>) context.getArgument(id, IFaction.class);
    }

    public static @NotNull FactionArgument playableFactions() {
        return new FactionArgument(true);
    }

    public static @NotNull FactionArgument factions() {
        return new FactionArgument(false);
    }

    public final boolean onlyPlayableFactions;

    public FactionArgument(boolean onlyPlayableFactions) {
        this.onlyPlayableFactions = onlyPlayableFactions;
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }

    @Override
    public <S> @NotNull CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, @NotNull SuggestionsBuilder builder) {
        IFaction<?>[] factions = this.onlyPlayableFactions
                ? VampirismAPI.factionRegistry().getPlayableFactions()
                : VampirismAPI.factionRegistry().getFactions();
        return SharedSuggestionProvider.suggest(
                Arrays.stream(factions).map(f -> f.getID().toString()),
                builder);
    }

    @Override
    public @NotNull IFaction<?> parse(@NotNull StringReader reader) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocation.read(reader);
        IFaction<?> faction = VampirismAPI.factionRegistry().getFactionByID(id);
        if (faction == null) throw FACTION_NOT_FOUND.create(id);
        if (this.onlyPlayableFactions && !(faction instanceof IPlayableFaction<?>))
            throw FACTION_NOT_PLAYABLE.create(id);
        return faction;
    }

    public static class Info implements ArgumentTypeInfo<FactionArgument, Info.Template> {
        public static final Info INSTANCE = new Info();

        @Override
        public void serializeToNetwork(@NotNull Template template, @NotNull FriendlyByteBuf buffer) {
            buffer.writeBoolean(template.onlyPlayable);
        }

        @Override
        public @NotNull Template deserializeFromNetwork(@NotNull FriendlyByteBuf buffer) {
            return new Template(buffer.readBoolean());
        }

        @Override
        public void serializeToJson(@NotNull Template template, @NotNull JsonObject json) {
            json.addProperty("only_playable", template.onlyPlayable);
        }

        @Override
        public @NotNull Template unpack(@NotNull FactionArgument argument) {
            return new Template(argument.onlyPlayableFactions);
        }

        public final class Template implements ArgumentTypeInfo.Template<FactionArgument> {
            private final boolean onlyPlayable;

            Template(boolean onlyPlayable) {
                this.onlyPlayable = onlyPlayable;
            }

            @Override
            public @NotNull FactionArgument instantiate(@NotNull CommandBuildContext context) {
                return new FactionArgument(onlyPlayable);
            }

            @Override
            public @NotNull ArgumentTypeInfo<FactionArgument, ?> type() {
                return Info.this;
            }
        }
    }
}
