package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.command.arguments.FactionArgument;
import de.teamlapen.vampirism.util.TotemHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.Locale;

/** Read-only inspection of the cached state of one already-loaded village totem. */
public final class VillageInspectCommand {

    private VillageInspectCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("village")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("capture")
                        .then(Commands.argument("faction", FactionArgument.factions())
                                .executes(VillageInspectCommand::capture)))
                .then(Commands.literal("abort")
                        .executes(VillageInspectCommand::abort))
                .then(Commands.literal("inspect")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(VillageInspectCommand::inspect)))
                .then(VillageTryCaptureCommand.register());
    }

    private static int capture(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        IFaction<?> faction = FactionArgument.getFaction(context, "faction");
        source.sendSuccess(() -> TotemHelper.forceFactionCommand(faction, player), true);
        return 0;
    }

    private static int abort(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        BlockPos sourcePos = BlockPos.containing(source.getPosition());
        if (!level.hasChunkAt(sourcePos)) {
            source.sendFailure(Component.literal("Cannot abort capture: the command source chunk is not loaded."));
            return 0;
        }
        TotemHelper.getTotemNearPosForCommand(level, sourcePos, true).ifPresentOrElse(totem -> {
            if (totem.getCapturingFaction() == null) {
                source.sendFailure(Component.literal("No active village capture is nearby."));
                return;
            }
            totem.breakCapture();
            source.sendSuccess(() -> Component.translatable("text.vampirism.village.village_capture_aborted"), false);
        }, () -> source.sendFailure(Component.literal("No loaded Vampirism village totem nearby.")));
        return 0;
    }

    private static int inspect(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        BlockPos pos = BlockPosArgument.getBlockPos(context, "pos");
        if (!source.getLevel().hasChunkAt(pos)) {
            source.sendFailure(Component.literal("Cannot inspect " + pos + ": its chunk is not loaded."));
            return 0;
        }

        BlockEntity blockEntity = source.getLevel().getBlockEntity(pos);
        if (!(blockEntity instanceof TotemBlockEntity totem)) {
            source.sendFailure(Component.literal("No Vampirism totem at " + pos + "."));
            return 0;
        }

        AABB area = totem.getVillageArea();
        String areaText = String.format(Locale.ROOT, "[%.1f, %.1f, %.1f -> %.1f, %.1f, %.1f]",
                area.minX, area.minY, area.minZ, area.maxX, area.maxY, area.maxZ);
        String result = String.format(Locale.ROOT,
                "Totem %s | cachedComplete=%s cachedInsideVillage=%s disabled=%s cachedBadOmenEligible=%s owner=%s attacker=%s phase=%s captureTimer=%d/%d abortTimer=%d captureProgress=%d/80 poiSnapshot=%s poiCount=%d area=%s",
                pos,
                totem.isComplete(),
                totem.isInsideVillage(),
                totem.isDisabled(),
                totem.isEligibleBadOmenTarget(),
                factionId(totem.getControllingFaction()),
                factionId(totem.getCapturingFaction()),
                totem.getCapturePhaseName(),
                totem.getCaptureTimerTicks(),
                totem.getCaptureDurationTicks(),
                totem.getCaptureAbortTimerTicks(),
                totem.getCaptureProgress(),
                totem.hasVillagePoiSnapshot(),
                totem.getCachedVillagePoiCount(),
                areaText);
        source.sendSuccess(() -> Component.literal(result), false);
        return 1;
    }

    private static String factionId(IFaction<?> faction) {
        return faction == null ? "none" : faction.getID().toString();
    }
}
