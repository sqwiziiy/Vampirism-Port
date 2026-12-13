package de.teamlapen.vampirism.network;

import com.mojang.datafixers.util.Either;
import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record ServerboundToggleActionPacket(ResourceLocation actionId, @Nullable Either<Integer, BlockPos> target) implements IMessage.IServerBoundMessage {
    private static final Logger LOGGER = LogManager.getLogger(ServerboundToggleActionPacket.class);
    private static final double MAX_TARGET_DISTANCE_SQR = 64.0D * 64.0D;

    public static @NotNull ServerboundToggleActionPacket createFromRaytrace(ResourceLocation action, @Nullable HitResult traceResult) {
        if (traceResult instanceof EntityHitResult entityHit) {
            return new ServerboundToggleActionPacket(action, entityHit.getEntity().getId());
        }
        if (traceResult instanceof BlockHitResult blockHit) {
            return new ServerboundToggleActionPacket(action, blockHit.getBlockPos());
        }
        return new ServerboundToggleActionPacket(action);
    }

    public ServerboundToggleActionPacket(ResourceLocation actionId, @Nullable Integer target) {
        this(actionId, target == null ? null : Either.left(target));
    }

    public ServerboundToggleActionPacket(ResourceLocation actionId, @Nullable BlockPos target) {
        this(actionId, target == null ? null : Either.right(target));
    }

    public ServerboundToggleActionPacket(ResourceLocation actionId) {
        this(actionId, (Either<Integer, BlockPos>) null);
    }

    static void encode(@NotNull ServerboundToggleActionPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeResourceLocation(msg.actionId);
        if (msg.target != null) {
            buf.writeBoolean(true);
            msg.target.ifLeft(entityId -> {
                buf.writeBoolean(true);
                buf.writeVarInt(entityId);
            });
            msg.target.ifRight(pos -> {
                buf.writeBoolean(false);
                buf.writeBlockPos(pos);
            });
        } else {
            buf.writeBoolean(false);
        }
    }

    static @NotNull ServerboundToggleActionPacket decode(@NotNull FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        Either<Integer, BlockPos> target = null;
        if (buf.readBoolean()) {
            target = buf.readBoolean() ? Either.left(buf.readVarInt()) : Either.right(buf.readBlockPos());
        }
        return new ServerboundToggleActionPacket(id, target);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void handle(@NotNull ServerboundToggleActionPacket msg, @NotNull ServerPlayer player) {
        IAction<?> action = RegUtil.getAction(msg.actionId);
        if (action == null) {
            LOGGER.warn("Player {} tried to toggle unknown action {}", player.getGameProfile().getName(), msg.actionId);
            return;
        }

        FactionPlayerHandler.getCurrentFactionPlayer(player).ifPresent(factionPlayer -> {
            if (!action.matchesFaction(factionPlayer.getFaction())) {
                LOGGER.warn("Player {} tried to toggle action {} for another faction", player.getGameProfile().getName(), msg.actionId);
                return;
            }

            IAction.ActivationContext context = createContext(player, msg.target);
            if (context == null) {
                return;
            }

            IActionHandler actionHandler = factionPlayer.getActionHandler();
            actionHandler.setSelectedAction((IAction) action);
            IAction.PERM result = actionHandler.toggleAction((IAction) action, context);
            syncFactionPlayer(factionPlayer);
            switch (result) {
                case NOT_UNLOCKED -> player.displayClientMessage(Component.translatable("text.vampirism.action.not_unlocked"), true);
                case DISABLED -> player.displayClientMessage(Component.translatable("text.vampirism.action.deactivated_by_serveradmin"), false);
                case COOLDOWN -> player.displayClientMessage(Component.translatable("text.vampirism.action.cooldown_not_over"), true);
                case DISALLOWED -> player.displayClientMessage(Component.translatable("text.vampirism.action.disallowed"), true);
                case PERMISSION_DISALLOWED -> player.displayClientMessage(Component.translatable("text.vampirism.action.permission_disallowed"), false);
                default -> {
                }
            }
        });
    }

    private static @Nullable IAction.ActivationContext createContext(@NotNull ServerPlayer player, @Nullable Either<Integer, BlockPos> target) {
        if (target == null) {
            return new ActionHandler.ActivationContext();
        }
        return target.map(entityId -> {
            Entity entity = player.level().getEntity(entityId);
            if (entity == null || entity.distanceToSqr(player) > MAX_TARGET_DISTANCE_SQR) {
                return null;
            }
            return new ActionHandler.ActivationContext(entity);
        }, pos -> {
            if (!player.level().isLoaded(pos) || player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > MAX_TARGET_DISTANCE_SQR) {
                return null;
            }
            return new ActionHandler.ActivationContext(pos);
        });
    }

    private static void syncFactionPlayer(@NotNull IFactionPlayer<?> factionPlayer) {
        FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
    }
}
