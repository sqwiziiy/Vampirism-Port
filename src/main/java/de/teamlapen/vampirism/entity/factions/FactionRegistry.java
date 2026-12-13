package de.teamlapen.vampirism.entity.factions;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.*;
import de.teamlapen.vampirism.api.entity.minion.IMinionData;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import dev.onyxstudios.cca.api.v3.component.ComponentKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fabric implementation of IFactionRegistry.
 * Replaces the Forge FactionRegistry (MinecraftForge capability/IMC system).
 * Uses CCA ComponentKey instead of Forge Capability for player faction data.
 */
public class FactionRegistry implements IFactionRegistry {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean TARGET_DEBUG = Boolean.getBoolean("vampirism.targetDebug");

    private final List<IFaction<?>> factions = new ArrayList<>();
    private IFaction<?>[] factionsArray;
    private IPlayableFaction<?>[] playableFactions;

    /**
     * Called by PlayableFaction.Builder.register() when a faction is built.
     */
    @ApiStatus.Internal
    void addFaction(IFaction<?> faction) {
        factions.add(faction);
        factionsArray = null;   // invalidate cache
        playableFactions = null;
    }

    // ── IFactionRegistry ─────────────────────────────────────────────────────

    @Override
    public @Nullable IFaction<?> getFaction(Entity entity) {
        if (entity instanceof IFactionEntity fe) {
            return fe.getFaction();
        }
        if (entity instanceof Player player) {
            return VampirismAPI.getFactionPlayerHandler(player)
                    .map(IFactionPlayerHandler::getCurrentFaction)
                    .orElse(null);
        }
        return null;
    }

    @Override
    public @Nullable IFaction<?> getFactionByID(ResourceLocation id) {
        for (IFaction<?> f : factions) {
            if (f.getID().equals(id)) return f;
        }
        return null;
    }

    @Override
    public IFaction<?>[] getFactions() {
        if (factionsArray == null) {
            factionsArray = factions.toArray(new IFaction[0]);
        }
        return factionsArray;
    }

    @Override
    public IPlayableFaction<?>[] getPlayableFactions() {
        if (playableFactions == null) {
            playableFactions = factions.stream()
                    .filter(f -> f instanceof IPlayableFaction)
                    .map(f -> (IPlayableFaction<?>) f)
                    .toArray(IPlayableFaction[]::new);
        }
        return playableFactions;
    }

    @Override
    public Predicate<LivingEntity> getPredicate(@NotNull IFaction<?> thisFaction, boolean ignoreDisguise) {
        return getPredicate(thisFaction, true, true, true, ignoreDisguise, null);
    }

    @Override
    public Predicate<LivingEntity> getPredicate(@NotNull IFaction<?> thisFaction, boolean player, boolean mob,
                                                boolean neutralPlayer, boolean ignoreDisguise,
                                                @Nullable IFaction<?> otherFaction) {
        return new FactionPredicate(thisFaction, player, mob, neutralPlayer, ignoreDisguise, otherFaction);
    }

    @Override
    public @NotNull <T extends IFactionEntity> IFactionBuilder<T> createFaction(ResourceLocation id, Class<T> entityInterface) {
        // Non-playable faction builder — minimal for Phase 5C (non-player faction entities are Phase 6)
        throw new UnsupportedOperationException("createFaction() for non-playable factions not yet implemented (Phase 6+)");
    }

    @Override
    public @NotNull <T extends IFactionPlayer<T> & dev.onyxstudios.cca.api.v3.component.Component>
    IPlayableFactionBuilder<T> createPlayableFaction(ResourceLocation id, Class<T> entityInterface,
                                                      Supplier<ComponentKey<T>> playerCapabilitySupplier) {
        return new PlayableFaction.Builder<>(id, entityInterface, playerCapabilitySupplier, this);
    }

    @Override
    public @Nullable Supplier<? extends IMinionData> getMinion(ResourceLocation minionId) {
        return null; // Phase 6+: minion data registry
    }

    // ── FactionPredicate ──────────────────────────────────────────────────────

    /**
     * Selects entities that are hostile to {@code thisFaction}.
     * Ported from Forge FactionPredicate; does not use the bitmask cache since Java's
     * lambda/predicate allocation overhead is negligible at mob-AI scale.
     */
    private static class FactionPredicate implements Predicate<LivingEntity> {

        private final IFaction<?> thisFaction;
        private final boolean includePlayer;
        private final boolean includeMob;
        private final boolean includeNeutralPlayer;
        private final boolean ignoreDisguise;
        private final @Nullable IFaction<?> otherFaction;

        FactionPredicate(IFaction<?> thisFaction, boolean includePlayer, boolean includeMob,
                         boolean includeNeutralPlayer, boolean ignoreDisguise, @Nullable IFaction<?> otherFaction) {
            this.thisFaction = thisFaction;
            this.includePlayer = includePlayer;
            this.includeMob = includeMob;
            this.includeNeutralPlayer = includeNeutralPlayer;
            this.ignoreDisguise = ignoreDisguise;
            this.otherFaction = otherFaction;
        }

        @Override
        public boolean test(LivingEntity entity) {
            boolean result;
            String reason;
            if (entity instanceof Player player) {
                if (!includePlayer || !player.isAlive()) {
                    logDecision(entity, null, false, !includePlayer ? "players_disabled" : "player_dead");
                    return false;
                }

                IFaction<?> pFaction = VampirismAPI.getFactionPlayerHandler(player)
                        .flatMap(IFactionPlayerHandler::getCurrentFactionPlayer)
                        .map(factionPlayer -> ignoreDisguise ? factionPlayer.getFaction() : factionPlayer.getDisguisedAs())
                        .orElse(null);
                if (pFaction == thisFaction) {
                    logDecision(entity, pFaction, false, "same_faction");
                    return false;
                }
                if (pFaction == null) {
                    result = thisFaction.isHostileTowardsNeutral() && includeNeutralPlayer && otherFaction == null;
                    reason = result ? "neutral_player" : "neutral_player_disabled";
                    logDecision(entity, null, result, reason);
                    return result;
                }
                result = otherFaction == null || pFaction == otherFaction;
                reason = result ? "enemy_faction" : "wrong_other_faction";
                logDecision(entity, pFaction, result, reason);
                return result;
            }
            // non-player entity
            if (!includeMob) {
                logDecision(entity, null, false, "mobs_disabled");
                return false;
            }
            if (entity instanceof IFactionEntity fe) {
                IFaction<?> eFaction = fe.getFaction();
                if (eFaction == thisFaction) {
                    logDecision(entity, eFaction, false, "same_faction");
                    return false;
                }
                result = otherFaction == null || eFaction == otherFaction;
                reason = result ? "enemy_faction" : "wrong_other_faction";
                logDecision(entity, eFaction, result, reason);
                return result;
            }
            logDecision(entity, null, false, "not_faction_entity");
            return false;
        }

        private void logDecision(@NotNull LivingEntity entity, @Nullable IFaction<?> targetFaction, boolean result, @NotNull String reason) {
            if (TARGET_DEBUG) {
                LOGGER.info("[VAMPIRISM TARGET DEBUG] faction_target_decision attacker=faction:{} target={} result={} reason={} targetFaction={}",
                        thisFaction.getID(),
                        entity.getClass().getSimpleName(),
                        result ? "attack" : "ignore",
                        reason,
                        targetFaction == null ? "null" : targetFaction.getID());
            }
        }
    }
}
