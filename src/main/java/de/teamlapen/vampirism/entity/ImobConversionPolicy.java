package de.teamlapen.vampirism.entity;

import com.mojang.authlib.GameProfile;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/** Server-only resolution of the Forge IMob mode, with no client-class dependency. */
final class ImobConversionPolicy {
    private ImobConversionPolicy() {
    }

    static Optional<Boolean> resolve(@NotNull MinecraftServer server, @NotNull IFaction<?> mobFaction,
                                     @NotNull VampirismConfig.Server.IMobOptions mode) {
        if (server.isDedicatedServer() || mode != VampirismConfig.Server.IMobOptions.SMART) {
            return desiredEnemyState(server.isDedicatedServer(), mode, false, false, false,
                    mobFaction.isHostileTowardsNeutral());
        }

        GameProfile hostProfile = server.getSingleplayerProfile();
        if (hostProfile == null || hostProfile.getId() == null || !server.isSingleplayerOwner(hostProfile)) {
            return Optional.empty();
        }
        ServerPlayer host = server.getPlayerList().getPlayer(hostProfile.getId());
        if (host == null || !host.isAlive()) {
            return Optional.empty();
        }
        return FactionPlayerHandler.getOpt(host)
                .map(handler -> {
                    IFaction<?> hostFaction = handler.getCurrentFaction();
                    boolean hostNeutral = hostFaction == null;
                    boolean sameFaction = hostFaction != null && hostFaction.getID().equals(mobFaction.getID());
                    return desiredEnemyState(false, mode, true, hostNeutral, sameFaction,
                            mobFaction.isHostileTowardsNeutral());
                })
                .orElseGet(Optional::empty);
    }

    /** Pure decision core shared with focused tests; hostNeutral is only meaningful when hostAvailable. */
    static Optional<Boolean> desiredEnemyState(boolean dedicated, @NotNull VampirismConfig.Server.IMobOptions mode,
                                              boolean hostAvailable, boolean hostNeutral, boolean sameFaction,
                                              boolean mobHostileTowardsNeutral) {
        return switch (mode) {
            case ALWAYS_IMOB -> Optional.of(true);
            case NEVER_IMOB -> Optional.of(false);
            case SMART -> {
                if (dedicated) {
                    yield Optional.of(false);
                }
                if (!hostAvailable) {
                    yield Optional.empty();
                }
                yield Optional.of(hostNeutral ? mobHostileTowardsNeutral : !sameFaction);
            }
        };
    }
}
