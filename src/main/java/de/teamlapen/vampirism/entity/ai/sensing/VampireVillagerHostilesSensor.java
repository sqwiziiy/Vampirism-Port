package de.teamlapen.vampirism.entity.ai.sensing;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.NearestVisibleLivingEntitySensor;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;

import java.util.HashMap;
import java.util.Map;

/** Vanilla villager hostile sensing with the four zombie-family types removed for converted villagers. */
public final class VampireVillagerHostilesSensor extends NearestVisibleLivingEntitySensor {
    private static final Map<EntityType<?>, Float> ACCEPTABLE_HOSTILES = createHostileMap();

    @Override
    protected boolean isMatchingEntity(LivingEntity observer, LivingEntity candidate) {
        Float distance = ACCEPTABLE_HOSTILES.get(candidate.getType());
        return distance != null && candidate.distanceToSqr(observer) <= (double) distance * distance;
    }

    @Override
    protected MemoryModuleType<LivingEntity> getMemory() {
        return MemoryModuleType.NEAREST_HOSTILE;
    }

    private static Map<EntityType<?>, Float> createHostileMap() {
        Map<EntityType<?>, Float> hostiles = new HashMap<>(VillagerHostilesSensor.ACCEPTABLE_DISTANCE_FROM_HOSTILES);
        hostiles.remove(EntityType.ZOMBIE);
        hostiles.remove(EntityType.ZOMBIE_VILLAGER);
        hostiles.remove(EntityType.DROWNED);
        hostiles.remove(EntityType.HUSK);
        return Map.copyOf(hostiles);
    }
}
