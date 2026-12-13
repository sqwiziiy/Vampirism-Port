package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Starts a normal totem capture only in a deliberately named local test world. */
public final class VillageTryCaptureCommand {

    private static final String TEST_WORLD_PREFIX = "VampirismTest-";

    private VillageTryCaptureCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("try-capture")
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(VillageTryCaptureCommand::tryCapture));
    }

    private static int tryCapture(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only the local player can start a test capture."));
            return 0;
        }
        MinecraftServer server = source.getServer();
        if (!server.isSingleplayer() || server.isPublished()
                || !server.isSingleplayerOwner(player.getGameProfile())) {
            source.sendFailure(Component.literal("This test command is restricted to the local singleplayer owner."));
            return 0;
        }
        if (player.level() != source.getLevel()) {
            source.sendFailure(Component.literal("The command source and player must be in the same level."));
            return 0;
        }
        String levelName = server.getWorldData().getLevelName();
        if (levelName == null || !levelName.startsWith(TEST_WORLD_PREFIX)) {
            source.sendFailure(Component.literal("Use this command only in a test world named "
                    + TEST_WORLD_PREFIX + "..."));
            return 0;
        }

        BlockPos pos = BlockPosArgument.getBlockPos(context, "pos");
        if (!source.getLevel().hasChunkAt(pos)) {
            source.sendFailure(Component.literal("Cannot start capture: the totem chunk is not loaded."));
            return 0;
        }
        BlockEntity blockEntity = source.getLevel().getBlockEntity(pos);
        if (!(blockEntity instanceof TotemBlockEntity totem)) {
            source.sendFailure(Component.literal("No Vampirism totem at " + pos + "."));
            return 0;
        }
        if (totem.getCapturingFaction() != null) {
            source.sendFailure(Component.literal("A capture is already active at " + pos + "."));
            return 0;
        }

        totem.initiateCapture(player);
        var attacker = totem.getCapturingFaction();
        if (attacker == null) {
            source.sendFailure(Component.literal("Normal capture admission did not start a raid at " + pos + "."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Normal raid started at " + pos + " for "
                + attacker.getID() + " (" + totem.getCapturePhaseName() + ")."), false);
        return 1;
    }
}
