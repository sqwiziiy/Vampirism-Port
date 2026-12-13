package de.teamlapen.vampirism.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.command.arguments.FactionArgument;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class MinionDebugCommand extends BasicCommand {
    private static final long REMOVE_CONFIRMATION_TICKS = 200L;
    private static final Map<MinecraftServer, Map<UUID, PendingMinionRemoval>> PENDING_REMOVALS = new WeakHashMap<>();

    private MinionDebugCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("minion")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_CHEAT))
                .then(Commands.literal("list")
                        .executes(ctx -> list(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> list(ctx, EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("max")
                        .executes(ctx -> max(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> max(ctx, EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("sync")
                        .executes(ctx -> sync(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> sync(ctx, EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clear(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> clear(ctx, EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("remove")
                        .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_ADMIN))
                        .then(Commands.argument("entity_uuid", UuidArgument.uuid())
                                .executes(ctx -> requestRemoval(ctx, UuidArgument.getUuid(ctx, "entity_uuid")))
                                .then(Commands.literal("confirm")
                                        .executes(ctx -> confirmRemoval(ctx, UuidArgument.getUuid(ctx, "entity_uuid"))))))
                .then(Commands.literal("setstate")
                        .then(Commands.argument("player", EntityArgument.players())
                                .then(Commands.argument("entity_uuid", StringArgumentType.word())
                                        .then(Commands.argument("state", StringArgumentType.word())
                                                .executes(ctx -> setState(
                                                        ctx,
                                                        EntityArgument.getPlayers(ctx, "player"),
                                                        parseUuid(StringArgumentType.getString(ctx, "entity_uuid")),
                                                        MinionCommandState.byName(StringArgumentType.getString(ctx, "state"))))))))
                .then(Commands.literal("addtest")
                        .then(Commands.argument("faction", FactionArgument.playableFactions())
                                .then(Commands.argument("entity_type", ResourceLocationArgument.id())
                                        .executes(ctx -> addTest(
                                                ctx,
                                                FactionArgument.getPlayableFaction(ctx, "faction"),
                                                ResourceLocationArgument.getId(ctx, "entity_type"),
                                                List.of(ctx.getSource().getPlayerOrException())))
                                        .then(Commands.argument("player", EntityArgument.players())
                                                .executes(ctx -> addTest(
                                                        ctx,
                                                        FactionArgument.getPlayableFaction(ctx, "faction"),
                                                        ResourceLocationArgument.getId(ctx, "entity_type"),
                                                        EntityArgument.getPlayers(ctx, "player")))))));
    }

    private static int list(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            List<PlayerMinionStorage.MinionEntry> entries = storage.getMinions();
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.vampirism.minion.list.header",
                    player.getName(),
                    entries.size(),
                    storage.getMaxMinions()), false);
            for (PlayerMinionStorage.MinionEntry entry : entries) {
                Component state = switch (entry.lifecycle()) {
                    case ACTIVE -> Component.translatable(entry.commandState().translationKey());
                    case COLLECTING -> Component.translatable(
                            "text.vampirism.minion.command.collecting_task",
                            entry.activeTaskId() == null
                                    ? Component.translatable("text.vampirism.minion.command.collecting_label")
                                    : Component.translatable("minion_task." + entry.activeTaskId().getNamespace() + "." + entry.activeTaskId().getPath()),
                            Math.max(0, entry.taskCooldown() / 20));
                    case RECOVERING -> Component.translatable("text.vampirism.minion.command.recovering", Math.max(1, entry.recoveryTicks() / 20));
                    case DEAD_READY -> Component.translatable("text.vampirism.minion.command.dead_ready");
                };
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "command.vampirism.minion.list.entry",
                        entry.minionId().toString(),
                        entry.entityType().toString(),
                        entry.entityUuid() == null ? "-" : entry.entityUuid().toString(),
                        entry.faction().toString(),
                        entry.minionLevel(),
                        state), false);
            }
        }
        return 1;
    }

    private static int max(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.vampirism.minion.max",
                    player.getName(),
                    storage.getMaxMinions(),
                    storage.getMinions().size()), false);
        }
        return 1;
    }

    private static int sync(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            storage.syncMinions();
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.vampirism.minion.sync",
                    player.getName()), false);
        }
        return 1;
    }

    private static int clear(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            int before = storage.getMinions().size();
            storage.clearMinions("command_clear");
            int removed = before - storage.getMinions().size();
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.vampirism.minion.clear",
                    player.getName(),
                    removed), true);
        }
        return 1;
    }

    private static int addTest(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull IPlayableFaction<?> faction, @NotNull ResourceLocation entityType, @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            boolean added = storage.addMinion(faction.getID(), entityType, null, 0, MinionCommandState.STAY, "command_addtest");
            if (added) {
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "command.vampirism.minion.addtest.success",
                        player.getName(),
                        faction.getID().toString(),
                        entityType.toString()), true);
            } else {
                ctx.getSource().sendFailure(Component.translatable(
                        "command.vampirism.minion.addtest.failed",
                        player.getName(),
                        faction.getID().toString(),
                        entityType.toString()));
            }
        }
        return 1;
    }

    private static int setState(@NotNull CommandContext<CommandSourceStack> ctx,
                                @NotNull Collection<ServerPlayer> players,
                                @NotNull UUID entityUuid,
                                @NotNull MinionCommandState state) {
        for (ServerPlayer player : players) {
            PlayerMinionStorage storage = PlayerMinionStorage.getOrCreate(player);
            boolean updated = false;
            Entity entity = findLoadedEntity(player, entityUuid);
            if (entity instanceof VampireMinionEntity vampireMinion && vampireMinion.isOwnedBy(player)) {
                vampireMinion.setCommandState(state, "command_setstate");
                updated = true;
            } else if (entity instanceof HunterMinionEntity hunterMinion && hunterMinion.isOwnedBy(player)) {
                hunterMinion.setCommandState(state, "command_setstate");
                updated = true;
            }
            if (updated) {
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "command.vampirism.minion.setstate.success",
                        player.getName(),
                        entityUuid.toString(),
                        Component.translatable(state.translationKey())), true);
                storage.syncMinions();
            } else {
                ctx.getSource().sendFailure(Component.translatable(
                        "command.vampirism.minion.setstate.failed",
                        player.getName(),
                        entityUuid.toString(),
                        Component.translatable(state.translationKey())));
            }
        }
        return 1;
    }

    private static int requestRemoval(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull UUID entityUuid)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(owner).orElse(null);
        if (storage == null) {
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.not_owned", entityUuid));
            return 0;
        }
        List<PlayerMinionStorage.MinionEntry> matches = storage.getMinions().stream()
                .filter(entry -> owner.getUUID().equals(entry.owner()) && entityUuid.equals(entry.entityUuid()))
                .toList();
        if (matches.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.not_owned", entityUuid));
            return 0;
        }
        if (matches.size() != 1) {
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.ambiguous", entityUuid));
            return 0;
        }

        MinecraftServer server = owner.getServer();
        long now = server.overworld().getGameTime();
        Map<UUID, PendingMinionRemoval> pending = PENDING_REMOVALS.computeIfAbsent(server, ignored -> new HashMap<>());
        pending.values().removeIf(value -> value.expiresAt() < now);
        PlayerMinionStorage.MinionEntry entry = matches.get(0);
        pending.put(owner.getUUID(), new PendingMinionRemoval(entry.minionId(), entityUuid, now + REMOVE_CONFIRMATION_TICKS));

        String displayName = entry.canonicalNameState() == PlayerMinionStorage.MinionNameState.ASSIGNED
                ? entry.canonicalName()
                : entry.entityType().toString();
        String confirmCommand = "/vampirism minion remove " + entityUuid + " confirm";
        Component message = Component.translatable("command.vampirism.minion.remove.requested", displayName, entityUuid)
                .append(" ")
                .append(Component.translatable("command.vampirism.minion.remove.confirm_button")
                        .withStyle(style -> style.withColor(ChatFormatting.RED)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, confirmCommand))));
        ctx.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int confirmRemoval(@NotNull CommandContext<CommandSourceStack> ctx, @NotNull UUID entityUuid)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        MinecraftServer server = owner.getServer();
        Map<UUID, PendingMinionRemoval> pending = PENDING_REMOVALS.get(server);
        PendingMinionRemoval request = pending == null ? null : pending.get(owner.getUUID());
        if (request == null || !request.entityUuid().equals(entityUuid)) {
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.no_confirmation", entityUuid));
            return 0;
        }
        long now = server.overworld().getGameTime();
        if (now > request.expiresAt()) {
            pending.remove(owner.getUUID());
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.expired", entityUuid));
            return 0;
        }

        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(owner).orElse(null);
        List<PlayerMinionStorage.MinionEntry> matches = storage == null ? List.of() : storage.getMinions().stream()
                .filter(entry -> owner.getUUID().equals(entry.owner()) && entityUuid.equals(entry.entityUuid())
                        && request.minionId().equals(entry.minionId()))
                .toList();
        if (matches.size() != 1) {
            pending.remove(owner.getUUID());
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.changed", entityUuid));
            return 0;
        }

        int removed = storage.removeMinionByEntityUuid(entityUuid, "command_admin_remove");
        pending.remove(owner.getUUID());
        if (pending.isEmpty()) {
            PENDING_REMOVALS.remove(server);
        }
        if (removed != 1) {
            ctx.getSource().sendFailure(Component.translatable("command.vampirism.minion.remove.changed", entityUuid));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.minion.remove.success", entityUuid), true);
        return 1;
    }

    private record PendingMinionRemoval(UUID minionId, UUID entityUuid, long expiresAt) {
    }

    private static Entity findLoadedEntity(@NotNull ServerPlayer player, @NotNull UUID entityUuid) {
        for (net.minecraft.server.level.ServerLevel level : player.server.getAllLevels()) {
            Entity entity = level.getEntity(entityUuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static @NotNull UUID parseUuid(@NotNull String value) {
        return UUID.fromString(value);
    }
}
