package de.teamlapen.vampirism.api.entity;

import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Interface for TaskMaster entities that provide tasks to faction players.
 */
public interface ITaskMasterEntity extends IEntityWithHome {
    
    /**
     * Get the biome type for this TaskMaster's appearance.
     */
    VillagerType getBiomeType();
    
    /**
     * Set the biome type for this TaskMaster's appearance.
     */
    void setBiomeType(@NotNull VillagerType type);
    
    /**
     * Get the village area this TaskMaster is assigned to.
     */
    @Nullable
    AABB getTargetVillageArea();
}
