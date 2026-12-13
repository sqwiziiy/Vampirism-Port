package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.inventory.HunterBasicMenu;
import de.teamlapen.vampirism.inventory.HunterTrainerMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client -> Server
 * Sent for simple one-shot input events that require no payload.
 *
 * Phase 10Z: Only FINISH_SUCK_BLOOD is handled. All other types are decoded
 * and silently ignored until their corresponding gameplay systems are ported.
 */
public record ServerboundSimpleInputPacket(Type type) implements IMessage.IServerBoundMessage {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    static void encode(@NotNull ServerboundSimpleInputPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeEnum(msg.type());
    }

    static @NotNull ServerboundSimpleInputPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundSimpleInputPacket(buf.readEnum(Type.class));
    }

    static void handle(@NotNull ServerboundSimpleInputPacket msg, @NotNull ServerPlayer player) {
        switch (msg.type()) {
            case FINISH_SUCK_BLOOD -> VampirePlayer.getOpt(player).ifPresent(v -> v.endFeeding(true));
            case TOGGLE_VAMPIRE_VISION -> VampirePlayer.getOpt(player).ifPresent(VampirePlayer::switchVision);
            case TRAINER_LEVELUP -> {
                if (player.containerMenu instanceof HunterTrainerMenu menu) {
                    menu.onLevelupClicked();
                }
            }
            case BASIC_HUNTER_LEVELUP -> {
                if (player.containerMenu instanceof HunterBasicMenu menu) {
                    menu.onLevelUpClicked();
                }
            }
            // Legacy enum ordinal retained for wire compatibility. Reversion now requires the
            // server-opened menu's container id and validated ritual context.
            case REVERT_BACK -> { }
            case VAMPIRISM_MENU -> {
                // Phase 20G: Open Vampirism Menu (Faction GUI)
                FactionPlayerHandler.getOpt(player).ifPresent(handler -> {
                    handler.getCurrentFactionPlayer().ifPresent(factionPlayer -> {
                        factionPlayer.getTaskManager().openVampirismMenu();
                    });
                });
            }
            case RESURRECT -> VampirePlayer.getOpt(player).ifPresent(VampirePlayer::tryResurrect);
            case GIVE_UP -> VampirePlayer.getOpt(player).ifPresent(VampirePlayer::giveUpDBNO);
            case RESET_SKILLS -> {
                // Phase 25H: Reset skills via GUI button (consumes Potion of Oblivion)
                FactionPlayerHandler.getOpt(player).ifPresent(handler -> {
                    handler.getCurrentFactionPlayer().ifPresent(factionPlayer -> {
                        // Check if player has Potion of Oblivion
                        if (player.getInventory().contains(new net.minecraft.world.item.ItemStack(de.teamlapen.vampirism.core.ModItems.OBLIVION_POTION))) {
                            // Consume one potion
                            player.getInventory().clearOrCountMatchingItems(
                                stack -> stack.is(de.teamlapen.vampirism.core.ModItems.OBLIVION_POTION),
                                1,
                                player.inventoryMenu.getCraftSlots()
                            );
                            
                            // Reset skills and recalculate points
                            factionPlayer.getSkillHandler().resetSkills();
                            int currentLevel = factionPlayer.getLevel();
                            int targetSkillPoints = currentLevel * 2;
                            int currentSkillPoints = factionPlayer.getSkillHandler().getMaxSkillPoints();
                            int pointsToAdd = targetSkillPoints - currentSkillPoints;
                            
                            if (pointsToAdd != 0) {
                                factionPlayer.getSkillHandler().addSkillPoints(pointsToAdd);
                            }
                        }
                    });
                });
            }
            case SHOW_MINION_CALL_SELECTION -> {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.command.deferred", Component.translatable("text.vampirism.minion.call_single")), true);
                debug("call_single_reject reason=legacy_simple_input_without_selection player={}", player.getGameProfile().getName());
            }
            // All other types deferred until their gameplay systems are ported
            default -> { /* no-op */ }
        }
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundSimpleInputPacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }

    /**
     * Must stay in the same ordinal order as Forge's ServerboundSimpleInputEvent.Type
     * for wire-format compatibility.
     */
    public enum Type {
        FINISH_SUCK_BLOOD,
        RESET_SKILLS,
        REVERT_BACK,
        TOGGLE_VAMPIRE_VISION,
        TRAINER_LEVELUP,
        BASIC_HUNTER_LEVELUP,
        SHOW_MINION_CALL_SELECTION,
        VAMPIRISM_MENU,
        RESURRECT,
        GIVE_UP
    }
}
