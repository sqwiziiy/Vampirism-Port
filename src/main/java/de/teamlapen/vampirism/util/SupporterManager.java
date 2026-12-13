package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.settings.Supporter;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Loads the faction-specific supporter profiles used by advanced mobs. */
public final class SupporterManager {
    private static final Supporter NO_HUNTER = new Supporter(REFERENCE.HUNTER_PLAYER_KEY, "none", "none", null, Map.of());
    private static final Supporter NO_VAMPIRE = new Supporter(REFERENCE.VAMPIRE_PLAYER_KEY, "none", "none", null, Map.of());
    private static volatile Supporter[][] supporters = {new Supporter[0], new Supporter[0]};

    private SupporterManager() {}

    public static @NotNull Supporter getRandomHunter(@NotNull RandomSource random) {
        Supporter[] entries = supporters[1];
        return entries.length == 0 ? NO_HUNTER : entries[random.nextInt(entries.length)];
    }

    public static @NotNull Supporter getRandomVampire(@NotNull RandomSource random) {
        Supporter[] entries = supporters[0];
        return entries.length == 0 ? NO_VAMPIRE : entries[random.nextInt(entries.length)];
    }

    public static void init() {
        CompletableFuture<?> load = VampirismAPI.settings().getSupportersAsync().thenAccept(optional ->
                optional.ifPresentOrElse(SupporterManager::setSupporters,
                        () -> de.teamlapen.vampirism.VampirismModFabric.LOGGER.warn("Failed to retrieve supporters")));
        load.exceptionally(error -> {
            de.teamlapen.vampirism.VampirismModFabric.LOGGER.error("Failed to initialize supporter profiles", error);
            return null;
        });
    }

    private static void setSupporters(Collection<Supporter> profiles) {
        Supporter[] vampireProfiles = profiles.stream()
                .filter(profile -> profile != null && REFERENCE.VAMPIRE_PLAYER_KEY.equals(profile.faction()))
                .toArray(Supporter[]::new);
        Supporter[] hunterProfiles = profiles.stream()
                .filter(profile -> profile != null && REFERENCE.HUNTER_PLAYER_KEY.equals(profile.faction()))
                .toArray(Supporter[]::new);
        supporters = new Supporter[][]{vampireProfiles, hunterProfiles};
    }
}
