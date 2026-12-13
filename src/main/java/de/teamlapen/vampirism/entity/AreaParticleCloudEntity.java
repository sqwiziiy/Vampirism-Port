package de.teamlapen.vampirism.entity;

import de.teamlapen.lib.lib.entity.BasicAreaParticleCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** Temporary, client-rendered particle cloud used by the vampire teleport action. */
public final class AreaParticleCloudEntity extends BasicAreaParticleCloud {
    public AreaParticleCloudEntity(@NotNull EntityType<? extends AreaParticleCloudEntity> type,
                                   @NotNull Level level) {
        super(type, level);
    }
}
