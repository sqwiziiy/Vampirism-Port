package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.items.IVampirismCrossbow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Client request to set or clear the Forge-compatible crossbow ammunition filter. */
public record ServerboundSelectAmmoTypePacket(boolean hasRestriction, @Nullable ResourceLocation ammoId)
        implements IMessage.IServerBoundMessage {

    public ServerboundSelectAmmoTypePacket {
        if (hasRestriction && ammoId == null) {
            throw new IllegalArgumentException("A restricted ammunition selection requires an item id");
        }
        if (!hasRestriction) {
            ammoId = null;
        }
    }

    static void encode(@NotNull ServerboundSelectAmmoTypePacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeBoolean(msg.hasRestriction);
        if (msg.hasRestriction) {
            buf.writeResourceLocation(msg.ammoId);
        }
    }

    static @NotNull ServerboundSelectAmmoTypePacket decode(@NotNull FriendlyByteBuf buf) {
        boolean hasRestriction = buf.readBoolean();
        return new ServerboundSelectAmmoTypePacket(hasRestriction,
                hasRestriction ? buf.readResourceLocation() : null);
    }

    static void handle(@NotNull ServerboundSelectAmmoTypePacket msg, @NotNull ServerPlayer player) {
        if (!FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.isInFaction(VReference.HUNTER_FACTION)).orElse(false)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IVampirismCrossbow crossbow) || !crossbow.canSelectAmmunition(stack)) {
            return;
        }

        Item ammo = null;
        if (msg.hasRestriction) {
            ammo = BuiltInRegistries.ITEM.getOptional(msg.ammoId)
                    .filter(IVampirismCrossbowArrow.class::isInstance)
                    .orElse(null);
            if (ammo == null) {
                return;
            }
        }
        crossbow.setAmmunition(stack, ammo);
    }
}
