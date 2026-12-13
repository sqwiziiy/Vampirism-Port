package de.teamlapen.vampirism.entity.converted.converter;

import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.convertible.IConvertingHandler;
import net.minecraft.world.entity.PathfinderMob;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Safe stand-in used until converted creature entities and real converting handlers are ported.
 */
class UnavailableConvertingHandler<T extends PathfinderMob> implements IConvertingHandler<T> {

    private static final Logger LOGGER = LogManager.getLogger(UnavailableConvertingHandler.class);

    private final String source;

    UnavailableConvertingHandler(@NotNull String source) {
        this.source = source;
    }

    @Override
    public @Nullable IConvertedCreature<T> createFrom(@NotNull T entity) {
        LOGGER.warn("Skipping conversion for {} via {} because converted creature entities are not ported yet", entity, source);
        return null;
    }
}
