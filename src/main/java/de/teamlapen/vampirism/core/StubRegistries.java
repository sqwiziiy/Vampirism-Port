package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.api.settings.ISettingsProvider;
import de.teamlapen.vampirism.api.settings.Supporter;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Intentionally remaining non-gameplay API placeholder.
 */
public final class StubRegistries {
    private StubRegistries() {}

    /**
     * No online settings API is wired in the Fabric port yet. This does not back
     * gameplay registries and {@link #syncSettingsCache()} is intentionally inert.
     */
    public static final class SettingsProviderStub implements ISettingsProvider {
        @Override
        public boolean isSettingTrue(@NotNull String key) {
            return false;
        }

        @Override
        public @NotNull Optional<String> getSettingsValue(@NotNull String key) {
            return Optional.empty();
        }

        @Override
        public @NotNull CompletableFuture<Optional<Collection<Supporter>>> getSupportersAsync() {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        @Override
        public void syncSettingsCache() {
        }
    }
}
