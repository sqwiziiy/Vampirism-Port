package de.teamlapen.vampirism.util;

import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class ClientPlayerProvider {
    private static Supplier<@Nullable Player> clientPlayer = () -> null;

    private ClientPlayerProvider() {
    }

    public static void setClientPlayerSupplier(Supplier<@Nullable Player> supplier) {
        clientPlayer = supplier;
    }

    public static @Nullable Player getClientPlayer() {
        return clientPlayer.get();
    }
}
