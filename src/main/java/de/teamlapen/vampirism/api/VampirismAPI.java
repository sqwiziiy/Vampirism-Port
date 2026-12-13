package de.teamlapen.vampirism.api;

import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.ISundamageRegistry;
import de.teamlapen.vampirism.api.entity.IVampirismEntityRegistry;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionManager;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.factions.IFactionRegistry;
import de.teamlapen.vampirism.api.entity.player.actions.IActionManager;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillManager;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampireVisionRegistry;
import de.teamlapen.vampirism.api.items.IExtendedBrewingRecipeRegistry;
import de.teamlapen.vampirism.api.settings.ISettingsProvider;
import de.teamlapen.vampirism.api.world.IVampirismWorld;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.function.Function;

/**
 * Class for core api methods.
 * Don't use before init since it is set up in pre-init.
 * TODO Phase 5: capability lookups will be wired to CCA ComponentKeys.
 */
public class VampirismAPI {

    private static boolean INIT;

    private static IFactionRegistry factionRegistry;
    private static ISundamageRegistry sundamageRegistry;
    private static IVampirismEntityRegistry entityRegistry;
    private static IVampireVisionRegistry vampireVisionRegistry;
    private static ISkillManager skillManager;
    private static IActionManager actionManager;
    private static IEntityActionManager entityActionManager;
    private static IExtendedBrewingRecipeRegistry extendedBrewingRecipeRegistry;
    private static ISettingsProvider settings;

    // TODO Phase 5: replace with CCA ComponentKey lookups
    public static Function<Player, Optional<IFactionPlayerHandler>> FACTION_HANDLER_LOOKUP = p -> Optional.empty();
    public static Function<Player, Optional<IVampirePlayer>> VAMPIRE_PLAYER_LOOKUP = p -> Optional.empty();
    public static Function<Player, Optional<IHunterPlayer>> HUNTER_PLAYER_LOOKUP = p -> Optional.empty();
    public static Function<PathfinderMob, Optional<IExtendedCreatureVampirism>> EXTENDED_CREATURE_LOOKUP = c -> Optional.empty();
    public static Function<Level, Optional<IVampirismWorld>> VAMPIRISM_WORLD_LOOKUP = l -> Optional.empty();

    public static ISkillManager skillManager() { return skillManager; }
    public static IActionManager actionManager() { return actionManager; }
    public static IEntityActionManager entityActionManager() { return entityActionManager; }
    public static IVampireVisionRegistry vampireVisionRegistry() { return vampireVisionRegistry; }
    public static IFactionRegistry factionRegistry() { return factionRegistry; }
    public static ISundamageRegistry sundamageRegistry() { return sundamageRegistry; }
    public static IVampirismEntityRegistry entityRegistry() { return entityRegistry; }
    public static IExtendedBrewingRecipeRegistry extendedBrewingRecipeRegistry() { return extendedBrewingRecipeRegistry; }
    public static ISettingsProvider settings() { return settings; }

    @ApiStatus.Internal
    public static void setUpRegistries(IFactionRegistry factionRegistryIn, ISundamageRegistry sundamageRegistryIn,
                                       IVampirismEntityRegistry entityRegistryIn, IActionManager actionManagerIn,
                                       ISkillManager skillManagerIn, IVampireVisionRegistry vampireVisionRegistryIn,
                                       IEntityActionManager entityActionManagerIn,
                                       IExtendedBrewingRecipeRegistry extendedBrewingRecipeRegistryIn,
                                       ISettingsProvider settingsIn) {
        if (INIT) throw new IllegalStateException("Vampirism API can only be setup once");
        factionRegistry = factionRegistryIn;
        sundamageRegistry = sundamageRegistryIn;
        entityRegistry = entityRegistryIn;
        actionManager = actionManagerIn;
        skillManager = skillManagerIn;
        vampireVisionRegistry = vampireVisionRegistryIn;
        entityActionManager = entityActionManagerIn;
        extendedBrewingRecipeRegistry = extendedBrewingRecipeRegistryIn;
        settings = settingsIn;
        INIT = true;
    }

    @SuppressWarnings("EmptyMethod")
    @ApiStatus.Internal
    public static void onSetupComplete() {
        settings.syncSettingsCache();
    }

    public static @NotNull Optional<IFactionPlayerHandler> getFactionPlayerHandler(@NotNull Player player) {
        return FACTION_HANDLER_LOOKUP.apply(player);
    }

    public static @NotNull Optional<IVampirePlayer> getVampirePlayer(@NotNull Player player) {
        return VAMPIRE_PLAYER_LOOKUP.apply(player);
    }

    public static @NotNull Optional<IHunterPlayer> getHunterPlayer(@NotNull Player player) {
        return HUNTER_PLAYER_LOOKUP.apply(player);
    }

    public static @NotNull Optional<IExtendedCreatureVampirism> getExtendedCreatureVampirism(@NotNull PathfinderMob creature) {
        return EXTENDED_CREATURE_LOOKUP.apply(creature);
    }

    public static @NotNull Optional<IVampirismWorld> getVampirismWorld(@NotNull Level w) {
        return VAMPIRISM_WORLD_LOOKUP.apply(w);
    }
}
