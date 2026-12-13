package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.hunter.IBasicHunter;
import de.teamlapen.vampirism.api.entity.vampire.IBasicVampire;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.HunterMinionEntity;
import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.VampireMinionEntity;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.network.ServerboundSelectMinionTaskPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

public final class MinionTestCommand extends BasicCommand {
    private static final DynamicCommandExceptionType FAIL = new DynamicCommandExceptionType(
            message -> Component.literal("Failed: " + message));

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("minion")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL_CHEAT));
        root.then(Commands.literal("spawnNew").then(vampireSpawnTree()).then(hunterSpawnTree()));
        root.then(Commands.literal("recall")
                .executes(context -> recall(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(context -> recall(context.getSource(), EntityArgument.getPlayer(context, "target")))));
        root.then(Commands.literal("respawnAll")
                .executes(context -> respawn(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(context -> respawn(context.getSource(), EntityArgument.getPlayer(context, "target")))));
        root.then(Commands.literal("purge")
                .executes(context -> purge(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(context -> purge(context.getSource(), EntityArgument.getPlayer(context, "target")))));
        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> vampireSpawnTree() {
        var lordSkin = Commands.argument("use_lord_skin", BoolArgumentType.bool())
                .executes(context -> spawnVampire(context.getSource(), StringArgumentType.getString(context, "name"),
                        IntegerArgumentType.getInteger(context, "type"), BoolArgumentType.getBool(context, "use_lord_skin")));
        var type = Commands.argument("type", IntegerArgumentType.integer(-1, IBasicVampire.TYPES))
                .executes(context -> spawnVampire(context.getSource(), StringArgumentType.getString(context, "name"),
                        IntegerArgumentType.getInteger(context, "type"), false))
                .then(lordSkin);
        var name = Commands.argument("name", StringArgumentType.string())
                .executes(context -> spawnVampire(context.getSource(), StringArgumentType.getString(context, "name"), -1, false))
                .then(type);
        return Commands.literal("vampire")
                .executes(context -> spawnVampire(context.getSource(), "Minion", -1, false))
                .then(name);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> hunterSpawnTree() {
        var lordSkin = Commands.argument("use_lord_skin", BoolArgumentType.bool())
                .executes(context -> spawnHunter(context.getSource(), StringArgumentType.getString(context, "name"),
                        IntegerArgumentType.getInteger(context, "type"), IntegerArgumentType.getInteger(context, "hat"),
                        BoolArgumentType.getBool(context, "use_lord_skin")));
        var hat = Commands.argument("hat", IntegerArgumentType.integer(-1, 3))
                .executes(context -> spawnHunter(context.getSource(), StringArgumentType.getString(context, "name"),
                        IntegerArgumentType.getInteger(context, "type"), IntegerArgumentType.getInteger(context, "hat"), false))
                .then(lordSkin);
        var type = Commands.argument("type", IntegerArgumentType.integer(-1, IBasicHunter.TYPES))
                .executes(context -> spawnHunter(context.getSource(), StringArgumentType.getString(context, "name"),
                        IntegerArgumentType.getInteger(context, "type"), 0, false))
                .then(hat);
        var name = Commands.argument("name", StringArgumentType.string())
                .executes(context -> spawnHunter(context.getSource(), StringArgumentType.getString(context, "name"), -1, 0, false))
                .then(type);
        return Commands.literal("hunter")
                .executes(context -> spawnHunter(context.getSource(), "Minion", -1, 0, false))
                .then(name);
    }

    private static int spawnVampire(@NotNull CommandSourceStack source, String name, int type, boolean useLordSkin)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerMinionStorage storage = validateSpawn(player, VReference.VAMPIRE_FACTION);
        boolean increasedStats = VampirismComponentKeys.VAMPIRE_PLAYER.maybeGet(player)
                .map(component -> component.getSkillHandler().isSkillEnabled(VampireSkills.MINION_STATS_INCREASE))
                .orElse(false);
        VampireMinionEntity minion = ModEntities.VAMPIRE_MINION.create(player.serverLevel());
        if (minion == null) {
            throw FAIL.create("Failed to create minion entity");
        }
        minion.setOwnerUUID(player.getUUID());
        minion.applyMinionAppearance(name, type, useLordSkin ? 1 : 0, -1, "test_command_spawn");
        minion.setIncreasedStats(increasedStats);
        minion.updateMinionAttributes(true);
        minion.setCommandState(MinionCommandState.STAY, "test_command_spawn", false);
        return addMinion(player, storage, VReference.VAMPIRE_FACTION, minion);
    }

    private static int spawnHunter(@NotNull CommandSourceStack source, String name, int type, int hat, boolean useLordSkin)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PlayerMinionStorage storage = validateSpawn(player, VReference.HUNTER_FACTION);
        boolean increasedStats = VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(component -> component.getSkillHandler().isSkillEnabled(HunterSkills.MINION_STATS_INCREASE))
                .orElse(false);
        HunterMinionEntity minion = ModEntities.HUNTER_MINION.create(player.serverLevel());
        if (minion == null) {
            throw FAIL.create("Failed to create minion entity");
        }
        minion.setOwnerUUID(player.getUUID());
        minion.applyMinionAppearance(name, type, useLordSkin ? 1 : 0, hat, "test_command_spawn");
        minion.setIncreasedStats(increasedStats);
        minion.updateMinionAttributes(true);
        minion.setCommandState(MinionCommandState.STAY, "test_command_spawn", false);
        return addMinion(player, storage, VReference.HUNTER_FACTION, minion);
    }

    private static PlayerMinionStorage validateSpawn(ServerPlayer player, IPlayableFaction<?> faction)
            throws CommandSyntaxException {
        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
        if (handler == null || handler.getMaxMinions() <= 0) {
            throw FAIL.create("Can't have minions");
        }
        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            throw FAIL.create("Failed to get new minion slot");
        }
        if (storage.getMinions().size() >= handler.getMaxMinions()) {
            throw FAIL.create("No free slot");
        }
        if (handler.getCurrentFaction() != faction) {
            throw FAIL.create("Wrong faction");
        }
        return storage;
    }

    private static int addMinion(ServerPlayer player, PlayerMinionStorage storage,
                                 IPlayableFaction<?> faction, Entity entity)
            throws CommandSyntaxException {
        entity.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        if (!player.serverLevel().addFreshEntity(entity)) {
            throw FAIL.create("Failed to spawn minion entity");
        }
        if (!storage.addMinion(faction.getID(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                entity.getUUID(), 0, MinionCommandState.STAY, "test_command_spawn")) {
            entity.discard();
            throw FAIL.create("Failed to get new minion slot");
        }
        return 0;
    }

    private static int recall(@NotNull CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        requireMinionCapacity(player);
        ServerboundSelectMinionTaskPacket.recallAllLoadedMinionsForCommand(player);
        return 0;
    }

    private static int respawn(@NotNull CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        requireMinionCapacity(player);
        ServerboundSelectMinionTaskPacket.respawnDeadReadyMinionsForCommand(player);
        return 0;
    }

    private static int purge(@NotNull CommandSourceStack source, ServerPlayer player) {
        PlayerMinionStorage.getOpt(player).ifPresent(storage -> storage.clearMinions("test_command_purge"));
        player.displayClientMessage(Component.literal("Reload world"), false);
        return 0;
    }

    private static void requireMinionCapacity(ServerPlayer player) throws CommandSyntaxException {
        if (FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getMaxMinions).orElse(0) <= 0) {
            throw FAIL.create("Can't have minions");
        }
    }

    private MinionTestCommand() {
    }
}
